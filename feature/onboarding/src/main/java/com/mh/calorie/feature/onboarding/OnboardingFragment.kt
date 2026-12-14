package com.mh.calorie.feature.onboarding

import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.TextView
import androidx.core.view.isVisible
import androidx.fragment.app.Fragment
import androidx.lifecycle.lifecycleScope
import androidx.navigation.fragment.findNavController
import com.google.android.material.slider.Slider
import com.mh.calorie.core.designsystem.widget.WheelPickerView
import com.mh.calorie.core.domain.repository.UserProfileRepository
import com.mh.calorie.core.domain.repository.WeightRecordRepository
import com.mh.calorie.core.model.GoalChoice
import com.mh.calorie.core.model.Motivation
import com.mh.calorie.core.model.Sex
import com.mh.calorie.core.model.UserProfile
import com.mh.calorie.feature.onboarding.databinding.FragmentOnboardingBinding
import dagger.hilt.android.AndroidEntryPoint
import kotlinx.coroutines.launch
import java.time.LocalDateTime
import javax.inject.Inject
import kotlin.math.abs
import kotlin.math.roundToInt

/**
 * 初次启动的信息收集：10 个步骤共用一个宿主壳。
 *
 * 设计原则：
 * 1. 切页不新建 Fragment，只替换中间容器里的布局 —— 所以返回上一步时，之前选的值天然还在；
 * 2. 状态集中在本类字段里，不进 View、不进 Bundle —— View 只负责显示；
 * 3. 所有渲染都从 render(index) 进：标题、进度、按钮、内容、交互一次改完，避免"某个页面忘了刷新"。
 */
@AndroidEntryPoint
class OnboardingFragment : Fragment() {

    @Inject lateinit var profileRepo: UserProfileRepository
    @Inject lateinit var weightRepo: WeightRecordRepository

    private var _binding: FragmentOnboardingBinding? = null
    private val binding get() = _binding!!

    // ---- 用户在这一轮里选了什么（Fragment 存活期间一直有效）----
    private var goalIndex: Int? = null
    private var motivationIndex: Int? = null
    private var sexIndex: Int? = null
    private var ageYears = 25
    private var heightCm = 169
    private var weightKg = 50.0f
    private var targetKg = 60.5f
    private var weeklyRateKg = 0.8f

    private var stepIndex = 0
    private val steps = Step.entries

    override fun onCreateView(
        inflater: LayoutInflater, container: ViewGroup?, savedInstanceState: Bundle?
    ): View = FragmentOnboardingBinding.inflate(inflater, container, false)
        .also { _binding = it }
        .root

    override fun onDestroyView() {
        super.onDestroyView()
        _binding = null
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        // 欢迎页的返回 = 退出 onboarding（正常情况下进不来，防御性处理）
        binding.btnBack.setOnClickListener {
            if (stepIndex == 0) findNavController().popBackStack()
            else render(stepIndex - 1)
        }
        binding.btnPrimary.setOnClickListener { onPrimary() }
        render(0)
    }

    // ---------------- 壳 ----------------

    private fun render(index: Int) {
        stepIndex = index
        val step = steps[index]

        // 标题：欢迎页和完成页没有标题，直接隐藏，避免出现一根空栏
        binding.tvTitle.text = step.title
        binding.tvTitle.isVisible = step.title.isNotEmpty()
        binding.btnBack.isVisible = index > 0

        // 进度：-1 表示这一步不显示进度条（欢迎页）
        binding.progress.isVisible = step.progress >= 0f
        binding.progress.max = 100
        binding.progress.progress = (step.progress.coerceAtLeast(0f) * 100).roundToInt()

        // 内容：先清空再加，防止上一步的 View 残留
        binding.stepContainer.removeAllViews()
        val root = layoutInflater.inflate(step.layout, binding.stepContainer, false)
        binding.stepContainer.addView(root)

        // 按钮文案随位置变：最后一步=完成，第一步=开始，其余=下一步
        binding.btnPrimary.text = getString(
            when {
                index == steps.lastIndex -> R.string.onboarding_finish
                index == 0 -> R.string.onboarding_start
                else -> R.string.onboarding_next
            }
        )
        // 每次进新页都恢复可用，避免上一步"未选中被禁用"的状态带过来
        binding.btnPrimary.isEnabled = true

        when (step) {
            Step.WELCOME -> Unit
            Step.GOAL -> bindGoal(root)
            Step.MOTIVATION -> bindMotivation(root)
            Step.SEX -> bindSex(root)
            Step.AGE -> bindAge(root)
            Step.HEIGHT -> bindHeight(root)
            Step.WEIGHT -> bindWeight(root)
            Step.TARGET -> bindTarget(root)
            Step.PERIOD -> bindPeriod(root)
            Step.DONE -> bindDone(root)
        }
    }

