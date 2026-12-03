package com.example.chessoid

data class LessonStep(
    val instruction: String,
    val expectedMoveUci: String,
    val opponentReplyUci: String? = null
)

data class LessonStage(
    val name: String,
    val steps: List<LessonStep>,
    val isTestMode: Boolean = false,
    val variationName: String = ""
)

data class CoachLesson(
    val id: String,
    val title: String,
    val category: String,
    val summary: String,
    val playerColor: String = "white",
    val startingFen: String = CoachCatalog.STANDARD_START_FEN,
    val stages: List<LessonStage>
)

object CoachCatalog {

    const val STANDARD_START_FEN = "rnbqkbnr/pppppppp/8/8/8/8/PPPPPPPP/RNBQKBNR w KQkq - 0 1"
    const val AFTER_E4_FEN = "rnbqkbnr/pppppppp/8/8/4P3/8/PPPP1PPP/RNBQKBNR b KQkq e3 0 1"
    const val AFTER_D4_FEN = "rnbqkbnr/pppppppp/8/8/3P4/8/PPP1PPPP/RNBQKBNR b KQkq d3 0 1"

    private fun withMasteryTest(guidedStages: List<LessonStage>): List<LessonStage> {
        val picked = guidedStages.random()
        val testStage = LessonStage(
            name = "Mastery Test",
            steps = picked.steps,
            isTestMode = true,
            variationName = picked.variationName
        )
        return guidedStages + testStage
    }

    // =========================================================================
    // WHITE OPENINGS (5)
    // =========================================================================

    // 1. Queen's Gambit
    private fun buildQueensGambit(): CoachLesson {
        val accepted = LessonStage(
            name = "Accepted",
            variationName = "Queen's Gambit Accepted",
            steps = listOf(
                LessonStep("Claim the center by pushing your queen's pawn to d4.", "d2d4", "d7d5"),
                LessonStep("Offer the Queen's Gambit! Push c4 to challenge Black's d5 pawn.", "c2c4", "d5c4"),
                LessonStep("Black accepted! Develop your knight to f3 to stop ...e5.", "g1f3", "g8f6"),
                LessonStep("Push e3 to open the diagonal for your light-squared bishop.", "e2e3", "e7e6"),
                LessonStep("Recapture on c4 with your bishop to regain the pawn with active pieces.", "f1c4", null)
            )
        )
        val declined = LessonStage(
            name = "Declined",
            variationName = "Queen's Gambit Declined",
            steps = listOf(
                LessonStep("Claim the center by pushing your queen's pawn to d4.", "d2d4", "d7d5"),
                LessonStep("Offer the Queen's Gambit with c4 to pressure Black's center.", "c2c4", "e7e6"),
                LessonStep("Black declined with e6. Develop your knight to c3 to pressure d5.", "b1c3", "g8f6"),
                LessonStep("Bring your bishop to g5, pinning the f6 knight to Black's queen.", "c1g5", "f8e7"),
                LessonStep("Play e3 to solidify d4 and open the diagonal for your f1 bishop.", "e2e3", null)
            )
        )
        val slav = LessonStage(
            name = "Slav Defense",
            variationName = "Slav Defense",
            steps = listOf(
                LessonStep("Claim the center by pushing your queen's pawn to d4.", "d2d4", "d7d5"),
                LessonStep("Offer the Queen's Gambit with c4.", "c2c4", "c7c6"),
                LessonStep("Black played the Slav (c6). Develop your knight to f3.", "g1f3", "g8f6"),
                LessonStep("Develop your other knight to c3 to keep pressure on d5.", "b1c3", "d5c4"),
                LessonStep("Black took on c4! Play a4 to stop ...b5 from protecting their extra pawn.", "a2a4", null)
            )
        )
        return CoachLesson(
            id = "queens_gambit",
            title = "Queen's Gambit",
            category = "Opening - White",
            summary = "Learn Accepted, Declined, and Slav Defense, then prove it in a random mastery test.",
            stages = withMasteryTest(listOf(accepted, declined, slav))
        )
    }

