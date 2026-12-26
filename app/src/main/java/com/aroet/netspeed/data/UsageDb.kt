package com.aroet.netspeed.data

import android.content.ContentValues
import android.content.Context
import android.database.sqlite.SQLiteDatabase
import android.database.sqlite.SQLiteOpenHelper

/** Bytes used on a single local calendar day. [day] is a local epoch-day number. */
data class DayUsage(val day: Long, val mobile: Long, val wifi: Long) {
    val total: Long get() = mobile + wifi
}

/**
 * Daily usage and speed-test history in plain SQLite.
 * Exactly one instance lives in [com.aroet.netspeed.InetSpeedApp]; the widget, service and UI all share it.
 */
class UsageDb(context: Context) :
    SQLiteOpenHelper(context.applicationContext, "usage.db", null, VERSION), UsageStore {

    override fun onCreate(db: SQLiteDatabase) {
        db.execSQL(
            "CREATE TABLE daily (" +
                "day INTEGER PRIMARY KEY, " +
                "mobile INTEGER NOT NULL DEFAULT 0, " +
                "wifi INTEGER NOT NULL DEFAULT 0)"
        )
        createSpeedTestsTable(db)
    }

    override fun onUpgrade(db: SQLiteDatabase, oldVersion: Int, newVersion: Int) {
        createSpeedTestsTable(db)
        if (!hasSpeedTestColumn(db, "jitter")) {
            db.execSQL("ALTER TABLE speed_tests ADD COLUMN jitter INTEGER NOT NULL DEFAULT 0")
        }
        if (!hasSpeedTestColumn(db, "loss")) {
            db.execSQL("ALTER TABLE speed_tests ADD COLUMN loss INTEGER NOT NULL DEFAULT 0")
        }
        if (!hasSpeedTestColumn(db, "server")) {
            db.execSQL("ALTER TABLE speed_tests ADD COLUMN server TEXT NOT NULL DEFAULT ''")
        }
        if (!hasSpeedTestColumn(db, "data_capped")) {
            db.execSQL("ALTER TABLE speed_tests ADD COLUMN data_capped INTEGER NOT NULL DEFAULT 0")
        }
    }

    private fun createSpeedTestsTable(db: SQLiteDatabase) {
        db.execSQL(
            "CREATE TABLE IF NOT EXISTS speed_tests (" +
                "id INTEGER PRIMARY KEY AUTOINCREMENT, " +
                "timestamp INTEGER NOT NULL, " +
                "isp_name TEXT NOT NULL, " +
                "conn_type TEXT NOT NULL, " +
                "ping INTEGER NOT NULL, " +
                "jitter INTEGER NOT NULL DEFAULT 0, " +
                "loss INTEGER NOT NULL DEFAULT 0, " +
                "download INTEGER NOT NULL, " +
                "upload INTEGER NOT NULL, " +
                "server TEXT NOT NULL DEFAULT '', " +
                "data_capped INTEGER NOT NULL DEFAULT 0)"
        )
    }

    private fun hasSpeedTestColumn(db: SQLiteDatabase, name: String): Boolean =
        db.rawQuery("PRAGMA table_info(speed_tests)", null).use { cursor ->
            var found = false
            while (cursor.moveToNext()) {
                if (cursor.getString(1) == name) {
                    found = true
                    break
                }
            }
            found
        }

    // ---- daily usage -------------------------------------------------------------------------

    /** Adds [mobile] / [wifi] bytes to [day]. */
    override fun add(day: Long, mobile: Long, wifi: Long) {
        if (mobile <= 0L && wifi <= 0L) return
        val db = writableDatabase
        db.beginTransaction()
        try {
            db.execSQL("INSERT OR IGNORE INTO daily(day, mobile, wifi) VALUES(?, 0, 0)", arrayOf<Any>(day))
            db.execSQL(
                "UPDATE daily SET mobile = mobile + ?, wifi = wifi + ? WHERE day = ?",
                arrayOf<Any>(mobile.coerceAtLeast(0L), wifi.coerceAtLeast(0L), day)
            )
            db.setTransactionSuccessful()
        } finally {
            db.endTransaction()
        }
    }

    /** Raises a day's counters to at least the given values. Never lowers anything. */
    fun raiseDay(day: Long, mobile: Long, wifi: Long) {
        if (mobile <= 0L && wifi <= 0L) return
        val db = writableDatabase
        db.beginTransaction()
        try {
            db.execSQL("INSERT OR IGNORE INTO daily(day, mobile, wifi) VALUES(?, 0, 0)", arrayOf<Any>(day))
            db.execSQL(
                "UPDATE daily SET mobile = MAX(mobile, ?), wifi = MAX(wifi, ?) WHERE day = ?",
                arrayOf<Any>(mobile.coerceAtLeast(0L), wifi.coerceAtLeast(0L), day)
            )
            db.setTransactionSuccessful()
        } finally {
            db.endTransaction()
        }
    }

    override fun get(day: Long): DayUsage = range(day, day).firstOrNull() ?: DayUsage(day, 0L, 0L)

    /** Rows between [from] and [to] (inclusive). Days without traffic have no row. */
    fun range(from: Long, to: Long): List<DayUsage> {
        val out = ArrayList<DayUsage>()
        readableDatabase.rawQuery(
            "SELECT day, mobile, wifi FROM daily WHERE day BETWEEN ? AND ? ORDER BY day ASC",
            arrayOf(from.toString(), to.toString())
        ).use { c ->
            while (c.moveToNext()) out.add(DayUsage(c.getLong(0), c.getLong(1), c.getLong(2)))
        }
        return out
    }

    fun all(): List<DayUsage> = range(0L, Long.MAX_VALUE / 2)

    override fun sumMobile(from: Long, to: Long): Long =
        readableDatabase.rawQuery(
            "SELECT COALESCE(SUM(mobile), 0) FROM daily WHERE day BETWEEN ? AND ?",
            arrayOf(from.toString(), to.toString())
        ).use { c -> if (c.moveToFirst()) c.getLong(0) else 0L }

    fun pruneOlderThan(day: Long) {
        writableDatabase.execSQL("DELETE FROM daily WHERE day < ?", arrayOf<Any>(day))
    }

    override fun clearUsage() {
        writableDatabase.execSQL("DELETE FROM daily")
    }

    // ---- speed tests -------------------------------------------------------------------------

    /** Stores a result and returns its row id. Keeps at most [MAX_TESTS] rows. */
    fun saveSpeedTest(r: SpeedTestResult): Long {
        val db = writableDatabase
        db.beginTransaction()
        try {
            val values = ContentValues().apply {
                put("timestamp", r.timestamp)
                put("isp_name", r.ispName)
                put("conn_type", r.link.name)
                put("ping", r.pingMs)
                put("jitter", r.jitterMs)
                put("loss", r.lossPercent)
                put("download", r.downloadBps)
                put("upload", r.uploadBps)
                put("server", r.server)
                put("data_capped", if (r.dataCapped) 1 else 0)
            }
            val id = db.insert("speed_tests", null, values)
            db.execSQL(
                "DELETE FROM speed_tests WHERE id NOT IN " +
                    "(SELECT id FROM speed_tests ORDER BY timestamp DESC LIMIT $MAX_TESTS)"
            )
            db.setTransactionSuccessful()
            return id
        } finally {
            db.endTransaction()
        }
    }

    fun getSpeedTestHistory(limit: Int = 30): List<SpeedTestResult> {
        val out = ArrayList<SpeedTestResult>()
        readableDatabase.rawQuery(
            "SELECT id, ping, jitter, loss, download, upload, isp_name, conn_type, server, timestamp, data_capped " +
                "FROM speed_tests ORDER BY timestamp DESC LIMIT ?",
            arrayOf(limit.toString())
        ).use { c ->
            while (c.moveToNext()) {
                out.add(
                    SpeedTestResult(
                        id = c.getLong(0),
                        pingMs = c.getLong(1),
                        jitterMs = c.getLong(2),
                        lossPercent = c.getInt(3),
                        downloadBps = c.getLong(4),
                        uploadBps = c.getLong(5),
                        ispName = c.getString(6) ?: "",
                        link = LinkType.fromStored(c.getString(7)),
                        server = c.getString(8) ?: "",
                        timestamp = c.getLong(9),
                        dataCapped = c.getInt(10) != 0,
                    )
                )
            }
        }
        return out
    }

    fun deleteSpeedTest(id: Long) {
        writableDatabase.execSQL("DELETE FROM speed_tests WHERE id = ?", arrayOf<Any>(id))
    }

    fun clearSpeedTests() {
        writableDatabase.execSQL("DELETE FROM speed_tests")
    }

    private companion object {
        const val VERSION = 4
        const val MAX_TESTS = 100
    }
}
