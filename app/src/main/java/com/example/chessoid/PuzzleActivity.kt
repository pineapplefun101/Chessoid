package com.example.chessoid

import android.graphics.Color
import android.graphics.Typeface
import android.os.Bundle
import android.view.Gravity
import android.widget.FrameLayout
import android.widget.GridLayout
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.TextView
import androidx.activity.enableEdgeToEdge
import androidx.appcompat.app.AppCompatActivity
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat
import com.chaquo.python.Python
import com.chaquo.python.android.AndroidPlatform
import java.io.File
import androidx.appcompat.app.AlertDialog

class PuzzleActivity : AppCompatActivity() {

    private var soundManager: SoundManager? = null
    private lateinit var sessionManager: SessionManager
    private var savePuzzleCallback: (() -> Unit)? = null

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContentView(R.layout.activity_puzzle)
        ViewCompat.setOnApplyWindowInsetsListener(findViewById(R.id.main)) { v, insets ->
            val systemBars = insets.getInsets(WindowInsetsCompat.Type.systemBars())
            v.setPadding(systemBars.left, systemBars.top, systemBars.right, systemBars.bottom)
            insets
        }

        soundManager = SoundManager(this)

        // Extract the puzzle database to internal storage if not already copied
        val dbFile = File(filesDir, "puzzles.db")
        if (!dbFile.exists()) {
            assets.open("puzzles.db").use { input ->
                dbFile.outputStream().use { output ->
                    input.copyTo(output)
                }
            }
        }
        val dbPath = dbFile.absolutePath

        if (!Python.isStarted()) {
            Python.start(AndroidPlatform(this))
        }
        val chessLogic = Python.getInstance().getModule("chess_logic")

        val boardGrid = findViewById<GridLayout>(R.id.chessBoardGrid)
        val streakText = findViewById<TextView>(R.id.streakText)
        val tvPuzzleElo = findViewById<TextView>(R.id.tvPuzzleElo)
        val tvPuzzleStatus = findViewById<TextView>(R.id.tvPuzzleStatus)
        val btnHint = findViewById<LinearLayout>(R.id.btnShowSolution)
        val btnSkip = findViewById<LinearLayout>(R.id.btnNextPuzzle)
        val historyDb = HistoryDbHelper(this)
        val promotionBar = PromotionBarController(findViewById(R.id.promotionBar))
        sessionManager = SessionManager(this)

