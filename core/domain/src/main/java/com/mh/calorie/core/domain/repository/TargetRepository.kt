package com.mh.calorie.core.domain.repository

import com.mh.calorie.core.model.NutritionTarget
import kotlinx.coroutines.flow.Flow

/**
 * 每日营养目标的读取契约。
 *
 * 只给读：目标不是用户直接编辑的东西，是档案算出来的结果，
 * 所以没有 setXxx 方法。以后要支持"手动覆盖目标"，再加写方法。
 */
interface TargetRepository {

    /** 当前生效的每日目标 */
    fun observe(): Flow<NutritionTarget>
}
