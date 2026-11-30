package com.mh.calorie.core.model

import java.time.LocalDate

/**
 * 「某天某餐次里有几份这道菜」纯粹是列表的派生计算，不该问仓库要。
 * 放在 model 里，UI、UseCase、测试都能直接用，也不需要多写一条 SQL。
 */
fun List<FoodLog>.ofDate(date: LocalDate): List<FoodLog> = filter { it.date == date }

fun List<FoodLog>.ofMeal(date: LocalDate, meal: MealType): List<FoodLog> =
    ofDate(date).filter { it.meal == meal }

fun List<FoodLog>.countOf(date: LocalDate, meal: MealType, name: String): Int =
    ofMeal(date, meal).firstOrNull { it.name == name }?.count ?: 0

fun List<FoodLog>.idOf(date: LocalDate, meal: MealType, name: String): Long? =
    ofMeal(date, meal).firstOrNull { it.name == name }?.id

fun List<FoodLog>.totalCount(date: LocalDate, meal: MealType): Int =
    ofMeal(date, meal).sumOf { it.count }
