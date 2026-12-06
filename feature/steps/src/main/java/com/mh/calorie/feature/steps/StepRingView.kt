package com.mh.calorie.feature.steps

import android.content.Context
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.RectF
import android.util.AttributeSet
import android.view.View
import androidx.core.content.ContextCompat
import kotlin.math.min

/**
 * 步数页的整圆进度环：淡灰轨道 + 琥珀色进度 + 圆头端帽。
 *
 * 和断食页的 FastingRingView 形状相近，但断食那个在 feature:fasting 里
 * （模块之间不能互相依赖），而两者的差异也真实存在：
 * 这里不要端点圆点、从 12 点开始、线宽更粗。所以各写一份，比硬抽公共控件更清楚。
 *
 * 中心文字同样交给叠在上面的 TextView，不在 canvas 里画字。
 */
class StepRingView @JvmOverloads constructor(
    context: Context,
    attrs: AttributeSet? = null,
    defStyleAttr: Int = 0
) : View(context, attrs, defStyleAttr) {

    private val ringWidth = resources.getDimension(R.dimen.steps_ring_width)

    private val trackPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeWidth = ringWidth
        strokeCap = Paint.Cap.ROUND
        color = ContextCompat.getColor(context, R.color.steps_ring_track)
    }

    private val progressPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeWidth = ringWidth
        strokeCap = Paint.Cap.ROUND
        color = ContextCompat.getColor(context, R.color.steps_amber)
    }

    private val arcRect = RectF()

    private var progress = 0f

    /** 传 0f..1f；超出范围自己夹住，避免外部算错画出一整圈 */
    fun setProgress(value: Float) {
        val safe = value.coerceIn(0f, 1f)
        if (safe == progress) return
        progress = safe
        invalidate()
    }

    override fun onDraw(canvas: Canvas) {
        // 留出线宽的一半，否则圆头会被 View 边界裁掉
        val inset = ringWidth / 2f
        val size = min(width, height).toFloat()
        val dx = (width - size) / 2f + inset
        val dy = (height - size) / 2f + inset
        arcRect.set(dx, dy, width - dx, height - dy)

        canvas.drawArc(arcRect, 0f, 360f, false, trackPaint)

        if (progress > 0f) {
            canvas.drawArc(arcRect, START_ANGLE, 360f * progress, false, progressPaint)
        }
    }

    private companion object {
        /** 12 点方向 */
        const val START_ANGLE = -90f
    }
}