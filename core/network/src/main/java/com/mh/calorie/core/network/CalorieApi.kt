package com.mh.calorie.core.network

import kotlinx.serialization.json.JsonElement
import okhttp3.MultipartBody
import retrofit2.http.Body
import retrofit2.http.DELETE
import retrofit2.http.GET
import retrofit2.http.Multipart
import retrofit2.http.POST
import retrofit2.http.PUT
import retrofit2.http.Part
import retrofit2.http.Path
import retrofit2.http.Query

interface CalorieApi {

    // ---------- 认证 ----------

    @POST("api/v1/auth/register")
    suspend fun register(@Body body: RegisterRequestDto): ApiResponse<AuthResponseDto>

    @POST("api/v1/auth/login")
    suspend fun login(@Body body: LoginRequestDto): ApiResponse<AuthResponseDto>

    @GET("api/v1/auth/me")
    suspend fun me(): ApiResponse<UserInfoDto>

    @POST("api/v1/auth/logout")
    suspend fun logout(): ApiResponse<JsonElement>

    // ---------- 档案 / 目标 ----------

    @GET("api/v1/profile")
    suspend fun profile(): ApiResponse<UserProfileDto>

    @PUT("api/v1/profile")
    suspend fun updateProfile(@Body body: UserProfileDto): ApiResponse<UserProfileDto>

    @GET("api/v1/profile/target")
    suspend fun target(): ApiResponse<NutritionTargetDto>

    // ---------- 体重 ----------

    @GET("api/v1/weight-records")
    suspend fun weightRecords(): ApiResponse<List<WeightRecordDto>>

    @POST("api/v1/weight-records")
    suspend fun addWeight(@Body body: WeightRecordRequestDto): ApiResponse<WeightRecordDto>

    @PUT("api/v1/weight-records/{id}")
    suspend fun updateWeight(
        @Path("id") id: Long,
        @Body body: WeightRecordRequestDto
    ): ApiResponse<WeightRecordDto>

    @DELETE("api/v1/weight-records/{id}")
    suspend fun deleteWeight(@Path("id") id: Long): ApiResponse<JsonElement>

    // ---------- 食物记录 ----------

    @GET("api/v1/food-logs")
    suspend fun foodLogs(@Query("date") date: String?): ApiResponse<List<FoodLogDto>>

    @POST("api/v1/food-logs/add-or-increase")
    suspend fun addOrIncreaseFood(@Body body: FoodLogAddRequestDto): ApiResponse<FoodLogDto>

    @POST("api/v1/food-logs/{id}/increase")
    suspend fun increaseFood(@Path("id") id: Long): ApiResponse<FoodLogDto>

    @POST("api/v1/food-logs/{id}/decrease")
    suspend fun decreaseFood(@Path("id") id: Long): ApiResponse<FoodLogDto>

    @DELETE("api/v1/food-logs/{id}")
    suspend fun deleteFood(@Path("id") id: Long): ApiResponse<JsonElement>

    // ---------- 喝水 ----------

    @GET("api/v1/water-records")
    suspend fun waterRecords(): ApiResponse<List<WaterRecordDto>>

    @GET("api/v1/water-records/goal")
    suspend fun waterGoal(): ApiResponse<Int>

    @POST("api/v1/water-records")
    suspend fun addWater(@Body body: WaterRecordRequestDto): ApiResponse<WaterRecordDto>

    @DELETE("api/v1/water-records/{id}")
    suspend fun deleteWater(@Path("id") id: Long): ApiResponse<JsonElement>

    // ---------- 运动记录 ----------

    @GET("api/v1/sport-records")
    suspend fun sportRecords(): ApiResponse<List<SportRecordDto>>

    @POST("api/v1/sport-records")
    suspend fun addSport(@Body body: SportRecordRequestDto): ApiResponse<SportRecordDto>

    @DELETE("api/v1/sport-records/{id}")
    suspend fun deleteSport(@Path("id") id: Long): ApiResponse<JsonElement>

    // ---------- 自定义食物 ----------

    @GET("api/v1/custom-foods")
    suspend fun customFoods(): ApiResponse<List<CustomFoodDto>>

    @POST("api/v1/custom-foods")
    suspend fun addCustomFood(@Body body: CustomFoodRequestDto): ApiResponse<CustomFoodDto>

