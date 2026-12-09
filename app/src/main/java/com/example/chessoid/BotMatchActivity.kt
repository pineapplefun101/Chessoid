package com.example.chessoid

import android.content.Intent
import android.graphics.Color
import android.graphics.Typeface
import android.os.Bundle
import android.text.Spannable
import android.text.SpannableStringBuilder
import android.text.style.ForegroundColorSpan
import android.view.Gravity
import android.view.View
import android.widget.Button
import android.widget.FrameLayout
import android.widget.GridLayout
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import androidx.activity.enableEdgeToEdge
import androidx.appcompat.app.AppCompatActivity
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat
import com.chaquo.python.Python
import com.chaquo.python.android.AndroidPlatform
import kotlin.random.Random

class BotMatchActivity : AppCompatActivity() {


    private var soundManager: SoundManager? = null
    private lateinit var sessionManager: SessionManager
    private var saveStateCallback: (() -> Unit)? = null

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContentView(R.layout.activity_bot_match)
        ViewCompat.setOnApplyWindowInsetsListener(findViewById(R.id.main)) { v, insets ->
            val systemBars = insets.getInsets(WindowInsetsCompat.Type.systemBars())
            v.setPadding(systemBars.left, systemBars.top, systemBars.right, systemBars.bottom)
            insets
        }
        soundManager = SoundManager(this)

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
        val promotionBar = PromotionBarController(findViewById(R.id.promotionBar))

        // Rematch restarts this activity with the exact same Intent extras (color & rank)
        btnRematch.setOnClickListener {
            sessionManager.clearBotMatch()
            intent.removeExtra("RESUME_MATCH")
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

        sessionManager = SessionManager(this)
        val isResuming = intent.getBooleanExtra("RESUME_MATCH", false)
        val savedMatch = if (isResuming) sessionManager.loadBotMatch() else null

        // 1. Unpack settings (or load from saved session)
        val playerColor = savedMatch?.playerColor ?: run {
            val rawColor = intent.getStringExtra("PLAYER_COLOR") ?: "white"
            if (rawColor == "random") {
                if (Random.nextBoolean()) "white" else "black"
            } else {
                rawColor
            }
        }
        val isFlipped = (playerColor == "black")
        val skillLevel = savedMatch?.skillLevel ?: intent.getIntExtra("SKILL_LEVEL", 10)
        val priorElapsedMs = savedMatch?.elapsedMs ?: 0L

        // 2. Restore saved moves or start fresh, then boot the engine
        val enginePath = "${applicationInfo.nativeLibraryDir}/libstockfish.so"
        if (savedMatch != null) {
            botLogic.callAttr("restore_from_uci_moves", savedMatch.uciMoves)
        } else {
            sessionManager.clearBotMatch()
            botLogic.callAttr("reset_board")
        }
        botLogic.callAttr("init_engine", enginePath, skillLevel)
        botLogic.callAttr("set_player_color", playerColor)

        boardGrid.post {
            val squareSize = boardGrid.width / 8
            val pieceViews = arrayOfNulls<ImageView>(64)

            var selectedIndex = -1
            var selectedSquareName = ""
            var currentLegalMoves = listOf<String>()
            var isBotThinking = false
            var isGameOver = false

            saveStateCallback = {
                if (!isGameOver) {
                    val uciMoves = botLogic.callAttr("get_uci_history").toString()
                    val totalElapsed = priorElapsedMs + (System.currentTimeMillis() - matchStartTime)
                    sessionManager.saveBotMatch(playerColor, skillLevel, uciMoves, totalElapsed)
                }
            }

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
                        setTypeface(null, Typeface.BOLD)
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
                        setTypeface(null, Typeface.BOLD)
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
                sessionManager.clearBotMatch()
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
                    val pieceView = pieceViews[gridIndex] ?: continue

                    boardGrid.getChildAt(gridIndex).setBackgroundColor(Color.TRANSPARENT)
                    if (pieceImageId != 0) {
                        pieceView.setImageResource(pieceImageId)
                    } else {
                        pieceView.setImageDrawable(null)
                    }
                }
                selectedIndex = -1
                selectedSquareName = ""
                currentLegalMoves = emptyList()
            }

