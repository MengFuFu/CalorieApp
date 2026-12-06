package com.mh.calorie.core.data.steps

/**
 * 步数基线的纯计算。
 *
 * 为什么单独抽出来：这段逻辑最容易出错（跨天、重启、时区、回退），
 * 但又完全不依赖 Android —— 抽成纯函数后可以用普通 JUnit 覆盖所有分支，
 * 不用连真机、不用等时钟。
 *
 * 术语：
 *  - total      ：TYPE_STEP_COUNTER 的累计值（开机以来，单位步）
 *  - lastTotal  ：上一次采样时的 total
 *  - baseTotal  ：今天 0 点时的 total
 *  - 今天步数    = total - baseTotal
 */
internal object StepBaselineCalculator {

    /**
     * 计数器回退的容忍度。
     * 传感器上报是整数，正常不会抖动；留 5 步余量是防某些机型在
     * 重校准瞬间回吐几拍，避免误判成“重启”而把当天清零。
     */
    private const val RESET_TOLERANCE = 5f

    /** 持久化下来的三个量；null 表示“从来没采过样” */
    data class State(
        val lastTotal: Float?,
        val baseDay: Long?,
        val baseTotal: Float?
    )

    data class Result(
        val steps: Int,
        val baseDay: Long,
        val baseTotal: Float
    )

    fun compute(state: State, total: Float, todayEpochDay: Long): Result {
        val lastTotal = state.lastTotal
        val baseDay = state.baseDay
        val baseTotal = state.baseTotal

        // ① 首次运行 / 基线被清空：
        //    平台只给“开机以来累计”，装 App 之前走过的步数无法还原，
        //    所以只能把此刻当作今天起点（0 步）。
        if (lastTotal == null || baseDay == null || baseTotal == null) {
            return Result(steps = 0, baseDay = todayEpochDay, baseTotal = total)
        }

        // ② 计数器回退 = 重启手机 / 传感器重校准：
        //    累计值从 0 重新开始，旧基线全部作废，今天从 0 起算。
        if (total < lastTotal - RESET_TOLERANCE) {
            return Result(
                steps = total.toInt().coerceAtLeast(0),
                baseDay = todayEpochDay,
                baseTotal = 0f
            )
        }

        // ③ 同一天：沿用今天的起点
        if (baseDay == todayEpochDay) {
            return Result(
                steps = (total - baseTotal).toInt().coerceAtLeast(0),
                baseDay = baseDay,
                baseTotal = baseTotal
            )
        }

        // ④ 跨天，且零点之后还没采过样：
        //    以上一次采样值作为今天的起点 —— 丢掉的是“上次采样→零点”的尾巴，
        //    保住的是“零点→现在”的全部。反过来（现在的写法）会丢掉整晚。
        return Result(
            steps = (total - lastTotal).toInt().coerceAtLeast(0),
            baseDay = todayEpochDay,
            baseTotal = lastTotal
        )
    }
}