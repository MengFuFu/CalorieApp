package com.mh.calorie.core.data.food

import com.mh.calorie.core.domain.repository.FoodRecognitionRepository
import com.mh.calorie.core.model.FoodRecognitionItem
import com.mh.calorie.core.network.CalorieApi
import com.mh.calorie.core.network.requireData
import okhttp3.MediaType.Companion.toMediaTypeOrNull
import okhttp3.MultipartBody
import okhttp3.RequestBody.Companion.toRequestBody
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class RemoteFoodRecognitionRepository @Inject constructor(
    private val api: CalorieApi
) : FoodRecognitionRepository {

    override suspend fun recognize(
        imageBytes: ByteArray, // 图片的二进制数据
        fileName: String, // 图片文件名
        mediaType: String // 图片类型，例如 `image/jpeg`
    ): List<FoodRecognitionItem> {
        // 图片本身是二进制数据,Retrofit 不能直接把 `ByteArray` 当作文件上传，所以要转成 `RequestBody`
        // `mediaType.toMediaTypeOrNull()` 把字符串：image/jpeg转成 OkHttp 能识别的 `MediaType`。
        val body = imageBytes.toRequestBody(mediaType.toMediaTypeOrNull())
        val part = MultipartBody.Part.createFormData("file", fileName, body)

        return api.recognizeFood(part)
            .requireData()
            .items
            .map {
                FoodRecognitionItem(
                    name = it.name,
                    confidence = it.confidence.toFloat(),
                    estimatedGrams = it.estimatedGrams.toFloat()
                )
            }
    }
}