    // 2. Italian Game
    private fun buildItalianGame(): CoachLesson {
        val giuocoPiano = LessonStage(
            name = "Giuoco Piano",
            variationName = "Giuoco Piano",
            steps = listOf(
                LessonStep("Open with e4 to claim the center and free your bishop and queen.", "e2e4", "e7e5"),
                LessonStep("Develop your knight to f3, attacking Black's e5 pawn.", "g1f3", "b8c6"),
                LessonStep("Place your bishop on c4, targeting Black's weak f7 square.", "f1c4", "f8c5"),
                LessonStep("Play c3 to prepare a strong central pawn push to d4.", "c2c3", "g8f6"),
                LessonStep("Strike the center immediately with d4!", "d2d4", null)
            )
        )
        val twoKnights = LessonStage(
            name = "Two Knights",
            variationName = "Two Knights Defense",
            steps = listOf(
                LessonStep("Open with e4 to claim the center.", "e2e4", "e7e5"),
                LessonStep("Develop your knight to f3 to attack e5.", "g1f3", "b8c6"),
                LessonStep("Bring your bishop to c4, aiming directly at f7.", "f1c4", "g8f6"),
                LessonStep("Black played Nf6. Jump your knight to g5 to double-attack f7!", "f3g5", "d7d5"),
                LessonStep("Black blocked the diagonal with d5. Capture on d5 with your e4 pawn.", "e4d5", null)
            )
        )
        val hungarian = LessonStage(
            name = "Hungarian Defense",
            variationName = "Hungarian Defense",
            steps = listOf(
                LessonStep("Open with e4 to claim the center.", "e2e4", "e7e5"),
                LessonStep("Develop your knight to f3 to attack e5.", "g1f3", "b8c6"),
                LessonStep("Develop your bishop to c4.", "f1c4", "f8e7"),
                LessonStep("Black played passively with Be7. Seize space in the center with d4.", "d2d4", "d7d6"),
                LessonStep("Develop your queenside knight to c3 to back up your center.", "b1c3", null)
            )
        )
        return CoachLesson(
            id = "italian_game",
            title = "Italian Game",
            category = "Opening - White",
            summary = "Master Giuoco Piano, Two Knights, and Hungarian setups with rapid development.",
            stages = withMasteryTest(listOf(giuocoPiano, twoKnights, hungarian))
        )
    }

    // 3. London System
    private fun buildLondonSystem(): CoachLesson {
        val classical = LessonStage(
            name = "Classical",
            variationName = "London Classical",
            steps = listOf(
                LessonStep("Start with d4 to stake a claim in the center.", "d2d4", "d7d5"),
                LessonStep("Bring your dark-squared bishop out to f4 before closing the diagonal.", "c1f4", "g8f6"),
                LessonStep("Play e3 to support d4 and open a path for your f1 bishop.", "e2e3", "e7e6"),
                LessonStep("Develop your knight to f3 to control e5.", "g1f3", "c7c5"),
                LessonStep("Play c3 to complete the rock-solid London pawn pyramid.", "c2c3", null)
            )
        )
        val mirrorBf5 = LessonStage(
            name = "Against Bf5",
            variationName = "London vs Bf5",
            steps = listOf(
                LessonStep("Start with d4.", "d2d4", "d7d5"),
                LessonStep("Develop your bishop to f4.", "c1f4", "c8f5"),
                LessonStep("Play e3 to solidify the center.", "e2e3", "e7e6"),
                LessonStep("Black mirrored your bishop. Challenge the center actively with c4!", "c2c4", "g8f6"),
                LessonStep("Develop your knight to c3 to increase pressure on d5.", "b1c3", null)
            )
        )
        val vsKingsIndian = LessonStage(
            name = "vs King's Indian",
            variationName = "London vs King's Indian",
            steps = listOf(
                LessonStep("Start with d4.", "d2d4", "g8f6"),
                LessonStep("Bring your bishop out to f4.", "c1f4", "g7g6"),
                LessonStep("Play e3 to build your solid center.", "e2e3", "f8g7"),
                LessonStep("Develop your knight to f3.", "g1f3", "e8g8"),
                LessonStep("Develop your light-squared bishop to e2 to prepare castling.", "f1e2", null)
            )
        )
        return CoachLesson(
            id = "london_system",
            title = "London System",
            category = "Opening - White",
            summary = "Build a reliable d4-Bf4-e3 pyramid against Classical, Bf5, and fianchetto setups.",
            stages = withMasteryTest(listOf(classical, mirrorBf5, vsKingsIndian))
        )
    }

