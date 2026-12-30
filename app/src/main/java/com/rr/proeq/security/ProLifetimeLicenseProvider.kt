package com.rr.proeq.security

import android.content.ContentProvider
import android.content.ContentValues
import android.database.Cursor
import android.database.MatrixCursor
import android.net.Uri
import android.os.Binder

/**
 * Read-only cross-app license check for the separately installed RrTube & Transpose app.
 * Only the expected package UID may query the status.
 */
class ProLifetimeLicenseProvider : ContentProvider() {

    override fun onCreate(): Boolean = true

    override fun query(
        uri: Uri,
        projection: Array<out String>?,
        selection: String?,
        selectionArgs: Array<out String>?,
        sortOrder: String?
    ): Cursor {
        val appContext = requireNotNull(context) { "Provider is not attached to a context" }
        val callerPackages = appContext.packageManager.getPackagesForUid(Binder.getCallingUid()).orEmpty()
        if (callerPackages.none { it in AUTHORIZED_CALLER_PACKAGES }) {
            throw SecurityException("Only RrTube & Transpose may read the RrProEQ license status")
        }

        val isLifetimeActive = TrialLicenseManager.getInstance(appContext)
            .evaluateAndHeartbeat()
            .isProUnlocked
        return MatrixCursor(COLUMNS, 1).apply {
            addRow(arrayOf(if (isLifetimeActive) 1 else 0))
        }
    }

    override fun getType(uri: Uri): String? = null

    override fun insert(uri: Uri, values: ContentValues?): Uri? = null

    override fun delete(uri: Uri, selection: String?, selectionArgs: Array<out String>?): Int = 0

    override fun update(
        uri: Uri,
        values: ContentValues?,
        selection: String?,
        selectionArgs: Array<out String>?
    ): Int = 0

    private companion object {
        val AUTHORIZED_CALLER_PACKAGES = setOf(
            "com.example.transpose",
            "com.example.transpose.protest"
        )
        val COLUMNS = arrayOf("is_pro_lifetime")
    }
}
