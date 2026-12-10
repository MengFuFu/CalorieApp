package com.mh.calorie.feature.habit

import android.view.LayoutInflater
import android.view.ViewGroup
import androidx.recyclerview.widget.RecyclerView
import com.mh.calorie.core.model.habit.Habit
import com.mh.calorie.core.model.habit.HabitCategory
import com.mh.calorie.feature.habit.databinding.ItemHabitBinding
import java.time.LocalDate

class HabitAdapter(
    private val onClick: (Habit) -> Unit,
    private val onLongClick: (Habit) -> Unit,
) : RecyclerView.Adapter<HabitAdapter.Holder>() {

    private var items: List<Habit> = emptyList()
    private var today: LocalDate = LocalDate.now()

    fun submit(list: List<Habit>, today: LocalDate = LocalDate.now()) {
        items = list
        this.today = today
        notifyDataSetChanged()
    }

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): Holder =
        Holder(ItemHabitBinding.inflate(LayoutInflater.from(parent.context), parent, false))

    override fun getItemCount(): Int = items.size

    override fun onBindViewHolder(holder: Holder, position: Int) = holder.bind(items[position])

    inner class Holder(private val binding: ItemHabitBinding) :
        RecyclerView.ViewHolder(binding.root) {

        fun bind(habit: Habit) {
            val context = binding.root.context

            // 自动型卡片用更深一档的渐变，视觉上区分"系统自动完成"
            binding.root.setBackgroundResource(
                if (habit.auto) R.drawable.bg_habit_card_auto else R.drawable.bg_habit_card
            )

            binding.tvName.text = habit.name
            binding.tvStreak.text = if (habit.auto) {
                context.getString(R.string.habit_streak_auto, habit.streak(today))
            } else {
                context.getString(R.string.habit_streak, habit.streak(today))
            }

            // 未打卡时把圆环和文字压暗，避免"看着像已打卡"
            val checked = habit.checkedOn(today)
            binding.tvCheck.alpha = if (checked) 1f else 0.45f
            binding.tvStreak.alpha = if (checked) 1f else 0.8f
            binding.tvIllustration.text = habit.category.emoji()
            binding.tvIllustration.alpha = if (checked) 0.9f else 0.45f

            binding.root.setOnClickListener { onClick(habit) }
            binding.root.setOnLongClickListener { onLongClick(habit); true }
        }
    }
}

/** 插画占位：有真实插画后删掉这个方法，改用 imageRes */
internal fun HabitCategory.emoji(): String = when (this) {
    HabitCategory.DIET -> "🥗"
    HabitCategory.SPORT -> "🏃"
    HabitCategory.WATER -> "💧"
    HabitCategory.SLEEP -> "🌙"
    HabitCategory.OTHER -> "📖"
}