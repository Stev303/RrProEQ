using System.IO;
using System.Security.Cryptography;
using System.Text;
using System.Text.Json;
using Microsoft.Win32;

namespace RrProEQ.Windows.Security;

public sealed class TrialLicenseUiState
{
    public string DeviceId { get; init; } = "RR-0000-0000-0000";
    public bool IsProUnlocked { get; init; }
    public bool IsTrialExpired { get; init; }
    public bool IsClockTampered { get; init; }
    public long RemainingMillis { get; init; } = TrialLicenseManager.TrialDurationMs;
    public string ActivatedLicenseKey { get; init; } = "";

    public bool HasFullAccess => IsProUnlocked || (!IsTrialExpired && !IsClockTampered && RemainingMillis > 0);

    public string FormatRemainingCompact()
    {
        if (IsProUnlocked) return "PRO LIFETIME";
        if (IsClockTampered) return "JAM DIUBAH!";
        if (IsTrialExpired || RemainingMillis <= 0) return "TRIAL HABIS";

        long totalSeconds = RemainingMillis / 1000L;
        long days = totalSeconds / 86400L;
        long hours = (totalSeconds % 86400L) / 3600L;
        long minutes = (totalSeconds % 3600L) / 60L;

        if (days > 0) return $"TRIAL: {days}h {hours}j";
        if (hours > 0) return $"TRIAL: {hours}j {minutes}m";
        return $"TRIAL: {Math.Max(1L, minutes)}m";
    }

    public string FormatRemainingDetailed()
    {
        if (IsProUnlocked) return "Lisensi Penuh Permanen (Lifetime)";
        if (IsClockTampered) return "Terkunci: Sistem mendeteksi perubahan jam/tanggal PC.";
        if (IsTrialExpired || RemainingMillis <= 0) return "Masa percobaan gratis 3 hari telah berakhir.";

        long totalSeconds = RemainingMillis / 1000L;
        long days = totalSeconds / 86400L;
        long hours = (totalSeconds % 86400L) / 3600L;
        long minutes = (totalSeconds % 3600L) / 60L;
        return $"Sisa Trial Gratis: {days} Hari {hours} Jam {minutes} Menit";
    }
}

internal sealed class VaultRecord
{
    public string DeviceId { get; set; } = "";
    public long FirstSeenWallMs { get; set; }
    public long MaxSeenWallMs { get; set; }
    public long AccumulatedUptimeMs { get; set; }
    public long LastTickCountMs { get; set; }
    public bool ClockTampered { get; set; }
    public string LicenseKey { get; set; } = "";
    public string HmacSignature { get; set; } = "";
}

public sealed class TrialLicenseManager
{
    public const long TrialDurationMs = 3L * 24L * 60L * 60L * 1000L;
    public const string LicensePriceLabel = "Rp 25.000";
    public const string DeveloperWhatsAppNumber = "6285113151791";

    private const string RegistrySubKey = @"Software\RrProEQ";
    private const string RegistryValueName = "SignedVaultPayload";
    private const string CrockfordAlphabet = "0123456789ABCDEFGHJKMNPQRSTVWXYZ";

    private const string MasterLicenseSecret = "RR_PRO_EQ_2026_OFFLINE_HMAC_SECRET_KEY_V1#STEV303";
    private const string VaultIntegritySecret = "RR_PRO_EQ_2026_WIN_VAULT_SIGNING_SALT_V1#STEV303";

    private static readonly Lazy<TrialLicenseManager> LazyInstance = new(() => new TrialLicenseManager());
    public static TrialLicenseManager Instance => LazyInstance.Value;

    private readonly object _syncLock = new();
    public string DeviceId { get; }

    private TrialLicenseManager()
    {
        DeviceId = ComputeWindowsHardwareDeviceId();
    }

