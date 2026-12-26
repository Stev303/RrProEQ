package com.rr.proeq.security

import android.annotation.SuppressLint
import android.content.ContentValues
import android.content.Context
import android.os.Build
import android.os.Environment
import android.os.SystemClock
import android.provider.MediaStore
import android.provider.Settings
import com.google.gson.Gson
import com.rr.proeq.data.PresetDatabaseHelper
import java.io.File
import java.nio.charset.StandardCharsets
import java.security.MessageDigest
import javax.crypto.Mac
import javax.crypto.spec.SecretKeySpec

data class TrialLicenseUiState(
    val deviceId: String = "RR-0000-0000-0000",
    val isProUnlocked: Boolean = false,
    val isTrialExpired: Boolean = false,
    val isClockTampered: Boolean = false,
    val remainingMillis: Long = TrialLicenseManager.TRIAL_DURATION_MS,
    val activatedLicenseKey: String = ""
) {
    val hasFullAccess: Boolean
        get() = isProUnlocked || (!isTrialExpired && !isClockTampered && remainingMillis > 0L)

    fun formatRemainingCompact(): String {
        if (isProUnlocked) return "PRO LIFETIME"
        if (isClockTampered) return "JAM DIUBAH!"
        if (isTrialExpired || remainingMillis <= 0L) return "TRIAL HABIS"

        val totalSeconds = remainingMillis / 1000L
        val days = totalSeconds / 86400L
        val hours = (totalSeconds % 86400L) / 3600L
        val minutes = (totalSeconds % 3600L) / 60L

        return when {
            days > 0L -> "TRIAL: ${days}h ${hours}j"
            hours > 0L -> "TRIAL: ${hours}j ${minutes}m"
            else -> "TRIAL: ${minutes.coerceAtLeast(1L)}m"
        }
    }

    fun formatRemainingDetailed(): String {
        if (isProUnlocked) return "Lisensi Penuh Permanen (Lifetime)"
        if (isClockTampered) return "Terkunci: Sistem mendeteksi perubahan jam/tanggal perangkat."
        if (isTrialExpired || remainingMillis <= 0L) return "Masa percobaan gratis 3 hari telah berakhir."

        val totalSeconds = remainingMillis / 1000L
        val days = totalSeconds / 86400L
        val hours = (totalSeconds % 86400L) / 3600L
        val minutes = (totalSeconds % 3600L) / 60L
        return "Sisa Trial Gratis: $days Hari $hours Jam $minutes Menit"
    }
}

private data class VaultRecord(
    val deviceId: String = "",
    val firstSeenWallMs: Long = 0L,
    val maxSeenWallMs: Long = 0L,
    val accumulatedUptimeMs: Long = 0L,
    val lastElapsedRealtimeMs: Long = 0L,
    val clockTampered: Boolean = false,
    val licenseKey: String = "",
    val hmacSignature: String = ""
)

class TrialLicenseManager private constructor(context: Context) {

    companion object {
        const val TRIAL_DURATION_MS: Long = 3L * 24L * 60L * 60L * 1000L // 72 Hours (3 Days)
        const val LICENSE_PRICE_LABEL: String = "Rp 25.000"
        const val DEVELOPER_WHATSAPP_NUMBER: String = "6285113151791"

        private const val PREFS_NAME = "rr_pro_eq_sec_vault_v1"
        private const val KEY_VAULT_JSON = "signed_vault_payload"
        private const val CROCKFORD_ALPHABET = "0123456789ABCDEFGHJKMNPQRSTVWXYZ"

        // Master HMAC secret key (must match RrProEQ-Admin-Keygen.html)
        private const val MASTER_LICENSE_SECRET = "RR_PRO_EQ_2026_OFFLINE_HMAC_SECRET_KEY_V1#STEV303"
        private const val VAULT_INTEGRITY_SECRET = "RR_PRO_EQ_2026_VAULT_SIGNING_SALT_V1#STEV303"

        @Volatile
        private var INSTANCE: TrialLicenseManager? = null

        fun getInstance(context: Context): TrialLicenseManager {
            return INSTANCE ?: synchronized(this) {
                val instance = TrialLicenseManager(context.applicationContext)
                INSTANCE = instance
                instance
            }
        }
    }

