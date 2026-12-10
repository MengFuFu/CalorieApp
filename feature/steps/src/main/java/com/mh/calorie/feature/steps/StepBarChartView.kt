package com.mh.calorie.feature.steps

import android.content.Context
import android.graphics.Canvas
import android.graphics.DashPathEffect
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RectF
import android.util.AttributeSet
import android.view.View
import androidx.core.content.ContextCompat

/**
 * 步数柱状图：周视图 7 根柱、月视图 5 根柱。
 *
 * 设计稿里没有 Y 轴刻度、没有图例，只有：
 *  - 4 条水平虚线（等分，纯装饰，用来暗示刻度）
 *  - 每根柱左右各一条竖向虚线（分隔列）
 *  - 底部标签（周：周一…今日；月：12/1、12/8…）
 * 所以这个 View 不接收 min/max，直接把「最大值」当满高——
 * 数据全是 0 时按 1 处理，避免除零，画出来就是一条平线。
 */
class StepBarChartView @JvmOverloads constructor(
    context: Context,
    attrs: AttributeSet? = null,
    defStyleAttr: Int = 0
) : View(context, attrs, defStyleAttr) {

    /** 每根柱：label + 值 */
    private var bars: List<Pair<String, Int>> = emptyList()

    private val barPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = ContextCompat.getColor(context, R.color.steps_amber)
        style = Paint.Style.FILL
    }

    private val gridPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = ContextCompat.getColor(context, R.color.steps_grid)
        style = Paint.Style.STROKE
        strokeWidth = dp(1f)
        pathEffect = DashPathEffect(floatArrayOf(dp(4f), dp(5f)), 0f)
    }

    private val labelPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = ContextCompat.getColor(context, R.color.steps_axis_text)
        textSize = sp(11f)
        textAlign = Paint.Align.CENTER
    }

    private val barRect = RectF()
    private val gridPath = Path()

    /** 数据变了要重画；长度/最大值都变了，所以不用做 diff */
    fun setBars(newBars: List<Pair<String, Int>>) {
        bars = newBars
        invalidate()
    }

    override fun onDraw(canvas: Canvas) {
        super.onDraw(canvas)
        if (bars.isEmpty()) return

        val labelsHeight = sp(18f)
        val chartLeft = dp(8f)
        val chartRight = width - dp(8f)
        val chartTop = dp(6f)
        val chartBottom = height - labelsHeight
        val chartHeight = chartBottom - chartTop
        if (chartHeight <= 0f || chartRight <= chartLeft) return

        val columnWidth = (chartRight - chartLeft) / bars.size

        // 1) 4 条水平虚线
        gridPath.reset()
        for (i in 0..GRID_ROWS) {
            val y = chartTop + chartHeight * i / GRID_ROWS
            gridPath.moveTo(chartLeft, y)
            gridPath.lineTo(chartRight, y)
        }

        // 2) 每列左右各一条竖向虚线（画在列边界上，最后一列右侧也要有）
        for (i in 0..bars.size) {
            val x = chartLeft + columnWidth * i
            gridPath.moveTo(x, chartTop)
            gridPath.lineTo(x, chartBottom)
        }
        canvas.drawPath(gridPath, gridPaint)

        // 3) 柱子
        val maxValue = (bars.maxOfOrNull { it.second } ?: 0).coerceAtLeast(1)
        val barWidth = minOf(columnWidth * 0.42f, dp(24f))
        bars.forEachIndexed { index, bar ->
            val fraction = bar.second.toFloat() / maxValue
            if (fraction <= 0f) return@forEachIndexed
            val centerX = chartLeft + columnWidth * index + columnWidth / 2f
            val barHeight = chartHeight * fraction * MAX_HEIGHT_RATIO
            barRect.set(
                centerX - barWidth / 2f,
                chartBottom - barHeight,
                centerX + barWidth / 2f,
                chartBottom
            )
            canvas.drawRect(barRect, barPaint)
        }

        // 4) 底部标签
        val labelBaseline = height - sp(4f)
        bars.forEachIndexed { index, bar ->
            val centerX = chartLeft + columnWidth * index + columnWidth / 2f
            canvas.drawText(bar.first, centerX, labelBaseline, labelPaint)
        }
    }

    private fun dp(value: Float): Float = value * resources.displayMetrics.density

    private fun sp(value: Float): Float = value * resources.displayMetrics.scaledDensity

    private companion object {
        /** 水平虚线数量 */
        const val GRID_ROWS = 4

        /** 最高柱只占 92% 高度，留一点白，和设计稿一致 */
        const val MAX_HEIGHT_RATIO = 0.92f
    }
}