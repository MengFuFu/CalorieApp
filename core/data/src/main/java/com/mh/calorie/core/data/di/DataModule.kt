package com.mh.calorie.core.data.di

import com.mh.calorie.core.data.auth.InMemoryAuthRepository
import com.mh.calorie.core.data.auth.RemoteAuthRepository
import com.mh.calorie.core.data.body.BodyMeasurementRepositoryImpl
import com.mh.calorie.core.data.body.RemoteBodyMeasurementRepository
import com.mh.calorie.core.data.fasting.FastingRepositoryImpl
import com.mh.calorie.core.data.fasting.RemoteFastingRepository
import com.mh.calorie.core.data.food.CustomFoodRepositoryImpl
import com.mh.calorie.core.data.food.FoodLogRepositoryImpl
import com.mh.calorie.core.data.food.RemoteCustomFoodRepository
import com.mh.calorie.core.data.food.RemoteFoodLogRepository
import com.mh.calorie.core.data.food.RemoteFoodRecognitionRepository
import com.mh.calorie.core.data.habit.InMemoryHabitRepositoryImpl
import com.mh.calorie.core.data.habit.RemoteHabitRepository
import com.mh.calorie.core.data.profile.InMemoryUserProfileRepository
import com.mh.calorie.core.data.profile.RemoteUserProfileRepository
import com.mh.calorie.core.data.sport.CustomSportRepositoryImpl
import com.mh.calorie.core.data.sport.RemoteCustomSportRepository
import com.mh.calorie.core.data.sport.RemoteSportRecordRepository
import com.mh.calorie.core.data.sport.SportRecordRepositoryImpl
import com.mh.calorie.core.data.steps.RemoteStepRepository
import com.mh.calorie.core.data.steps.SensorStepRepositoryImpl
import com.mh.calorie.core.data.water.WaterRepositoryImpl
import com.mh.calorie.core.data.target.InMemoryTargetRepository
import com.mh.calorie.core.data.water.RemoteWaterRepository
import com.mh.calorie.core.data.weight.RemoteWeightRecordRepository
import com.mh.calorie.core.data.weight.WeightRecordRepositoryImpl
import com.mh.calorie.core.domain.repository.AuthRepository
import com.mh.calorie.core.domain.repository.BodyMeasurementRepository
import com.mh.calorie.core.domain.repository.CustomFoodRepository
import com.mh.calorie.core.domain.repository.CustomSportRepository
import com.mh.calorie.core.domain.repository.FastingRepository
import com.mh.calorie.core.domain.repository.FoodLogRepository
import com.mh.calorie.core.domain.repository.FoodRecognitionRepository
import com.mh.calorie.core.domain.repository.HabitRepository
import com.mh.calorie.core.domain.repository.SportRecordRepository
import com.mh.calorie.core.domain.repository.StepRepository
import com.mh.calorie.core.domain.repository.TargetRepository
import com.mh.calorie.core.domain.repository.UserProfileRepository
import com.mh.calorie.core.domain.repository.WaterRepository
import com.mh.calorie.core.domain.repository.WeightRecordRepository
import dagger.Binds
import dagger.Module
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent
import javax.inject.Singleton

/**
 * 接口 → 实现的唯一绑定点。
 * 放在实现所在的模块（core:data）而不是 app：
 * 谁提供实现，谁负责声明；app 只做“把模块拼起来”，不该知道食物记录是谁实现的。
 */
@Module
@InstallIn(SingletonComponent::class)
abstract class DataModule {

    @Binds
    @Singleton
    abstract fun bindFoodLogRepository(impl: RemoteFoodLogRepository): FoodLogRepository

    @Binds
    @Singleton
    abstract fun bindCustomFoodRepository(impl: RemoteCustomFoodRepository): CustomFoodRepository

    @Binds
    @Singleton
    abstract fun bindWeightRecordRepository(impl: RemoteWeightRecordRepository): WeightRecordRepository

    @Binds
    @Singleton
    abstract fun bindUserProfileRepository(impl: RemoteUserProfileRepository): UserProfileRepository

    @Binds
    @Singleton
    abstract fun bindBodyMeasurementRepository(impl: RemoteBodyMeasurementRepository): BodyMeasurementRepository

    @Binds
    @Singleton
    abstract fun bindSportRecordRepository(impl: RemoteSportRecordRepository): SportRecordRepository

    @Binds
    @Singleton
    abstract fun bindCustomSportRepository(impl: RemoteCustomSportRepository): CustomSportRepository

    @Binds
    @Singleton
    abstract fun bindWaterRepository(impl: RemoteWaterRepository): WaterRepository

    @Binds
    @Singleton
    abstract fun bindTargetRepository(impl: InMemoryTargetRepository): TargetRepository

    @Binds
    @Singleton
    abstract fun bindAuthRepository(impl: RemoteAuthRepository): AuthRepository

    @Binds
    @Singleton
    abstract fun bindFastingRepository(impl: RemoteFastingRepository): FastingRepository

    @Binds
    @Singleton
    abstract fun bindStepRepository(impl: RemoteStepRepository): StepRepository


    @Binds
    @Singleton
    abstract fun bindHabitRepository(impl: RemoteHabitRepository): HabitRepository

    @Binds
    @Singleton
    abstract fun bindFoodRecognitionRepository(
        impl: RemoteFoodRecognitionRepository
    ): FoodRecognitionRepository
}
