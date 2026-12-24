package com.mh.calorie.core.model

data class FoodRecognitionItem(
    val name: String,
    val confidence: Float, // AI 识别置信度
    val estimatedGrams: Float // 估算重量，单位克
) {
}