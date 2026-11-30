package com.mh.calorie.core.common.result

/**
 * 统一结果类型：所有 usecase 对外返回它，UI 层只处理 Loading/Success/Error 三种，不再 try/catch。
 * 用 sealed interface 而不是 sealed class：Kotlin 1.9+ 里接口更利于跨模块扩展。
 */
sealed interface AppResult<out T> {
    data class Success<T>(val data: T) : AppResult<T>
    data class Failure(val error: AppError): AppResult<Nothing>
    data object Loading : AppResult<Nothing>
}

/** 错误分类：UI 决定弹 Toast 还是页面级错误都由它判断，不再传裸字符串 */
sealed interface AppError {
    data class Business(val code: Int, val message: String) : AppError // 后端 1001~1500
    data class Network(val cause: Throwable) : AppError
    data class Unknown(val cause: Throwable) : AppError
}

/** 成功就取数据，否则 null；避免每处 when 都写三行 */
fun <T> AppResult<T>.dataOrNull(): T? = (this as? AppResult.Success)?.data

inline fun <T, R> AppResult<T>.map(transform: (T) -> R): AppResult<R> = when(this) {
    is AppResult.Success -> AppResult.Success(transform(data))
    is AppResult.Failure -> this
    AppResult.Loading -> AppResult.Loading
}