    // 4. Ruy Lopez
    private fun buildRuyLopez(): CoachLesson {
        val morphy = LessonStage(
            name = "Morphy Defense",
            variationName = "Morphy Defense",
            steps = listOf(
                LessonStep("Open with e4.", "e2e4", "e7e5"),
                LessonStep("Develop your knight to f3, attacking e5.", "g1f3", "b8c6"),
                LessonStep("Play Bb5 to put pressure on the knight defending e5.", "f1b5", "a7a6"),
                LessonStep("Black kicked your bishop with a6. Retreat to a4 to keep the pressure.", "b5a4", "g8f6"),
                LessonStep("Castle kingside (e1 to g1) to get your king safe and ready Re1.", "e1g1", null)
            )
        )
        val berlin = LessonStage(
            name = "Berlin Defense",
            variationName = "Berlin Defense",
            steps = listOf(
                LessonStep("Open with e4.", "e2e4", "e7e5"),
                LessonStep("Develop your knight to f3.", "g1f3", "b8c6"),
                LessonStep("Play Bb5 to enter the Ruy Lopez.", "f1b5", "g8f6"),
                LessonStep("Black counterattacked e4. Ignore it and castle kingside (e1 to g1).", "e1g1", "f6e4"),
                LessonStep("Black took e4. Strike the center with d4 to open lines against their king!", "d2d4", null)
            )
        )
        val steinitz = LessonStage(
            name = "Steinitz Defense",
            variationName = "Steinitz Defense",
            steps = listOf(
                LessonStep("Open with e4.", "e2e4", "e7e5"),
                LessonStep("Develop your knight to f3.", "g1f3", "b8c6"),
                LessonStep("Play Bb5 to pressure c6.", "f1b5", "d7d6"),
                LessonStep("Black defended passively with d6. Seize the center immediately with d4.", "d2d4", "c8d7"),
                LessonStep("Develop your knight to c3 to reinforce e4 and d5.", "b1c3", null)
            )
        )
        return CoachLesson(
            id = "ruy_lopez",
            title = "Ruy Lopez",
            category = "Opening - White",
            summary = "Apply lasting kingside and central pressure against Morphy, Berlin, and Steinitz.",
            stages = withMasteryTest(listOf(morphy, berlin, steinitz))
        )
    }

    // 5. Scotch Game
    private fun buildScotchGame(): CoachLesson {
        val classical = LessonStage(
            name = "Classical",
            variationName = "Scotch Classical",
            steps = listOf(
                LessonStep("Open with e4.", "e2e4", "e7e5"),
                LessonStep("Develop your knight to f3.", "g1f3", "b8c6"),
                LessonStep("Blast open the center immediately with d4!", "d2d4", "e5d4"),
                LessonStep("Recapture on d4 with your knight.", "f3d4", "f8c5"),
                LessonStep("Black attacked your d4 knight with Bc5. Defend it cleanly with Be3.", "c1e3", null)
            )
        )
        val schmidt = LessonStage(
            name = "Schmidt Variation",
            variationName = "Schmidt Variation",
            steps = listOf(
                LessonStep("Open with e4.", "e2e4", "e7e5"),
                LessonStep("Develop your knight to f3.", "g1f3", "b8c6"),
                LessonStep("Strike the center with d4.", "d2d4", "e5d4"),
                LessonStep("Recapture on d4 with your knight.", "f3d4", "g8f6"),
                LessonStep("Trade knights on c6 to double Black's pawns and gain space.", "d4c6", null)
            )
        )
        val queenLine = LessonStage(
            name = "Queen Attack",
            variationName = "Scotch vs Qh4",
            steps = listOf(
                LessonStep("Open with e4.", "e2e4", "e7e5"),
                LessonStep("Develop your knight to f3.", "g1f3", "b8c6"),
                LessonStep("Strike the center with d4.", "d2d4", "e5d4"),
                LessonStep("Recapture on d4 with your knight.", "f3d4", "d8h4"),
                LessonStep("Black's queen threatens e4. Defend it smoothly by developing Nc3.", "b1c3", null)
            )
        )
        return CoachLesson(
            id = "scotch_game",
            title = "Scotch Game",
            category = "Opening - White",
            summary = "Crack open the center on move 3 against Bc5, Nf6, and early queen attacks.",
            stages = withMasteryTest(listOf(classical, schmidt, queenLine))
        )
    }

    // =========================================================================
    // BLACK DEFENSES (5)
    // =========================================================================

