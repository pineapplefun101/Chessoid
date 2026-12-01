package com.example.chessoid

import android.content.ContentValues
import android.content.Context
import android.database.sqlite.SQLiteDatabase
import android.database.sqlite.SQLiteOpenHelper

data class MatchRecord(
    val id: Long,
    val gameType: String,     // "BOT" or "PUZZLE"
    val result: String,       // "WIN", "LOSS", or "DRAW"
    val difficulty: Int,      // Skill Level (1-20) for BOT, Elo rating for PUZZLE
    val playerColor: String,  // "white" or "black"
    val durationMs: Long,     // Match/puzzle duration in milliseconds
    val timestamp: Long,      // Epoch time (ms) when the match finished
    val moveHistory: String,   // Space-separated SAN moves (e.g., "e4 e5 Nf3 Nc6")
    val startingFen: String = ""  // Standard starting board for Bot Match
)

class HistoryDbHelper(context: Context) :
    SQLiteOpenHelper(context, DATABASE_NAME, null, DATABASE_VERSION) {

    companion object {
        private const val DATABASE_NAME = "chessoid_history.db"
        private const val DATABASE_VERSION = 3

        private const val TABLE_HISTORY = "match_history"
        private const val COL_ID = "id"
        private const val COL_GAME_TYPE = "game_type"
        private const val COL_RESULT = "result"
        private const val COL_DIFFICULTY = "difficulty"
        private const val COL_PLAYER_COLOR = "player_color"
        private const val COL_DURATION_MS = "duration_ms"
        private const val COL_TIMESTAMP = "timestamp"
        private const val COL_MOVE_HISTORY = "move_history"

        private const val COL_STARTING_FEN = "starting_fen"
    }

    override fun onCreate(db: SQLiteDatabase) {
        val createTableSql = """
            CREATE TABLE $TABLE_HISTORY (
                $COL_ID INTEGER PRIMARY KEY AUTOINCREMENT,
                $COL_GAME_TYPE TEXT NOT NULL,
                $COL_RESULT TEXT NOT NULL,
                $COL_DIFFICULTY INTEGER NOT NULL,
                $COL_PLAYER_COLOR TEXT NOT NULL,
                $COL_DURATION_MS INTEGER NOT NULL,
                $COL_TIMESTAMP INTEGER NOT NULL,
                $COL_MOVE_HISTORY TEXT NOT NULL DEFAULT '',
                $COL_STARTING_FEN TEXT NOT NULL DEFAULT ''
            )
        """.trimIndent()
        db.execSQL(createTableSql)
    }

    override fun onUpgrade(db: SQLiteDatabase, oldVersion: Int, newVersion: Int) {
        if (oldVersion < 2) {
            db.execSQL(
                "ALTER TABLE $TABLE_HISTORY ADD COLUMN $COL_MOVE_HISTORY TEXT NOT NULL DEFAULT ''"
            )
        }
        if (oldVersion < 3 ) {
            db.execSQL(
                "ALTER TABLE $TABLE_HISTORY ADD COLUMN $COL_STARTING_FEN TEXT NOT NULL DEFAULT ''"
            )
        }
    }

    fun insertMatch(
        gameType: String,
        result: String,
        difficulty: Int,
        playerColor: String,
        durationMs: Long,
        moveHistory: String = "",
        startingFen : String = ""
    ): Long {
        val values = ContentValues().apply {
            put(COL_GAME_TYPE, gameType)
            put(COL_RESULT, result)
            put(COL_DIFFICULTY, difficulty)
            put(COL_PLAYER_COLOR, playerColor)
            put(COL_DURATION_MS, durationMs)
            put(COL_TIMESTAMP, System.currentTimeMillis())
            put(COL_MOVE_HISTORY, moveHistory)
            put(COL_STARTING_FEN, startingFen)
        }
        return writableDatabase.insert(TABLE_HISTORY, null, values)
    }

    fun getAllMatches(): List<MatchRecord> {
        val records = mutableListOf<MatchRecord>()
        val cursor = readableDatabase.query(
            TABLE_HISTORY,
            null,
            null,
            null,
            null,
            null,
            "$COL_TIMESTAMP DESC"
        )

        cursor.use {
            while (it.moveToNext()) {
                records.add(
                    MatchRecord(
                        id = it.getLong(it.getColumnIndexOrThrow(COL_ID)),
                        gameType = it.getString(it.getColumnIndexOrThrow(COL_GAME_TYPE)),
                        result = it.getString(it.getColumnIndexOrThrow(COL_RESULT)),
                        difficulty = it.getInt(it.getColumnIndexOrThrow(COL_DIFFICULTY)),
                        playerColor = it.getString(it.getColumnIndexOrThrow(COL_PLAYER_COLOR)),
                        durationMs = it.getLong(it.getColumnIndexOrThrow(COL_DURATION_MS)),
                        timestamp = it.getLong(it.getColumnIndexOrThrow(COL_TIMESTAMP)),
                        moveHistory = it.getString(it.getColumnIndexOrThrow(COL_MOVE_HISTORY)),
                        startingFen = it.getString(it.getColumnIndexOrThrow(COL_STARTING_FEN))
                    )
                )
            }
        }
        return records
    }
}