    private fun onPrimary() {
        if (stepIndex == steps.lastIndex) {
            save()
            return
        }
        // 目标、动力是必答项：没选就不让往下走（按钮同时是禁用态，这里是兜底）
        if (steps[stepIndex] == Step.GOAL && goalIndex == null) return
        if (steps[stepIndex] == Step.MOTIVATION && motivationIndex == null) return
        render(stepIndex + 1)
    }

    // ---------------- 选项卡片（目标 / 动力 / 性别 共用同一套 UI） ----------------

    private fun showOptions(root: View, labels: List<String>, selected: Int?, onPick: (Int) -> Unit) {
        // 4 个槽位是同一套布局，性别页只有 2 个，所以按"槽位在不在"过滤
        val slots = listOf(R.id.opt1, R.id.opt2, R.id.opt3, R.id.opt4)
            .mapNotNull { root.findViewById<View>(it) }
        val labelIds = listOf(
            R.id.tvOptionLabel1, R.id.tvOptionLabel2, R.id.tvOptionLabel3, R.id.tvOptionLabel4
        )

        slots.forEachIndexed { i, slot ->
            val usable = i < labels.size
            slot.isVisible = usable
            if (!usable) return@forEachIndexed

            root.findViewById<TextView>(labelIds[i]).text = labels[i]
            // 选中态只靠背景 drawable 表达，不引入额外状态
            slot.setBackgroundResource(
                if (i == selected) R.drawable.bg_onboarding_selected
                else R.drawable.bg_onboarding_option
            )
            slot.setOnClickListener {
                onPick(i)
                showOptions(root, labels, i, onPick)  // 立刻重画选中态
                binding.btnPrimary.isEnabled = true
            }
        }
        binding.btnPrimary.isEnabled = selected != null
    }

    private fun bindGoal(root: View) {
        root.findViewById<TextView>(R.id.tvStepTitle).text = getString(R.string.onboarding_goal_title)
        root.findViewById<TextView>(R.id.tvStepHint).text = getString(R.string.onboarding_goal_hint)
        showOptions(root, GoalChoice.entries.map { it.label }, goalIndex) { goalIndex = it }
    }

    private fun bindMotivation(root: View) {
        root.findViewById<TextView>(R.id.tvStepTitle).text = getString(R.string.onboarding_motivation_title)
        root.findViewById<TextView>(R.id.tvStepHint).text = getString(R.string.onboarding_motivation_hint)
        showOptions(root, Motivation.entries.map { it.label }, motivationIndex) { motivationIndex = it }
    }

    private fun bindSex(root: View) {
        // 性别与 GoalType 无关，所以单独硬编码两个选项，不依赖枚举 label
        showOptions(root, listOf("男生", "女生"), sexIndex) { sexIndex = it }
    }

    // ---------------- 滚轮步骤：四步同形，只差刻度与单位 ----------------

