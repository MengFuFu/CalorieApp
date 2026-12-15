package com.mh.calorie.core.network

import okhttp3.Interceptor
import okhttp3.Response
import javax.inject.Inject
import javax.inject.Singleton

/**
 * AuthInterceptor 是 OkHttp 的拦截器，
 * 每次发网络请求都会先跑到这里，自动把 token 加到请求头里
 */
@Singleton
class AuthInterceptor @Inject constructor(
    private val tokenStore: TokenStore
) : Interceptor {

    // 每一次网络请求都会进这个函数
    override fun intercept(chain: Interceptor.Chain): Response { // `chain` 代表这次请求链条；`Response` 是服务器返回结果
        val original = chain.request() // 拿到原始的请求（url、请求头、请求体这些）
        val token = tokenStore.token()

        val request = if(token.isNullOrBlank()) {
            original //如果没有 token（没登录）：直接用原来的请求，不加头部
        } else {
            // 基于旧请求复制一份新请求，新增请求头
            original.newBuilder()
                .header("Authorization", "Bearer $token")
                .build()
        }

        //把构造好的请求放行，继续发给服务器，拿到返回结果返回出去
        return chain.proceed(request)
    }

}