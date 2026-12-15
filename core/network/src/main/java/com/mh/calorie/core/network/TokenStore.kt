package com.mh.calorie.core.network

import android.content.Context
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import javax.inject.Inject
import javax.inject.Singleton

/**
 * 登录 token 和当前账号的本地存储。
 * AuthInterceptor 每次请求从这里取 token；
 * AuthRepository 订阅 accountFlow 实现 observeCurrentUser()。
 */
@Singleton
class TokenStore @Inject constructor(
    @ApplicationContext context: Context
) {
    private val prefs = context.getSharedPreferences("momo_network", Context.MODE_PRIVATE)

    private val _token = MutableStateFlow(prefs.getString(KEY_TOKEN, null))
    val tokenFlow: StateFlow<String?> = _token.asStateFlow()

    private val _account = MutableStateFlow(prefs.getString(KEY_ACCOUNT, null))
    val accountFlow: StateFlow<String?> = _account.asStateFlow()

    fun token(): String? = _token.value

    fun save(token: String, account: String) {
        prefs.edit()
            .putString(KEY_TOKEN, token)
            .putString(KEY_ACCOUNT, account)
            .apply()
        _token.value = token
        _account.value = account
    }

    fun clear() {
        prefs.edit()
            .remove(KEY_TOKEN)
            .remove(KEY_ACCOUNT)
            .apply()
        _token.value = null
        _account.value = null
    }

    private companion object {
        const val KEY_TOKEN = "token"
        const val KEY_ACCOUNT = "account"
    }
}