    private fun bindAge(root: View) {
        root.findViewById<TextView>(R.id.tvStepHint).text = getString(R.string.onboarding_age_hint)
        val ages = (18..80).toList()
        val wheel = root.findViewById<WheelPickerView>(R.id.wheel)
        wheel.setItems(ages.map { "$it 岁" }, ages.indexOf(ageYears).coerceAtLeast(0))
        wheel.onSelected = { i -> ageYears = ages[i] }
        // 年龄的单位已经写进刻度里了，右侧单位标签就不显示
        root.findViewById<TextView>(R.id.tvUnit).isVisible = false
    }

    private fun bindHeight(root: View) {
        root.findViewById<TextView>(R.id.tvStepHint).text = getString(R.string.onboarding_height_hint)
        val heights = (140..220).toList()
        val wheel = root.findViewById<WheelPickerView>(R.id.wheel)
        wheel.setItems(heights.map { "$it cm" }, (heightCm - 140).coerceIn(0, heights.lastIndex))
        wheel.onSelected = { i -> heightCm = heights[i] }
        root.findViewById<TextView>(R.id.tvUnit).isVisible = false
    }

    private fun bindWeight(root: View) {
        root.findViewById<TextView>(R.id.tvStepHint).text = getString(R.string.onboarding_weight_hint)
        // 刻度用"十分之一公斤"当整数索引，避免 float 在滚轮里换算误差
        val tenths = (300..2000).toList()   // 30.0 ~ 200.0 kg
        val wheel = root.findViewById<WheelPickerView>(R.id.wheel)
        wheel.setItems(tenths.map { formatKg(it / 10f) }, (weightKg * 10).roundToInt().coerceIn(300, 2000) - 300)
        wheel.onSelected = { i -> weightKg = tenths[i] / 10f }
        root.findViewById<TextView>(R.id.tvUnit).apply {
            isVisible = true
            text = "kg"
        }
    }

    private fun bindTarget(root: View) {
        root.findViewById<TextView>(R.id.tvStepHint).text = getString(R.string.onboarding_target_hint)
        val tenths = (300..2500).toList()   // 30.0 ~ 250.0 kg
        val wheel = root.findViewById<WheelPickerView>(R.id.wheel)
        wheel.setItems(tenths.map { formatKg(it / 10f) }, (targetKg * 10).roundToInt().coerceIn(300, 2500) - 300)
        wheel.onSelected = { i -> targetKg = tenths[i] / 10f }
        root.findViewById<TextView>(R.id.tvUnit).apply {
            isVisible = true
            text = "kg"
        }
    }

    /** 50.0 显示成 "50.0"，50.04 也显示成 "50.0"：个位数补一位小数才对齐设计稿 */
    private fun formatKg(v: Float): String =
        if (abs(v - v.roundToInt()) < 0.05f) "${v.roundToInt()}.0" else "%.1f".format(v)

    // ---------------- 周期：只存"每周变化速度"，天数由它推 ----------------

    private fun bindPeriod(root: View) {
        root.findViewById<TextView>(R.id.tvStepHint).text = getString(R.string.onboarding_period_hint)
        val slider = root.findViewById<Slider>(R.id.sliderSpeed)
        val tvDays = root.findViewById<TextView>(R.id.tvDays)
        val tvSummary = root.findViewById<TextView>(R.id.tvSummary)
        val speedLabels = listOf(
            root.findViewById<TextView>(R.id.tvSlow),
            root.findViewById<TextView>(R.id.tvNormal),
            root.findViewById<TextView>(R.id.tvFast)
        )

        fun refresh() {
            val days = planDaysOf()
            tvDays.text = days.toString()
            tvSummary.text = getString(
                R.string.onboarding_period_summary, formatKg(weeklyRateKg), days
            )
            // 三档只做视觉提示，滑块位置决定实际值
            val level = when {
                weeklyRateKg < 0.5f -> 0
                weeklyRateKg < 1.0f -> 1
                else -> 2
            }
            speedLabels.forEachIndexed { i, tv ->
                tv.setTextColor(if (i == level) 0xFF4FA82F.toInt() else 0xFF8C8C8C.toInt())
            }
        }

        slider.value = weeklyRateKg.coerceIn(0f, 1.5f)
        slider.addOnChangeListener { _, value, _ ->
            weeklyRateKg = value
            refresh()   // 只刷新这一页文字，不重建布局
        }
        refresh()
    }

