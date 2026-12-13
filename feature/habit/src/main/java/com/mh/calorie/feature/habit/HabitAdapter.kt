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
            val checked = habit.checkedOn(today)

            // 只有"每日打卡"是绿卡，其余统一蓝卡
            binding.root.setBackgroundResource(
                if (habit.auto) R.drawable.bg_habit_card_auto else R.drawable.bg_habit_card_blue
            )

            binding.tvName.text = habit.name
            binding.tvStreak.text = if (habit.auto) {
                context.getString(R.string.habit_streak_auto, habit.streak(today))
            } else {
                context.getString(R.string.habit_streak, habit.streak(today))
            }

            // 已打卡：白色实心圆 + 与卡片同色的勾；未打卡：透明描边圆 + 白勾
            val accent = context.getColor(
                if(habit.auto) R.color.habit_card_end else R.color.habit_blue_end
            )
            if (checked) {
                binding.checkCircle.setBackgroundResource(R.drawable.bg_habit_check_filled)
                binding.ivCheck.imageTintList = android.content.res.ColorStateList.valueOf(accent)
                binding.ivCheck.alpha = 1f
                binding.tvName.alpha = 1f
                binding.tvStreak.alpha = 1f
                binding.tvIllustration.alpha = 0.95f
            } else {
                binding.checkCircle.setBackgroundResource(R.drawable.bg_habit_check)
                binding.ivCheck.imageTintList =
                    android.content.res.ColorStateList.valueOf(context.getColor(R.color.habit_white))
                binding.ivCheck.alpha = 0.75f
                binding.tvName.alpha = 0.88f
                binding.tvStreak.alpha = 0.75f
                binding.tvIllustration.alpha = 0.35f
            }

            binding.tvIllustration.text = habit.category.emoji()

            binding.root.setOnClickListener { onClick(habit) }
            binding.root.setOnLongClickListener {
                onLongClick(habit)
                true
            }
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