            btnUndo.setOnClickListener {
                if (isBotThinking || isGameOver) return@setOnClickListener
                promotionBar.hide()

                val newFen = botLogic.callAttr("undo_move", playerColor).toString()
                if (newFen.isNotEmpty()) {
                    syncBoardFromFen(newFen)
                    updateMoveHistory()
                }
            }

            btnResign.setOnClickListener {
                if (isGameOver) return@setOnClickListener
                promotionBar.hide()

                isGameOver = true
                sessionManager.clearBotMatch()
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

            // Ask Stockfish for a move and redraw the entire board from the updated FEN
            fun requestBotMove() {
                isBotThinking = true
                boardGrid.postDelayed({
                    val botMoveUci = botLogic.callAttr("get_bot_reply").toString()

                    if (botMoveUci != "GAME_OVER" && botMoveUci.length >= 4) {
                        syncBoardFromFen(botLogic.callAttr("get_fen").toString())
                        soundManager?.playMove()
                        updateMoveHistory()
                    }
                    checkGameOver()
                    isBotThinking = false
                }, 150)
            }

            fun clearHighlights() {
                for (i in 0..63) {
                    boardGrid.getChildAt(i).setBackgroundColor(Color.TRANSPARENT)
                }
                selectedIndex = -1
                selectedSquareName = ""
                currentLegalMoves = emptyList()
            }

            fun executePlayerMove(moveUci: String) {
                val moved = botLogic.callAttr("make_move", moveUci).toBoolean()
                if (!moved) return

                syncBoardFromFen(botLogic.callAttr("get_fen").toString())
                soundManager?.playMove()
                updateMoveHistory()

                if (!checkGameOver()) {
                    requestBotMove()
                }
            }

            // Build the 64 squares with in-corner coordinates (rotated 180 degrees if player is Black)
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
                    if (isBotThinking || isGameOver) return@setOnClickListener
                    if (promotionBar.isVisible) return@setOnClickListener

                    val clickedSquareName = gridIndexToSquareName(gridIndex, isFlipped)

                    // CASE 1: EXECUTE A MOVE
                    if (selectedIndex != -1 && currentLegalMoves.contains(clickedSquareName)) {
                        val fromSq = selectedSquareName
                        val toSq = clickedSquareName
                        clearHighlights()

                        val needsPromo = botLogic
                            .callAttr("is_promotion_move", fromSq, toSq)
                            .toBoolean()

                        if (needsPromo) {
                            promotionBar.show(
                                isWhite = !isFlipped,
                                onPieceSelected = { promoChar ->
                                    executePlayerMove(fromSq + toSq + promoChar)
                                },
                                onCancel = {
                                    clearHighlights()
                                }
                            )
                        } else {
                            executePlayerMove(fromSq + toSq)
                        }
                    }
                    // CASE 2: SELECT A PIECE
                    else {
                        clearHighlights()

                        val pyLegalMoves = botLogic.callAttr("get_legal_moves", clickedSquareName).asList()
                        currentLegalMoves = pyLegalMoves.map { it.toString() }

                        for (destName in currentLegalMoves) {
                            val destIndex = squareNameToGridIndex(destName, isFlipped)
                            boardGrid.getChildAt(destIndex).setBackgroundColor(Color.parseColor("#8000FF00"))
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

            // Render current position & move history from Python
            syncBoardFromFen(botLogic.callAttr("get_fen").toString())
            updateMoveHistory()

            // 3. If it's the bot's turn (either opening as White, or resumed mid-turn), trigger Stockfish
            val moveCount = botLogic.callAttr("get_move_history").asList().size
            val isBotTurn = (isFlipped && moveCount % 2 == 0) || (!isFlipped && moveCount % 2 == 1)
            if (isBotTurn && !checkGameOver()) {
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

    override fun onPause() {
        super.onPause()
        saveStateCallback?.invoke()
    }

    override fun onDestroy() {
        super.onDestroy()
        soundManager?.release()
    }


}