    private val appContext = context.applicationContext
    private val prefs = appContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
    private val dbHelper = PresetDatabaseHelper.getInstance(appContext)
    private val gson = Gson()

    val deviceId: String = computeHardwareDeviceId()

    @Synchronized
    fun evaluateAndHeartbeat(): TrialLicenseUiState {
        val nowWall = System.currentTimeMillis()
        val nowElapsed = SystemClock.elapsedRealtime()

        val candidates = listOfNotNull(
            readFromPrefs(),
            readFromSqlite(),
            readFromMediaAnchor(),
            readFromExternalFileAnchor()
        ).filter { it.deviceId == deviceId && verifyVaultRecord(it) }

        val updatedRecord: VaultRecord = if (candidates.isEmpty()) {
            // First time ever on this device: initialize clean 3-day trial anchor
            signVaultRecord(
                VaultRecord(
                    deviceId = deviceId,
                    firstSeenWallMs = nowWall,
                    maxSeenWallMs = nowWall,
                    accumulatedUptimeMs = 0L,
                    lastElapsedRealtimeMs = nowElapsed,
                    clockTampered = false,
                    licenseKey = ""
                )
            )
        } else {
            // Merge anti-cheat state across all storage vaults:
            // Earliest install timestamp, highest seen wall clock, highest accumulated uptime, any tamper flag, and valid license key
            val earliestInstall = candidates.minOf { it.firstSeenWallMs }.takeIf { it > 0L } ?: nowWall
            val highestWall = candidates.maxOf { it.maxSeenWallMs }.takeIf { it > 0L } ?: nowWall
            val highestUptime = candidates.maxOf { it.accumulatedUptimeMs }.coerceAtLeast(0L)
            val prevElapsed = candidates.maxOf { it.lastElapsedRealtimeMs }.coerceAtLeast(0L)
            val existingTamper = candidates.any { it.clockTampered }
            val validSavedKey = candidates.map { it.licenseKey }
                .firstOrNull { it.isNotBlank() && isActivationKeyValidForDevice(it, deviceId) } ?: ""

            // Detect backward clock manipulation (> 2 minutes backward jump)
            val backwardJumpDetected = (nowWall < highestWall - 120_000L)
            val isTampered = existingTamper || backwardJumpDetected

            // Monotonic uptime accumulation (immune to system date/time edits)
            val uptimeDelta = if (nowElapsed >= prevElapsed) {
                (nowElapsed - prevElapsed).coerceIn(0L, 12L * 3600L * 1000L)
            } else {
                // Device rebooted since last check
                nowElapsed.coerceIn(0L, 12L * 3600L * 1000L)
            }

            val newAccumulatedUptime = highestUptime + uptimeDelta
            val newMaxWall = maxOf(highestWall, nowWall)

            signVaultRecord(
                VaultRecord(
                    deviceId = deviceId,
                    firstSeenWallMs = earliestInstall,
                    maxSeenWallMs = newMaxWall,
                    accumulatedUptimeMs = newAccumulatedUptime,
                    lastElapsedRealtimeMs = nowElapsed,
                    clockTampered = isTampered,
                    licenseKey = validSavedKey
                )
            )
        }

        persistToAllVaults(updatedRecord)
        return mapToUiState(updatedRecord, nowWall)
    }