    public TrialLicenseUiState EvaluateAndHeartbeat()
    {
        lock (_syncLock)
        {
            long nowWall = DateTimeOffset.UtcNow.ToUnixTimeMilliseconds();
            long nowTick = Environment.TickCount64;

            var candidates = new List<VaultRecord?>
            {
                ReadFromRegistry(),
                ReadFromLocalAppData(),
                ReadFromProgramData()
            }
            .Where(r => r != null && r.DeviceId == DeviceId && VerifyVaultRecord(r))
            .Cast<VaultRecord>()
            .ToList();

            VaultRecord updated;
            if (candidates.Count == 0)
            {
                updated = SignVaultRecord(new VaultRecord
                {
                    DeviceId = DeviceId,
                    FirstSeenWallMs = nowWall,
                    MaxSeenWallMs = nowWall,
                    AccumulatedUptimeMs = 0L,
                    LastTickCountMs = nowTick,
                    ClockTampered = false,
                    LicenseKey = ""
                });
            }
            else
            {
                long earliestInstall = candidates.Min(c => c.FirstSeenWallMs);
                if (earliestInstall <= 0) earliestInstall = nowWall;

                long highestWall = candidates.Max(c => c.MaxSeenWallMs);
                if (highestWall <= 0) highestWall = nowWall;

                long highestUptime = Math.Max(0L, candidates.Max(c => c.AccumulatedUptimeMs));
                long prevTick = Math.Max(0L, candidates.Max(c => c.LastTickCountMs));
                bool existingTamper = candidates.Any(c => c.ClockTampered);
                string savedKey = candidates
                    .Select(c => c.LicenseKey)
                    .FirstOrDefault(k => !string.IsNullOrWhiteSpace(k) && IsActivationKeyValidForDevice(k, DeviceId)) ?? "";

                bool backwardJump = nowWall < highestWall - 120_000L;
                bool isTampered = existingTamper || backwardJump;

                long tickDelta = nowTick >= prevTick
                    ? Math.Clamp(nowTick - prevTick, 0L, 12L * 3600L * 1000L)
                    : Math.Clamp(nowTick, 0L, 12L * 3600L * 1000L);

                updated = SignVaultRecord(new VaultRecord
                {
                    DeviceId = DeviceId,
                    FirstSeenWallMs = earliestInstall,
                    MaxSeenWallMs = Math.Max(highestWall, nowWall),
                    AccumulatedUptimeMs = highestUptime + tickDelta,
                    LastTickCountMs = nowTick,
                    ClockTampered = isTampered,
                    LicenseKey = savedKey
                });
            }

            PersistToAllVaults(updated);
            return MapToUiState(updated, nowWall);
        }
    }

    public (bool Success, string Message, TrialLicenseUiState State) ActivateWithKey(string rawInput)
    {
        lock (_syncLock)
        {
            string formattedKey = NormalizeActivationKey(rawInput);
            if (!IsActivationKeyValidForDevice(formattedKey, DeviceId))
            {
                return (false, $"Kode aktivasi tidak valid untuk ID Perangkat {DeviceId}.", EvaluateAndHeartbeat());
            }

            long nowWall = DateTimeOffset.UtcNow.ToUnixTimeMilliseconds();
            long nowTick = Environment.TickCount64;

            var existing = new List<VaultRecord?>
            {
                ReadFromRegistry(),
                ReadFromLocalAppData(),
                ReadFromProgramData()
            }.FirstOrDefault(r => r != null && r.DeviceId == DeviceId && VerifyVaultRecord(r));

            var unlocked = SignVaultRecord(new VaultRecord
            {
                DeviceId = DeviceId,
                FirstSeenWallMs = existing?.FirstSeenWallMs ?? nowWall,
                MaxSeenWallMs = Math.Max(existing?.MaxSeenWallMs ?? nowWall, nowWall),
                AccumulatedUptimeMs = existing?.AccumulatedUptimeMs ?? 0L,
                LastTickCountMs = nowTick,
                ClockTampered = false,
                LicenseKey = formattedKey
            });

            PersistToAllVaults(unlocked);
            return (true, "Aktivasi berhasil! PRO Lifetime aktif.", MapToUiState(unlocked, nowWall));
        }
    }

