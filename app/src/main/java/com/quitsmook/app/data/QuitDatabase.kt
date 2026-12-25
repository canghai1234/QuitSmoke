package com.quitsmook.app.data

import android.content.ContentValues
import android.content.Context
import android.database.sqlite.SQLiteDatabase
import android.database.sqlite.SQLiteOpenHelper

class QuitDatabase(context: Context) : SQLiteOpenHelper(
    context.applicationContext,
    DB_NAME,
    null,
    DB_VERSION,
) {
    override fun onConfigure(db: SQLiteDatabase) {
        super.onConfigure(db)
        db.setForeignKeyConstraintsEnabled(true)
    }

    override fun onCreate(db: SQLiteDatabase) {
        SCHEMA.forEach(db::execSQL)
        DEFAULTS.forEach { (key, value) ->
            db.insertOrThrow("settings", null, ContentValues().apply {
                put("key", key)
                put("value", value)
            })
        }
    }

    override fun onUpgrade(db: SQLiteDatabase, oldVersion: Int, newVersion: Int) {
        // Version 1 is shared with the original Qt release. Future migrations go here.
    }

    companion object {
        const val DB_NAME = "quitsmook.db"
        const val DB_VERSION = 1

        // Order matters for backup compatibility with the Qt version.
        val TABLES = listOf(
            "settings", "quit_sessions", "smoking_profiles", "checkins", "cravings",
            "smoking_logs", "breathing_sessions", "goals", "health_records", "badges",
        )

        val DEFAULTS = linkedMapOf(
            "dailyCigarettes" to "20",
            "pricePerPack" to "25.00",
            "cigarettesPerPack" to "20",
            "theme" to "light",
            "quitDateTime" to "0",
            "onboardingCompleted" to "0",
            "animationEnabled" to "1",
            "widgetPrivacy" to "0",
            "reminderEnabled" to "0",
            "reminderTime" to "20:00",
        )

        private val SCHEMA = listOf(
            "CREATE TABLE settings(key TEXT PRIMARY KEY NOT NULL,value TEXT NOT NULL)",
            "CREATE TABLE quit_sessions(id INTEGER PRIMARY KEY AUTOINCREMENT,start_ts INTEGER NOT NULL " +
                "CHECK(start_ts>0),end_ts INTEGER CHECK(end_ts>=start_ts),status TEXT NOT NULL CHECK(status IN " +
                "('planned','active','ended')),end_reason TEXT,note TEXT,created_at INTEGER NOT NULL)",
            "CREATE TABLE smoking_profiles(id INTEGER PRIMARY KEY AUTOINCREMENT,effective_ts INTEGER UNIQUE " +
                "NOT NULL,daily_cigarettes INTEGER NOT NULL CHECK(daily_cigarettes BETWEEN 1 AND " +
                "500),price_per_pack INTEGER NOT NULL CHECK(price_per_pack BETWEEN 0 AND " +
                "100000000),cigarettes_per_pack INTEGER NOT NULL CHECK(cigarettes_per_pack BETWEEN 1 AND 500))",
            "CREATE TABLE checkins(date TEXT PRIMARY KEY NOT NULL,session_id INTEGER REFERENCES " +
                "quit_sessions(id),smoked INTEGER NOT NULL CHECK(smoked IN(0,1)),mood INTEGER CHECK(mood BETWEEN " +
                "1 AND 5),craving_level INTEGER CHECK(craving_level BETWEEN 1 AND 5),note TEXT,created_at " +
                "INTEGER NOT NULL,updated_at INTEGER NOT NULL)",
            "CREATE TABLE cravings(id INTEGER PRIMARY KEY AUTOINCREMENT,session_id INTEGER REFERENCES " +
                "quit_sessions(id),ts INTEGER NOT NULL,local_date TEXT NOT NULL,intensity INTEGER " +
                "CHECK(intensity BETWEEN 1 AND 5),intensity_after INTEGER CHECK(intensity_after BETWEEN 1 AND " +
                "5),triggers TEXT NOT NULL,coping TEXT NOT NULL,resisted INTEGER CHECK(resisted " +
                "IN(0,1)),duration_sec INTEGER NOT NULL CHECK(duration_sec>=0),mood INTEGER CHECK(mood BETWEEN 1 " +
                "AND 5),source TEXT,note TEXT,updated_at INTEGER NOT NULL)",
            "CREATE TABLE smoking_logs(id INTEGER PRIMARY KEY AUTOINCREMENT,session_id INTEGER REFERENCES " +
                "quit_sessions(id),craving_id INTEGER UNIQUE REFERENCES cravings(id) ON DELETE SET NULL,ts " +
                "INTEGER,local_date TEXT NOT NULL,count INTEGER NOT NULL CHECK(count BETWEEN 1 AND 500),source " +
                "TEXT NOT NULL,note TEXT,created_at INTEGER NOT NULL)",
            "CREATE TABLE breathing_sessions(id INTEGER PRIMARY KEY AUTOINCREMENT,session_id INTEGER " +
                "REFERENCES quit_sessions(id),craving_id INTEGER REFERENCES cravings(id) ON DELETE SET " +
                "NULL,start_ts INTEGER NOT NULL,duration_sec INTEGER NOT NULL CHECK(duration_sec>0),cycle_count " +
                "INTEGER NOT NULL CHECK(cycle_count>=0),mode TEXT,completed INTEGER NOT NULL CHECK(completed " +
                "IN(0,1)))",
            "CREATE TABLE goals(id INTEGER PRIMARY KEY AUTOINCREMENT,title TEXT NOT NULL,icon " +
                "TEXT,target_amount INTEGER NOT NULL CHECK(target_amount>0),priority INTEGER NOT NULL,status " +
                "TEXT NOT NULL CHECK(status IN('active','done')),created_at INTEGER NOT NULL,completed_at " +
                "INTEGER,note TEXT)",
            "CREATE TABLE health_records(date TEXT PRIMARY KEY NOT NULL,breathing INTEGER CHECK(breathing " +
                "BETWEEN 1 AND 5),sleep INTEGER CHECK(sleep BETWEEN 1 AND 5),energy INTEGER CHECK(energy BETWEEN " +
                "1 AND 5),exercise INTEGER CHECK(exercise BETWEEN 1 AND 5),cough INTEGER CHECK(cough BETWEEN 1 " +
                "AND 5),taste INTEGER CHECK(taste BETWEEN 1 AND 5),note TEXT,created_at INTEGER NOT " +
                "NULL,updated_at INTEGER NOT NULL)",
            "CREATE TABLE badges(id TEXT PRIMARY KEY NOT NULL,unlocked_at INTEGER NOT NULL)",
            "CREATE INDEX cravings_time ON cravings(ts DESC,id DESC)",
            "CREATE INDEX cravings_date ON cravings(local_date)",
            "CREATE INDEX smoking_date ON smoking_logs(local_date)",
            "CREATE INDEX smoking_time ON smoking_logs(ts)",
            "CREATE INDEX breath_time ON breathing_sessions(start_ts)",
            "CREATE INDEX session_time ON quit_sessions(start_ts)",
            "PRAGMA user_version=1",
        )
    }
}