    @Synchronized
    fun activateWithKey(rawInputKey: String): Result<TrialLicenseUiState> {
        val formattedKey = normalizeActivationKey(rawInputKey)
        if (!isActivationKeyValidForDevice(formattedKey, deviceId)) {
            return Result.failure(
                IllegalArgumentException("Kode aktivasi tidak valid untuk ID Perangkat $deviceId.")
            )
        }

        val current = evaluateAndHeartbeat()
        val nowWall = System.currentTimeMillis()
        val nowElapsed = SystemClock.elapsedRealtime()

        val existing = listOfNotNull(readFromPrefs(), readFromSqlite(), readFromMediaAnchor(), readFromExternalFileAnchor())
            .firstOrNull { it.deviceId == deviceId && verifyVaultRecord(it) }

        val unlockedRecord = signVaultRecord(
            VaultRecord(
                deviceId = deviceId,
                firstSeenWallMs = existing?.firstSeenWallMs ?: nowWall,
                maxSeenWallMs = maxOf(existing?.maxSeenWallMs ?: nowWall, nowWall),
                accumulatedUptimeMs = existing?.accumulatedUptimeMs ?: 0L,
                lastElapsedRealtimeMs = nowElapsed,
                clockTampered = false,
                licenseKey = formattedKey
            )
        )
        persistToAllVaults(unlockedRecord)
        val uiState = mapToUiState(unlockedRecord, nowWall)
        return Result.success(uiState)
    }

    private fun mapToUiState(record: VaultRecord, nowWall: Long): TrialLicenseUiState {
        val unlocked = record.licenseKey.isNotBlank() &&
            isActivationKeyValidForDevice(record.licenseKey, deviceId)

        if (unlocked) {
            return TrialLicenseUiState(
                deviceId = deviceId,
                isProUnlocked = true,
                isTrialExpired = false,
                isClockTampered = false,
                remainingMillis = TRIAL_DURATION_MS,
                activatedLicenseKey = record.licenseKey
            )
        }

        val wallElapsed = (nowWall - record.firstSeenWallMs).coerceAtLeast(0L)
        val maxWallElapsed = (record.maxSeenWallMs - record.firstSeenWallMs).coerceAtLeast(0L)
        val effectiveElapsed = maxOf(wallElapsed, maxWallElapsed, record.accumulatedUptimeMs)
        val remaining = if (record.clockTampered) 0L else (TRIAL_DURATION_MS - effectiveElapsed).coerceAtLeast(0L)

        return TrialLicenseUiState(
            deviceId = deviceId,
            isProUnlocked = false,
            isTrialExpired = remaining <= 0L,
            isClockTampered = record.clockTampered,
            remainingMillis = remaining,
            activatedLicenseKey = ""
        )
    }

    @SuppressLint("HardwareIds")
    private fun computeHardwareDeviceId(): String {
        val androidId = runCatching {
            Settings.Secure.getString(appContext.contentResolver, Settings.Secure.ANDROID_ID)
        }.getOrNull().orEmpty().ifBlank { "unknown_android_id" }

        val rawFingerprint = listOf(
            "RRPROEQ-DEV-V1",
            androidId.lowercase().trim(),
            Build.BOARD.lowercase().trim(),
            Build.BRAND.lowercase().trim(),
            Build.DEVICE.lowercase().trim(),
            Build.HARDWARE.lowercase().trim()
        ).joinToString("|")

        val digest = MessageDigest.getInstance("SHA-256")
            .digest(rawFingerprint.toByteArray(StandardCharsets.UTF_8))

        val code = encodeCrockford(digest, 12)
        return "RR-${code.substring(0, 4)}-${code.substring(4, 8)}-${code.substring(8, 12)}"
    }

    fun isActivationKeyValidForDevice(inputKey: String, targetDeviceId: String): Boolean {
        val cleanInput = normalizeActivationKey(inputKey)
        val expected = computeExpectedActivationKey(targetDeviceId)
        return MessageDigest.isEqual(
            cleanInput.toByteArray(StandardCharsets.UTF_8),
            expected.toByteArray(StandardCharsets.UTF_8)
        )
    }

    private fun computeExpectedActivationKey(targetDeviceId: String): String {
        val message = "RRPROEQ-LIFETIME-ACTIVATE-V1|${targetDeviceId.uppercase().trim()}"
        val macBytes = hmacSha256(MASTER_LICENSE_SECRET, message)
        val code = encodeCrockford(macBytes, 16)
        return "PRO-${code.substring(0, 4)}-${code.substring(4, 8)}-${code.substring(8, 12)}-${code.substring(12, 16)}"
    }

