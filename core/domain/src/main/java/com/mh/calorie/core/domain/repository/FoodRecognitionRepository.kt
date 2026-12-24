package com.mh.calorie.core.domain.repository

import com.mh.calorie.core.model.FoodRecognitionItem

interface FoodRecognitionRepository {

    /**
     * `MultipartBody` 就是 OkHttp 用来构造 **表单上传请求体** 的类
     * 上传图片时，图片是二进制数据，不能简单写成 JSON。所以需要使用 `multipart/form-data`
     * MultipartBody
     * ├── part 1：file
     * │   ├── 名字：file
     * │   ├── 文件名：food.jpg
     * │   ├── 类型：image/jpeg
     * │   └── 内容：图片二进制
     * └── part 2：其他普通参数
     */
    suspend fun recognize(
        imageBytes: ByteArray,
        fileName: String,
        mediaType: String
    ): List<FoodRecognitionItem>

}