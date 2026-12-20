package com.mh.calorie.feature.plan

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.mh.calorie.core.domain.repository.UserProfileRepository
import com.mh.calorie.core.model.GoalChoice
import com.mh.calorie.core.model.UserProfile
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import javax.inject.Inject

@HiltViewModel
class PlanEditViewModel @Inject constructor(
    private val profileRepo: UserProfileRepository
) : ViewModel() {

    private val _profile = MutableStateFlow<UserProfile?>(null)
    val profile: StateFlow<UserProfile?> = _profile.asStateFlow()

    private val _saved = MutableSharedFlow<Unit>()
    val saved: SharedFlow<Unit> = _saved.asSharedFlow()

    private val _saving = MutableStateFlow(false)
    val saving: StateFlow<Boolean> = _saving.asStateFlow()

    private val _error = MutableSharedFlow<Unit>()
    val error: SharedFlow<Unit> = _error.asSharedFlow()

    init {
        viewModelScope.launch {
            _profile.value = profileRepo.observe().first()
        }
    }

    fun save(
        goal: GoalChoice,
        targetWeightKg: Float,
        weeklyRateKg: Float,
        planDays: Int
    ) {
        if (_saving.value) return
        val current = _profile.value ?: return

        _saving.value = true
        viewModelScope.launch {
            try {
                profileRepo.update(
                    current.copy(
                        goal = goal,
                        targetWeightKg = targetWeightKg,
                        weeklyRateKg = weeklyRateKg,
                        planDays = planDays
                    )
                )
                _saved.emit(Unit)
            } catch (_: Exception) {
                _error.emit(Unit)
            } finally {
                _saving.value = false
            }
        }
    }
}