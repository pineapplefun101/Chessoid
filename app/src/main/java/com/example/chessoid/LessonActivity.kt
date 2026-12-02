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
import android.view.Gravity
import android.graphics.Typeface
import android.widget.FrameLayout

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

        val lesson = CoachCatalog.getLessonById(intent.getStringExtra("LESSON_ID"))
        if (lesson == null) {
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

        tvLessonHeader.text = lesson.title
        val isFlipped = (lesson.playerColor == "black")


        var currentFen = lesson.startingFen.ifEmpty { CoachCatalog.STANDARD_START_FEN }
        var stepIndex = 0
        var selectedBoardIndex: Int? = null
        var isWaitingForReply = false

        boardGrid.post {
            val squareSize = boardGrid.width / 8
            val pieceViews = arrayOfNulls<ImageView>(64)

            fun clearHighlights() {
                for (i in 0..63) {
                    boardGrid.getChildAt(i).setBackgroundColor(Color.TRANSPARENT)
                }
            }

            fun boardIndexToGridIndex(boardIdx: Int): Int {
                return if (isFlipped) 63 - boardIdx else boardIdx
            }

            fun uciSquareToBoardIndex(sq: String): Int {
                val file = sq[0] - 'a'
                val rank = sq[1] - '1'
                return (7 - rank) * 8 + file
            }

            fun boardIndexToUciSquare(boardIdx: Int): String {
                val file = 'a' + (boardIdx % 8)
                val rank = 8 - (boardIdx / 8)
                return "$file$rank"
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

            fun updatePrompt() {
                if (stepIndex >= lesson.steps.size) {
                    tvCoachPrompt.text = "Lesson Complete! You've mastered ${lesson.title}. Tap Restart to drill it again."
                    tvCoachPrompt.setTextColor(Color.parseColor("#4CAF50"))
                } else {
                    tvCoachPrompt.text = lesson.steps[stepIndex].instruction
                    tvCoachPrompt.setTextColor(Color.WHITE)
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

                // Piece image fills the square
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

                // File label (a-h) in bottom-right corner of bottom row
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
                    if (isWaitingForReply || stepIndex >= lesson.steps.size) return@setOnClickListener

                    val clickedBoardIndex = if (isFlipped) 63 - gridIndex else gridIndex
                    val currentStep = lesson.steps[stepIndex]

                    if (selectedBoardIndex == null) {
                        selectedBoardIndex = clickedBoardIndex
                        clearHighlights()
                        cell.setBackgroundColor(Color.parseColor("#66FFEB3B"))
                    } else if (selectedBoardIndex == clickedBoardIndex) {
                        selectedBoardIndex = null
                        clearHighlights()
                    } else {
                        val fromSq = boardIndexToUciSquare(selectedBoardIndex!!)
                        val toSq = boardIndexToUciSquare(clickedBoardIndex)
                        val attemptedUci = fromSq + toSq

                        selectedBoardIndex = null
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
                                        stepIndex++
                                        isWaitingForReply = false
                                        updatePrompt()
                                    }, 500)
                                } else {
                                    stepIndex++
                                    updatePrompt()
                                }
                            }
                        } else {
                            cell.setBackgroundColor(Color.parseColor("#66F44336"))
                            val expectedFrom = currentStep.expectedMoveUci.substring(0, 2)
                            val expectedTo = currentStep.expectedMoveUci.substring(2, 4)
                            tvCoachPrompt.text = "Not quite — move from $expectedFrom to $expectedTo (or tap Hint)."
                            tvCoachPrompt.setTextColor(Color.parseColor("#F44336"))

                            boardGrid.postDelayed({
                                clearHighlights()
                                updatePrompt()
                            }, 900)
                        }
                    }
                }

                boardGrid.addView(cell)
            }

            // Hint: highlight the exact from (blue) and to (green) squares
            btnHint.setOnClickListener {
                if (isWaitingForReply || stepIndex >= lesson.steps.size) return@setOnClickListener
                val uci = lesson.steps[stepIndex].expectedMoveUci
                val fromGrid = boardIndexToGridIndex(uciSquareToBoardIndex(uci.substring(0, 2)))
                val toGrid = boardIndexToGridIndex(uciSquareToBoardIndex(uci.substring(2, 4)))

                clearHighlights()
                selectedBoardIndex = null
                boardGrid.getChildAt(fromGrid).setBackgroundColor(Color.parseColor("#663B82F6"))
                boardGrid.getChildAt(toGrid).setBackgroundColor(Color.parseColor("#664CAF50"))
            }

            // Restart: reset to step 1
            btnRestart.setOnClickListener {
                if (isWaitingForReply) return@setOnClickListener
                currentFen = lesson.startingFen.ifEmpty { CoachCatalog.STANDARD_START_FEN }
                stepIndex = 0
                selectedBoardIndex = null
                clearHighlights()
                renderBoard()
                updatePrompt()
            }

            renderBoard()
            updatePrompt()
        }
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