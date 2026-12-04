package com.mh.calorie.core.domain.repository

import com.mh.calorie.core.model.FastingPlan
import com.mh.calorie.core.model.FastingSession
import kotlinx.coroutines.flow.Flow
import java.time.LocalDateTime

/**
 * 断食仓储。
 *
 * 只有「当前会话」和「历史会话」两个出口，不提供 getXxx() 同步方法：
 * 一旦提供同步读，页面就会退化成 onResume 里手工拉数据（这是上一轮刚清理掉的问题）。
 */
interface FastingRepository {

    /** 所有未取消的会话，按开始时间倒序；UI 自己取第一条当「当前」 */
    fun observeAll(): Flow<List<FastingSession>>

    /** 开始一次断食（startedAt 可以是未来时间 = 预约） */
    suspend fun start(plan: FastingPlan, startedAt: LocalDateTime)

    /** 结束当前这次（提前结束也走这里，成功与否由 isSuccess 判断） */
    suspend fun end(at: LocalDateTime)

    /** 取消：把当前会话直接删掉，不进入统计 */
    suspend fun cancelCurrent()

    /** 删除一条历史记录（设计稿卡片右上角的 ×）。删的就是那条，不影响当前进行中的会话 */
    suspend fun remove(id: Long)
}