    /** 同一个公式在保存时还要用一次，所以抽出来，保证"页面显示的周期"和"落库的周期"一致 */
    private fun planDaysOf(): Int {
        val diff = abs(targetKg - weightKg)
        return if (weeklyRateKg <= 0.05f) 90
        else ((diff / weeklyRateKg) * 7).roundToInt().coerceIn(7, 90)
    }

    // ---------------- 完成页：只读汇总 ----------------

    private fun bindDone(root: View) {
        root.findViewById<TextView>(R.id.tvDoneTitle).text = getString(R.string.onboarding_done_title)
        root.findViewById<TextView>(R.id.tvHeight).text = "${heightCm}cm"
        root.findViewById<TextView>(R.id.tvWeight).text = "${formatKg(weightKg)}kg"
        root.findViewById<TextView>(R.id.tvGoal).text = goalChoice().label
        root.findViewById<TextView>(R.id.tvAge).text = "$ageYears 岁"

        val bmi = weightKg / ((heightCm / 100f) * (heightCm / 100f))
        root.findViewById<TextView>(R.id.tvBmi).text = "%.1f".format(bmi)
        root.findViewById<TextView>(R.id.tvBmiLabel).text = bmiLabel(bmi)
        root.findViewById<TextView>(R.id.tvBmiTip).text = getString(R.string.onboarding_bmi_tip)
    }

    private fun goalChoice(): GoalChoice = GoalChoice.entries[goalIndex ?: GoalChoice.MAINTAIN.ordinal]

    private fun bmiLabel(bmi: Float): String = when {
        bmi < 18.5f -> "偏低"
        bmi < 24f -> "正常"
        bmi < 28f -> "超重"
        else -> "肥胖"
    }

    // ---------------- 保存：唯一的写库入口 ----------------

    private fun save() {
        val profile = UserProfile(
            startWeightKg = weightKg,
            targetWeightKg = targetKg,
            heightCm = heightCm.toFloat(),
            sex = when (sexIndex) { 0 -> Sex.MALE; 1 -> Sex.FEMALE; else -> Sex.UNSPECIFIED },
            ageYears = ageYears,
            goal = goalChoice(),          // 4 选项在这里映射成引擎的三向目标
            motivation = Motivation.entries.getOrNull(motivationIndex ?: -1),
            planDays = planDaysOf(),
            weeklyRateKg = weeklyRateKg,
            onboarded = true,
        )

        // 防连点：写库期间禁用按钮，成功后才离开
        binding.btnPrimary.isEnabled = false
        viewLifecycleOwner.lifecycleScope.launch {
            profileRepo.update(profile)
            weightRepo.add(LocalDateTime.now(), weightKg)   // 当前体重同时成为第一条体重记录
            findNavController().popBackStack()
        }
    }

    // ---------------- 步骤表 ----------------

    /** progress 是 0~1 的百分比；-1 表示该步不显示进度条 */
    private enum class Step(val title: String, val layout: Int, val progress: Float) {
        WELCOME("", R.layout.step_welcome, -1f),
        GOAL("计划目标", R.layout.step_choice, 0.11f),
        MOTIVATION("动力来源", R.layout.step_choice, 0.22f),
        SEX("身体数据", R.layout.step_choice, 0.33f),
        AGE("身体数据", R.layout.step_wheel, 0.44f),
        HEIGHT("身体数据", R.layout.step_wheel, 0.55f),
        WEIGHT("当前体重", R.layout.step_wheel, 0.66f),
        TARGET("目标体重", R.layout.step_wheel, 0.77f),
        PERIOD("期望周期", R.layout.step_period, 0.88f),
        DONE("", R.layout.step_done, 1f)
    }
}