package com.mh.calorie.feature.water

import android.animation.ValueAnimator
import android.content.Context
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RectF
import android.util.AttributeSet
import android.view.View
import android.view.animation.DecelerateInterpolator
import android.view.animation.LinearInterpolator
import androidx.core.content.ContextCompat
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin
import kotlin.math.tan
import com.mh.calorie.core.designsystem.R as DsR

/**
 * 喝水页的大玻璃杯。
 *
 * 只负责三件事：画杯身、按比例画水、让水面晃。
 * 杯里的文字（1200 ml /（进度：75%））由布局里的 TextView 叠上来画，
 * 因为自绘文字要自己算基线、字号缩放、多语言换行，没必要重复造。
 *
 * 水面 = 一条倾斜直线 + 一道正弦波 + 整体上下呼吸，三者相位都由一个
 * 0..2π 的 ValueAnimator 驱动，所以永远连续、不会跳帧。
 */
class WaterGlassView @JvmOverloads constructor(
    context: Context,
    attrs: AttributeSet? = null
) : View(context, attrs) {

    /** 目标水位 0f..1f */
    private var ratio = 0f

    /** 当前实际绘制的水位：和 ratio 之间做补间，才有“涨上去”的感觉 */
    private var drawnRatio = 0f

    /** 摇晃相位 0..2π */
    private var phase = 0f

    private val density = resources.displayMetrics.density
    private fun dp(value: Float): Float = value * density

    private val glassPath = Path()
    private val waterPath = Path()

    private val bodyPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.FILL
        color = ContextCompat.getColor(context, R.color.water_glass_body)
    }
    private val strokePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeWidth = dp(2.5f)
        color = ContextCompat.getColor(context, R.color.water_glass_stroke)
    }
    private val waterPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.FILL
        color = ContextCompat.getColor(context, DsR.color.water_blue)
    }
    /** 水面高光：沿水面画一条半透明白线，让“水是液体”更明确 */
    private val crestPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeWidth = dp(1.5f)
        color = 0x66FFFFFF
    }
    /** 杯壁高光：左侧一条竖直白条，和设计图一致 */
    private val highlightPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.FILL
        color = 0x59FFFFFF
    }
    private val highlightRect = RectF()

    private var sloshAnimator: ValueAnimator? = null
    private var fillAnimator: ValueAnimator? = null

    fun setRatio(value: Float) {
        val safe = value.coerceIn(0f, 1f)
        if (safe == ratio) return
        ratio = safe
        animateFill()
        syncSlosh()
    }

    /** 水位补间：420ms 减速，水位“涨”上去而不是瞬移 */
    private fun animateFill() {
        fillAnimator?.cancel()
        fillAnimator = ValueAnimator.ofFloat(drawnRatio, ratio).apply {
            duration = 420L
            interpolator = DecelerateInterpolator()
            addUpdateListener {
                drawnRatio = it.animatedValue as Float
                invalidate()
            }
            start()
        }
    }

    /** 有水才晃，空了就停，避免不可见的 View 一直重绘 */
    private fun syncSlosh() {
        val shouldRun = isAttachedToWindow && ratio > 0.01f
        when {
            shouldRun && sloshAnimator == null -> startSlosh()
            !shouldRun -> stopSlosh()
        }
    }

    private fun startSlosh() {
        sloshAnimator = ValueAnimator.ofFloat(0f, (2 * PI).toFloat()).apply {
            duration = 2200L
            interpolator = LinearInterpolator()
            repeatCount = ValueAnimator.INFINITE
            repeatMode = ValueAnimator.RESTART
            addUpdateListener {
                phase = it.animatedValue as Float
                invalidate()
            }
            start()
        }
    }

    private fun stopSlosh() {
        sloshAnimator?.cancel()
        sloshAnimator = null
        phase = 0f
        invalidate()
    }

    override fun onAttachedToWindow() {
        super.onAttachedToWindow()
        syncSlosh()
    }

    override fun onDetachedFromWindow() {
        super.onDetachedFromWindow()
        stopSlosh()
        fillAnimator?.cancel()
        fillAnimator = null
    }

    override fun onVisibilityChanged(changedView: View, visibility: Int) {
        super.onVisibilityChanged(changedView, visibility)
        // 页面被别处盖住时没必要继续算波浪
        if (visibility == VISIBLE) syncSlosh() else stopSlosh()
    }

    override fun onDraw(canvas: Canvas) {
        super.onDraw(canvas)
        val w = width.toFloat()
        val h = height.toFloat()
        if (w <= 0f || h <= 0f) return

        buildGlassPath(w, h)

        // 1. 杯身（淡蓝底）+ 杯壁描边
        canvas.drawPath(glassPath, bodyPaint)
        canvas.drawPath(glassPath, strokePaint)

        // 2. 水：裁进杯形，只画水面以下
        if (drawnRatio > 0f) {
            canvas.save()
            canvas.clipPath(glassPath)
            buildWaterPath(w, h)
            canvas.drawPath(waterPath, waterPaint)
            // 水面高光：单独再画一次水面线（不填充），压在水的上沿
            canvas.drawPath(surfaceLinePath(w, h), crestPaint)
            canvas.restore()
        }

        // 3. 杯壁高光（画在水之上，模拟玻璃反光）
        highlightRect.set(
            w * 0.16f, h * 0.16f,
            w * 0.16f + dp(9f), h * 0.86f
        )
        canvas.drawRoundRect(highlightRect, dp(5f), dp(5f), highlightPaint)
    }

    // ------------------------------------------------------------------ 几何

    /**
     * 梯形杯：杯口 100% 宽、杯底 78% 宽、底部圆角 dp(16)。
     * 左右各留 dp(2) 给描边不被裁掉（stroke 有一半画在路径外）。
     */
    private fun buildGlassPath(w: Float, h: Float) {
        val inset = dp(2.5f)
        val corner = dp(16f)
        val topY = inset
        val bottomY = h - inset
        val leftTop = dp(2f)
        val rightTop = w - dp(2f)
        val halfBottom = (rightTop - leftTop) * 0.39f
        val cx = w / 2f
        val leftBottom = cx - halfBottom
        val rightBottom = cx + halfBottom

        glassPath.reset()
        glassPath.moveTo(leftTop, topY)
        glassPath.lineTo(rightTop, topY)
        glassPath.lineTo(rightBottom, bottomY - corner)
        glassPath.quadTo(rightBottom, bottomY, rightBottom - corner, bottomY)
        glassPath.lineTo(leftBottom + corner, bottomY)
        glassPath.quadTo(leftBottom, bottomY, leftBottom, bottomY - corner)
        glassPath.close()
    }

    /** 水面的基准 y：水位从杯口下方一点点算到杯底 */
    private fun baseWaterY(h: Float): Float {
        val topY = dp(2.5f)
        val usable = (h - dp(2.5f)) - topY
        return (h - dp(2.5f)) - usable * drawnRatio
    }

    /** 某点的水面 y：倾斜 + 正弦波 + 整体呼吸 */
    private fun waterYAt(x: Float, w: Float, h: Float): Float {
        val slope = tan(Math.toRadians((2.4f * sin(phase)).toDouble()).toFloat())
        val tilt = (x - w / 2f) * slope
        val wave = dp(2f) * sin(phase + x / w * (2f * PI).toFloat())
        val breath = dp(1.2f) * cos(phase)
        return baseWaterY(h) + tilt + wave + breath
    }

    /** 水面以下的多边形：沿宽度采样 16 段，再沿杯底闭合 */
    private fun buildWaterPath(w: Float, h: Float) {
        val steps = 16
        waterPath.reset()
        waterPath.moveTo(0f, waterYAt(0f, w, h))
        for (i in 1..steps) {
            val x = w * i / steps
            waterPath.lineTo(x, waterYAt(x, w, h))
        }
        waterPath.lineTo(w, h + dp(4f))   // 往下多画一点，底部圆角处不会露缝
        waterPath.lineTo(0f, h + dp(4f))
        waterPath.close()
    }

    /** 只画水面那条线，用于高光 */
    private fun surfaceLinePath(w: Float, h: Float): Path {
        val path = Path()
        val steps = 16
        path.moveTo(0f, waterYAt(0f, w, h))
        for (i in 1..steps) {
            val x = w * i / steps
            path.lineTo(x, waterYAt(x, w, h))
        }
        return path
    }
}