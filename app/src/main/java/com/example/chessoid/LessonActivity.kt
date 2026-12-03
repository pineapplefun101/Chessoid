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

class LessonActivity : AppCompatActivity() {

    private var soundManager: SoundManager? = null

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContentView(R.layout.activity_lesson)
        ViewCompat.setOnApplyWindowInsetsListener(findViewById(R.id.main)) { v, insets ->
            val systemBars = insets.getInsets(WindowInsetsCompat.Type.systemBars())
            v.setPadding(systemBars.left, systemBars.top, systemBars.right, systemBars.bottom)
            insets
        }

        soundManager = SoundManager(this)

        val lessonId = intent.getStringExtra("LESSON_ID")
        var activeLesson = CoachCatalog.getLessonById(lessonId) ?: run {
            finish()
            return
        }

        if (!Python.isStarted()) {
            Python.start(AndroidPlatform(this))
        }
        val chessLogic = Python.getInstance().getModule("chess_logic")

        val tvLessonHeader = findViewById<TextView>(R.id.tvLessonHeader)
        val tvCoachPrompt = findViewById<TextView>(R.id.tvCoachPrompt)
        val boardGrid = findViewById<GridLayout>(R.id.chessBoardGrid)
        val btnHint = findViewById<LinearLayout>(R.id.btnHint)
        val btnRestart = findViewById<LinearLayout>(R.id.btnRestart)

        val isFlipped = (activeLesson.playerColor == "black")

        var currentFen = activeLesson.startingFen.ifEmpty { CoachCatalog.STANDARD_START_FEN }
        var stageIndex = 0
        var stepIndex = 0
        var mistakes = 0
        var isLessonComplete = false
        var isWaitingForReply = false
        var selectedSquareName = ""
        var currentLegalMoves = listOf<String>()

