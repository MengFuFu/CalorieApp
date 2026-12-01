package com.mh.calorie.core.data.auth

import com.mh.calorie.core.domain.repository.AuthRepository
import com.mh.calorie.core.model.AuthError
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import javax.inject.Inject
import javax.inject.Singleton

/**
 * [AuthRepository] 的内存实现：账号存在一个 Map 里，进程一关就没了。
 *
 * 接后端（M15）时把这个类换成 Retrofit 实现即可：
 * 方法签名已经全是 suspend、返回 Flow，界面那边一行都不用改。
 */
@Singleton
class InMemoryAuthRepository @Inject constructor() : AuthRepository {

    private val mutex = Mutex()

    /** 账号 → 密码。键统一转小写，避免 Alice / alice 被当成两个账号 */
    private val accounts = mutableMapOf("demo" to "123456")

    private val _currentUser = MutableStateFlow<String?>(null)

    override fun observeCurrentUser(): Flow<String?> = _currentUser.asStateFlow()

    override suspend fun register(account: String, password: String, confirm: String): AuthError? =
        mutex.withLock {
            val key = normalize(account)
            when {
                key.isEmpty() -> AuthError.EMPTY_ACCOUNT
                password.isEmpty() -> AuthError.EMPTY_PASSWORD
                key.length < MIN_LENGTH || password.length < MIN_LENGTH -> AuthError.TOO_SHORT
                password != confirm -> AuthError.CONFIRM_MISMATCH
                accounts.containsKey(key) -> AuthError.ACCOUNT_EXISTS
                else -> {
                    accounts[key] = password
                    null
                }
            }
        }

    override suspend fun login(account: String, password: String): AuthError? =
        mutex.withLock {
            val key = normalize(account)
            when {
                key.isEmpty() -> AuthError.EMPTY_ACCOUNT
                password.isEmpty() -> AuthError.EMPTY_PASSWORD
                !accounts.containsKey(key) -> AuthError.ACCOUNT_NOT_FOUND
                accounts[key] != password -> AuthError.WRONG_PASSWORD
                else -> {
                    _currentUser.value = key
                    null
                }
            }
        }

    override suspend fun logout() {
        mutex.withLock { _currentUser.value = null }
    }

    private fun normalize(account: String): String = account.trim().lowercase()

    private companion object {
        const val MIN_LENGTH = 3
    }
}