        boardGrid.post {
            val squareSize = boardGrid.width / 8
            val pieceViews = arrayOfNulls<ImageView>(64)
            val rankViews = arrayOfNulls<TextView>(8)
            val fileViews = arrayOfNulls<TextView>(8)

            var currentStreak = 0
            var targetElo = 1000
            val eloStep = 50
            var isFlipped = false
            var isLocked = false
            var selectedIndex = -1
            var selectedSquareName = ""
            var currentLegalMoves = listOf<String>()
            var currentPuzzleRating = 1000
            var puzzleStartTime = System.currentTimeMillis()

            var priorElapsedMs = 0L

            savePuzzleCallback = {
                val remaining = chessLogic.callAttr("get_remaining_solution").toString()
                val currentFen = chessLogic.callAttr("get_fen").toString()
                if (remaining.isNotEmpty() && currentFen.isNotEmpty()) {
                    val totalElapsed = priorElapsedMs + (System.currentTimeMillis() - puzzleStartTime)
                    sessionManager.savePuzzle(
                        fen = currentFen,
                        remainingMoves = remaining,
                        rating = currentPuzzleRating,
                        streak = currentStreak,
                        targetElo = targetElo,
                        elapsedMs = totalElapsed
                    )
                }
            }

            fun clearHighlights() {
                for (i in 0..63) {
                    boardGrid.getChildAt(i).setBackgroundColor(Color.TRANSPARENT)
                }
                selectedIndex = -1
                selectedSquareName = ""
                currentLegalMoves = emptyList()
            }

            fun updateCoordinateLabels() {
                for (row in 0..7) {
                    rankViews[row]?.text =
                        if (isFlipped) (row + 1).toString() else (8 - row).toString()
                }
                for (col in 0..7) {
                    fileViews[col]?.text =
                        if (isFlipped) ('h' - col).toString() else ('a' + col).toString()
                }
            }

            fun syncBoardFromFen(fenString: String) {
                val boardArray = fenToBoardArray(fenString)
                for (gridIndex in 0..63) {
                    val boardIndex = if (isFlipped) 63 - gridIndex else gridIndex
                    val pieceImageId = boardArray[boardIndex]
                    val pieceView = pieceViews[gridIndex] ?: continue

                    if (pieceImageId != 0) {
                        pieceView.setImageResource(pieceImageId)
                    } else {
                        pieceView.setImageDrawable(null)
                    }
                }
            }

            fun loadNewPuzzle() {
                promotionBar.hide()
                isLocked = false
                clearHighlights()

                val rawResult =
                    chessLogic.callAttr("load_puzzle_by_elo", dbPath, targetElo).toString()
                if (rawResult.isEmpty()) return

                val parts = rawResult.split("|")
                val fenString = parts[0]
                val puzzleRating = parts[1]

                currentPuzzleRating = puzzleRating.toIntOrNull() ?: targetElo
                puzzleStartTime = System.currentTimeMillis()
                priorElapsedMs = 0L

                tvPuzzleElo.text = "Elo: $puzzleRating"

                val fenParts = fenString.split(" ")
                isFlipped = (fenParts.size > 1 && fenParts[1] == "b")
                tvPuzzleStatus.text = if (isFlipped) "Black to Move" else "White to Move"

                updateCoordinateLabels()
                syncBoardFromFen(fenString)
            }

            // Skip button (|>) - Resets streak and loads next puzzle
            btnSkip.setOnClickListener {
                promotionBar.hide()
                if (isLocked) return@setOnClickListener
                sessionManager.clearPuzzle()
                currentStreak = 0
                streakText.text = "Streak: $currentStreak"
                loadNewPuzzle()
            }

            // Hint button (>) - Plays the next player move (and opponent reply if any)
            btnHint.setOnClickListener {
                promotionBar.hide()
                if (isLocked) return@setOnClickListener
                val result = chessLogic.callAttr("pop_hint_move").toString()
                val parts = result.split("|")

                when (parts[0]) {
                    "MOVE" -> {
                        isLocked = true
                        currentStreak = 0
                        streakText.text = "Streak: $currentStreak"
                        clearHighlights()
                        syncBoardFromFen(parts[1])
                        soundManager?.playMove()

                        boardGrid.postDelayed({
                            syncBoardFromFen(parts[2])
                            soundManager?.playMove()
                            isLocked = false
                        }, 400)
                    }

                    "LAST" -> {
                        isLocked = true
                        sessionManager.clearPuzzle()
                        currentStreak = 0
                        streakText.text = "Streak: $currentStreak"
                        clearHighlights()
                        syncBoardFromFen(parts[1])
                        soundManager?.playMove()

                        boardGrid.postDelayed({ loadNewPuzzle() }, 1000)
                    }
                }
            }

            fun submitPuzzleMove(moveUci: String, targetCell: android.view.View) {
                val result = chessLogic.callAttr("check_puzzle_move", moveUci).toString()
                val parts = result.split("|")

                when (parts[0]) {
                    "WRONG" -> {
                        isLocked = true
                        sessionManager.clearPuzzle()
                        targetCell.setBackgroundColor(Color.parseColor("#80FF0000"))
                        currentStreak = 0
                        targetElo = 1000
                        streakText.text = "Streak: $currentStreak"

                        historyDb.insertMatch(
                            gameType = "PUZZLE",
                            result = "LOSS",
                            difficulty = currentPuzzleRating,
                            playerColor = if (isFlipped) "black" else "white",
                            durationMs = System.currentTimeMillis() - puzzleStartTime
                        )

                        boardGrid.postDelayed({ loadNewPuzzle() }, 600)
                    }

                    "CORRECT" -> {
                        isLocked = true
                        clearHighlights()
                        syncBoardFromFen(parts[1])
                        soundManager?.playMove()

                        boardGrid.postDelayed({
                            syncBoardFromFen(parts[2])
                            soundManager?.playMove()
                            isLocked = false
                        }, 400)
                    }

                    "SOLVED" -> {
                        isLocked = true
                        sessionManager.clearPuzzle()
                        clearHighlights()
                        syncBoardFromFen(parts[1])
                        soundManager?.playMove()

                        currentStreak++
                        targetElo = (targetElo + eloStep).coerceAtMost(2800)
                        streakText.text = "Streak: $currentStreak"

                        historyDb.insertMatch(
                            gameType = "PUZZLE",
                            result = "WIN",
                            difficulty = currentPuzzleRating,
                            playerColor = if (isFlipped) "black" else "white",
                            durationMs = System.currentTimeMillis() - puzzleStartTime
                        )

                        boardGrid.postDelayed({ loadNewPuzzle() }, 1000)
                    }
                }
            }

            // Build the 64 squares with in-corner coordinates
            for (gridIndex in 0..63) {
                val row = gridIndex / 8
                val col = gridIndex % 8
                val isLightSquare = (row + col) % 2 == 0
                val coordColor =
                    if (isLightSquare) Color.parseColor("#525252") else Color.parseColor("#EAEAEA")

                val cell = FrameLayout(this).apply {
                    setBackgroundColor(Color.TRANSPARENT)
                    layoutParams = GridLayout.LayoutParams().apply {
                        width = squareSize
                        height = squareSize
                    }
                }

                val pieceView = ImageView(this).apply {
                    setPadding(8, 8, 8, 8)
                    scaleType = ImageView.ScaleType.FIT_XY
                    layoutParams = FrameLayout.LayoutParams(
                        FrameLayout.LayoutParams.MATCH_PARENT,
                        FrameLayout.LayoutParams.MATCH_PARENT
                    )
                }
                pieceViews[gridIndex] = pieceView
                cell.addView(pieceView)

                // Rank label (1-8) in top-left corner of leftmost column
                if (col == 0) {
                    val tvRank = TextView(this).apply {
                        setTextColor(coordColor)
                        textSize = 10f
                        setTypeface(null, Typeface.BOLD)
                        setPadding(5, 2, 0, 0)
                        layoutParams = FrameLayout.LayoutParams(
                            FrameLayout.LayoutParams.WRAP_CONTENT,
                            FrameLayout.LayoutParams.WRAP_CONTENT,
                            Gravity.TOP or Gravity.START
                        )
                    }
                    rankViews[row] = tvRank
                    cell.addView(tvRank)
                }

                // File label (a-h) in bottom-right corner of bottom row
                if (row == 7) {
                    val tvFile = TextView(this).apply {
                        setTextColor(coordColor)
                        textSize = 10f
                        setTypeface(null, Typeface.BOLD)
                        setPadding(0, 0, 5, 2)
                        layoutParams = FrameLayout.LayoutParams(
                            FrameLayout.LayoutParams.WRAP_CONTENT,
                            FrameLayout.LayoutParams.WRAP_CONTENT,
                            Gravity.BOTTOM or Gravity.END
                        )
                    }
                    fileViews[col] = tvFile
                    cell.addView(tvFile)
                }

                cell.setOnClickListener {
                    if (isLocked) return@setOnClickListener
                    if (promotionBar.isVisible) return@setOnClickListener

                    val clickedSquareName = gridIndexToSquareName(gridIndex, isFlipped)

                    // CASE 1: EXECUTE A MOVE
// CASE 1: EXECUTE A MOVE
                    if (selectedIndex != -1 && currentLegalMoves.contains(clickedSquareName)) {
                        val fromSq = selectedSquareName
                        val toSq = clickedSquareName
                        clearHighlights()

                        val needsPromo = chessLogic
                            .callAttr("is_promotion_move", fromSq, toSq)
                            .toBoolean()

                        if (needsPromo) {
                            promotionBar.show(
                                isWhite = !isFlipped,
                                onPieceSelected = { promoChar ->
                                    submitPuzzleMove(fromSq + toSq + promoChar, cell)
                                },
                                onCancel = {
                                    clearHighlights()
                                }
                            )
                        } else {
                            submitPuzzleMove(fromSq + toSq, cell)
                        }
                    }
                    // CASE 2: SELECT A PIECE
                    else {
                        clearHighlights()

                        val pyLegalMoves =
                            chessLogic.callAttr("get_legal_moves", clickedSquareName).asList()
                        currentLegalMoves = pyLegalMoves.map { it.toString() }

                        for (destName in currentLegalMoves) {
                            val destIndex = squareNameToGridIndex(destName, isFlipped)
                            boardGrid.getChildAt(destIndex)
                                .setBackgroundColor(Color.parseColor("#8000FF00"))
                        }

                        if (currentLegalMoves.isNotEmpty()) {
                            selectedIndex = gridIndex
                            selectedSquareName = clickedSquareName
                            cell.setBackgroundColor(Color.parseColor("#80FFFF00"))
                        }
                    }
                }

                boardGrid.addView(cell)
            }

            fun restoreSavedPuzzle(saved: SavedPuzzle) {
                promotionBar.hide()
                isLocked = false
                clearHighlights()

                currentStreak = saved.streak
                targetElo = saved.targetElo
                currentPuzzleRating = saved.rating
                priorElapsedMs = saved.elapsedMs
                puzzleStartTime = System.currentTimeMillis()

                streakText.text = "Streak: $currentStreak"
                tvPuzzleElo.text = "Elo: ${saved.rating}"

                val fenString = chessLogic
                    .callAttr("restore_puzzle_state", saved.fen, saved.remainingMoves)
                    .toString()
                val fenParts = fenString.split(" ")
                isFlipped = (fenParts.size > 1 && fenParts[1] == "b")
                tvPuzzleStatus.text = if (isFlipped) "Black to Move" else "White to Move"

                updateCoordinateLabels()
                syncBoardFromFen(fenString)
            }

            val savedPuzzle = sessionManager.loadPuzzle()
            if (savedPuzzle != null) {
                AlertDialog.Builder(this)
                    .setTitle("Continue Puzzle?")
                    .setMessage("Resume your ${savedPuzzle.rating} Elo puzzle (Streak: ${savedPuzzle.streak})?")
                    .setPositiveButton("Continue") { _, _ ->
                        restoreSavedPuzzle(savedPuzzle)
                    }
                    .setNegativeButton("New Puzzle") { _, _ ->
                        sessionManager.clearPuzzle()
                        loadNewPuzzle()
                    }
                    .setCancelable(false)
                    .show()
            } else {
                loadNewPuzzle()
            }
        }
    }

    private fun gridIndexToSquareName(gridIndex: Int, isFlipped: Boolean): String {
        val boardIndex = if (isFlipped) 63 - gridIndex else gridIndex
        val col = boardIndex % 8
        val row = boardIndex / 8
        return "${'a' + col}${8 - row}"
    }

    private fun squareNameToGridIndex(squareName: String, isFlipped: Boolean): Int {
        val col = squareName[0] - 'a'
        val row = 8 - squareName[1].digitToInt()
        val boardIndex = (row * 8) + col
        return if (isFlipped) 63 - boardIndex else boardIndex
    }

    private fun charToDrawable(c: Char): Int {
        return when (c) {
            'r' -> R.drawable.b_rook
            'n' -> R.drawable.b_knight
            'b' -> R.drawable.b_bishop
            'q' -> R.drawable.b_queen
            'k' -> R.drawable.b_king
            'p' -> R.drawable.b_pawn
            'R' -> R.drawable.w_rook
            'N' -> R.drawable.w_knight
            'B' -> R.drawable.w_bishop
            'Q' -> R.drawable.w_queen
            'K' -> R.drawable.w_king
            'P' -> R.drawable.w_pawn
            else -> 0
        }
    }

    private fun fenToBoardArray(fen: String): IntArray {
        val board = IntArray(64) { 0 }
        val piecePlacement = fen.split(" ")[0]
        val rows = piecePlacement.split("/")

        var index = 0
        for (row in rows) {
            for (char in row) {
                if (char.isDigit()) {
                    index += char.digitToInt()
                } else {
                    board[index] = charToDrawable(char)
                    index++
                }
            }
        }
        return board
    }

    override fun onPause() {
        super.onPause()
        savePuzzleCallback?.invoke()
    }

    override fun onDestroy() {
        super.onDestroy()
        soundManager?.release()
    }
}

