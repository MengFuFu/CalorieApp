package com.mh.calorie.feature.plan

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.mh.calorie.core.domain.plan.PlanCalculator
import com.mh.calorie.core.domain.repository.FastingRepository
import com.mh.calorie.core.domain.repository.FoodLogRepository
import com.mh.calorie.core.domain.repository.SportRecordRepository
import com.mh.calorie.core.domain.repository.TargetRepository
import com.mh.calorie.core.domain.repository.UserProfileRepository
import com.mh.calorie.core.domain.repository.WeightRecordRepository
import com.mh.calorie.core.model.FastingSession
import com.mh.calorie.core.model.FoodLog
import com.mh.calorie.core.model.NutritionTarget
import com.mh.calorie.core.model.SportRecord
import com.mh.calorie.core.model.UserProfile
import com.mh.calorie.core.model.WeightRecord
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.stateIn
import java.time.LocalDateTime
import javax.inject.Inject

@HiltViewModel
class PlanViewModel @Inject constructor(
    private val profileRepo: UserProfileRepository,
    private val targetRepo: TargetRepository,
    private val foodRepo: FoodLogRepository,
    private val fastingRepo: FastingRepository,
    private val sportRepo: SportRecordRepository,
    private val weightRepo: WeightRecordRepository
) : ViewModel() {

    // 冷流
    private val nowFlow = flow {
        while (true) {
            emit(LocalDateTime.now())
            delay(1_000)
        }
    }.stateIn( // 把冷流转换成 `StateFlow`
        viewModelScope, // ViewModel 销毁时自动取消
        SharingStarted.WhileSubscribed(5_000), // 没有订阅者后，延迟 5 秒再停止
        LocalDateTime.now() // 初始值，避免页面第一次渲染时没有时间
    )

    private val baseFlow = combine(
        profileRepo.observe(),
        targetRepo.observe(),
        foodRepo.observeAll(),
        nowFlow
    ) { profile, target, logs, now ->
        BaseData(profile, target, logs, now)
    }

    private val activityFlow = combine(
        fastingRepo.observeAll(),
        sportRepo.observeAll(),
        weightRepo.observeAll(),
        nowFlow
    ) { sessions, sports, weights, now ->
        ActivityData(sessions, sports, weights, now)
    }

    val uiState: StateFlow<PlanUiState> = combine(baseFlow, activityFlow) { base, activity ->
        val now = base.now
        val today = now.toLocalDate()
        val profile = base.profile
        val target = base.target
        val logs = base.logs.filter { it.date == today }
        val eatenKcal = logs.sumOf { it.kcal.toDouble() }.toFloat()
        val eatenCarb = logs.sumOf { it.carbGram.toDouble() }.toFloat()
        val eatenProtein = logs.sumOf { it.proteinGram.toDouble() }.toFloat()
        val eatenFat = logs.sumOf { it.fatGram.toDouble() }.toFloat()
        val latestWeight = activity.weights.maxByOrNull { it.recordedAt }?.weightKg
            ?: profile.startWeightKg
        val active = activity.sessions.firstOrNull { !it.cancelled && it.endedAt == null }
        val weekStart = today.minusDays(6)
        val todaySports = activity.sports.filter { it.date == today }
        val weekSports = activity.sports.filter {
            !it.date.isBefore(weekStart) && !it.date.isAfter(today)
        }

        PlanUiState(
            goalLabel = profile.goal.label,
            planDays = profile.planDays,
            weeklyRateKg = profile.weeklyRateKg,
            startWeightKg = profile.startWeightKg,
            currentWeightKg = latestWeight,
            targetWeightKg = profile.targetWeightKg,
            weightProgress = PlanCalculator.weightProgress(
                profile.startWeightKg,
                latestWeight,
                profile.targetWeightKg
            ),
            onboarded = profile.onboarded,
            target = target,
            eatenKcal = eatenKcal,
            eatenCarbG = eatenCarb,
            eatenProteinG = eatenProtein,
            eatenFatG = eatenFat,
            fastingActive = active != null,
            fastingPlanLabel = active?.plan?.label.orEmpty(),
            fastingElapsedMinutes = active?.actualMinutes(now) ?: 0L,
            fastingTargetMinutes = active?.plan?.fastHours?.toLong()?.times(60L) ?: 0L,
            todaySportCount = todaySports.size,
            todaySportKcal = todaySports.sumOf { it.kcal.toDouble() }.toFloat(),
            weekSportKcal = weekSports.sumOf { it.kcal.toDouble() }.toFloat(),
            todayDate = today
        )
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), PlanUiState())

    private data class BaseData(
        val profile: UserProfile,
        val target: NutritionTarget,
        val logs: List<FoodLog>,
        val now: LocalDateTime
    )

    private data class ActivityData(
        val sessions: List<FastingSession>,
        val sports: List<SportRecord>,
        val weights: List<WeightRecord>,
        val now: LocalDateTime
    )

}