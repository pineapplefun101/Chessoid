package com.example.chessoid

import android.graphics.Color
import android.os.Bundle
import android.widget.GridLayout
import android.widget.ImageView
import androidx.activity.enableEdgeToEdge
import androidx.appcompat.app.AppCompatActivity
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat
import com.chaquo.python.Python
import com.chaquo.python.android.AndroidPlatform
import kotlin.random.Random
import android.content.Intent
import android.view.View
import android.widget.Button
import android.widget.LinearLayout
import android.widget.TextView
import android.text.Spannable
import android.text.SpannableStringBuilder
import android.text.style.ForegroundColorSpan
import android.view.Gravity
import android.widget.ScrollView

class BotMatchActivity : AppCompatActivity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContentView(R.layout.activity_bot_match)
        ViewCompat.setOnApplyWindowInsetsListener(findViewById(R.id.main)) { v, insets ->
            val systemBars = insets.getInsets(WindowInsetsCompat.Type.systemBars())
            v.setPadding(systemBars.left, systemBars.top, systemBars.right, systemBars.bottom)
            insets
        }

        val boardGrid = findViewById<GridLayout>(R.id.chessBoardGrid)

        val gameOverBanner = findViewById<LinearLayout>(R.id.gameOverBanner)
        val tvGameOverTitle = findViewById<TextView>(R.id.tvGameOverTitle)
        val tvGameOverSubtitle = findViewById<TextView>(R.id.tvGameOverSubtitle)
        val btnRematch = findViewById<Button>(R.id.btnRematch)
        val btnExit = findViewById<Button>(R.id.btnExit)
        val btnUndo = findViewById<LinearLayout>(R.id.btnUndo)
        val btnResign = findViewById<LinearLayout>(R.id.btnResign)
        val moveHistoryScroll = findViewById<ScrollView>(R.id.moveHistoryScroll)
        val moveHistoryContainer = findViewById<LinearLayout>(R.id.moveHistoryContainer)
        val historyDb = HistoryDbHelper(this)
        val matchStartTime = System.currentTimeMillis()

        // Rematch restarts this activity with the exact same Intent extras (color & rank)
        btnRematch.setOnClickListener {
            recreate()
        }

        // Exit jumps straight back to MainActivity, clearing BotSettingsActivity from the stack
        btnExit.setOnClickListener {
            val exitIntent = Intent(this, MainActivity::class.java).apply {
                flags = Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP
            }
            startActivity(exitIntent)
            finish()
        }

        if (!Python.isStarted()) {
            Python.start(AndroidPlatform(this))
        }

        val py = Python.getInstance()
        val botLogic = py.getModule("bot_logic")

        // 1. Unpack settings and resolve "random"
        val rawColor = intent.getStringExtra("PLAYER_COLOR") ?: "white"
        val playerColor = if (rawColor == "random") {
            if (Random.nextBoolean()) "white" else "black"
        } else {
            rawColor
        }
        val isFlipped = (playerColor == "black")
        val skillLevel = intent.getIntExtra("SKILL_LEVEL", 10)

        // 2. Reset the board and boot the engine with Skill Level (1-20)
        val enginePath = "${applicationInfo.nativeLibraryDir}/libstockfish.so"
        botLogic.callAttr("reset_board")
        botLogic.callAttr("init_engine", enginePath, skillLevel)

        boardGrid.post {
            val squareSize = boardGrid.width / 8

            var selectedIndex = -1
            var selectedSquareName = ""
            var currentLegalMoves = listOf<String>()
            var isBotThinking = false
            var isGameOver = false

            fun getSerializedMoves(): String {
                return botLogic.callAttr("get_move_history")
                    .asList()
                    .joinToString(" ") { it.toString() }
            }

            fun updateMoveHistory() {
                val moves = botLogic.callAttr("get_move_history").asList().map { it.toString() }
                moveHistoryContainer.removeAllViews()

                val whiteMoveColor = Color.parseColor("#4CAF50") // Green
                val blackMoveColor = Color.parseColor("#F44336") // Red
                val pieceColor = Color.WHITE
                val numberColor = Color.parseColor("#A0A0A0")    // Muted gray
                val pieceChars = setOf('K', 'Q', 'R', 'B', 'N')

                fun colorizeMove(move: String, sideColor: Int): SpannableStringBuilder {
                    val builder = SpannableStringBuilder()
                    for (ch in move) {
                        val start = builder.length
                        builder.append(ch)
                        val color = if (ch in pieceChars) pieceColor else sideColor
                        builder.setSpan(
                            ForegroundColorSpan(color),
                            start,
                            builder.length,
                            Spannable.SPAN_EXCLUSIVE_EXCLUSIVE
                        )
                    }
                    return builder
                }

                // Step by 2 so each row holds: [Move #]  [White Move]       [Black Move]
                for (i in moves.indices step 2) {
                    val row = LinearLayout(this@BotMatchActivity).apply {
                        orientation = LinearLayout.HORIZONTAL
                        layoutParams = LinearLayout.LayoutParams(
                            LinearLayout.LayoutParams.MATCH_PARENT,
                            LinearLayout.LayoutParams.WRAP_CONTENT
                        )
                        setPadding(0, 4, 0, 4)
                    }

                    val tvNumber = TextView(this@BotMatchActivity).apply {
                        text = "${(i / 2) + 1}."
                        setTextColor(numberColor)
                        textSize = 15f
                        layoutParams = LinearLayout.LayoutParams(
                            0,
                            LinearLayout.LayoutParams.WRAP_CONTENT,
                            0.35f
                        )
                    }

                    val tvWhite = TextView(this@BotMatchActivity).apply {
                        text = colorizeMove(moves[i], whiteMoveColor)
                        textSize = 16f
                        setTypeface(null, android.graphics.Typeface.BOLD)
                        gravity = Gravity.START
                        layoutParams = LinearLayout.LayoutParams(
                            0,
                            LinearLayout.LayoutParams.WRAP_CONTENT,
                            1f
                        )
                    }

                    val tvBlack = TextView(this@BotMatchActivity).apply {
                        text = if (i + 1 < moves.size) {
                            colorizeMove(moves[i + 1], blackMoveColor)
                        } else {
                            ""
                        }
                        textSize = 16f
                        setTypeface(null, android.graphics.Typeface.BOLD)
                        gravity = Gravity.END
                        layoutParams = LinearLayout.LayoutParams(
                            0,
                            LinearLayout.LayoutParams.WRAP_CONTENT,
                            1f
                        )
                    }

                    row.addView(tvNumber)
                    row.addView(tvWhite)
                    row.addView(tvBlack)
                    moveHistoryContainer.addView(row)
                }

                // Auto-scroll to the latest move at the bottom
                moveHistoryScroll.post {
                    moveHistoryScroll.fullScroll(ScrollView.FOCUS_DOWN)
                }
            }

            fun checkGameOver(): Boolean {
                val status = botLogic.callAttr("get_game_status").toString()
                if (status == "ONGOING") return false

                isGameOver = true
                val durationMs = System.currentTimeMillis() - matchStartTime
                val matchResult: String

                when (status) {
                    "WHITE_WINS" -> {
                        val playerWon = (playerColor == "white")
                        matchResult = if (playerWon) "WIN" else "LOSS"
                        tvGameOverTitle.text = "Checkmate!"
                        tvGameOverSubtitle.text = if (playerWon) "You Win!" else "You Lose"
                    }
                    "BLACK_WINS" -> {
                        val playerWon = (playerColor == "black")
                        matchResult = if (playerWon) "WIN" else "LOSS"
                        tvGameOverTitle.text = "Checkmate!"
                        tvGameOverSubtitle.text = if (playerWon) "You Win!" else "You Lose"
                    }
                    else -> {
                        matchResult = "DRAW"
                        tvGameOverTitle.text = "Draw"
                        tvGameOverSubtitle.text = "Stalemate or Insufficient Material"
                    }
                }

                historyDb.insertMatch(
                    gameType = "BOT",
                    result = matchResult,
                    difficulty = skillLevel,
                    playerColor = playerColor,
                    durationMs = durationMs,
                    moveHistory = getSerializedMoves()
                )

                gameOverBanner.visibility = View.VISIBLE
                return true
            }

            fun syncBoardFromFen(fen: String) {
                val boardArray = fenToBoardArray(fen)
                for (gridIndex in 0..63) {
                    val boardIndex = if (isFlipped) 63 - gridIndex else gridIndex
                    val pieceImageId = boardArray[boardIndex]
                    val square = boardGrid.getChildAt(gridIndex) as ImageView

                    square.setBackgroundColor(Color.TRANSPARENT)
                    if (pieceImageId != 0) {
                        square.setImageResource(pieceImageId)
                    } else {
                        square.setImageDrawable(null)
                    }
                }
                selectedIndex = -1
                selectedSquareName = ""
                currentLegalMoves = emptyList()
            }

            btnUndo.setOnClickListener {
                if (isBotThinking || isGameOver) return@setOnClickListener

                val newFen = botLogic.callAttr("undo_move", playerColor).toString()
                if (newFen.isNotEmpty()) {
                    syncBoardFromFen(newFen)
                    updateMoveHistory()
                }
            }

            btnResign.setOnClickListener {
                if (isGameOver) return@setOnClickListener

                isGameOver = true
                val durationMs = System.currentTimeMillis() - matchStartTime
                historyDb.insertMatch(
                    gameType = "BOT",
                    result = "LOSS",
                    difficulty = skillLevel,
                    playerColor = playerColor,
                    durationMs = durationMs,
                    moveHistory = getSerializedMoves()
                )

                for (i in 0..63) {
                    boardGrid.getChildAt(i).setBackgroundColor(Color.TRANSPARENT)
                }
                tvGameOverTitle.text = "Resigned"
                tvGameOverSubtitle.text = "You Lose"
                gameOverBanner.visibility = View.VISIBLE
            }

            val initialBoard = arrayOf(
                R.drawable.b_rook, R.drawable.b_knight, R.drawable.b_bishop, R.drawable.b_queen, R.drawable.b_king, R.drawable.b_bishop, R.drawable.b_knight, R.drawable.b_rook,
                R.drawable.b_pawn, R.drawable.b_pawn, R.drawable.b_pawn, R.drawable.b_pawn, R.drawable.b_pawn, R.drawable.b_pawn, R.drawable.b_pawn, R.drawable.b_pawn,
                0, 0, 0, 0, 0, 0, 0, 0,
                0, 0, 0, 0, 0, 0, 0, 0,
                0, 0, 0, 0, 0, 0, 0, 0,
                0, 0, 0, 0, 0, 0, 0, 0,
                R.drawable.w_pawn, R.drawable.w_pawn, R.drawable.w_pawn, R.drawable.w_pawn, R.drawable.w_pawn, R.drawable.w_pawn, R.drawable.w_pawn, R.drawable.w_pawn,
                R.drawable.w_rook, R.drawable.w_knight, R.drawable.w_bishop, R.drawable.w_queen, R.drawable.w_king, R.drawable.w_bishop, R.drawable.w_knight, R.drawable.w_rook
            )



            // Reusable helper to ask Stockfish for a move and render it on the (possibly flipped) grid
            fun requestBotMove() {
                isBotThinking = true
                boardGrid.postDelayed({
                    val botMoveUci = botLogic.callAttr("get_bot_reply").toString()

                    if (botMoveUci != "GAME_OVER" && botMoveUci.length >= 4) {
                        val botSourceIndex = squareNameToGridIndex(botMoveUci.substring(0, 2), isFlipped)
                        val botDestIndex = squareNameToGridIndex(botMoveUci.substring(2, 4), isFlipped)

                        val botSourceSquare = boardGrid.getChildAt(botSourceIndex) as ImageView
                        val botDestSquare = boardGrid.getChildAt(botDestIndex) as ImageView

                        botDestSquare.setImageDrawable(botSourceSquare.drawable)
                        botSourceSquare.setImageDrawable(null)

                        updateMoveHistory()
                    }
                    checkGameOver()
                    isBotThinking = false
                }, 150)
            }

            // Build the 64 squares (rotated 180 degrees if player is Black)
            for (gridIndex in 0..63) {
                val square = ImageView(this)
                square.tag = gridIndex
                square.setBackgroundColor(Color.TRANSPARENT)
                square.setPadding(8, 8, 8, 8)
                square.scaleType = ImageView.ScaleType.FIT_XY

                val boardIndex = if (isFlipped) 63 - gridIndex else gridIndex
                val pieceImageId = initialBoard[boardIndex]
                if (pieceImageId != 0) {
                    square.setImageResource(pieceImageId)
                }

                val params = GridLayout.LayoutParams()
                params.width = squareSize
                params.height = squareSize
                square.layoutParams = params

                square.setOnClickListener {
                    if (isBotThinking || isGameOver) return@setOnClickListener
                    if (isBotThinking) return@setOnClickListener

                    val clickedIndex = square.tag as Int
                    val clickedSquareName = gridIndexToSquareName(clickedIndex, isFlipped)

                    // CASE 1: EXECUTE A MOVE
                    if (selectedIndex != -1 && currentLegalMoves.contains(clickedSquareName)) {
                        val moveUci = selectedSquareName + clickedSquareName
                        botLogic.callAttr("make_move", moveUci)

                        val sourceSquare = boardGrid.getChildAt(selectedIndex) as ImageView
                        val destSquare = boardGrid.getChildAt(clickedIndex) as ImageView
                        destSquare.setImageDrawable(sourceSquare.drawable)
                        sourceSquare.setImageDrawable(null)

                        updateMoveHistory()

                        for (i in 0..63) {
                            boardGrid.getChildAt(i).setBackgroundColor(Color.TRANSPARENT)
                        }
                        selectedIndex = -1
                        selectedSquareName = ""
                        currentLegalMoves = emptyList()

                        // Ask Stockfish for its reply
                        if (!checkGameOver()) {
                            requestBotMove()
                        }
                    }
                    // CASE 2: SELECT A PIECE
                    else {
                        for (i in 0..63) {
                            boardGrid.getChildAt(i).setBackgroundColor(Color.TRANSPARENT)
                        }

                        val pyLegalMoves = botLogic.callAttr("get_legal_moves", clickedSquareName).asList()
                        currentLegalMoves = pyLegalMoves.map { it.toString() }

                        for (destName in currentLegalMoves) {
                            val destIndex = squareNameToGridIndex(destName, isFlipped)
                            boardGrid.getChildAt(destIndex).setBackgroundColor(Color.parseColor("#8000FF00"))
                        }

                        if (currentLegalMoves.isNotEmpty()) {
                            selectedIndex = clickedIndex
                            selectedSquareName = clickedSquareName
                            square.setBackgroundColor(Color.parseColor("#80FFFF00"))
                        } else {
                            selectedIndex = -1
                            selectedSquareName = ""
                        }
                    }
                }



                boardGrid.addView(square)
            }

            // 3. Now that the UI board is built, if the player is Black, let the Bot (White) open
            if (isFlipped) {
                requestBotMove()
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
}