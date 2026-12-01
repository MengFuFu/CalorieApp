package com.mh.calorie.core.data.body

import com.mh.calorie.core.model.BodyPart
import com.mh.calorie.core.model.latestByPart
import com.mh.calorie.core.model.seriesOf
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate
import java.time.LocalDateTime

class BodyMeasurementRepositoryImplTest {

    private val repo = BodyMeasurementRepositoryImpl()

    @Test
    fun `同一分钟连记两条都保留`() = runTest {
        val at = LocalDateTime.of(2030, 5, 1, 8, 30)
        repo.add(at, BodyPart.CHEST, 91.0f)
        repo.add(at, BodyPart.CHEST, 92.0f)

        val sameDay = repo.observeAll().first()
            .filter { it.part == BodyPart.CHEST && it.date == LocalDate.of(2030, 5, 1) }

        assertEquals(2, sameDay.size)
        // 第二条被顺延过秒，所以「最新」是 92.0
        assertEquals(92.0f, sameDay.maxByOrNull { it.recordedAt }!!.valueCm, 0.01f)
    }

    @Test
    fun `latestByPart 取每个部位最后一次`() = runTest {
        // +2 小时：保证晚于演示数据的今天 08:00，凌晨跑也不会被"未来"的演示点压住
        val at = LocalDateTime.now().plusHours(2).withSecond(0).withNano(0)
        repo.add(at, BodyPart.WAIST, 78.5f)
        repo.add(at.plusMinutes(1), BodyPart.WAIST, 77.0f)

        val latest = repo.observeAll().first().latestByPart()

        assertEquals(BodyPart.entries.size, latest.size)   // 六个部位都有演示数据
        assertEquals(77.0f, latest[BodyPart.WAIST]!!, 0.01f)
    }

    @Test
    fun `seriesOf 只返回该部位且按时间升序`() = runTest {
        val at = LocalDateTime.now().plusHours(2).withSecond(0).withNano(0)
        repo.add(at, BodyPart.THIGH, 55.5f)

        val series = repo.observeAll().first().seriesOf(BodyPart.THIGH, 30)

        assertTrue(series.all { it.part == BodyPart.THIGH })
        assertEquals(series.sortedBy { it.recordedAt }, series)
        assertEquals(55.5f, series.last().valueCm, 0.01f)   // 刚加的排最后
    }
}