    fun normalizeActivationKey(raw: String): String {
        val normalized = raw.uppercase()
            .replace('O', '0')
            .replace('I', '1')
            .replace('L', '1')

        // The admin tool copies a full WhatsApp reply, not only the key.
        // Extract the formatted PRO token so trailing message text cannot corrupt it.
        val token = Regex(
            """(?<![A-Z0-9])PR[O0][\\s-]*((?:[0-9A-HJKMNP-TV-Z]{4}[\\s-]*){4})(?![0-9A-Z])"""
        ).find(normalized)?.groupValues?.get(1)
        val cleaned = (token ?: normalized).filter { it in CROCKFORD_ALPHABET }
        val body = when {
            token != null && cleaned.length == 16 -> cleaned
            token == null && cleaned.length == 16 -> cleaned
            else -> return raw.uppercase().trim()
        }

        return "PRO-${body.substring(0, 4)}-${body.substring(4, 8)}-${body.substring(8, 12)}-${body.substring(12, 16)}"
    }

    private fun signVaultRecord(record: VaultRecord): VaultRecord {
        val payloadToSign = listOf(
            record.deviceId,
            record.firstSeenWallMs,
            record.maxSeenWallMs,
            record.accumulatedUptimeMs,
            record.lastElapsedRealtimeMs,
            record.clockTampered,
            record.licenseKey
        ).joinToString("|")
        val sig = encodeCrockford(hmacSha256(VAULT_INTEGRITY_SECRET, payloadToSign), 24)
        return record.copy(hmacSignature = sig)
    }

    private fun verifyVaultRecord(record: VaultRecord): Boolean {
        if (record.deviceId.isBlank() || record.hmacSignature.isBlank()) return false
        val expected = signVaultRecord(record.copy(hmacSignature = "")).hmacSignature
        return MessageDigest.isEqual(
            record.hmacSignature.toByteArray(StandardCharsets.UTF_8),
            expected.toByteArray(StandardCharsets.UTF_8)
        )
    }

    private fun persistToAllVaults(record: VaultRecord) {
        val json = gson.toJson(record)
        try {
            prefs.edit().putString(KEY_VAULT_JSON, json).apply()
        } catch (_: Exception) {
        }
        try {
            dbHelper.saveVaultRecord(KEY_VAULT_JSON, json)
        } catch (_: Exception) {
        }
        try {
            writeToMediaAnchor(json)
        } catch (_: Exception) {
        }
        try {
            writeToExternalFileAnchor(json)
        } catch (_: Exception) {
        }
    }

    private fun readFromPrefs(): VaultRecord? {
        return try {
            val json = prefs.getString(KEY_VAULT_JSON, null) ?: return null
            gson.fromJson(json, VaultRecord::class.java)
        } catch (_: Exception) {
            null
        }
    }

    private fun readFromSqlite(): VaultRecord? {
        return try {
            val json = dbHelper.getVaultRecord(KEY_VAULT_JSON) ?: return null
            gson.fromJson(json, VaultRecord::class.java)
        } catch (_: Exception) {
            null
        }
    }

    private fun anchorFileName(): String {
        val suffix = deviceId.replace("RR-", "").replace("-", "")
        return "rrproeq_vault_$suffix.txt"
    }

    private fun legacyAnchorFileName(): String {
        val suffix = deviceId.replace("RR-", "").replace("-", "")
        return ".rrproeq_anchor_$suffix.dat"
    }

