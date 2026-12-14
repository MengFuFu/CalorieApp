package com.mh.calorie.core.designsystem.widget

import android.content.Context
import android.graphics.Canvas
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.PorterDuff
import android.graphics.PorterDuffXfermode
import android.graphics.Shader
import android.util.AttributeSet
import android.view.MotionEvent
import android.view.View
import kotlin.math.roundToInt

/**
 * 横向体重刻度尺。
 *
 * 视觉规则：
 * - 每 0.1 一个小刻度；0.5 中刻度；1.0 长刻度；
 * - 长刻度正下方画整数数字（同一个 x，保证对齐）；
 * - 中间固定绿线，不参与渐隐；
 * - 左右边缘用 DST_IN 渐变擦除，形成淡出。
 */
class WeightRulerView @JvmOverloads constructor(
    context: Context,
    attrs: AttributeSet? = null,
    defStyleAttr: Int = 0
) : View(context, attrs, defStyleAttr) {

    private val density = resources.displayMetrics.density

    /** 每 0.1 kg 占 6dp：一屏约 6kg，和设计稿密度一致 */
    private val tickSpacing = 6f * density

    private val tickPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        strokeWidth = 1.2f * density
    }
    private val labelPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = 0xFF9EA3A0.toInt()
        textSize = 13f * resources.displayMetrics.scaledDensity
        textAlign = Paint.Align.CENTER
    }
    private val centerPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = 0xFF4FA82F.toInt()
        strokeWidth = 2f * density
    }
    private val fadePaint = Paint().apply {
        xfermode = PorterDuffXfermode(PorterDuff.Mode.DST_IN)
    }

    private var minValue = 30f
    private var maxValue = 200f
    private var current = 60f

    var onValueChanged: ((Float) -> Unit)? = null
    val value: Float get() = current

    fun setRange(min: Float, max: Float) {
        minValue = min
        maxValue = max
        current = current.coerceIn(min, max)
        invalidate()
    }

    fun setValue(v: Float, notify: Boolean = false) {
        current = v.coerceIn(minValue, maxValue)
        invalidate()
        if (notify) onValueChanged?.invoke(current)
    }

    override fun onDraw(canvas: Canvas) {
        super.onDraw(canvas)

        val centerX = width / 2f
        val tickTop = height * 0.22f
        val centerTenth = (current * 10f).roundToInt()
        val halfTicks = (width / 2f / tickSpacing).toInt() + 2

        // 1. 离屏图层：刻度 + 数字标签，之后整体做边缘渐隐
        canvas.saveLayer(0f, 0f, width.toFloat(), height.toFloat(), null)

        for (i in (centerTenth - halfTicks)..(centerTenth + halfTicks)) {
            val v = i / 10f
            if (v < minValue || v > maxValue) continue
            val x = centerX + (i - current * 10f) * tickSpacing
            val major = i % 10 == 0
            val medium = i % 5 == 0

            tickPaint.color = when {
                major -> 0xFFCFD3D0.toInt()
                medium -> 0xFFDBDEDB.toInt()
                else -> 0xFFE4E7E4.toInt()
            }
            val tickHeight = when {
                major -> 24f * density
                medium -> 15f * density
                else -> 9f * density
            }
            // 所有刻度从同一条顶线向下延伸，长刻度多出来的部分自然朝下
            canvas.drawLine(x, tickTop, x, tickTop + tickHeight, tickPaint)

            // 数字放在最长刻度正下方，x 与长刻度保持一致
            if (major) {
                canvas.drawText(
                    v.roundToInt().toString(),
                    x,
                    tickTop + 24f * density + 16f * density,
                    labelPaint
                )
            }
        }

        // 2. 左右渐隐（中间不透明，两边完全透明）
        val fadeFraction = 0.16f
        val shader = LinearGradient(
            0f, 0f, width.toFloat(), 0f,
            intArrayOf(0x00FFFFFF, 0xFFFFFFFF.toInt(), 0xFFFFFFFF.toInt(), 0x00FFFFFF),
            floatArrayOf(0f, fadeFraction, 1f - fadeFraction, 1f),
            Shader.TileMode.CLAMP
        )
        fadePaint.shader = shader
        canvas.drawRect(0f, 0f, width.toFloat(), height.toFloat(), fadePaint)
        canvas.restore()

        // 顶部略高于刻度顶，底部略过最长刻度
        canvas.drawLine(
            centerX,
            tickTop - 8f * density,
            centerX,
            tickTop + 24f * density + 4f * density,
            centerPaint
        )
    }

    private var lastX = 0f
    private var dragging = false

    override fun onTouchEvent(event: MotionEvent): Boolean {
        when (event.actionMasked) {
            MotionEvent.ACTION_DOWN -> {
                lastX = event.x
                dragging = true
                parent?.requestDisallowInterceptTouchEvent(true)
                return true
            }

            MotionEvent.ACTION_MOVE -> {
                if (!dragging) return false
                val dx = event.x - lastX
                lastX = event.x
                // 往右拖 -> 值变小
                setValue(current - dx / tickSpacing * 0.1f, notify = true)
                return true
            }

            MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> {
                dragging = false
                parent?.requestDisallowInterceptTouchEvent(false)
                val snapped = (current * 10f).roundToInt() / 10f
                setValue(snapped, notify = true)
                return true
            }
        }
        return super.onTouchEvent(event)
    }
}