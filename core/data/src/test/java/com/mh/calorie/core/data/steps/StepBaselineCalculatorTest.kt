package com.mh.calorie.core.data.steps

import org.junit.Assert.assertEquals
import org.junit.Test

/**
 * StepBaselineCalculator 的单测。
 *
 * 为什么这层必须测：跨天、重启、传感器重校准这些场景在真机上
 * 要么要等一天、要么要重启手机，人工验证成本极高且不可重复；
 * 抽成纯函数后，这里可以 0.1 秒跑完全部分支。
 *
 * 约定：today 用一个固定数字 20000 代替真实 epochDay，
 * 计算器不关心它具体是哪天，只做相等/大小比较。
 */
class StepBaselineCalculatorTest {

    private val today = 20_000L

    /** 三个量都从磁盘读；null = 该键不存在 */
    private fun state(
        lastTotal: Float? = null,
        baseDay: Long? = null,
        baseTotal: Float? = null
    ) = StepBaselineCalculator.State(lastTotal, baseDay, baseTotal)

    // ---------------------------------------------------------------- ① 首次运行

    @Test
    fun `首次运行没有历史采样 今天从 0 步开始`() {
        val result = StepBaselineCalculator.compute(
            state = state(),
            total = 1234f,
            todayEpochDay = today
        )
        assertEquals(0, result.steps)
        assertEquals(today, result.baseDay)
        assertEquals(1234f, result.baseTotal, 0.001f)
    }

    @Test
    fun `三个键只缺一个也当作首次运行`() {
        // 升级过程中可能只写了一半，缺任何一项都不能信
        val result = StepBaselineCalculator.compute(
            state = state(lastTotal = 1234f, baseDay = null, baseTotal = 900f),
            total = 1300f,
            todayEpochDay = today
        )
        assertEquals(0, result.steps)
        assertEquals(1300f, result.baseTotal, 0.001f)
    }

    // ---------------------------------------------------------------- ③ 同一天

    @Test
    fun `同一天 步数等于当前累计减今天基线`() {
        val result = StepBaselineCalculator.compute(
            state = state(lastTotal = 1500f, baseDay = today, baseTotal = 1200f),
            total = 2000f,
            todayEpochDay = today
        )
        assertEquals(800, result.steps)
        assertEquals(today, result.baseDay)
        assertEquals(1200f, result.baseTotal, 0.001f) // 基线必须保持不动
    }

    @Test
    fun `同一天且累计值恰好等于上次采样 步数不变`() {
        val result = StepBaselineCalculator.compute(
            state = state(lastTotal = 2000f, baseDay = today, baseTotal = 1200f),
            total = 2000f,
            todayEpochDay = today
        )
        assertEquals(800, result.steps)
    }

    // ---------------------------------------------------------------- ④ 跨天

    @Test
    fun `跨天且零点没有回调 用上次采样当基线 保住凌晨的步数`() {
        // 昨天 23:50 最后一次采样是 5000，今天 07:30 第一次回调是 5040：
        // 中间那 40 步就是"凌晨走的"，必须算进今天
        val result = StepBaselineCalculator.compute(
            state = state(lastTotal = 5000f, baseDay = today - 1, baseTotal = 4000f),
            total = 5040f,
            todayEpochDay = today
        )
        assertEquals(40, result.steps)
        assertEquals(today, result.baseDay)
        assertEquals(5000f, result.baseTotal, 0.001f)
    }

    @Test
    fun `基线日期在未来（用户改过系统时间）按跨天处理`() {
        val result = StepBaselineCalculator.compute(
            state = state(lastTotal = 500f, baseDay = today + 3, baseTotal = 100f),
            total = 560f,
            todayEpochDay = today
        )
        assertEquals(60, result.steps)
        assertEquals(500f, result.baseTotal, 0.001f)
    }

    // ---------------------------------------------------------------- ② 回退

    @Test
    fun `计数器回退 视为重启 今天从 0 重新累计`() {
        // 重启前累计 9000，重启后传感器从 120 开始
        val result = StepBaselineCalculator.compute(
            state = state(lastTotal = 9000f, baseDay = today, baseTotal = 8000f),
            total = 120f,
            todayEpochDay = today
        )
        assertEquals(120, result.steps) // 开机以来走过的，不能压成 0
        assertEquals(today, result.baseDay)
        assertEquals(0f, result.baseTotal, 0.001f)
    }

    @Test
    fun `回退发生在跨天之后 同样按重启处理`() {
        val result = StepBaselineCalculator.compute(
            state = state(lastTotal = 9000f, baseDay = today - 1, baseTotal = 8500f),
            total = 30f,
            todayEpochDay = today
        )
        assertEquals(30, result.steps)
        assertEquals(0f, result.baseTotal, 0.001f)
    }

    @Test
    fun `回退幅度在容差内 不当作重启`() {
        // 传感器重校准会回吐几拍，5 步以内当作正常抖动
        val result = StepBaselineCalculator.compute(
            state = state(lastTotal = 1000f, baseDay = today, baseTotal = 900f),
            total = 998f,
            todayEpochDay = today
        )
        assertEquals(98, result.steps) // 走"同一天"分支，而不是清零
    }

    @Test
    fun `回退幅度刚好超过容差 当作重启`() {
        val result = StepBaselineCalculator.compute(
            state = state(lastTotal = 1000f, baseDay = today, baseTotal = 900f),
            total = 994f, // 差 6 步 > 容差 5
            todayEpochDay = today
        )
        assertEquals(994, result.steps)
        assertEquals(0f, result.baseTotal, 0.001f)
    }
}