    private fun writeToMediaAnchor(json: String) {
        val fileName = anchorFileName()
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            val resolver = appContext.contentResolver
            val collection = MediaStore.Downloads.EXTERNAL_CONTENT_URI
            val selection = "${MediaStore.MediaColumns.DISPLAY_NAME} = ?"
            val args = arrayOf(fileName)

            val existingUri = resolver.query(
                collection,
                arrayOf(MediaStore.MediaColumns._ID),
                selection, args, null
            )?.use { cursor ->
                if (cursor.moveToFirst()) {
                    val id = cursor.getLong(0)
                    android.content.ContentUris.withAppendedId(collection, id)
                } else null
            }

            val targetUri = existingUri ?: run {
                val values = ContentValues().apply {
                    put(MediaStore.MediaColumns.DISPLAY_NAME, fileName)
                    put(MediaStore.MediaColumns.MIME_TYPE, "application/octet-stream")
                    put(MediaStore.MediaColumns.RELATIVE_PATH, Environment.DIRECTORY_DOWNLOADS)
                }
                resolver.insert(collection, values)
            }

            targetUri?.let { uri ->
                resolver.openOutputStream(uri, "wt")?.use { out ->
                    out.write(json.toByteArray(StandardCharsets.UTF_8))
                }
            }
        } else {
            @Suppress("DEPRECATION")
            val dir = Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_DOWNLOADS)
            if (!dir.exists()) dir.mkdirs()
            File(dir, fileName).writeText(json, StandardCharsets.UTF_8)
        }
    }

    private fun readFromMediaAnchor(): VaultRecord? {
        return try {
            val fileName = anchorFileName()
            val text = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                var foundText: String? = null
                val resolver = appContext.contentResolver
                val collection = MediaStore.Downloads.EXTERNAL_CONTENT_URI
                for (fname in listOf(anchorFileName(), legacyAnchorFileName())) {
                    val candidate = resolver.query(
                        collection,
                        arrayOf(MediaStore.MediaColumns._ID),
                        "${MediaStore.MediaColumns.DISPLAY_NAME} = ?",
                        arrayOf(fname),
                        null
                    )?.use { cursor ->
                        if (cursor.moveToFirst()) {
                            val id = cursor.getLong(0)
                            val uri = android.content.ContentUris.withAppendedId(collection, id)
                            resolver.openInputStream(uri)?.bufferedReader(StandardCharsets.UTF_8)?.use { it.readText() }
                        } else null
                    }
                    if (!candidate.isNullOrBlank()) {
                        foundText = candidate
                        break
                    }
                }
                foundText
            } else {
                @Suppress("DEPRECATION")
                val file = File(Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_DOWNLOADS), fileName)
                if (file.exists()) file.readText(StandardCharsets.UTF_8) else null
            }
            if (text.isNullOrBlank()) null else gson.fromJson(text, VaultRecord::class.java)
        } catch (_: Exception) {
            null
        }
    }

    private fun hmacSha256(secret: String, message: String): ByteArray {
        val mac = Mac.getInstance("HmacSHA256")
        val keySpec = SecretKeySpec(secret.toByteArray(StandardCharsets.UTF_8), "HmacSHA256")
        mac.init(keySpec)
        return mac.doFinal(message.toByteArray(StandardCharsets.UTF_8))
    }

    private fun encodeCrockford(bytes: ByteArray, length: Int): String {
        val sb = StringBuilder(length)
        for (i in 0 until length) {
            val unsigned = bytes[i % bytes.size].toInt() and 0xFF
            sb.append(CROCKFORD_ALPHABET[unsigned % 32])
        }
        return sb.toString()
    }

    private fun externalAnchorFile(): File {
        val suffix = deviceId.replace("RR-", "").replace("-", "")
        @Suppress("DEPRECATION")
        val dir = File(Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_DOWNLOADS), "RrProEQ")
        if (!dir.exists()) dir.mkdirs()
        return File(dir, ".vault_$suffix.dat")
    }

    private fun writeToExternalFileAnchor(json: String) {
        val file = externalAnchorFile()
        file.parentFile?.mkdirs()
        file.writeText(json, StandardCharsets.UTF_8)
    }

    private fun readFromExternalFileAnchor(): VaultRecord? {
        return try {
            val file = externalAnchorFile()
            if (!file.exists()) return null
            val text = file.readText(StandardCharsets.UTF_8)
            if (text.isBlank()) null else gson.fromJson(text, VaultRecord::class.java)
        } catch (_: Exception) {
            null
        }
    }
}