        boardGrid.post {
            val squareSize = boardGrid.width / 8
            val pieceViews = arrayOfNulls<ImageView>(64)

            fun clearHighlights() {
                for (i in 0..63) {
                    boardGrid.getChildAt(i).setBackgroundColor(Color.TRANSPARENT)
                }
                selectedSquareName = ""
                currentLegalMoves = emptyList()
            }

            fun renderBoard() {
                val boardArray = fenToBoardArray(currentFen)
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

            fun updateHeader() {
                val currentStage = activeLesson.stages[stageIndex]
                tvLessonHeader.text = "${activeLesson.title} (${stageIndex + 1}/${activeLesson.stages.size}) - ${currentStage.name}"
            }

            fun updatePrompt() {
                updateHeader()
                val currentStage = activeLesson.stages[stageIndex]

                if (isLessonComplete) {
                    val scoreText = if (mistakes == 0) {
                        "Perfect! You nailed the ${currentStage.variationName} with 0 mistakes."
                    } else {
                        "Completed (${currentStage.variationName}) with $mistakes mistake(s)."
                    }
                    tvCoachPrompt.text = "$scoreText Tap Restart to run it again."
                    tvCoachPrompt.setTextColor(Color.parseColor("#4CAF50"))
                    return
                }

                if (currentStage.isTestMode) {
                    val opponentLabel = if (isFlipped) "White" else "Black"
                    tvCoachPrompt.text = when (stepIndex) {
                        0 -> "Mastery Test: Start the ${activeLesson.title} on your own."
                        else -> "$opponentLabel responded! Play the right continuation from memory. (Mistakes: $mistakes)"
                    }
                } else {
                    tvCoachPrompt.text = currentStage.steps[stepIndex].instruction
                }
                tvCoachPrompt.setTextColor(Color.WHITE)
            }

            fun advanceAfterMove() {
                val currentStage = activeLesson.stages[stageIndex]
                stepIndex++

                if (stepIndex < currentStage.steps.size) {
                    isWaitingForReply = false
                    updatePrompt()
                    return
                }

                // Current stage is finished
                if (stageIndex + 1 < activeLesson.stages.size) {
                    val nextStage = activeLesson.stages[stageIndex + 1]
                    isWaitingForReply = true
                    tvCoachPrompt.text = "${currentStage.name} complete! Next up: ${nextStage.name}..."
                    tvCoachPrompt.setTextColor(Color.parseColor("#4CAF50"))

                    boardGrid.postDelayed({
                        stageIndex++
                        stepIndex = 0
                        if (activeLesson.stages[stageIndex].isTestMode) {
                            mistakes = 0
                        }
                        currentFen = activeLesson.startingFen.ifEmpty { CoachCatalog.STANDARD_START_FEN }
                        clearHighlights()
                        renderBoard()
                        isWaitingForReply = false
                        updatePrompt()
                    }, 1500)
                } else {
                    // Final stage (Mastery Test) finished
                    isLessonComplete = true
                    isWaitingForReply = false
                    updatePrompt()
                }
            }

            // Build the 64 squares with in-corner coordinates
            for (gridIndex in 0..63) {
                val row = gridIndex / 8
                val col = gridIndex % 8
                val isLightSquare = (row + col) % 2 == 0
                val coordColor = if (isLightSquare) Color.parseColor("#525252") else Color.parseColor("#EAEAEA")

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

                if (col == 0) {
                    val rankText = if (isFlipped) (row + 1).toString() else (8 - row).toString()
                    val tvRank = TextView(this).apply {
                        text = rankText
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
                    cell.addView(tvRank)
                }

                if (row == 7) {
                    val fileText = if (isFlipped) ('h' - col).toString() else ('a' + col).toString()
                    val tvFile = TextView(this).apply {
                        text = fileText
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
                    cell.addView(tvFile)
                }

                cell.setOnClickListener {
                    if (isWaitingForReply || isLessonComplete) return@setOnClickListener

                    val currentStage = activeLesson.stages[stageIndex]
                    val currentStep = currentStage.steps[stepIndex]
                    val clickedSquareName = gridIndexToSquareName(gridIndex, isFlipped)

                    // CASE 1: EXECUTE A MOVE (tapped a highlighted green legal destination)
                    if (selectedSquareName.isNotEmpty() && currentLegalMoves.contains(clickedSquareName)) {
                        val attemptedUci = selectedSquareName + clickedSquareName
                        clearHighlights()

                        if (attemptedUci == currentStep.expectedMoveUci) {
                            val updatedFen = chessLogic
                                .callAttr("apply_uci_move", currentFen, attemptedUci)
                                .toString()

                            if (updatedFen.isNotEmpty()) {
                                currentFen = updatedFen
                                renderBoard()
                                soundManager?.playMove()

                                val replyUci = currentStep.opponentReplyUci
                                if (replyUci != null) {
                                    isWaitingForReply = true
                                    tvCoachPrompt.text = "Nice move! Opponent is responding..."
                                    tvCoachPrompt.setTextColor(Color.parseColor("#4CAF50"))

                                    boardGrid.postDelayed({
                                        val afterReplyFen = chessLogic
                                            .callAttr("apply_uci_move", currentFen, replyUci)
                                            .toString()
                                        if (afterReplyFen.isNotEmpty()) {
                                            currentFen = afterReplyFen
                                            renderBoard()
                                            soundManager?.playMove()
                                        }
                                        advanceAfterMove()
                                    }, 500)
                                } else {
                                    advanceAfterMove()
                                }
                            }
                        } else {
                            if (currentStage.isTestMode) {
                                mistakes++
                                tvCoachPrompt.text = "Not the line! Try again from memory. (Mistakes: $mistakes)"
                            } else {
                                tvCoachPrompt.text = "Not quite! Try again - ${currentStep.instruction}"
                            }
                            tvCoachPrompt.setTextColor(Color.parseColor("#F44336"))
                        }
                    }
                    // CASE 2: SELECT A PIECE & HIGHLIGHT LEGAL MOVES
                    else {
                        clearHighlights()

                        val pyLegalMoves = chessLogic
                            .callAttr("get_legal_moves_for_fen", currentFen, clickedSquareName)
                            .asList()
                        currentLegalMoves = pyLegalMoves.map { it.toString() }

                        for (destName in currentLegalMoves) {
                            val destIndex = squareNameToGridIndex(destName, isFlipped)
                            boardGrid.getChildAt(destIndex).setBackgroundColor(Color.parseColor("#8000FF00"))
                        }

                        if (currentLegalMoves.isNotEmpty()) {
                            selectedSquareName = clickedSquareName
                            cell.setBackgroundColor(Color.parseColor("#80FFFF00"))
                        }
                    }
                }

                boardGrid.addView(cell)
            }

            // Hint: highlight the exact from (blue) and to (green) squares
            btnHint.setOnClickListener {
                if (isWaitingForReply || isLessonComplete) return@setOnClickListener
                val currentStage = activeLesson.stages[stageIndex]
                val uci = currentStage.steps[stepIndex].expectedMoveUci
                val fromGrid = squareNameToGridIndex(uci.substring(0, 2), isFlipped)
                val toGrid = squareNameToGridIndex(uci.substring(2, 4), isFlipped)

                if (currentStage.isTestMode) {
                    mistakes++
                    tvCoachPrompt.text = "Hint used - play the highlighted move. (Mistakes: $mistakes)"
                    tvCoachPrompt.setTextColor(Color.parseColor("#FFA726"))
                }

                clearHighlights()
                boardGrid.getChildAt(fromGrid).setBackgroundColor(Color.parseColor("#663B82F6"))
                boardGrid.getChildAt(toGrid).setBackgroundColor(Color.parseColor("#664CAF50"))
            }

            // Restart: reset back to Stage 1 and roll a fresh random Mastery Test
            btnRestart.setOnClickListener {
                if (isWaitingForReply) return@setOnClickListener
                activeLesson = CoachCatalog.getLessonById(lessonId) ?: activeLesson
                currentFen = activeLesson.startingFen.ifEmpty { CoachCatalog.STANDARD_START_FEN }
                stageIndex = 0
                stepIndex = 0
                mistakes = 0
                isLessonComplete = false
                clearHighlights()
                renderBoard()
                updatePrompt()
            }

            renderBoard()
            updatePrompt()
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

    override fun onDestroy() {
        super.onDestroy()
        soundManager?.release()
    }
}