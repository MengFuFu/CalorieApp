package com.mh.calorie.core.data.profile

import com.mh.calorie.core.domain.repository.UserProfileRepository
import com.mh.calorie.core.model.UserProfile
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class InMemoryUserProfileRepository @Inject constructor() : UserProfileRepository {

    private val _profile = MutableStateFlow(UserProfile())
    override fun observe(): Flow<UserProfile> = _profile.asStateFlow()

    private val mutex = Mutex()

    override suspend fun setStartWeight(kg: Float) = mutex.withLock {
        _profile.update { it.copy(startWeightKg = kg) }
    }

    override suspend fun setTargetWeight(kg: Float) = mutex.withLock {
        _profile.update { it.copy(targetWeightKg = kg) }
    }

    override suspend fun update(profile: UserProfile) = mutex.withLock {
        _profile.value = profile
    }

}