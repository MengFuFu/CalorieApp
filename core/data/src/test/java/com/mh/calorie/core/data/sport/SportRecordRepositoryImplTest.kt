package com.mh.calorie.core.data.sport

import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Test
import java.time.LocalDateTime

class SportRecordRepositoryImplTest {

    private val repo = SportRecordRepositoryImpl()

    /** 用未来日期隔离演示数据，断言只关心增量。 */
    private val at: LocalDateTime = LocalDateTime.now().plusDays(40).withHour(10).withMinute(0).withSecond(0)

    @Test
    fun `新增一条运动后能读到`() = runTest {
        val before = repo.observeAll().first().size
        repo.add(at, "测试运动", 10f, "min", 30f)
        val after = repo.observeAll().first()
        assertEquals(before + 1, after.size)
        assertEquals("测试运动", after.last().name)
        assertEquals(30f, after.last().kcal, 0.001f)
    }

    @Test
    fun `同一分钟连记两条都会被保留且时间被顺延`() = runTest {
        repo.add(at, "跳绳", 10f, "min", 80f)
        repo.add(at, "跳绳二组", 10f, "min", 90f)
        val mine = repo.observeAll().first().filter { it.name.startsWith("跳绳") }
        assertEquals(2, mine.size)
        assertNotEquals(mine[0].recordedAt, mine[1].recordedAt)
    }

    @Test
    fun `列表按记录时间升序`() = runTest {
        repo.add(at.plusHours(2), "后记", 10f, "min", 40f)
        repo.add(at.plusHours(1), "先记", 10f, "min", 20f)
        val mine = repo.observeAll().first().filter { it.name == "先记" || it.name == "后记" }
        assertEquals(listOf("先记", "后记"), mine.map { it.name })
    }
}