    // 6. Sicilian Defense (vs 1. e4)
    private fun buildSicilianDefense(): CoachLesson {
        val openNajdorf = LessonStage(
            name = "Open Sicilian",
            variationName = "Open Sicilian (Najdorf)",
            steps = listOf(
                LessonStep("White played e4. Fight for the d4 square asymmetrically with c5!", "c7c5", "g1f3"),
                LessonStep("Play d6 to control e5 and prepare knight development.", "d7d6", "d2d4"),
                LessonStep("White pushed d4. Trade your flank c5 pawn for their central d4 pawn.", "c5d4", "f3d4"),
                LessonStep("Develop your knight to f6, immediately attacking White's e4 pawn.", "g8f6", "b1c3"),
                LessonStep("Play a6 (the Najdorf) to stop Bb5+ and Nb5 while preparing ...e5 or ...b5.", "a7a6", null)
            )
        )
        val alapin = LessonStage(
            name = "Alapin (2. c3)",
            variationName = "Sicilian Alapin",
            steps = listOf(
                LessonStep("Meet 1. e4 with c5.", "c7c5", "c2c3"),
                LessonStep("White played c3 to build a big center. Counterattack immediately with d5!", "d7d5", "e4d5"),
                LessonStep("Recapture on d5 with your queen. White cannot kick her with Nc3.", "d8d5", "d2d4"),
                LessonStep("Develop your knight to f6 to control e4 and d5.", "g8f6", "g1f3"),
                LessonStep("Play e6 to open the diagonal for your dark-squared bishop.", "e7e6", null)
            )
        )
        val closed = LessonStage(
            name = "Closed Sicilian",
            variationName = "Closed Sicilian",
            steps = listOf(
                LessonStep("Meet 1. e4 with c5.", "c7c5", "b1c3"),
                LessonStep("White played Nc3. Develop your knight to c6 to control d4.", "b8c6", "g2g3"),
                LessonStep("Prepare to fianchetto your bishop by pushing g6.", "g7g6", "f1g2"),
                LessonStep("Place your bishop on g7 to fire down the long h8-a1 diagonal.", "f8g7", "d2d3"),
                LessonStep("Play d6 to solidify e5 and free your light-squared bishop.", "d7d6", null)
            )
        )
        return CoachLesson(
            id = "sicilian_defense",
            title = "Sicilian Defense",
            category = "Defense - Black",
            summary = "Counter 1. e4 dynamically against the Open, Alapin, and Closed Sicilians.",
            playerColor = "black",
            startingFen = AFTER_E4_FEN,
            stages = withMasteryTest(listOf(openNajdorf, alapin, closed))
        )
    }

    // 7. Caro-Kann Defense (vs 1. e4)
    private fun buildCaroKann(): CoachLesson {
        val classical = LessonStage(
            name = "Classical",
            variationName = "Caro-Kann Classical",
            steps = listOf(
                LessonStep("White played e4. Play c6 to prepare a rock-solid d5 push.", "c7c6", "d2d4"),
                LessonStep("Challenge White's e4 pawn right away with d5.", "d7d5", "b1c3"),
                LessonStep("Capture on e4 to open up the position cleanly.", "d5e4", "c3e4"),
                LessonStep("Develop your light-squared bishop outside the pawn chain to f5!", "c8f5", "e4g3"),
                LessonStep("Tuck your bishop safely back to g6 where it stays active.", "f5g6", null)
            )
        )
        val advance = LessonStage(
            name = "Advance (3. e5)",
            variationName = "Caro-Kann Advance",
            steps = listOf(
                LessonStep("Meet 1. e4 with c6.", "c7c6", "d2d4"),
                LessonStep("Strike the center with d5.", "d7d5", "e4e5"),
                LessonStep("White pushed e5. Get your light-squared bishop out to f5 before playing e6!", "c8f5", "g1f3"),
                LessonStep("Now close the chain solidly with e6.", "e7e6", "f1e2"),
                LessonStep("Attack White's d4 pawn base with c5!", "c6c5", null)
            )
        )
        val exchange = LessonStage(
            name = "Exchange",
            variationName = "Caro-Kann Exchange",
            steps = listOf(
                LessonStep("Meet 1. e4 with c6.", "c7c6", "d2d4"),
                LessonStep("Push d5 to challenge e4.", "d7d5", "e4d5"),
                LessonStep("Recapture on d5 with your c6 pawn to keep a strong center.", "c6d5", "f1d3"),
                LessonStep("Develop your knight to c6 to pressure d4.", "b8c6", "c2c3"),
                LessonStep("Develop your kingside knight to f6.", "g8f6", null)
            )
        )
        return CoachLesson(
            id = "caro_kann",
            title = "Caro-Kann Defense",
            category = "Defense - Black",
            summary = "Defend 1. e4 solidly against Classical, Advance, and Exchange variations.",
            playerColor = "black",
            startingFen = AFTER_E4_FEN,
            stages = withMasteryTest(listOf(classical, advance, exchange))
        )
    }

