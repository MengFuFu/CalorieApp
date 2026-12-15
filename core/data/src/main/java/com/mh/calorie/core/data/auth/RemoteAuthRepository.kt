package com.mh.calorie.core.data.auth

import com.mh.calorie.core.domain.repository.AuthRepository
import com.mh.calorie.core.model.AuthError
import com.mh.calorie.core.network.ApiException
import com.mh.calorie.core.network.CalorieApi
import com.mh.calorie.core.network.LoginRequestDto
import com.mh.calorie.core.network.RegisterRequestDto
import com.mh.calorie.core.network.TokenStore
import com.mh.calorie.core.network.requireData
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class RemoteAuthRepository @Inject constructor(
    private val api: CalorieApi,
    private val tokenStore: TokenStore
) : AuthRepository {

    override fun observeCurrentUser(): Flow<String?> =
        combine(tokenStore.tokenFlow, tokenStore.accountFlow) { token, account ->
            if (token.isNullOrBlank()) null else account
        }

    override suspend fun register(
        account: String,
        password: String,
        confirm: String
    ): AuthError? {
        val key = normalize(account)
        validateRegister(key, password, confirm)?.let { return it }

        return try {
             val data = api.register(RegisterRequestDto(key, password, confirm)).requireData()
            tokenStore.save(data.token, data.account)
            null
        } catch (e: ApiException) {
            mapError(e)
        }
    }

    override suspend fun login(account: String, password: String): AuthError? {
        val key = normalize(account)
        validateLogin(key, password)?.let { return it }

        return try {
            val data = api.login(LoginRequestDto(key, password)).requireData()
            tokenStore.save(data.token, data.account)
            null
        } catch (e: ApiException) {
            mapError(e)
        }
    }

    override suspend fun logout() {
        try {
            api.logout()
        } catch (e: Exception) {
            // 网络失败也清本地 token，保证能退出
        }
        tokenStore.clear()
    }

    private fun validateRegister(key: String, password: String, confirm: String): AuthError? =
        when {
            key.isEmpty() -> AuthError.EMPTY_ACCOUNT
            password.isEmpty() -> AuthError.EMPTY_PASSWORD
            key.length < MIN_LENGTH || password.length < MIN_LENGTH -> AuthError.TOO_SHORT
            password != confirm -> AuthError.CONFIRM_MISMATCH
            else -> null
        }

    private fun validateLogin(key: String, password: String): AuthError? =
        when {
            key.isEmpty() -> AuthError.EMPTY_ACCOUNT
            password.isEmpty() -> AuthError.EMPTY_PASSWORD
            else -> null
        }

    private fun normalize(account: String): String = account.trim().lowercase()

    private fun mapError(e: ApiException): AuthError? =
        when (e.code) {
            1001 -> AuthError.EMPTY_ACCOUNT
            1002 -> AuthError.EMPTY_PASSWORD
            1003 -> AuthError.TOO_SHORT
            1004 -> AuthError.ACCOUNT_EXISTS
            1005 -> AuthError.ACCOUNT_NOT_FOUND
            1006 -> AuthError.WRONG_PASSWORD
            1007 -> AuthError.CONFIRM_MISMATCH
            else -> throw e
        }

    private companion object {
        const val MIN_LENGTH = 3
    }
}