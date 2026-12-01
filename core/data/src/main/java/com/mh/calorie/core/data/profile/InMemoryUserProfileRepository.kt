package com.mh.calorie.core.data.profile

import com.mh.calorie.core.domain.repository.UserProfileRepository
import com.mh.calorie.core.model.UserProfile
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class InMemoryUserProfileRepository @Inject constructor() : UserProfileRepository {

    private val _profile = MutableStateFlow(UserProfile())
    override fun observe(): Flow<UserProfile> = _profile.asStateFlow()

    override suspend fun setStartWeight(kg: Float) = _profile.update { it.copy(startWeightKg = kg) }
    override suspend fun setTargetWeight(kg: Float) = _profile.update { it.copy(targetWeightKg = kg) }
}