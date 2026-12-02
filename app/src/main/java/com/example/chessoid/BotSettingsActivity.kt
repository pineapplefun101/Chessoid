package com.example.chessoid

import android.content.Intent
import android.os.Bundle
import android.widget.Button
import android.widget.RadioGroup
import android.widget.SeekBar
import android.widget.TextView
import androidx.activity.enableEdgeToEdge
import androidx.appcompat.app.AppCompatActivity
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat
import androidx.appcompat.app.AlertDialog

class BotSettingsActivity : AppCompatActivity() {

    private var selectedRank = 10


    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContentView(R.layout.activity_bot_settings)
        ViewCompat.setOnApplyWindowInsetsListener(findViewById(R.id.main)) { v, insets ->
            val systemBars = insets.getInsets(WindowInsetsCompat.Type.systemBars())
            v.setPadding(systemBars.left, systemBars.top, systemBars.right, systemBars.bottom)
            insets
        }

        val tvDifficultyLabel = findViewById<TextView>(R.id.tvDifficultyLabel)
        val seekDifficulty = findViewById<SeekBar>(R.id.seekDifficulty)
        val radioGroupColor = findViewById<RadioGroup>(R.id.radioGroupColor)
        val btnStartMatch = findViewById<Button>(R.id.btnStartMatch)

        val sessionManager = SessionManager(this)
        val savedMatch = sessionManager.loadBotMatch()
        if (savedMatch != null) {
            AlertDialog.Builder(this)
                .setTitle("Continue Bot Match?")
                .setMessage("You have an unfinished match (Rank ${savedMatch.skillLevel}, ${savedMatch.playerColor.replaceFirstChar { it.uppercase() }}).")
                .setPositiveButton("Continue") { _, _ ->
                    val resumeIntent = Intent(this, BotMatchActivity::class.java).apply {
                        putExtra("RESUME_MATCH", true)
                    }
                    startActivity(resumeIntent)
                    finish()
                }
                .setNegativeButton("New Match") { _, _ ->
                    sessionManager.clearBotMatch()
                }
                .setCancelable(false)
                .show()
        }

        // 1. Dynamic SeekBar Logic (Maps directly to 1-20 Skill Level)
        seekDifficulty.setOnSeekBarChangeListener(object : SeekBar.OnSeekBarChangeListener {
            override fun onProgressChanged(seekBar: SeekBar?, progress: Int, fromUser: Boolean) {
                selectedRank = progress.coerceIn(1, 20)
                tvDifficultyLabel.text = "Bot Rank: $selectedRank / 20"
            }

            override fun onStartTrackingTouch(seekBar: SeekBar?) {}
            override fun onStopTrackingTouch(seekBar: SeekBar?) {}
        })

        // 2. Start Match Logic
        btnStartMatch.setOnClickListener {
            val selectedColorId = radioGroupColor.checkedRadioButtonId
            val playerColor = when (selectedColorId) {
                R.id.radioBlack -> "black"
                R.id.radioRandom -> "random"
                else -> "white"
            }

            val intent = Intent(this, BotMatchActivity::class.java)
            intent.putExtra("PLAYER_COLOR", playerColor)
            intent.putExtra("SKILL_LEVEL", selectedRank)
            startActivity(intent)
        }
    }
}