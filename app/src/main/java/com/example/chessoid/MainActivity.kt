package com.example.chessoid

import android.os.Bundle
import androidx.activity.enableEdgeToEdge
import androidx.appcompat.app.AppCompatActivity
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat
import android.widget.ImageButton
import android.content.Intent
import android.media.Image

class MainActivity : AppCompatActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_main)

        // 1. Find the Puzzles button by its ID
        val btnPuzzles = findViewById<ImageButton>(R.id.btnPuzzles)
        val btnBotMatch = findViewById<ImageButton>(R.id.btnBotMatch)
        val btnHistory = findViewById<ImageButton>(R.id.btnHistory)
        val btnCoaching = findViewById<ImageButton>(R.id.btnCoaching)

        // 2. Set what happens when the button is clicked
        btnPuzzles.setOnClickListener {
            // 3. Create an Intent to transition to the PuzzleActivity
            val intent = Intent(this, PuzzleActivity::class.java)
            startActivity(intent)
        }

        btnBotMatch.setOnClickListener {
            val intent = Intent(this, BotSettingsActivity::class.java)
            startActivity(intent)

        }

        btnHistory.setOnClickListener  {
            val intent = Intent(this, HistoryActivity::class.java)
            startActivity(intent)
        }

        btnCoaching.setOnClickListener {
            startActivity(Intent(this, CoachActivity::class.java))
        }
    }
}