    // 8. French Defense (vs 1. e4)
    private fun buildFrenchDefense(): CoachLesson {
        val advance = LessonStage(
            name = "Advance (3. e5)",
            variationName = "French Advance",
            steps = listOf(
                LessonStep("Meet 1. e4 with e6, preparing d5.", "e7e6", "d2d4"),
                LessonStep("Strike White's center with d5.", "d7d5", "e4e5"),
                LessonStep("White pushed e5. Immediately attack the base of their pawn chain with c5!", "c7c5", "c2c3"),
                LessonStep("Develop your knight to c6 to pile more pressure on d4.", "b8c6", "g1f3"),
                LessonStep("Bring your queen to b6 to hit both d4 and b2.", "d8b6", null)
            )
        )
        val classical = LessonStage(
            name = "Classical",
            variationName = "French Classical",
            steps = listOf(
                LessonStep("Meet 1. e4 with e6.", "e7e6", "d2d4"),
                LessonStep("Push d5 to challenge e4.", "d7d5", "b1c3"),
                LessonStep("Develop your knight to f6, attacking White's e4 pawn.", "g8f6", "c1g5"),
                LessonStep("White pinned your knight with Bg5. Unpin calmly with Be7.", "f8e7", "e4e5"),
                LessonStep("White pushed e5. Retreat your knight to d7, eyeing c5 and f6.", "f6d7", null)
            )
        )
        val exchange = LessonStage(
            name = "Exchange",
            variationName = "French Exchange",
            steps = listOf(
                LessonStep("Meet 1. e4 with e6.", "e7e6", "d2d4"),
                LessonStep("Push d5 to challenge the center.", "d7d5", "e4d5"),
                LessonStep("Recapture on d5 with your e6 pawn.", "e6d5", "g1f3"),
                LessonStep("Develop your knight to f6.", "g8f6", "f1d3"),
                LessonStep("Place your bishop actively on d6 to prepare castling.", "f8d6", null)
            )
        )
        return CoachLesson(
            id = "french_defense",
            title = "French Defense",
            category = "Defense - Black",
            summary = "Undermine White's center with ...c5 against Advance, Classical, and Exchange lines.",
            playerColor = "black",
            startingFen = AFTER_E4_FEN,
            stages = withMasteryTest(listOf(advance, classical, exchange))
        )
    }

    // 9. King's Indian Defense (vs 1. d4)
    private fun buildKingsIndian(): CoachLesson {
        val classical = LessonStage(
            name = "Classical",
            variationName = "King's Indian Classical",
            steps = listOf(
                LessonStep("White played d4. Develop your knight to f6 to control e4 and d5.", "g8f6", "c2c4"),
                LessonStep("Push g6 to prepare your kingside fianchetto.", "g7g6", "b1c3"),
                LessonStep("Place your bishop on g7, dominating the long dark diagonal.", "f8g7", "e2e4"),
                LessonStep("Play d6 to stop e5 and prepare your own ...e5 break.", "d7d6", "g1f3"),
                LessonStep("Castle kingside (e8 to g8) before launching your counterattack.", "e8g8", null)
            )
        )
        val fianchetto = LessonStage(
            name = "vs Fianchetto",
            variationName = "King's Indian vs Fianchetto",
            steps = listOf(
                LessonStep("Meet 1. d4 with Nf6.", "g8f6", "c2c4"),
                LessonStep("Play g6 to prepare Bg7.", "g7g6", "g2g3"),
                LessonStep("Fianchetto your bishop to g7.", "f8g7", "f1g2"),
                LessonStep("Castle kingside (e8 to g8) early.", "e8g8", "g1f3"),
                LessonStep("Play d6 to support a future ...e5 or ...c5 pawn break.", "d7d6", null)
            )
        )
        val vsLondon = LessonStage(
            name = "vs London",
            variationName = "King's Indian vs London",
            steps = listOf(
                LessonStep("Meet 1. d4 with Nf6.", "g8f6", "c1f4"),
                LessonStep("White went for the London (Bf4). Stay flexible with g6.", "g7g6", "e2e3"),
                LessonStep("Place your bishop on g7.", "f8g7", "g1f3"),
                LessonStep("Castle kingside (e8 to g8).", "e8g8", "f1e2"),
                LessonStep("Play d6 to prepare ...Nbd7 and a central ...e5 strike.", "d7d6", null)
            )
        )
        return CoachLesson(
            id = "kings_indian",
            title = "King's Indian Defense",
            category = "Defense - Black",
            summary = "Meet 1. d4 with a dynamic fianchetto against Classical, Fianchetto, and London setups.",
            playerColor = "black",
            startingFen = AFTER_D4_FEN,
            stages = withMasteryTest(listOf(classical, fianchetto, vsLondon))
        )
    }

