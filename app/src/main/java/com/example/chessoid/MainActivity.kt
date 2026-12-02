package com.example.chessoid

import android.os.Bundle
import androidx.activity.enableEdgeToEdge
import androidx.appcompat.app.AppCompatActivity
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat
import android.widget.ImageButton
import android.content.Intent
import android.media.Image
import android.widget.LinearLayout

class MainActivity : AppCompatActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_main)



        findViewById<LinearLayout>(R.id.btnPlayBot).setOnClickListener {
            startActivity(Intent(this, BotSettingsActivity::class.java))
        }

        findViewById<LinearLayout>(R.id.btnPuzzles).setOnClickListener {
            startActivity(Intent(this, PuzzleActivity::class.java))
        }

        findViewById<LinearLayout>(R.id.btnCoach).setOnClickListener {
            startActivity(Intent(this, CoachActivity::class.java))
        }

        findViewById<LinearLayout>(R.id.btnHistory).setOnClickListener {
            startActivity(Intent(this, HistoryActivity::class.java))
        }
    }
}