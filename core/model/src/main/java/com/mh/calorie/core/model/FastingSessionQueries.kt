package com.mh.calorie.core.model

/**
 * 「当前会话」= 未取消、未手动结束的那一条（仓库保证最多一条）。
 * 首页和断食页共用这一个判断，避免两边口径不一致。
 */
fun List<FastingSession>.activeSession(): FastingSession? =
    firstOrNull { !it.cancelled && it.endedAt == null }