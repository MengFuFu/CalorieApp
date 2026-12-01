package com.mh.calorie.core.domain.repository

import com.mh.calorie.core.model.AuthError
import kotlinx.coroutines.flow.Flow

/**
 * 账号鉴权契约。
 *
 * 返回 AuthError? 而不是抛异常：这七种都是"用户输入不对"的正常分支，
 * 用返回值表达更直白，界面拿到后直接翻文案；真出网络故障了才走异常。
 * 成功统一返回 null。
 */
interface AuthRepository {

    /** 当前登录的账号（未登录是 null），首页/我的页订阅它来刷新 */
    fun observeCurrentUser(): Flow<String?>

    suspend fun register(account: String, password: String, confirm: String): AuthError?

    suspend fun login(account: String, password: String): AuthError?

    suspend fun logout()
}
