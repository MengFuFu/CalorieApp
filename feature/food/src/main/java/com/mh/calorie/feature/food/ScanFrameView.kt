package com.mh.calorie.feature.food

import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Path
import android.util.AttributeSet
import android.view.View

class ScanFrameView @JvmOverloads constructor(
    context: Context,
    attrs: AttributeSet? = null,
    defStyleAttr: Int = 0
) : View(context, attrs, defStyleAttr) {

    private val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.WHITE
        style = Paint.Style.STROKE
        strokeWidth = 3f * resources.displayMetrics.density
        strokeCap = Paint.Cap.ROUND
        strokeJoin = Paint.Join.ROUND
    }
    private val path = Path()

    override fun onDraw(canvas: Canvas) {
        super.onDraw(canvas)
        val w = width.toFloat()
        val h = height.toFloat()
        val len = 28f * resources.displayMetrics.density
        val inset = 2f * resources.displayMetrics.density
        path.reset()
        path.moveTo(inset, inset + len)
        path.lineTo(inset, inset)
        path.lineTo(inset + len, inset)
        path.moveTo(w - inset - len, inset)
        path.lineTo(w - inset, inset)
        path.lineTo(w - inset, inset + len)
        path.moveTo(inset, h - inset - len)
        path.lineTo(inset, h - inset)
        path.lineTo(inset + len, h - inset)
        path.moveTo(w - inset - len, h - inset)
        path.lineTo(w - inset, h - inset)
        path.lineTo(w - inset, h - inset - len)
        canvas.drawPath(path, paint)
    }
}