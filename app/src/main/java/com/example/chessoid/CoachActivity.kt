package com.example.chessoid

import android.content.Intent
import android.os.Bundle
import android.view.LayoutInflater
import android.widget.LinearLayout
import android.widget.TextView
import androidx.activity.enableEdgeToEdge
import androidx.appcompat.app.AppCompatActivity
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat

class CoachActivity : AppCompatActivity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContentView(R.layout.activity_coach)
        ViewCompat.setOnApplyWindowInsetsListener(findViewById(R.id.main)) { v, insets ->
            val systemBars = insets.getInsets(WindowInsetsCompat.Type.systemBars())
            v.setPadding(systemBars.left, systemBars.top, systemBars.right, systemBars.bottom)
            insets
        }

        val coachContainer = findViewById<LinearLayout>(R.id.coachContainer)
        val inflater = LayoutInflater.from(this)

        for (lesson in CoachCatalog.lessons) {
            val banner = inflater.inflate(R.layout.item_coach_banner, coachContainer, false)

            banner.findViewById<TextView>(R.id.tvLessonTitle).text = lesson.title
            banner.findViewById<TextView>(R.id.tvLessonCategory).text = lesson.category
            banner.findViewById<TextView>(R.id.tvLessonSummary).text = lesson.summary
            banner.findViewById<TextView>(R.id.tvLessonSteps).text = "${lesson.stages.size} Stages"

            banner.setOnClickListener {
                val intent = Intent(this, LessonActivity::class.java).apply {
                    putExtra("LESSON_ID", lesson.id)
                }
                startActivity(intent)
            }

            coachContainer.addView(banner)
        }
    }
}