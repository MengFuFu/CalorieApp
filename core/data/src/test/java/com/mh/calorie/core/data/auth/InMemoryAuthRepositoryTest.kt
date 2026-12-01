package com.mh.calorie.core.data.auth

import com.mh.calorie.core.model.AuthError
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

/** 鉴权仓储的单元测试：把七种错误分支和成功分支各钉一条。 */
class InMemoryAuthRepositoryTest {

    @Test
    fun `登录成功会把当前用户推给订阅者`() = runTest {
        val repo = InMemoryAuthRepository()

        val error = repo.login("demo", "123456")

        assertNull(error)
        assertEquals("demo", repo.observeCurrentUser().first())
    }

    @Test
    fun `账号不区分大小写且会去掉首尾空格`() = runTest {
        val repo = InMemoryAuthRepository()

        val error = repo.login("  DEMO  ", "123456")

        assertNull(error)
    }

    @Test
    fun `密码错误返回 WRONG_PASSWORD`() = runTest {
        val repo = InMemoryAuthRepository()

        assertEquals(AuthError.WRONG_PASSWORD, repo.login("demo", "654321"))
    }

    @Test
    fun `账号不存在返回 ACCOUNT_NOT_FOUND`() = runTest {
        val repo = InMemoryAuthRepository()

        assertEquals(AuthError.ACCOUNT_NOT_FOUND, repo.login("nobody", "123456"))
    }

    @Test
    fun `注册时两次密码不一致返回 CONFIRM_MISMATCH`() = runTest {
        val repo = InMemoryAuthRepository()

        assertEquals(AuthError.CONFIRM_MISMATCH, repo.register("alice", "123456", "123457"))
    }

    @Test
    fun `注册账号过短返回 TOO_SHORT`() = runTest {
        val repo = InMemoryAuthRepository()

        assertEquals(AuthError.TOO_SHORT, repo.register("ab", "123456", "123456"))
    }

    @Test
    fun `重复注册返回 ACCOUNT_EXISTS`() = runTest {
        val repo = InMemoryAuthRepository()

        assertEquals(AuthError.ACCOUNT_EXISTS, repo.register("demo", "123456", "123456"))
    }

    @Test
    fun `注册成功后可以直接登录`() = runTest {
        val repo = InMemoryAuthRepository()

        assertNull(repo.register("alice", "123456", "123456"))
        assertNull(repo.login("alice", "123456"))
    }

    @Test
    fun `退出登录会清空当前用户`() = runTest {
        val repo = InMemoryAuthRepository()
        repo.login("demo", "123456")

        repo.logout()

        assertNull(repo.observeCurrentUser().first())
    }
}
