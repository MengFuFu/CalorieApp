package com.mh.calorie.core.data.water

import com.mh.calorie.core.model.netOn
import com.mh.calorie.core.model.ratioOn
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Test
import java.time.LocalDate
import java.time.LocalDateTime

/**
 * 喝水仓储的单元测试。
 * 内存实现本身没有演示数据，所以不用像体重/围度测试那样做"增量断言"。
 */
class WaterRepositoryImplTest {

    @Test
    fun `记一次喝水后能读回来`() = runTest {
        val repo = WaterRepositoryImpl()
        repo.add(LocalDateTime.of(2030, 1, 2, 9, 30), 200)

        val records = repo.observeAll().first()

        assertEquals(1, records.size)
        assertEquals(200, records.single().ml)
        assertEquals(100, records.single().ratio)
    }

    @Test
    fun `同一秒连记两次两条都保留`() = runTest {
        val repo = WaterRepositoryImpl()
        val at = LocalDateTime.of(2030, 1, 2, 9, 30, 15)
        repo.add(at, 200)
        repo.add(at, 300)

        val records = repo.observeAll().first()

        assertEquals(2, records.size)
        assertEquals(2, records.map { it.recordedAt }.distinct().size)
    }

    @Test
    fun `水位按净水量除以目标并截断到 1`() = runTest {
        val repo = WaterRepositoryImpl()
        val date = LocalDate.of(2030, 1, 2)
        repo.add(date.atTime(9, 0), 1000, 100)

        val records = repo.observeAll().first()

        assertEquals(1000, records.netOn(date))
        assertEquals(0.606f, records.ratioOn(date, 1650), 0.01f)
        assertEquals(1f, records.ratioOn(date, 500), 0.0001f)
    }
}
