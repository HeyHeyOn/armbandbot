package com.heyheyon.armbandbot

import android.content.Context
import android.database.sqlite.SQLiteDatabase
import android.database.sqlite.SQLiteOpenHelper
import android.util.Base64
import java.io.File

/** An independent, device-local cache. No text, credentials or final moderation actions. */
internal data class JevScore(val fingerprint: String, val probability: Double)

internal interface JevResultStore {
    fun read(bot: String, ids: Set<String>): Map<String, JevScore>
    fun write(bot: String, values: Map<String, JevScore>)
}

internal class LocalJevResults(context: Context, name: String = "jev-results.db") :
    SQLiteOpenHelper(context.applicationContext, File(context.noBackupFilesDir, name).absolutePath, null, 1),
    JevResultStore {
    companion object {
        @Volatile private var instance: LocalJevResults? = null
        fun shared(context: Context): LocalJevResults = instance ?: synchronized(this) {
            instance ?: LocalJevResults(context).also { instance = it }
        }
    }

    override fun onCreate(db: SQLiteDatabase) {
        db.execSQL("""CREATE TABLE scores (
            bot TEXT NOT NULL, id TEXT NOT NULL, fingerprint BLOB NOT NULL, probability REAL NOT NULL,
            PRIMARY KEY (bot, id)) WITHOUT ROWID""")
    }

    override fun onUpgrade(db: SQLiteDatabase, oldVersion: Int, newVersion: Int) =
        error("Unsupported Jev cache schema")

    private fun encoded(id: String) = Base64.encodeToString(id.toByteArray(Charsets.ISO_8859_1), Base64.NO_WRAP)

    override fun read(bot: String, ids: Set<String>): Map<String, JevScore> = buildMap {
        val db = readableDatabase
        ids.chunked(400).forEach { batch ->
            val keys = batch.associateBy(::encoded)
            val params = keys.keys.joinToString(",") { "?" }
            db.rawQuery("SELECT id,fingerprint,probability FROM scores WHERE bot=? AND id IN ($params)",
                (listOf(bot) + keys.keys).toTypedArray()).use { rows ->
                while (rows.moveToNext()) {
                    val probability = rows.getDouble(2)
                    if (probability in 0.0..1.0) put(keys.getValue(rows.getString(0)),
                        JevScore(String(rows.getBlob(1), Charsets.ISO_8859_1), probability))
                }
            }
        }
    }

    override fun write(bot: String, values: Map<String, JevScore>) {
        val db = writableDatabase
        db.beginTransaction()
        try {
            db.compileStatement("INSERT OR REPLACE INTO scores (bot,id,fingerprint,probability) VALUES (?,?,?,?)").use { stmt ->
                stmt.bindString(1, bot)
                for ((id, score) in values) {
                    stmt.bindString(2, encoded(id))
                    stmt.bindBlob(3, score.fingerprint.toByteArray(Charsets.ISO_8859_1))
                    stmt.bindDouble(4, score.probability)
                    stmt.execute()
                }
            }
            db.setTransactionSuccessful()
        } finally {
            db.endTransaction()
        }
    }

    fun removeBot(bot: String) {
        writableDatabase.delete("scores", "bot=?", arrayOf(bot))
    }
}
