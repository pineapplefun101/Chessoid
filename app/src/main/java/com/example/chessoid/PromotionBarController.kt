package com.example.chessoid

import android.view.View
import android.widget.ImageView
import android.widget.TextView

class PromotionBarController(private val barView: View) {

    private val btnQueen: ImageView = barView.findViewById(R.id.btnPromoQueen)
    private val btnRook: ImageView = barView.findViewById(R.id.btnPromoRook)
    private val btnBishop: ImageView = barView.findViewById(R.id.btnPromoBishop)
    private val btnKnight: ImageView = barView.findViewById(R.id.btnPromoKnight)
    private val btnCancel: TextView = barView.findViewById(R.id.btnPromoCancel)

    var isVisible: Boolean = false
        private set

    fun show(
        isWhite: Boolean,
        onPieceSelected: (String) -> Unit,
        onCancel: () -> Unit = {}
    ) {
        btnQueen.setImageResource(if (isWhite) R.drawable.w_queen else R.drawable.b_queen)
        btnRook.setImageResource(if (isWhite) R.drawable.w_rook else R.drawable.b_rook)
        btnBishop.setImageResource(if (isWhite) R.drawable.w_bishop else R.drawable.b_bishop)
        btnKnight.setImageResource(if (isWhite) R.drawable.w_knight else R.drawable.b_knight)

        fun pick(uciChar: String) {
            hide()
            onPieceSelected(uciChar)
        }

        btnQueen.setOnClickListener { pick("q") }
        btnRook.setOnClickListener { pick("r") }
        btnBishop.setOnClickListener { pick("b") }
        btnKnight.setOnClickListener { pick("n") }
        btnCancel.setOnClickListener {
            hide()
            onCancel()
        }

        barView.visibility = View.VISIBLE
        isVisible = true
    }

    fun hide() {
        barView.visibility = View.GONE
        isVisible = false
    }
}