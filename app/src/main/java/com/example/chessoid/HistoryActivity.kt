package com.example.chessoid

import android.graphics.Color
import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.widget.LinearLayout
import android.widget.TextView
import androidx.activity.enableEdgeToEdge
import androidx.appcompat.app.AppCompatActivity
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import android.content.Intent

class HistoryActivity : AppCompatActivity() {

    private lateinit var historyDb: HistoryDbHelper
    private lateinit var historyContainer: LinearLayout
    private lateinit var tvHistorySummary: TextView
    private lateinit var tvEmptyHistory: TextView

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContentView(R.layout.activity_history)
        ViewCompat.setOnApplyWindowInsetsListener(findViewById(R.id.main)) { v, insets ->
            val systemBars = insets.getInsets(WindowInsetsCompat.Type.systemBars())
            v.setPadding(systemBars.left, systemBars.top, systemBars.right, systemBars.bottom)
            insets
        }

        historyDb = HistoryDbHelper(this)
        historyContainer = findViewById(R.id.historyContainer)
        tvHistorySummary = findViewById(R.id.tvHistorySummary)
        tvEmptyHistory = findViewById(R.id.tvEmptyHistory)
    }

    override fun onResume() {
        super.onResume()
        loadHistory()
    }

    private fun loadHistory() {
        val records = historyDb.getAllMatches()
        historyContainer.removeAllViews()

        val wins = records.count { it.result == "WIN" }
        val losses = records.count { it.result == "LOSS" }
        val draws = records.count { it.result == "DRAW" }
        tvHistorySummary.text = "Wins: $wins  •  Losses: $losses  •  Draws: $draws"

        if (records.isEmpty()) {
            tvEmptyHistory.visibility = View.VISIBLE
            return
        }
        tvEmptyHistory.visibility = View.GONE

        val inflater = LayoutInflater.from(this)
        val dateFormat = SimpleDateFormat("MMM d, h:mm a", Locale.getDefault())

        for (record in records) {
            val banner = inflater.inflate(R.layout.item_history_banner, historyContainer, false)

            val tvTitle = banner.findViewById<TextView>(R.id.tvBannerTitle)
            val tvDetails = banner.findViewById<TextView>(R.id.tvBannerDetails)
            val tvResult = banner.findViewById<TextView>(R.id.tvBannerResult)
            val tvDuration = banner.findViewById<TextView>(R.id.tvBannerDuration)

            // Title: "Bot Match • Rank 10" or "Puzzle • 1150 Elo"
            tvTitle.text = if (record.gameType == "BOT") {
                "Bot Match • Rank ${record.difficulty}"
            } else {
                "Puzzle • ${record.difficulty} Elo"
            }

            // Details: "White • Nov 30, 6:15 PM"
            val colorLabel = record.playerColor.replaceFirstChar { it.uppercase() }
            val dateLabel = dateFormat.format(Date(record.timestamp))
            tvDetails.text = "$colorLabel • $dateLabel"

            // Result with color coding matching your move history
            tvResult.text = record.result
            tvResult.setTextColor(
                when (record.result) {
                    "WIN" -> Color.parseColor("#4CAF50")
                    "LOSS" -> Color.parseColor("#F44336")
                    else -> Color.parseColor("#A0A0A0")
                }
            )

            // Duration: "2:14"
            tvDuration.text = formatDuration(record.durationMs)

            if (record.gameType != "PUZZLE" && record.moveHistory.isNotBlank()) {
                banner.isClickable = true
                banner.isFocusable = true
                banner.setOnClickListener {
                    val replayIntent = Intent(this, MatchReplayActivity::class.java).apply {
                        putExtra("TITLE", tvTitle.text.toString())
                        putExtra("RESULT", record.result)
                        putExtra("PLAYER_COLOR", record.playerColor)
                        putExtra("STARTING_FEN", record.startingFen)
                        putExtra("MOVE_HISTORY", record.moveHistory)
                    }
                    startActivity(replayIntent)
                }
            } else {
                banner.isClickable = false
                banner.isFocusable = false
                banner.foreground = null
            }
            historyContainer.addView(banner)
        }


    }

    private fun formatDuration(durationMs: Long): String {
        val totalSeconds = durationMs / 1000
        val minutes = totalSeconds / 60
        val seconds = totalSeconds % 60
        return String.format(Locale.US, "%d:%02d", minutes, seconds)
    }
}