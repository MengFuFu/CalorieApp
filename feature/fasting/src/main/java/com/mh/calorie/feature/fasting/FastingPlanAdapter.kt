package com.mh.calorie.feature.fasting

import android.content.res.ColorStateList
import android.view.LayoutInflater
import android.view.ViewGroup
import androidx.core.content.ContextCompat
import androidx.recyclerview.widget.RecyclerView
import com.mh.calorie.core.model.FastingPlan
import com.mh.calorie.feature.fasting.databinding.ItemFastingPlanBinding

/**
 * 计划列表：8 条固定数据，不需要 ListAdapter/DiffUtil（内容永不变化）。
 * 星星是「填 5 个 ImageView + 改 tint」，比用 drawable 组合省事且不会错位。
 */
class FastingPlanAdapter(
    private val onPick: (FastingPlan) -> Unit
) : RecyclerView.Adapter<FastingPlanAdapter.PlanViewHolder>() {

    private val items = mutableListOf<FastingPlan>()

    fun submit(list: List<FastingPlan>) {
        items.clear()
        items.addAll(list)
        notifyDataSetChanged()
    }

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): PlanViewHolder {
        val binding = ItemFastingPlanBinding.inflate(
            LayoutInflater.from(parent.context), parent, false
        )
        return PlanViewHolder(binding)
    }

    override fun getItemCount(): Int = items.size

    override fun onBindViewHolder(holder: PlanViewHolder, position: Int) {
        holder.bind(items[position])
    }

    inner class PlanViewHolder(
        private val binding: ItemFastingPlanBinding
    ) : RecyclerView.ViewHolder(binding.root) {

        fun bind(plan: FastingPlan) {
            val context = binding.root.context
            binding.tvPlanLabel.text = plan.label
            binding.tvPlanDesc.text = context.getString(descRes(plan))

            val onColor = ContextCompat.getColor(context, R.color.fasting_star_on)
            val offColor = ContextCompat.getColor(context, R.color.fasting_star_off)
            val stars = listOf(
                binding.ivStar1, binding.ivStar2, binding.ivStar3,
                binding.ivStar4, binding.ivStar5
            )
            stars.forEachIndexed { index, star ->
                star.imageTintList = ColorStateList.valueOf(
                    if (index < plan.stars) onColor else offColor
                )
            }

            binding.root.setOnClickListener { onPick(plan) }
        }

        /** 文案放在 strings 里，而不是塞进 FastingPlan 枚举：core:model 是纯 JVM，不该依赖资源 */
        private fun descRes(plan: FastingPlan): Int = when (plan) {
            FastingPlan.H12_12 -> R.string.fasting_plan_desc_12_12
            FastingPlan.H13_11 -> R.string.fasting_plan_desc_13_11
            FastingPlan.H14_10 -> R.string.fasting_plan_desc_14_10
            FastingPlan.H15_9 -> R.string.fasting_plan_desc_15_9
            FastingPlan.H16_8 -> R.string.fasting_plan_desc_16_8
            FastingPlan.H17_7 -> R.string.fasting_plan_desc_17_7
            FastingPlan.H18_6 -> R.string.fasting_plan_desc_18_6
            FastingPlan.H19_5 -> R.string.fasting_plan_desc_19_5
        }
    }
}