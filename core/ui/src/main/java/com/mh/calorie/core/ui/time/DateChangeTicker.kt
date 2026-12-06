package com.mh.calorie.core.ui.time

import androidx.fragment.app.Fragment
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.repeatOnLifecycle
import java.time.LocalDate
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch

/** 跨天探针的默认检查间隔：30 秒一次，跨天最多晚 30 秒被发现 */
private const val DEFAULT_CHECK_INTERVAL_MS = 30_000L

/**
 * 前台跨天探针。
 *
 * 只在 STARTED 之后运行、STOPPED 之前取消 —— 后台不做任何轮询，
 * 避免为了"跨天"这件事去申请闹钟权限或唤醒 CPU。
 *
 * 每次进入 STARTED 都会先比较一次日期再睡：
 * 这样"昨晚放后台、今早解锁"也能立刻发现跨天，而不是再等 30 秒。
 *
 * @param onDateChanged 日期变化时回调新日期（在主线程）
 */
fun Fragment.startDateChangeTicker(
    intervalMillis: Long = DEFAULT_CHECK_INTERVAL_MS,
    onDateChanged: (LocalDate) -> Unit
): Job {
    var lastKnown = LocalDate.now()
    return viewLifecycleOwner.lifecycleScope.launch {
        viewLifecycleOwner.repeatOnLifecycle(Lifecycle.State.STARTED) {
            while (isActive) {
                val today = LocalDate.now()
                if (today != lastKnown) {
                    lastKnown = today
                    onDateChanged(today)
                }
                delay(intervalMillis)
            }
        }
    }
}