    @POST("api/v1/custom-foods/toggle-favorite")
    suspend fun toggleCustomFoodFavorite(@Query("name") name: String): ApiResponse<CustomFoodDto>

    @GET("api/v1/custom-foods/by-name")
    suspend fun customFoodByName(@Query("name") name: String): ApiResponse<CustomFoodDto>

    // ---------- 自定义运动 ----------

    @GET("api/v1/custom-sports")
    suspend fun customSports(): ApiResponse<List<CustomSportDto>>

    @POST("api/v1/custom-sports")
    suspend fun addCustomSport(@Body body: CustomSportRequestDto): ApiResponse<CustomSportDto>

    // ---------- 围度 ----------

    @GET("api/v1/body-measurements")
    suspend fun bodyMeasurements(): ApiResponse<List<BodyMeasurementDto>>

    @POST("api/v1/body-measurements")
    suspend fun addBodyMeasurement(
        @Body body: BodyMeasurementRequestDto
    ): ApiResponse<BodyMeasurementDto>

    @DELETE("api/v1/body-measurements/{id}")
    suspend fun deleteBodyMeasurement(@Path("id") id: Long): ApiResponse<JsonElement>

    // ---------- 断食 ----------

    @GET("api/v1/fasting-sessions")
    suspend fun fastingSessions(): ApiResponse<List<FastingSessionDto>>

    @POST("api/v1/fasting-sessions/start")
    suspend fun startFasting(@Body body: FastingStartRequestDto): ApiResponse<FastingSessionDto>

    @POST("api/v1/fasting-sessions/end")
    suspend fun endFasting(@Body body: FastingEndRequestDto): ApiResponse<FastingSessionDto>

    @POST("api/v1/fasting-sessions/cancel-current")
    suspend fun cancelCurrentFasting(): ApiResponse<JsonElement>

    @DELETE("api/v1/fasting-sessions/{id}")
    suspend fun deleteFasting(@Path("id") id: Long): ApiResponse<JsonElement>

    // ---------- 习惯 ----------

    @GET("api/v1/habits")
    suspend fun habits(): ApiResponse<List<HabitDto>>

    @GET("api/v1/habits/templates")
    suspend fun habitTemplates(): ApiResponse<List<HabitTemplateDto>>

    @POST("api/v1/habits")
    suspend fun addHabit(@Body body: HabitTemplateDto): ApiResponse<HabitDto>

    @POST("api/v1/habits/{id}/toggle")
    suspend fun toggleHabit(
        @Path("id") id: Long,
        @Query("date") date: String?
    ): ApiResponse<JsonElement>

    @POST("api/v1/habits/auto-check-in")
    suspend fun autoCheckIn(@Query("date") date: String?): ApiResponse<JsonElement>

    @DELETE("api/v1/habits/{id}")
    suspend fun deleteHabit(@Path("id") id: Long): ApiResponse<JsonElement>

    // ---------- 步数 ----------

    @GET("api/v1/steps")
    suspend fun stepsRange(
        @Query("from") from: String?,
        @Query("to") to: String?
    ): ApiResponse<List<StepCountDto>>

    @GET("api/v1/steps/today")
    suspend fun stepsToday(): ApiResponse<StepCountDto>

    @GET("api/v1/steps/recent")
    suspend fun stepsRecent(@Query("days") days: Int?): ApiResponse<List<StepCountDto>>

    @GET("api/v1/steps/goal")
    suspend fun stepsGoal(): ApiResponse<Int>

    @PUT("api/v1/steps/goal")
    suspend fun setStepsGoal(@Query("goal") goal: Int): ApiResponse<Int>

    @POST("api/v1/steps")
    suspend fun upsertSteps(@Body body: StepDailyRequestDto): ApiResponse<StepCountDto>

    // ---------- AI 食物识别 ----------

    /**
     * @Multipart:
     * 表示这次请求是 `multipart/form-data` 格式,
     * 它可以同时携带：
     * - 图片文件
     * - 普通文本参数
     */
    @Multipart
    @POST("api/v1/ai/food-recognize")
    suspend fun recognizeFood(
        /**
         * `@Part` 表示它是 multipart 请求中的一个文件部分。
         * `MultipartBody.Part` 是 Retrofit 对 “文件部分” 的封装。
         */
        @Part file: MultipartBody.Part
    ): ApiResponse<FoodRecognitionResponseDto>
}