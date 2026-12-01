package com.mh.calorie.core.model

/**
 * 登录/注册失败的七种情况。
 *
 * 放在 model 而不是某个界面里：数据层要产出它（校验失败），界面层要消费它（翻成文案），
 * 两边都得看见同一个定义，才不会出现"数据层返回了 8 种、界面只认 7 种"的漏网。
 */
enum class AuthError {
    /** 账号没填 */
    EMPTY_ACCOUNT,

    /** 密码没填 */
    EMPTY_PASSWORD,

    /** 账号或密码少于 3 位 */
    TOO_SHORT,

    /** 注册时账号已存在 */
    ACCOUNT_EXISTS,

    /** 登录时账号不存在 */
    ACCOUNT_NOT_FOUND,

    /** 密码不对 */
    WRONG_PASSWORD,

    /** 两次密码不一致 */
    CONFIRM_MISMATCH,
}
