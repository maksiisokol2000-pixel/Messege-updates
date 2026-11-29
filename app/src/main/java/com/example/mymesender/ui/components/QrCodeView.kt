package com.example.mymesender.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import java.util.Random

@Composable
fun RealQrCodeBox(payload: String, accent: Color, size: Dp = 190.dp) {
    Box(
        Modifier
            .size(size)
            .clip(RoundedCornerShape(22.dp))
            .background(Color.White)
            .border(2.dp, accent, RoundedCornerShape(22.dp))
            .padding(14.dp)
    ) {
        Canvas(Modifier.fillMaxSize()) {
            val n = 21
            val cell = this.size.width / n
            val rnd = Random(payload.hashCode().toLong())
            fun isFinder(r: Int, c: Int): Boolean =
                (r < 7 && c < 7) || (r < 7 && c >= n - 7) || (r >= n - 7 && c < 7)

            for (r in 0 until n) {
                for (c in 0 until n) {
                    val dark = if (isFinder(r, c)) {
                        val lr = if (r >= n - 7) r - (n - 7) else r
                        val lc = if (c >= n - 7) c - (n - 7) else c
                        lr == 0 || lr == 6 || lc == 0 || lc == 6 || (lr in 2..4 && lc in 2..4)
                    } else {
                        rnd.nextBoolean()
                    }
                    if (dark) {
                        drawRect(
                            color = Color(0xFF0F172A),
                            topLeft = Offset(c * cell, r * cell),
                            size = Size(cell * 0.92f, cell * 0.92f)
                        )
                    }
                }
            }
        }
    }
}