    private TrialLicenseUiState MapToUiState(VaultRecord record, long nowWall)
    {
        bool unlocked = !string.IsNullOrWhiteSpace(record.LicenseKey) &&
                        IsActivationKeyValidForDevice(record.LicenseKey, DeviceId);

        if (unlocked)
        {
            return new TrialLicenseUiState
            {
                DeviceId = DeviceId,
                IsProUnlocked = true,
                IsTrialExpired = false,
                IsClockTampered = false,
                RemainingMillis = TrialDurationMs,
                ActivatedLicenseKey = record.LicenseKey
            };
        }

        long wallElapsed = Math.Max(0L, nowWall - record.FirstSeenWallMs);
        long maxWallElapsed = Math.Max(0L, record.MaxSeenWallMs - record.FirstSeenWallMs);
        long effectiveElapsed = Math.Max(wallElapsed, Math.Max(maxWallElapsed, record.AccumulatedUptimeMs));
        long remaining = record.ClockTampered ? 0L : Math.Max(0L, TrialDurationMs - effectiveElapsed);

        return new TrialLicenseUiState
        {
            DeviceId = DeviceId,
            IsProUnlocked = false,
            IsTrialExpired = remaining <= 0L,
            IsClockTampered = record.ClockTampered,
            RemainingMillis = remaining,
            ActivatedLicenseKey = ""
        };
    }

    private static string ComputeWindowsHardwareDeviceId()
    {
        string machineGuid = ReadRegistry64(@"SOFTWARE\Microsoft\Cryptography", "MachineGuid");
        string hwProfileGuid = ReadRegistry64(@"SYSTEM\CurrentControlSet\Control\IDConfigDB\Hardware Profiles\0001", "HwProfileGuid");
        string cpuName = ReadRegistry64(@"HARDWARE\DESCRIPTION\System\CentralProcessor\0", "ProcessorNameString");
        string baseBoardProduct = ReadRegistry64(@"HARDWARE\DESCRIPTION\System\BIOS", "BaseBoardProduct");

        string rawFingerprint = string.Join("|",
            "RRPROEQ-WIN-DEV-V1",
            machineGuid.Trim().ToLowerInvariant(),
            hwProfileGuid.Trim().ToLowerInvariant(),
            cpuName.Trim().ToLowerInvariant(),
            baseBoardProduct.Trim().ToLowerInvariant(),
            Environment.MachineName.Trim().ToLowerInvariant()
        );

        byte[] digest = SHA256.HashData(Encoding.UTF8.GetBytes(rawFingerprint));
        string code = EncodeCrockford(digest, 12);
        return $"RR-{code[..4]}-{code.Substring(4, 4)}-{code.Substring(8, 4)}";
    }

    private static string ReadRegistry64(string subKeyPath, string valueName)
    {
        try
        {
            using var baseKey = RegistryKey.OpenBaseKey(RegistryHive.LocalMachine, RegistryView.Registry64);
            using var subKey = baseKey.OpenSubKey(subKeyPath);
            return subKey?.GetValue(valueName)?.ToString() ?? "";
        }
        catch
        {
            return "";
        }
    }

    public static bool IsActivationKeyValidForDevice(string inputKey, string targetDeviceId)
    {
        string cleanInput = NormalizeActivationKey(inputKey);
        string expected = ComputeExpectedActivationKey(targetDeviceId);
        return CryptographicOperations.FixedTimeEquals(
            Encoding.UTF8.GetBytes(cleanInput),
            Encoding.UTF8.GetBytes(expected)
        );
    }

    private static string ComputeExpectedActivationKey(string targetDeviceId)
    {
        string message = $"RRPROEQ-LIFETIME-ACTIVATE-V1|{targetDeviceId.Trim().ToUpperInvariant()}";
        byte[] macBytes = HmacSha256(MasterLicenseSecret, message);
        string code = EncodeCrockford(macBytes, 16);
        return $"PRO-{code[..4]}-{code.Substring(4, 4)}-{code.Substring(8, 4)}-{code.Substring(12, 4)}";
    }

    public static string NormalizeActivationKey(string raw)
    {
        var sb = new StringBuilder();
        foreach (char ch in raw.ToUpperInvariant())
        {
            char mapped = ch switch
            {
                'O' => '0',
                'I' or 'L' => '1',
                _ => ch
            };
            if (CrockfordAlphabet.Contains(mapped))
                sb.Append(mapped);
        }

        string cleaned = sb.ToString();
        string body;
        if (cleaned.StartsWith("PR0") && cleaned.Length >= 19)
            body = cleaned.Substring(3, 16);
        else if (cleaned.Length >= 16)
            body = cleaned[^16..];
        else
            return raw.Trim().ToUpperInvariant();

        return $"PRO-{body[..4]}-{body.Substring(4, 4)}-{body.Substring(8, 4)}-{body.Substring(12, 4)}";
    }

