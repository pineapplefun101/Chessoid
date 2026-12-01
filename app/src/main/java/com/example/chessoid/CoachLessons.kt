package com.example.chessoid

data class LessonStep(
    val expectedMoveUci: String,       // User's move in UCI format (e.g., "d2d4")
    val opponentReplyUci: String?,     // Auto-reply after user moves (null on final step)
    val instruction: String            // Step-by-step guidance shown above the board
)

data class CoachLesson(
    val id: String,
    val title: String,
    val category: String,              // e.g., "Opening • White", "Defense • Black", "Tactic"
    val summary: String,               // Short description shown on the banner
    val playerColor: String = "white", // "white" or "black" (flips board automatically)
    val startingFen: String = "",      // Empty = standard starting position (custom FEN for tactics)
    val steps: List<LessonStep>
)

object CoachCatalog {
    const val STANDARD_START_FEN =
        "rnbqkbnr/pppppppp/8/8/8/8/PPPPPPPP/RNBQKBNR w KQkq - 0 1"

    val lessons: List<CoachLesson> = listOf(
        CoachLesson(
            id = "queens_gambit",
            title = "The Queen's Gambit",
            category = "Opening • White",
            summary = "Control the center by offering the c4 flank pawn.",
            playerColor = "white",
            steps = listOf(
                LessonStep(
                    expectedMoveUci = "d2d4",
                    opponentReplyUci = "d7d5",
                    instruction = "Step 1: Stake a claim in the center. Move your Queen's pawn from d2 to d4."
                ),
                LessonStep(
                    expectedMoveUci = "c2c4",
                    opponentReplyUci = "e7e6",
                    instruction = "Step 2: Play the Queen's Gambit! Move c2 to c4 to challenge Black's d5 pawn."
                ),
                LessonStep(
                    expectedMoveUci = "b1c3",
                    opponentReplyUci = "g8f6",
                    instruction = "Step 3: Black declined with e6. Develop your Knight from b1 to c3 to pressure d5."
                ),
                LessonStep(
                    expectedMoveUci = "c1g5",
                    opponentReplyUci = null,
                    instruction = "Step 4: Pin Black's Knight to the Queen by moving your Bishop from c1 to g5."
                )
            )
        )
        // Add future openings, defenses, and tactics right here
    )

    fun getLessonById(id: String?): CoachLesson? {
        return lessons.find { it.id == id }
    }
}