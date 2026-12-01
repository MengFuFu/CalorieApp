package com.mh.calorie.core.data.weight

import app.cash.turbine.test
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import java.time.LocalDate
import java.time.LocalDateTime

class WeightRecordRepositoryImplTest {

    private val repo = WeightRecordRepositoryImpl()

    @Test
    fun `同一天再记一条不覆盖历史`() = runTest {
        val today = LocalDate.now()
        repo.add(today.atTime(9, 0), 51.0f)
        repo.add(today.atTime(21, 0), 52.0f)

        repo.observeAll().test {
            val list = awaitItem()
            assertEquals(2, list.count { it.date == today })
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun `同一分钟连记两条都能生效`() = runTest {
        val at = LocalDateTime.of(2030, 1, 1, 8, 30)
        repo.add(at, 50.0f)
        repo.add(at, 51.0f)

        repo.observeAll().test {
            val sameMinute = awaitItem().filter { it.date == LocalDate.of(2030, 1, 1) }
            assertEquals(2, sameMinute.size)
            // 第二条的 recordedAt 被顺延过，所以「当天最新」拿到的是 51.0
            assertEquals(51.0f, sameMinute.maxByOrNull { it.recordedAt }!!.weightKg, 0.01f)
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun `weightOn 取当天最后一次`() = runTest {
        val day = LocalDate.of(2030, 2, 2)
        repo.add(day.atTime(7, 0), 60.0f)
        repo.add(day.atTime(23, 0), 61.0f)

        assertEquals(61.0f, repo.weightOn(day)!!, 0.01f)
    }

    @Test
    fun `没有记录的那天返回 null`() = runTest {
        assertNull(repo.weightOn(LocalDate.of(1999, 1, 1)))
    }
}