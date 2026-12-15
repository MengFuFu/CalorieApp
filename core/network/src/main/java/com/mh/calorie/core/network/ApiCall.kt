package com.mh.calorie.core.network


/** 统一检查 code，非 0 直接抛业务异常 */
fun ApiResponse<*>.assertOk() {
    if(code != 0) {
        throw ApiException(code, message)
    }
}

/** 需要 data 的接口用这个；data 为空视为异常 */
fun <T> ApiResponse<T>.requireData(): T {
    assertOk()
    return data ?: throw ApiException(-1, "响应data为空")
}