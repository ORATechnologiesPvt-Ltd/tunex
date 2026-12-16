package com.zyvo.tunex.database

import android.content.Context
import android.database.sqlite.SQLiteDatabase
import android.database.sqlite.SQLiteOpenHelper

/**
 * Structured local storage. Deliberately plain SQLiteOpenHelper (the spec allows
 * "Room / SQLite"): no annotation processor, no KSP version coupling, and the
 * schema stays readable. All access is from Dispatchers.IO callers.
 */
class TuneXDatabase(context: Context) : SQLiteOpenHelper(
    context.applicationContext, DB_NAME, null, DB_VERSION
) {
    override fun onCreate(db: SQLiteDatabase) {
        db.execSQL("""
            CREATE TABLE conversations (
                id INTEGER PRIMARY KEY AUTOINCREMENT,
                role TEXT NOT NULL,
                content TEXT NOT NULL,
                ts INTEGER NOT NULL
            )
        """.trimIndent())
        db.execSQL("""
            CREATE TABLE tasks (
                id INTEGER PRIMARY KEY AUTOINCREMENT,
                instruction TEXT NOT NULL,
                started_at INTEGER NOT NULL,
                ended_at INTEGER,
                status TEXT NOT NULL,
                steps INTEGER NOT NULL DEFAULT 0,
                summary TEXT NOT NULL DEFAULT ''
            )
        """.trimIndent())
        db.execSQL("""
            CREATE TABLE steps (
                id INTEGER PRIMARY KEY AUTOINCREMENT,
                task_id INTEGER NOT NULL,
                action TEXT NOT NULL,
                result TEXT NOT NULL,
                verified INTEGER NOT NULL DEFAULT 0,
                ts INTEGER NOT NULL
            )
        """.trimIndent())
        db.execSQL("""
            CREATE TABLE preferences (key TEXT PRIMARY KEY, value TEXT NOT NULL)
        """.trimIndent())
    }

    override fun onUpgrade(db: SQLiteDatabase, oldVersion: Int, newVersion: Int) {
        // v1 baseline: no migrations yet.
    }

    fun addMessage(role: String, content: String) {
        writableDatabase.insert("conversations", null, android.content.ContentValues().apply {
            put("role", role); put("content", content); put("ts", System.currentTimeMillis())
        })
    }

    fun recentMessages(limit: Int = 20): List<ConversationMessage> {
        val out = mutableListOf<ConversationMessage>()
        val c = readableDatabase.rawQuery(
            "SELECT id,role,content,ts FROM conversations ORDER BY id DESC LIMIT ?",
            arrayOf(limit.toString())
        )
        c.use {
            while (it.moveToNext()) out.add(
                ConversationMessage(it.getLong(0), it.getString(1), it.getString(2), it.getLong(3))
            )
        }
        return out.asReversed()
    }

    fun newTask(instruction: String): Long = writableDatabase.insert(
        "tasks", null, android.content.ContentValues().apply {
            put("instruction", instruction)
            put("started_at", System.currentTimeMillis())
            put("status", "running")
        }
    )

    fun finishTask(id: Long, status: String, steps: Int, summary: String) {
        writableDatabase.update("tasks", android.content.ContentValues().apply {
            put("status", status); put("ended_at", System.currentTimeMillis())
            put("steps", steps); put("summary", summary.take(500))
        }, "id=?", arrayOf(id.toString()))
    }

    fun addStep(taskId: Long, action: String, result: String, verified: Boolean) {
        writableDatabase.insert("steps", null, android.content.ContentValues().apply {
            put("task_id", taskId); put("action", action.take(300))
            put("result", result.take(500)); put("verified", if (verified) 1 else 0)
            put("ts", System.currentTimeMillis())
        })
    }

    fun stepsFor(taskId: Long): List<StepRecord> {
        val out = mutableListOf<StepRecord>()
        val c = readableDatabase.rawQuery(
            "SELECT id,task_id,action,result,verified,ts FROM steps WHERE task_id=? ORDER BY id",
            arrayOf(taskId.toString())
        )
        c.use {
            while (it.moveToNext()) out.add(
                StepRecord(it.getLong(0), it.getLong(1), it.getString(2), it.getString(3), it.getInt(4) == 1, it.getLong(5))
            )
        }
        return out
    }

    fun recentTasks(limit: Int = 30): List<TaskRecord> {
        val out = mutableListOf<TaskRecord>()
        val c = readableDatabase.rawQuery(
            "SELECT id,instruction,started_at,ended_at,status,steps,summary FROM tasks ORDER BY id DESC LIMIT ?",
            arrayOf(limit.toString())
        )
        c.use {
            while (it.moveToNext()) out.add(
                TaskRecord(
                    it.getLong(0), it.getString(1), it.getLong(2),
                    if (it.isNull(3)) null else it.getLong(3),
                    it.getString(4), it.getInt(5), it.getString(6)
                )
            )
        }
        return out
    }

    fun clearHistory() {
        writableDatabase.execSQL("DELETE FROM steps")
        writableDatabase.execSQL("DELETE FROM tasks")
        writableDatabase.execSQL("DELETE FROM conversations")
    }

    fun getPref(key: String, default: String = ""): String {
        val c = readableDatabase.rawQuery("SELECT value FROM preferences WHERE key=?", arrayOf(key))
        c.use { return if (it.moveToFirst()) it.getString(0) else default }
    }

    fun setPref(key: String, value: String) {
        writableDatabase.insertWithOnConflict(
            "preferences", null, android.content.ContentValues().apply {
                put("key", key); put("value", value)
            }, SQLiteDatabase.CONFLICT_REPLACE
        )
    }

    companion object {
        private const val DB_NAME = "tunex.db"
        private const val DB_VERSION = 1
    }
}