    // 10. Scandinavian Defense (vs 1. e4)
    private fun buildScandinavianDefense(): CoachLesson {
        val mainLine = LessonStage(
            name = "Main Line (Qa5)",
            variationName = "Scandinavian Main Line",
            steps = listOf(
                LessonStep("White played e4. Challenge it on move 1 with d5!", "d7d5", "e4d5"),
                LessonStep("Recapture on d5 with your queen.", "d8d5", "b1c3"),
                LessonStep("White attacked your queen with Nc3. Retreat to a5, pinning the knight.", "d5a5", "d2d4"),
                LessonStep("Develop your knight to f6.", "g8f6", "g1f3"),
                LessonStep("Play c6 to give your queen a safe retreat to c7 and control d5.", "c7c6", null)
            )
        )
        val modern = LessonStage(
            name = "Modern (2...Nf6)",
            variationName = "Scandinavian Modern",
            steps = listOf(
                LessonStep("Meet 1. e4 with d5.", "d7d5", "e4d5"),
                LessonStep("Instead of taking with the queen, develop Nf6 to recapture with the knight.", "g8f6", "d2d4"),
                LessonStep("Recapture the d5 pawn with your knight.", "f6d5", "g1f3"),
                LessonStep("Pin White's f3 knight by bringing your bishop out to g4.", "c8g4", "f1e2"),
                LessonStep("Play e6 to solidify your center and free your f8 bishop.", "e7e6", null)
            )
        )
        val advance = LessonStage(
            name = "vs Advance (2. e5)",
            variationName = "Scandinavian vs 2. e5",
            steps = listOf(
                LessonStep("Meet 1. e4 with d5.", "d7d5", "e4e5"),
                LessonStep("White declined the trade with e5. Hit the center immediately with c5!", "c7c5", "d2d4"),
                LessonStep("Develop your knight to c6 to pressure d4.", "b8c6", "c2c3"),
                LessonStep("Bring your light-squared bishop out to f5 before closing the chain.", "c8f5", "g1f3"),
                LessonStep("Play e6 to lock in a strong structure with an active bishop.", "e7e6", null)
            )
        )
        return CoachLesson(
            id = "scandinavian_defense",
            title = "Scandinavian Defense",
            category = "Defense - Black",
            summary = "Fight 1. e4 on move 1 with 1...d5 across Main Line Qa5, Modern Nf6, and 2. e5.",
            playerColor = "black",
            startingFen = AFTER_E4_FEN,
            stages = withMasteryTest(listOf(mainLine, modern, advance))
        )
    }

    val lessons: List<CoachLesson> = listOf(
        buildQueensGambit(),
        buildItalianGame(),
        buildLondonSystem(),
        buildRuyLopez(),
        buildScotchGame(),
        buildSicilianDefense(),
        buildCaroKann(),
        buildFrenchDefense(),
        buildKingsIndian(),
        buildScandinavianDefense()
    )

    fun getLessonById(id: String?): CoachLesson? {
        return when (id) {
            "queens_gambit" -> buildQueensGambit()
            "italian_game" -> buildItalianGame()
            "london_system" -> buildLondonSystem()
            "ruy_lopez" -> buildRuyLopez()
            "scotch_game" -> buildScotchGame()
            "sicilian_defense" -> buildSicilianDefense()
            "caro_kann" -> buildCaroKann()
            "french_defense" -> buildFrenchDefense()
            "kings_indian" -> buildKingsIndian()
            "scandinavian_defense" -> buildScandinavianDefense()
            else -> null
        }
    }
}