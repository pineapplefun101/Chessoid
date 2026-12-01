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

class MatchReplayActivity : AppCompatActivity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContentView(R.layout.activity_match_replay)
        ViewCompat.setOnApplyWindowInsetsListener(findViewById(R.id.main)) { v, insets ->
            val systemBars = insets.getInsets(WindowInsetsCompat.Type.systemBars())
            v.setPadding(systemBars.left, systemBars.top, systemBars.right, systemBars.bottom)
            insets
        }

        if (!Python.isStarted()) {
            Python.start(AndroidPlatform(this))
        }
        val chessLogic = Python.getInstance().getModule("chess_logic")

        // Unpack match data passed from HistoryActivity
        val title = intent.getStringExtra("TITLE") ?: "Match Replay"
        val result = intent.getStringExtra("RESULT") ?: ""
        val playerColor = intent.getStringExtra("PLAYER_COLOR") ?: "white"
        val startingFen = intent.getStringExtra("STARTING_FEN") ?: ""
        val moveHistoryStr = intent.getStringExtra("MOVE_HISTORY") ?: ""
        val isFlipped = (playerColor == "black")

        val tvReplayTitle = findViewById<TextView>(R.id.tvReplayTitle)
        val tvReplayMoveInfo = findViewById<TextView>(R.id.tvReplayMoveInfo)
        val boardGrid = findViewById<GridLayout>(R.id.chessBoardGrid)
        val btnFirstMove = findViewById<LinearLayout>(R.id.btnFirstMove)
        val btnPrevMove = findViewById<LinearLayout>(R.id.btnPrevMove)
        val btnNextMove = findViewById<LinearLayout>(R.id.btnNextMove)
        val btnLastMove = findViewById<LinearLayout>(R.id.btnLastMove)

        tvReplayTitle.text = if (result.isNotEmpty()) "$title • $result" else title

        val sanMoves = moveHistoryStr.trim().split(" ").filter { it.isNotEmpty() }
        val fens = chessLogic
            .callAttr("get_replay_fens", startingFen, moveHistoryStr)
            .asList()
            .map { it.toString() }

        // Start on the ending state of the match
        var currentIndex = (fens.size - 1).coerceAtLeast(0)

        boardGrid.post {
            val squareSize = boardGrid.width / 8

            // Build the 64 read-only squares once
            for (gridIndex in 0..63) {
                val square = ImageView(this)
                square.setBackgroundColor(Color.TRANSPARENT)
                square.setPadding(8, 8, 8, 8)
                square.scaleType = ImageView.ScaleType.FIT_XY

                val params = GridLayout.LayoutParams()
                params.width = squareSize
                params.height = squareSize
                square.layoutParams = params

                boardGrid.addView(square)
            }

            fun renderPosition() {
                if (fens.isEmpty()) return
                val boardArray = fenToBoardArray(fens[currentIndex])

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

                val lastIndex = fens.size - 1
                tvReplayMoveInfo.text = if (currentIndex == 0) {
                    "Start Position (0 / $lastIndex)"
                } else {
                    val san = sanMoves.getOrNull(currentIndex - 1) ?: ""
                    "Move $currentIndex / $lastIndex  •  $san"
                }

                // Dim buttons when at the start or end
                btnFirstMove.alpha = if (currentIndex > 0) 1.0f else 0.35f
                btnPrevMove.alpha = if (currentIndex > 0) 1.0f else 0.35f
                btnNextMove.alpha = if (currentIndex < lastIndex) 1.0f else 0.35f
                btnLastMove.alpha = if (currentIndex < lastIndex) 1.0f else 0.35f
            }

            btnFirstMove.setOnClickListener {
                if (currentIndex != 0) {
                    currentIndex = 0
                    renderPosition()
                }
            }

            btnPrevMove.setOnClickListener {
                if (currentIndex > 0) {
                    currentIndex--
                    renderPosition()
                }
            }

            btnNextMove.setOnClickListener {
                if (currentIndex < fens.size - 1) {
                    currentIndex++
                    renderPosition()
                }
            }

            btnLastMove.setOnClickListener {
                if (currentIndex != fens.size - 1) {
                    currentIndex = fens.size - 1
                    renderPosition()
                }
            }

            renderPosition()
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
}