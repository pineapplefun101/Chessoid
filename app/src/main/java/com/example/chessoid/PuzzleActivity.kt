package com.example.chessoid

import android.graphics.Color
import android.os.Bundle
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

class PuzzleActivity : AppCompatActivity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContentView(R.layout.activity_puzzle)
        ViewCompat.setOnApplyWindowInsetsListener(findViewById(R.id.main)) { v, insets ->
            val systemBars = insets.getInsets(WindowInsetsCompat.Type.systemBars())
            v.setPadding(systemBars.left, systemBars.top, systemBars.right, systemBars.bottom)
            insets
        }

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

        boardGrid.post {
            val squareSize = boardGrid.width / 8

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

            fun clearHighlights() {
                for (i in 0..63) {
                    boardGrid.getChildAt(i).setBackgroundColor(Color.TRANSPARENT)
                }
                selectedIndex = -1
                selectedSquareName = ""
                currentLegalMoves = emptyList()
            }
            fun loadNewPuzzle() {
                isLocked = false
                clearHighlights()

                val rawResult = chessLogic.callAttr("load_puzzle_by_elo", dbPath, targetElo).toString()
                if (rawResult.isEmpty()) return

                val parts = rawResult.split("|")
                val fenString = parts[0]
                val puzzleRating = parts[1]

                currentPuzzleRating = puzzleRating.toIntOrNull() ?: targetElo
                puzzleStartTime = System.currentTimeMillis()

                tvPuzzleElo.text = "Elo: $puzzleRating"

                val boardArray = fenToBoardArray(fenString)
                val fenParts = fenString.split(" ")
                isFlipped = (fenParts.size > 1 && fenParts[1] == "b")
                tvPuzzleStatus.text = if (isFlipped) "Black to Move" else "White to Move"

                for (gridIndex in 0..63) {
                    val boardIndex = if (isFlipped) 63 - gridIndex else gridIndex
                    val pieceImageId = boardArray[boardIndex]
                    val square = boardGrid.getChildAt(gridIndex) as ImageView

                    if (pieceImageId != 0) {
                        square.setImageResource(pieceImageId)
                    } else {
                        square.setImageDrawable(null)
                    }
                }
            }

            // Skip button (|>) - Resets streak and loads next puzzle
            btnSkip.setOnClickListener {
                if (isLocked) return@setOnClickListener
                currentStreak = 0
                streakText.text = "Streak: $currentStreak"
                loadNewPuzzle()
            }

            // Hint button (>) - Plays the next move in the solution
            btnHint.setOnClickListener {
                if (isLocked) return@setOnClickListener
                val result = chessLogic.callAttr("pop_hint_move").toString()

                if (result.startsWith("MOVE:") || result.startsWith("LAST:")) {
                    val moveUci = result.split(":")[1]
                    movePieceOnUi(moveUci, boardGrid, isFlipped)

                    currentStreak = 0
                    streakText.text = "Streak: $currentStreak"
                    clearHighlights()

                    if (result.startsWith("LAST:")) {
                        isLocked = true
                        boardGrid.postDelayed({ loadNewPuzzle() }, 1000)
                    }
                }
            }

            // Build the 64 squares once
            for (gridIndex in 0..63) {
                val square = ImageView(this)
                square.tag = gridIndex
                square.setBackgroundColor(Color.TRANSPARENT)
                square.setPadding(8, 8, 8, 8)
                square.scaleType = ImageView.ScaleType.FIT_XY

                val params = GridLayout.LayoutParams()
                params.width = squareSize
                params.height = squareSize
                square.layoutParams = params

                square.setOnClickListener {
                    if (isLocked) return@setOnClickListener

                    val clickedIndex = square.tag as Int
                    val clickedSquareName = gridIndexToSquareName(clickedIndex, isFlipped)

                    // CASE 1: EXECUTE A MOVE
                    if (selectedIndex != -1 && currentLegalMoves.contains(clickedSquareName)) {
                        val moveUci = selectedSquareName + clickedSquareName
                        val result = chessLogic.callAttr("check_puzzle_move", moveUci).toString()

                        if (result == "WRONG") {
                            isLocked = true
                            square.setBackgroundColor(Color.parseColor("#80FF0000"))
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
                        } else {
                            movePieceOnUi(moveUci, boardGrid, isFlipped)
                            clearHighlights()

                            if (result.startsWith("CORRECT:")) {
                                isLocked = true
                                val botReplyUci = result.split(":")[1]
                                boardGrid.postDelayed({
                                    movePieceOnUi(botReplyUci, boardGrid, isFlipped)
                                    isLocked = false
                                }, 400)
                            } else if (result == "SOLVED") {
                                isLocked = true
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
                    // CASE 2: SELECT A PIECE
                    else {
                        clearHighlights()

                        val pyLegalMoves = chessLogic.callAttr("get_legal_moves", clickedSquareName).asList()
                        currentLegalMoves = pyLegalMoves.map { it.toString() }

                        for (destName in currentLegalMoves) {
                            val destIndex = squareNameToGridIndex(destName, isFlipped)
                            boardGrid.getChildAt(destIndex).setBackgroundColor(Color.parseColor("#8000FF00"))
                        }

                        if (currentLegalMoves.isNotEmpty()) {
                            selectedIndex = clickedIndex
                            selectedSquareName = clickedSquareName
                            square.setBackgroundColor(Color.parseColor("#80FFFF00"))
                        }
                    }
                }

                boardGrid.addView(square)
            }

            loadNewPuzzle()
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

    private fun movePieceOnUi(moveUci: String, boardGrid: GridLayout, isFlipped: Boolean) {
        val sourceIndex = squareNameToGridIndex(moveUci.substring(0, 2), isFlipped)
        val destIndex = squareNameToGridIndex(moveUci.substring(2, 4), isFlipped)

        val sourceSquare = boardGrid.getChildAt(sourceIndex) as ImageView
        val destSquare = boardGrid.getChildAt(destIndex) as ImageView

        destSquare.setImageDrawable(sourceSquare.drawable)
        sourceSquare.setImageDrawable(null)
    }
}