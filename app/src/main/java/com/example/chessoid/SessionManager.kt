package com.example.chessoid

import android.content.Context

data class SavedBotMatch(
    val playerColor: String,
    val skillLevel: Int,
    val uciMoves: String,
    val elapsedMs: Long
)

data class SavedPuzzle(
    val fen: String,
    val remainingMoves: String,
    val rating: Int,
    val streak: Int,
    val targetElo: Int,
    val elapsedMs: Long
)

class SessionManager(context: Context) {

    private val prefs = context.getSharedPreferences("chessoid_sessions", Context.MODE_PRIVATE)

    // --- Bot Match ---

    fun saveBotMatch(playerColor: String, skillLevel: Int, uciMoves: String, elapsedMs: Long) {
        prefs.edit()
            .putBoolean("bot_active", true)
            .putString("bot_color", playerColor)
            .putInt("bot_skill", skillLevel)
            .putString("bot_moves", uciMoves)
            .putLong("bot_elapsed", elapsedMs)
            .apply()
    }

    fun hasSavedBotMatch(): Boolean = prefs.getBoolean("bot_active", false)

    fun loadBotMatch(): SavedBotMatch? {
        if (!hasSavedBotMatch()) return null
        return SavedBotMatch(
            playerColor = prefs.getString("bot_color", "white") ?: "white",
            skillLevel = prefs.getInt("bot_skill", 10),
            uciMoves = prefs.getString("bot_moves", "") ?: "",
            elapsedMs = prefs.getLong("bot_elapsed", 0L)
        )
    }

    fun clearBotMatch() {
        prefs.edit()
            .remove("bot_active")
            .remove("bot_color")
            .remove("bot_skill")
            .remove("bot_moves")
            .remove("bot_elapsed")
            .apply()
    }

    // --- Puzzle ---

    fun savePuzzle(
        fen: String,
        remainingMoves: String,
        rating: Int,
        streak: Int,
        targetElo: Int,
        elapsedMs: Long
    ) {
        prefs.edit()
            .putBoolean("puzzle_active", true)
            .putString("puzzle_fen", fen)
            .putString("puzzle_moves", remainingMoves)
            .putInt("puzzle_rating", rating)
            .putInt("puzzle_streak", streak)
            .putInt("puzzle_target_elo", targetElo)
            .putLong("puzzle_elapsed", elapsedMs)
            .apply()
    }

    fun hasSavedPuzzle(): Boolean = prefs.getBoolean("puzzle_active", false)

    fun loadPuzzle(): SavedPuzzle? {
        if (!hasSavedPuzzle()) return null
        val fen = prefs.getString("puzzle_fen", "") ?: ""
        val moves = prefs.getString("puzzle_moves", "") ?: ""
        if (fen.isEmpty() || moves.isEmpty()) return null
        return SavedPuzzle(
            fen = fen,
            remainingMoves = moves,
            rating = prefs.getInt("puzzle_rating", 1000),
            streak = prefs.getInt("puzzle_streak", 0),
            targetElo = prefs.getInt("puzzle_target_elo", 1000),
            elapsedMs = prefs.getLong("puzzle_elapsed", 0L)
        )
    }

    fun clearPuzzle() {
        prefs.edit()
            .remove("puzzle_active")
            .remove("puzzle_fen")
            .remove("puzzle_moves")
            .remove("puzzle_rating")
            .remove("puzzle_streak")
            .remove("puzzle_target_elo")
            .remove("puzzle_elapsed")
            .apply()
    }
}