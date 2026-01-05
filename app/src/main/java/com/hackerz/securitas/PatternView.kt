package com.hackerz.securitas

import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.util.AttributeSet
import android.view.MotionEvent
import android.view.View
import kotlin.math.hypot

class PatternView(context: Context, attrs: AttributeSet) : View(context, attrs) {
    private val dots = mutableListOf<Dot>()
    private val currentPath = mutableListOf<Int>()
    private val paint = Paint().apply {
        color = Color.BLUE
        strokeWidth = 10f
        style = Paint.Style.STROKE
        isAntiAlias = true
    }

    var onPatternDetected: ((String) -> Unit)? = null

    data class Dot(val id: Int, val x: Float, val y: Float)

    override fun onSizeChanged(w: Int, h: Int, oldw: Int, oldh: Int) {
        super.onSizeChanged(w, h, oldw, oldh)
        val padding = 100f
        dots.clear()
        dots.add(Dot(1, padding, padding))
        dots.add(Dot(2, w - padding, padding))
        dots.add(Dot(3, padding, h - padding))
        dots.add(Dot(4, w - padding, h - padding))
    }

    override fun onDraw(canvas: Canvas) {
        dots.forEach { canvas.drawCircle(it.x, it.y, 20f, paint) }
    }

    override fun onTouchEvent(event: MotionEvent): Boolean {
        when (event.action) {
            MotionEvent.ACTION_MOVE -> {
                dots.forEach { dot ->
                    if (hypot((event.x - dot.x).toDouble(), (event.y - dot.y).toDouble()) < 60) {
                        if (currentPath.isEmpty() || currentPath.last() != dot.id) {
                            currentPath.add(dot.id)
                        }
                    }
                }
            }
            MotionEvent.ACTION_UP -> {
                val pattern = currentPath.joinToString("")
                when {
                    pattern == "12431" || pattern == "24312" -> onPatternDetected?.invoke("O")
                    pattern == "1342" -> onPatternDetected?.invoke("U")
                }
                currentPath.clear()
            }
        }
        return true
    }
}
