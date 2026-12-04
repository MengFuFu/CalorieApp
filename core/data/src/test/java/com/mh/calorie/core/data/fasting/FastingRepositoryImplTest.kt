package com.mh.calorie.core.data.fasting

import com.mh.calorie.core.model.FastingPlan
import com.mh.calorie.core.model.summaryIn
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate
import java.time.LocalDateTime

/**
 * 三条断言对应三个真实风险：
 * 1. start 之后能读到、且 id 稳定
 * 2. end 之后 endedAt 必须落值（否则统计永远是 0）
 * 3. cancel 之后不进入统计（否则「取消计划」会被算成一次断食）
 */
class FastingRepositoryImplTest {

    private val repo = FastingRepositoryImpl()

    @Test
    fun `start 之后能读到一条未结束的会话`() = runTest {
        // 用 40 天后的时间做隔离，避免和任何演示数据/系统时钟纠缠
        val at = LocalDateTime.now().plusDays(40).withHour(9).withMinute(0)
        repo.start(FastingPlan.H16_8, at)

        val all = repo.observeAll().first()
        assertEquals(1, all.size)
        assertEquals(FastingPlan.H16_8, all.single().plan)
        assertNull(all.single().endedAt)
    }

    @Test
    fun `end 之后 endedAt 落值且时长按计划算成功`() = runTest {
        val start = LocalDateTime.now().plusDays(41).withHour(9).withMinute(0)
        repo.start(FastingPlan.H16_8, start)
        repo.end(start.plusHours(16))

        val session = repo.observeAll().first().single()
        assertNotNull(session.endedAt)
        // 16 小时正好达标
        assertEquals(true, session.isSuccess(start.plusHours(16)))
    }

    @Test
    fun `取消之后不进入统计`() = runTest {
        val start = LocalDateTime.now().plusDays(42).withHour(9).withMinute(0)
        repo.start(FastingPlan.H16_8, start)
        repo.cancelCurrent()

        val all = repo.observeAll().first()
        assertEquals(0, all.size)
        assertEquals(0, all.summaryIn(LocalDate.now().plusDays(42)).fastingDays)
    }

    @Test
    fun `删除后列表里不再有这条记录`() = runTest {
        repo.start(FastingPlan.H16_8, LocalDateTime.now().minusHours(3))
        repo.end(LocalDateTime.now())
        val target = repo.observeAll().first().first()

        repo.remove(target.id)

        val after = repo.observeAll().first()
        assertTrue(after.none { it.id == target.id })
    }
}