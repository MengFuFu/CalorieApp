package com.mh.calorie.core.network

import android.annotation.SuppressLint
import kotlinx.serialization.Serializable

/**
 * 后端统一返回体：
 * {
 *   "code": 0,
 *   "message": "success",
 *   "data": ...
 * }
 * code == 0 表示成功，其他值看后端 ErrorCode。
 */
@SuppressLint("UnsafeOptInUsageError")
@Serializable
data class ApiResponse<T>(
    val code: Int = 0,
    val message: String = "",
    val data: T? = null
)

class ApiException(
    val code: Int,
    override val message: String
) : RuntimeException(message)