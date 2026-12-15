package com.mh.calorie.core.data.weight

import com.mh.calorie.core.domain.repository.WeightRecordRepository
import com.mh.calorie.core.model.WeightRecord
import com.mh.calorie.core.network.CalorieApi
import com.mh.calorie.core.network.TokenStore
import com.mh.calorie.core.network.WeightRecordDto
import com.mh.calorie.core.network.WeightRecordRequestDto
import com.mh.calorie.core.network.requireData
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.format.DateTimeFormatter
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class RemoteWeightRecordRepository @Inject constructor(
    private val api: CalorieApi,
    private val tokenStore: TokenStore
) : WeightRecordRepository {

    private val _records = MutableStateFlow<List<WeightRecord>>(emptyList())
    private val mutex = Mutex()
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    init {
        // 登录后自动拉取体重记录，退出登录清空
        scope.launch {
            tokenStore.tokenFlow.collectLatest { token ->
                if (token.isNullOrBlank()) {
                    // 退出登录（无 token）→ 清空体重列表
                    mutex.withLock { _records.value = emptyList() }
                } else {
                    // 登录成功 → 调用 `refresh()` 从后端拉全部体重记录
                    refresh()
                }
            }
        }
    }

    override fun observeAll(): Flow<List<WeightRecord>> = _records.asStateFlow()

    override suspend fun add(recordedAt: LocalDateTime, weightKg: Float) = mutex.withLock {
        // 如果没登录：直接走本地新增 `addLocal`，不发网络请求
        if (tokenStore.token().isNullOrBlank()) {
            addLocal(recordedAt, weightKg)
            return@withLock
        }

        // 如果已登录：尝试调用后端接口上传体重
        try {
            // 成功：拿后端返回的记录，加到列表，按时间排序
            val saved = api.addWeight(
                WeightRecordRequestDto(
                    recordedAt = recordedAt.format(API_FORMAT),
                    weightKg = weightKg.toDouble()
                )
            ).requireData()

            val at = saved.recordedAt.parseDateTime() ?: recordedAt
            _records.value = (_records.value + WeightRecord(at, saved.weightKg.toFloat()))
                .sortedBy { it.recordedAt }
        } catch (_: Exception) {
            // 网络失败时保留本地显示，不阻塞页面
            addLocal(recordedAt, weightKg)
        }
    }

    override suspend fun weightOn(date: LocalDate): Float? =
        _records.value
            .filter { it.date == date }
            .maxByOrNull { it.recordedAt }
            ?.weightKg

    private suspend fun refresh() = mutex.withLock {
        try {
            _records.value = api.weightRecords()
                .requireData()
                .mapNotNull { it.toModel() }
                .sortedBy { it.recordedAt }
        } catch (_: Exception) {
            // 保留当前记录
        }
    }

    private fun addLocal(recordedAt: LocalDateTime, weightKg: Float) {
        var at = recordedAt
        /**
         * 检查列表里是不是已经存在完全一样的时间。
         * 如果重复，就执行 `at = at.plusSeconds(1)`，时间往后挪 1 秒，循环判断，直到找到一个不重复的时间。
         * 目的：保证每条记录的时间不会冲突。
         */
        while (_records.value.any { it.recordedAt == at }) {
            at = at.plusSeconds(1)
        }
        _records.value = (_records.value + WeightRecord(at, weightKg))
            .sortedBy { it.recordedAt }
    }

    private fun WeightRecordDto.toModel(): WeightRecord? {
        val at = recordedAt.parseDateTime() ?: return null
        return WeightRecord(at, weightKg.toFloat())
    }

    private fun String.parseDateTime(): LocalDateTime? =
        try {
            LocalDateTime.parse(this, API_FORMAT)
        } catch (_: Exception) {
            try {
                LocalDateTime.parse(this)
            } catch (_: Exception) {
                null
            }
        }

    private companion object {
        // 后端 JacksonConfig 统一输出 yyyy-MM-dd HH:mm:ss
        val API_FORMAT: DateTimeFormatter = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss")
    }
}