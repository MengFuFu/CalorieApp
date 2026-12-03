package com.mh.calorie.feature.fasting

import android.content.Context
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.RectF
import android.util.AttributeSet
import android.view.View
import androidx.core.content.ContextCompat
import kotlin.math.cos
import kotlin.math.min
import kotlin.math.sin

/**
 * 断食表盘：整圆轨道 + 顺时针进度弧 + 弧末端的实心圆点。
 *
 * 为什么不复用首页的 ArcGaugeView：
 *   1. 首页是「185° 开口弧」，这里是 360° 整圆；
 *   2. 首页进度从左侧起，这里从 12 点起；
 *   3. 首页的白色端点是画在弧上的，这里要跟着弧走且带一圈白描边。
 * 共用的只是「按比例算 sweepAngle」这一个思路。
 *
 * 中心文字不用 canvas 画，交给叠在上面的 TextView：
 * 这样字号、字体、颜色全能在 XML 里调，也不用处理文字测量的边界情况。
 */
class FastingRingView @JvmOverloads constructor(
    context: Context,
    attrs: AttributeSet? = null,
    defStyleAttr: Int = 0
) : View(context, attrs, defStyleAttr) {

    private val density = resources.displayMetrics.density

    private val trackWidth = resources.getDimension(R.dimen.fasting_ring_track_width)
    private val progressWidth = resources.getDimension(R.dimen.fasting_ring_progress_width)
    private val dotRadius = resources.getDimension(R.dimen.fasting_ring_dot_size) / 2f

    /** 轨道：整圈淡色 */
    private val trackPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeWidth = trackWidth
        strokeCap = Paint.Cap.ROUND
        color = ContextCompat.getColor(context, R.color.fasting_ring_track_green)
    }

    /** 进度：从 12 点开始顺时针 */
    private val progressPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeWidth = progressWidth
        strokeCap = Paint.Cap.ROUND
        color = ContextCompat.getColor(context, R.color.fasting_green)
    }

    /** 端点圆点：先画白描边再画实心，叠出「浮在弧线上」的感觉 */
    private val dotFillPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.FILL
        color = ContextCompat.getColor(context, R.color.fasting_green)
    }
    private val dotStrokePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeWidth = 2f * density
        color = ContextCompat.getColor(context, android.R.color.white)
    }

    private val arcRect = RectF()

    /** 0f..1f，外部夹好再传进来 */
    private var progress = 0f

    /** 是否画端点圆点（进度为 0 时不画，否则顶部会多一个点） */
    private var dotVisible = false

    /** 绿 / 红两套配色，由 Fragment 按状态切换 */
    fun setRingColors(progressColor: Int, trackColor: Int) {
        progressPaint.color = progressColor
        dotFillPaint.color = progressColor
        trackPaint.color = trackColor
        invalidate()
    }

    /** 传 0..1；超出范围自己夹住，避免外部算错了画出一整圈 */
    fun setProgress(value: Float) {
        val safe = value.coerceIn(0f, 1f)
        if (safe == progress) return
        progress = safe
        dotVisible = safe > 0.001f && safe < 0.999f
        invalidate()
    }

    /** 断食结束/无计划时把弧清空，但保留轨道 */
    fun clearProgress() {
        progress = 0f
        dotVisible = false
        invalidate()
    }

    override fun onDraw(canvas: Canvas) {
        val pad = maxOf(progressWidth, trackWidth) / 2f + dotRadius
        val size = min(width, height).toFloat()
        val inset = (size - min(width, height).toFloat()) / 2f + pad

        // 圆环的绘制矩形：留出 stroke 一半 + 圆点半径，否则会被 View 边界裁掉
        arcRect.set(inset, inset, width - inset, height - inset)

        // 1) 先画整圈轨道
        canvas.drawArc(arcRect, 0f, 360f, false, trackPaint)

        // 2) 再画进度弧：起点 -90° = 12 点方向
        if (progress <= 0f) return
        val sweep = 360f * progress
        canvas.drawArc(arcRect, START_ANGLE, sweep, false, progressPaint)

        // 3) 端点圆点：按极坐标算位置
        if (!dotVisible) return
        val radius = arcRect.width() / 2f
        val cx = arcRect.centerX()
        val cy = arcRect.centerY()
        val angleRad = Math.toRadians((START_ANGLE + sweep).toDouble())
        val dotX = cx + radius * cos(angleRad).toFloat()
        val dotY = cy + radius * sin(angleRad).toFloat()

        canvas.drawCircle(dotX, dotY, dotRadius, dotStrokePaint)
        canvas.drawCircle(dotX, dotY, dotRadius, dotFillPaint)
    }

    private companion object {
        /** 12 点方向 */
        const val START_ANGLE = -90f
    }
}