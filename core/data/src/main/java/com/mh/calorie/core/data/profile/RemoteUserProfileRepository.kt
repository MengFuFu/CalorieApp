package com.mh.calorie.core.data.profile

import com.mh.calorie.core.domain.repository.UserProfileRepository
import com.mh.calorie.core.model.GoalChoice
import com.mh.calorie.core.model.Motivation
import com.mh.calorie.core.model.Sex
import com.mh.calorie.core.model.UserProfile
import com.mh.calorie.core.network.CalorieApi
import com.mh.calorie.core.network.TokenStore
import com.mh.calorie.core.network.UserProfileDto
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
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class RemoteUserProfileRepository @Inject constructor(
    private val api: CalorieApi,
    private val tokenStore: TokenStore
) : UserProfileRepository {

    private val _profile = MutableStateFlow(UserProfile())
    private val mutex = Mutex()
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    init {
        // 登录/退出时自动同步：有 token 拉档案，没 token 回默认值
        scope.launch {
            tokenStore.tokenFlow.collectLatest { token ->
                if (token.isNullOrBlank()) {
                    _profile.value = UserProfile()
                } else {
                    refresh()
                }
            }
        }
    }

    override fun observe(): Flow<UserProfile> = _profile.asStateFlow()

    override suspend fun setStartWeight(kg: Float) {
        update(_profile.value.copy(startWeightKg = kg))
    }

    override suspend fun setTargetWeight(kg: Float) {
        update(_profile.value.copy(targetWeightKg = kg))
    }

    override suspend fun update(profile: UserProfile) = mutex.withLock {
        // 先更新本地，保证 onboarding 不因网络失败卡死
        _profile.value = profile

        if (tokenStore.token().isNullOrBlank()) return@withLock

        try {
            val saved = api.updateProfile(profile.toDto()).requireData() // 调用后端 `updateProfile`，把 `UserProfile` 转成 DTO（网络传输对象）上传
            _profile.value = saved.toModel()
        } catch (_: Exception) { // 后端返回最新档案，再覆盖本地
            // 网络失败时保留本地值，不崩
        }
    }

    private suspend fun refresh() {
        try {
            _profile.value = api.profile().requireData().toModel() // 从后端拉取档案：成功就覆盖本地；拉失败就维持现在的值不变
        } catch (_: Exception) {
            // 拉取失败时保留当前值
        }
    }

    // `toDto()`：业务模型 → 网络传输对象，给 Retrofit 发 JSON
    private fun UserProfile.toDto() = UserProfileDto(
        startWeightKg = startWeightKg.toDouble(),
        targetWeightKg = targetWeightKg.toDouble(),
        heightCm = heightCm.toDouble(),
        bodyFatPercent = bodyFatPercent?.toDouble(),
        sex = sex.name,
        ageYears = ageYears,
        goal = goal.name,
        motivation = motivation?.name,
        planDays = planDays,
        weeklyRateKg = weeklyRateKg.toDouble(),
        onboarded = onboarded
    )

    // `toModel()`：后端返回的 DTO → 业务模型；枚举用 `runCatching` 保护，后端返回非法值时不会崩溃，给默认值。
    private fun UserProfileDto.toModel() = UserProfile(
        startWeightKg = startWeightKg.toFloat(),
        targetWeightKg = targetWeightKg.toFloat(),
        heightCm = heightCm.toFloat(),
        bodyFatPercent = bodyFatPercent?.toFloat(),
        sex = runCatching { Sex.valueOf(sex) }.getOrDefault(Sex.UNSPECIFIED),
        ageYears = ageYears,
        goal = runCatching { GoalChoice.valueOf(goal) }.getOrDefault(GoalChoice.MAINTAIN),
        motivation = motivation?.let {
            runCatching { Motivation.valueOf(it) }.getOrNull()
        },
        planDays = planDays,
        weeklyRateKg = weeklyRateKg.toFloat(),
        onboarded = onboarded
    )
}