package com.rr.proeq.data

import android.content.ContentValues
import android.content.Context
import android.database.sqlite.SQLiteDatabase
import android.database.sqlite.SQLiteOpenHelper

data class PresetEntity(
    val id: Long = 0L,
    val name: String,
    val category: String,
    val payloadJson: String,
    val createdAt: Long = System.currentTimeMillis()
)

class PresetDatabaseHelper private constructor(context: Context) :
    SQLiteOpenHelper(context.applicationContext, DATABASE_NAME, null, DATABASE_VERSION) {

    companion object {
        private const val DATABASE_NAME = "rr_pro_eq_presets.db"
        private const val DATABASE_VERSION = 2
        private const val TABLE_PRESETS = "presets"
        private const val TABLE_TRIAL_VAULT = "trial_vault"

        private const val COL_ID = "id"
        private const val COL_NAME = "name"
        private const val COL_CATEGORY = "category"
        private const val COL_PAYLOAD = "payload_json"
        private const val COL_CREATED_AT = "created_at"

        private const val COL_VAULT_KEY = "vault_key"
        private const val COL_VAULT_VALUE = "vault_value"

        @Volatile
        private var INSTANCE: PresetDatabaseHelper? = null

        fun getInstance(context: Context): PresetDatabaseHelper {
            return INSTANCE ?: synchronized(this) {
                val instance = PresetDatabaseHelper(context.applicationContext)
                INSTANCE = instance
                instance
            }
        }
    }

    override fun onCreate(db: SQLiteDatabase) {
        db.execSQL(
            """
            CREATE TABLE $TABLE_PRESETS (
                $COL_ID INTEGER PRIMARY KEY AUTOINCREMENT,
                $COL_NAME TEXT NOT NULL,
                $COL_CATEGORY TEXT NOT NULL,
                $COL_PAYLOAD TEXT NOT NULL,
                $COL_CREATED_AT INTEGER NOT NULL
            )
            """.trimIndent()
        )
        createVaultTable(db)
    }

    private fun createVaultTable(db: SQLiteDatabase) {
        db.execSQL(
            """
            CREATE TABLE IF NOT EXISTS $TABLE_TRIAL_VAULT (
                $COL_VAULT_KEY TEXT PRIMARY KEY,
                $COL_VAULT_VALUE TEXT NOT NULL
            )
            """.trimIndent()
        )
    }

    override fun onUpgrade(db: SQLiteDatabase, oldVersion: Int, newVersion: Int) {
        if (oldVersion < 2) {
            createVaultTable(db)
        }
    }

    fun saveVaultRecord(key: String, value: String) {
        try {
            val values = ContentValues().apply {
                put(COL_VAULT_KEY, key)
                put(COL_VAULT_VALUE, value)
            }
            writableDatabase.insertWithOnConflict(
                TABLE_TRIAL_VAULT,
                null,
                values,
                SQLiteDatabase.CONFLICT_REPLACE
            )
        } catch (_: Exception) {
        }
    }

    fun getVaultRecord(key: String): String? {
        return try {
            readableDatabase.query(
                TABLE_TRIAL_VAULT,
                arrayOf(COL_VAULT_VALUE),
                "$COL_VAULT_KEY = ?",
                arrayOf(key),
                null, null, null
            ).use { cursor ->
                if (cursor.moveToFirst()) cursor.getString(0) else null
            }
        } catch (_: Exception) {
            null
        }
    }

    fun getAllPresets(): List<PresetEntity> {
        val list = mutableListOf<PresetEntity>()
        val db = readableDatabase
        db.query(
            TABLE_PRESETS,
            arrayOf(COL_ID, COL_NAME, COL_CATEGORY, COL_PAYLOAD, COL_CREATED_AT),
            null, null, null, null,
            "$COL_CREATED_AT DESC"
        ).use { cursor ->
            while (cursor.moveToNext()) {
                list.add(
                    PresetEntity(
                        id = cursor.getLong(0),
                        name = cursor.getString(1),
                        category = cursor.getString(2),
                        payloadJson = cursor.getString(3),
                        createdAt = cursor.getLong(4)
                    )
                )
            }
        }
        return list
    }

    fun insertPreset(preset: PresetEntity): Long {
        val values = ContentValues().apply {
            put(COL_NAME, preset.name)
            put(COL_CATEGORY, preset.category)
            put(COL_PAYLOAD, preset.payloadJson)
            put(COL_CREATED_AT, preset.createdAt)
        }
        return writableDatabase.insert(TABLE_PRESETS, null, values)
    }

    fun updatePreset(preset: PresetEntity) {
        val values = ContentValues().apply {
            put(COL_NAME, preset.name)
            put(COL_CATEGORY, preset.category)
            put(COL_PAYLOAD, preset.payloadJson)
            put(COL_CREATED_AT, preset.createdAt)
        }
        writableDatabase.update(TABLE_PRESETS, values, "$COL_ID = ?", arrayOf(preset.id.toString()))
    }

    fun renamePreset(id: Long, newName: String) {
        val values = ContentValues().apply {
            put(COL_NAME, newName)
        }
        writableDatabase.update(TABLE_PRESETS, values, "$COL_ID = ?", arrayOf(id.toString()))
    }

    fun deletePresetById(id: Long) {
        writableDatabase.delete(TABLE_PRESETS, "$COL_ID = ?", arrayOf(id.toString()))
    }

    fun deletePresetsByIds(ids: List<Long>) {
        if (ids.isEmpty()) return
        val placeholders = ids.joinToString(",") { "?" }
        val args = ids.map { it.toString() }.toTypedArray()
        writableDatabase.delete(TABLE_PRESETS, "$COL_ID IN ($placeholders)", args)
    }
}
