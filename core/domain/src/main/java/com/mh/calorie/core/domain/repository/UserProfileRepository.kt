package com.mh.calorie.core.domain.repository

import com.mh.calorie.core.model.UserProfile
import kotlinx.coroutines.flow.Flow

interface UserProfileRepository {
    fun observe(): Flow<UserProfile>

    suspend fun setStartWeight(kg: Float)

    suspend fun setTargetWeight(kg: Float)

    /** 信息收集完成时整包写入 */
    suspend fun update(profile: UserProfile)
}