    private static VaultRecord SignVaultRecord(VaultRecord record)
    {
        string payload = string.Join("|",
            record.DeviceId,
            record.FirstSeenWallMs,
            record.MaxSeenWallMs,
            record.AccumulatedUptimeMs,
            record.LastTickCountMs,
            record.ClockTampered,
            record.LicenseKey
        );
        record.HmacSignature = EncodeCrockford(HmacSha256(VaultIntegritySecret, payload), 24);
        return record;
    }

    private static bool VerifyVaultRecord(VaultRecord record)
    {
        if (string.IsNullOrWhiteSpace(record.DeviceId) || string.IsNullOrWhiteSpace(record.HmacSignature))
            return false;
        string payload = string.Join("|",
            record.DeviceId,
            record.FirstSeenWallMs,
            record.MaxSeenWallMs,
            record.AccumulatedUptimeMs,
            record.LastTickCountMs,
            record.ClockTampered,
            record.LicenseKey
        );
        string expected = EncodeCrockford(HmacSha256(VaultIntegritySecret, payload), 24);
        return CryptographicOperations.FixedTimeEquals(
            Encoding.UTF8.GetBytes(record.HmacSignature),
            Encoding.UTF8.GetBytes(expected)
        );
    }

    private void PersistToAllVaults(VaultRecord record)
    {
        string json = JsonSerializer.Serialize(record);
        try
        {
            using var key = Registry.CurrentUser.CreateSubKey(RegistrySubKey);
            key?.SetValue(RegistryValueName, json, RegistryValueKind.String);
        }
        catch { }

        try
        {
            string dir = Path.Combine(Environment.GetFolderPath(Environment.SpecialFolder.LocalApplicationData), "RrProEQ");
            Directory.CreateDirectory(dir);
            File.WriteAllText(Path.Combine(dir, "sec_vault.dat"), json);
        }
        catch { }

        try
        {
            string dir = Path.Combine(Environment.GetFolderPath(Environment.SpecialFolder.CommonApplicationData), "RrProEQ");
            Directory.CreateDirectory(dir);
            string suffix = DeviceId.Replace("RR-", "").Replace("-", "");
            string file = Path.Combine(dir, $".rrproeq_anchor_{suffix}.dat");
            File.WriteAllText(file, json);
            File.SetAttributes(file, FileAttributes.Hidden);
        }
        catch { }
    }

    private static VaultRecord? ReadFromRegistry()
    {
        try
        {
            using var key = Registry.CurrentUser.OpenSubKey(RegistrySubKey);
            var json = key?.GetValue(RegistryValueName)?.ToString();
            return string.IsNullOrWhiteSpace(json) ? null : JsonSerializer.Deserialize<VaultRecord>(json);
        }
        catch { return null; }
    }

    private static VaultRecord? ReadFromLocalAppData()
    {
        try
        {
            string file = Path.Combine(Environment.GetFolderPath(Environment.SpecialFolder.LocalApplicationData), "RrProEQ", "sec_vault.dat");
            return File.Exists(file) ? JsonSerializer.Deserialize<VaultRecord>(File.ReadAllText(file)) : null;
        }
        catch { return null; }
    }

    private VaultRecord? ReadFromProgramData()
    {
        try
        {
            string suffix = DeviceId.Replace("RR-", "").Replace("-", "");
            string file = Path.Combine(Environment.GetFolderPath(Environment.SpecialFolder.CommonApplicationData), "RrProEQ", $".rrproeq_anchor_{suffix}.dat");
            return File.Exists(file) ? JsonSerializer.Deserialize<VaultRecord>(File.ReadAllText(file)) : null;
        }
        catch { return null; }
    }

    private static byte[] HmacSha256(string secret, string message)
    {
        using var hmac = new HMACSHA256(Encoding.UTF8.GetBytes(secret));
        return hmac.ComputeHash(Encoding.UTF8.GetBytes(message));
    }

    private static string EncodeCrockford(byte[] bytes, int length)
    {
        var sb = new StringBuilder(length);
        for (int i = 0; i < length; i++)
        {
            sb.Append(CrockfordAlphabet[bytes[i % bytes.Length] % 32]);
        }
        return sb.ToString();
    }
}
