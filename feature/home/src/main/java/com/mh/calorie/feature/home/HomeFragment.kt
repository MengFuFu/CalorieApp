package com.mh.calorie.feature.home

import android.content.res.ColorStateList
import android.net.Uri
import com.mh.calorie.core.navigation.MomoRoute
import android.os.Bundle
import android.view.View
import android.widget.LinearLayout
import android.widget.Toast
import androidx.core.content.ContextCompat
import androidx.core.view.isVisible
import androidx.core.view.updatePadding
import androidx.fragment.app.Fragment
import androidx.navigation.fragment.findNavController
import com.mh.calorie.feature.home.R
import com.mh.calorie.core.domain.repository.SportRecordRepository
import com.mh.calorie.core.domain.repository.TargetRepository
import com.mh.calorie.feature.home.databinding.FragmentHomeBinding
import dagger.hilt.android.AndroidEntryPoint
import java.time.LocalDate
import java.util.Locale
import javax.inject.Inject
import kotlin.math.roundToInt
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.repeatOnLifecycle
import com.mh.calorie.core.domain.repository.FastingRepository
import com.mh.calorie.core.domain.repository.FoodLogRepository
import com.mh.calorie.core.domain.repository.HabitRepository
import com.mh.calorie.core.domain.repository.StepRepository
import com.mh.calorie.core.domain.repository.UserProfileRepository
import com.mh.calorie.core.domain.repository.WaterRepository
import com.mh.calorie.core.domain.repository.WeightRecordRepository
import com.mh.calorie.core.model.FastingSession
import com.mh.calorie.core.model.FoodLog
import com.mh.calorie.core.model.MealType
import com.mh.calorie.core.model.SportRecord
import com.mh.calorie.core.model.NutritionTarget
import com.mh.calorie.core.model.StepAvailability
import com.mh.calorie.core.model.StepCount
import com.mh.calorie.core.model.UserProfile
import com.mh.calorie.core.model.WaterRecord
import com.mh.calorie.core.model.WeightRecord
import com.mh.calorie.core.model.activeSession
import com.mh.calorie.core.model.habit.Habit
import com.mh.calorie.core.model.netOn
import com.mh.calorie.core.model.ofDate
import com.mh.calorie.core.ui.time.startDateChangeTicker
import com.mh.calorie.feature.home.databinding.ItemDietFoodRowBinding
import com.mh.calorie.feature.home.databinding.ItemDietMealRowBinding
import com.mh.calorie.feature.home.diet.DietDateSheet
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import java.time.Duration
import java.time.LocalDateTime
import java.time.format.DateTimeFormatter
import kotlin.math.exp
import kotlin.math.log

@AndroidEntryPoint
class HomeFragment : Fragment(R.layout.fragment_home) {

    @Inject
    lateinit var foodRepo: FoodLogRepository
    private var allLogs: List<FoodLog> = emptyList()

    @Inject
    lateinit var sportRepo: SportRecordRepository
    private var allSports: List<SportRecord> = emptyList()

    @Inject
    lateinit var targetRepo: TargetRepository

    @Inject
    lateinit var fastingRepo: FastingRepository

    private var fastingSessions: List<FastingSession> = emptyList()

    /** 只在「断食中」运行的每秒钟表；不跑的时候要 cancel，否则永不停止地重绘整页 */
    private var fastingTicker: Job? = null

    /** 按钮样式的原始 tint，切回空闲态时要还原，不能硬编码绿色 */
    private var fastingButtonDefaultTint: ColorStateList? = null

    private var target: NutritionTarget = NutritionTarget.DEFAULT

    @Inject
    lateinit var waterRepo: WaterRepository

    private var allWater: List<WaterRecord> = emptyList()

    /** 每日喝水目标，接口给 0 时退回 1650，避免首页显示「目标 0 ml」 */
    private var waterGoalMl: Int = DEFAULT_WATER_GOAL_ML

    @Inject
    lateinit var weightRepo: WeightRecordRepository

    @Inject
    lateinit var profileRepo: UserProfileRepository

    private var allWeights: List<WeightRecord> = emptyList()
    private var profile: UserProfile? = null

    @Inject
    lateinit var stepRepo: StepRepository

    private var stepToday: StepCount? = null

    /** 步数数据源是否可用 */
    private var stepAvailability: StepAvailability = StepAvailability.OK
    private var stepGoal: Int = 0

    private var _binding: FragmentHomeBinding? = null
    private val binding get() = _binding!!

    @Inject
    lateinit var habitRepo: HabitRepository

    private var habits: List<Habit> = emptyList()

    /** 饮食记录 */

    // 饮食卡当前查看的日期；点日期胶囊可切
    private var dietDate: LocalDate = LocalDate.now()
    // 被用户手动收起的餐次；不在集合里 = 展开（默认展开）
    private var dietMealCollapsed = mutableSetOf<MealType>()


    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)
        _binding = FragmentHomeBinding.bind(view)

        // 弧端位置只在测量后才知道，走回调 + post
        binding.arcGauge.onArcMeasured = { endDx, _ ->
            binding.arcGauge.post { alignLabelsToArc(binding, endDx) }
        }

        bindClicks()
        render()

        viewLifecycleOwner.lifecycleScope.launch {
            viewLifecycleOwner.repeatOnLifecycle(Lifecycle.State.STARTED) {
                weightRepo.observeAll().collect { snapshot ->
                    allWeights = snapshot
                    renderWeightCard()
                }
            }
        }
        viewLifecycleOwner.lifecycleScope.launch {
            viewLifecycleOwner.repeatOnLifecycle(Lifecycle.State.STARTED) {
                profileRepo.observe().collect { snapshot ->
                    profile = snapshot
                    renderWeightCard()
                }
            }
        }
        viewLifecycleOwner.lifecycleScope.launch {
            viewLifecycleOwner.repeatOnLifecycle(Lifecycle.State.STARTED) {
                foodRepo.observeAll().collect { snapshot ->
                    allLogs = snapshot
                    render()
                }
            }
        }
        viewLifecycleOwner.lifecycleScope.launch {
            viewLifecycleOwner.repeatOnLifecycle(Lifecycle.State.STARTED) {
                sportRepo.observeAll().collect { snapshot ->
                    allSports = snapshot
                    render()
                }
            }
        }
        viewLifecycleOwner.lifecycleScope.launch {
            viewLifecycleOwner.repeatOnLifecycle(Lifecycle.State.STARTED) {
                targetRepo.observe().collect { snapshot ->
                    target = snapshot
                    render()
                }
            }
        }

        viewLifecycleOwner.lifecycleScope.launch {
            viewLifecycleOwner.repeatOnLifecycle(Lifecycle.State.STARTED) {
                fastingRepo.observeAll().collect { snapshot ->
                    fastingSessions = snapshot
                    renderFastingCard()
                }
            }
        }

        viewLifecycleOwner.lifecycleScope.launch {
            viewLifecycleOwner.repeatOnLifecycle(Lifecycle.State.STARTED) {
                waterRepo.observeAll().collect { snapshot ->
                    allWater = snapshot
                    renderWaterCard()
                }
            }
        }

        viewLifecycleOwner.lifecycleScope.launch {
            viewLifecycleOwner.repeatOnLifecycle(Lifecycle.State.STARTED) {
                waterRepo.observeGoalMl().collect { goal ->
                    waterGoalMl = if (goal > 0) goal else DEFAULT_WATER_GOAL_ML
                    renderWaterCard()
                }
            }
        }

        viewLifecycleOwner.lifecycleScope.launch {
            viewLifecycleOwner.repeatOnLifecycle(Lifecycle.State.STARTED) {
                stepRepo.observeToday().collect { snapshot ->
                    stepToday = snapshot
                    renderStepsCard()
                }
            }
        }
        viewLifecycleOwner.lifecycleScope.launch {
            viewLifecycleOwner.repeatOnLifecycle(Lifecycle.State.STARTED) {
                stepRepo.observeGoal().collect { value ->
                    stepGoal = value
                    renderStepsCard()
                }
            }
        }
        viewLifecycleOwner.lifecycleScope.launch {
            viewLifecycleOwner.repeatOnLifecycle(Lifecycle.State.STARTED) {
                stepRepo.observeAvailability().collect { state ->
                    stepAvailability = state
                    renderStepsCard()
                }
            }
        }

        // 跨天：首页三张卡（步数、喝水、食物）都按"今天"取数，日期一换就整页重绘
        startDateChangeTicker { newDate ->
            dietDate = newDate
            stepRepo.onDateRolledOver()
            render()
        }

        viewLifecycleOwner.lifecycleScope.launch {
            viewLifecycleOwner.repeatOnLifecycle(Lifecycle.State.STARTED) {
                habitRepo.observeHabits().collect { habits = it; renderHabitCard() }
            }
        }

        // 饮食记录
        binding.groupDietDate.setOnClickListener {
            DietDateSheet.newInstance(dietDate)
                .show(childFragmentManager, "diet_date")
        }

        childFragmentManager.setFragmentResultListener(
            DietDateSheet.REQUEST_KEY, viewLifecycleOwner
        ) { _, bundle ->
            bundle.getString(DietDateSheet.RESULT_DATE)?.let { raw ->
                runCatching { LocalDate.parse(raw) }.onSuccess {
                    dietDate = it
                    render()
                }
            }
        }
    }

    /** 从食物库/运动库返回时会重新可见，这里刷一次，保证数字是最新的 */
    override fun onResume() {
        super.onResume()
        // 从系统设置里授权回来、或从别的页面切回来时，确保监听是活的
        stepRepo.refresh()
        if (_binding != null) render()
    }

    override fun onDestroyView() {
        super.onDestroyView()
        stopTicker()
        _binding = null
    }

    // ---------------------------------------------------------------- 渲染

    private fun render() {

        // 当日食物：热量 + 三大宏量都在 FoodLog 里按份数算好了
        val logs = allLogs.ofDate(dietDate)
        val intake = logs.sumOf { it.kcal.toDouble() }.toFloat()
        val carb = logs.sumOf { it.carbGram.toDouble() }.toFloat()
        val protein = logs.sumOf { it.proteinGram.toDouble() }.toFloat()
        val fat = logs.sumOf { it.fatGram.toDouble() }.toFloat()

        // 当日运动消耗
        val burned = allSports
            .filter { it.date == dietDate }
            .sumOf { it.kcal.toDouble() }
            .toFloat()

        val targetKcal = target.calorieKcal
        // 还可以吃 = 目标 + 运动 − 已摄入
        val remain = targetKcal + burned - intake

        binding.tvRemainingKcal.text = remain.coerceAtLeast(0f).roundToInt().toString()
        binding.tvIntakeKcal.text = getString(R.string.home_kcal_value, intake.roundToInt())
        binding.tvBurnedKcal.text = getString(R.string.home_kcal_value, burned.roundToInt())

        // 圆弧进度：吃掉的占「目标 + 运动」的比例，超了由控件自己夹到 1
        val budget = targetKcal + burned
        binding.arcGauge.setProgress(if (budget <= 0f) 0f else intake / budget)

        // 三条宏量
        renderMacro(
            binding, carb, target.carbG,
            binding.pbCarb::setProgress, binding.tvCarbValue::setText
        )
        renderMacro(
            binding, protein, target.proteinG,
            binding.pbProtein::setProgress, binding.tvProteinValue::setText
        )
        renderMacro(
            binding, fat, target.fatG,
            binding.pbFat::setProgress, binding.tvFatValue::setText
        )
        renderDietCard(logs)
    }

    /** 一条宏量：数值文案 + 进度条百分比 */
    private fun renderMacro(
        binding: FragmentHomeBinding,
        current: Float,
        target: Float,
        setProgress: (Int) -> Unit,
        setText: (CharSequence) -> Unit
    ) {
        setText(getString(R.string.home_macro_value, gram(current), gram(target)))
        val percent = if (target <= 0f) 0 else (current / target * 100f).roundToInt()
        setProgress(percent.coerceIn(0, 100))
    }

    /**
     * 只重绘喝水卡。
     *
     * 不放进 render()：喝水每秒都可能变，而 render() 会连带重算弧形进度和三条宏量，
     * 那是三联的界面重建，没必要。
     */
    private fun renderWaterCard() {
        val total = allWater.netOn(LocalDate.now())
        binding.tvWaterMl.text = getString(R.string.home_water_ml, total)
        binding.tvWaterTarget.text = getString(R.string.home_water_target, waterGoalMl)
    }

    /**
     * 只重绘体重卡
     */
    private fun renderWeightCard() {
        val currentWeight = allWeights.maxByOrNull { it.recordedAt }?.weightKg
            ?: profile?.startWeightKg
        val targetWeight = profile?.targetWeightKg

        binding.tvWeight.text = if(currentWeight != null) {
            String.format(Locale.US, "%.1f kg", currentWeight)
        } else {
            "- kg"
        }

        binding.tvWeightTarget.text = if (targetWeight != null) {
            String.format(Locale.US, "目标%.1f公斤", targetWeight)
        } else {
            "目标 — 公斤"
        }
    }

    /**
     * 首页断食卡三态：
     *   IDLE    —— 没有未结束会话          → 「规划你的断食窗口」/「记断食」/原样绿色
     *   RUNNING —— 现在落在 [start, plannedEnd) → 倒计时 / 「断食中」/ 红色药丸
     *   FINISHED—— 已过计划结束但会话还没关闭 → 「本轮已完成」/「断食中」灰色不可点
     *
     * 只有 RUNNING 才需要每秒刷新，所以秒表在这里启停，而不是在 onViewCreated 里常驻。
     */
    private fun renderFastingCard() {
        if (_binding == null) return

        val session = fastingSessions.activeSession()
        val now = LocalDateTime.now()
        val running = session != null &&
                !now.isBefore(session.startedAt) && now.isBefore(session.plannedEndAt)
        val finished = session != null && !now.isBefore(session.plannedEndAt)

        if (running || finished) {
            // 断食态：按钮 + 描述文字一起让位，换成吃掉整行的珊瑚胶囊
            binding.btnRecordFasting.visibility = View.GONE
            binding.tvFastingHint.visibility = View.GONE
            binding.layoutFastingPill.visibility = View.VISIBLE

            binding.tvFastingPillTime.text = if (running) {
                formatSpan(Duration.between(now, session!!.plannedEndAt))
            } else {
                getString(R.string.home_fasting_finished)
            }
            if (running) ensureTicker() else stopTicker()
        } else {
            binding.btnRecordFasting.visibility = View.VISIBLE
            binding.tvFastingHint.visibility = View.VISIBLE
            binding.layoutFastingPill.visibility = View.GONE
            binding.tvFastingPillTitle.visibility = View.VISIBLE   // 完成态复用过，这里复位
            stopTicker()
        }
    }

    /**
     * 步数卡：只有数字和目标，没有按钮（整卡可点，直接进步数页）。
     * 和喝水卡一样单独渲染，避免每秒的步数变化连带重算弧形与宏量。
     */
    private fun renderStepsCard() {
        when (stepAvailability) {
            StepAvailability.OK -> {
                val steps = stepToday?.steps ?: 0
                binding.tvSteps.text = getString(R.string.home_steps_value, steps)
                binding.tvStepsGoal.text = getString(R.string.home_steps_goal, stepGoal)
            }

            StepAvailability.NO_SENSOR -> {
                binding.tvSteps.text = getString(R.string.home_steps_unavailable)
                binding.tvStepsGoal.text = getString(R.string.home_steps_no_sensor)
            }

            StepAvailability.PERMISSION_REQUIRED -> {
                binding.tvSteps.text = getString(R.string.home_steps_unavailable)
                binding.tvStepsGoal.text = getString(R.string.home_steps_permission)
            }
        }
    }

    private fun renderHabitCard() {
        val today = LocalDate.now()
        val done = habits.count { it.checkedOn(today) } // 今天已打卡数
        val lastDate = habits.flatMap { it.dates }.maxOrNull()
        binding.tvHabitProgress.text = "$done/${habits.size}" // 总数 = 已添加习惯数
        binding.tvHabitUpdated.isVisible = lastDate != null
        if (lastDate != null) {
            binding.tvHabitUpdated.text = getString(
                R.string.habit_updated,
                lastDate.format(DateTimeFormatter.ofPattern("M/d", Locale.CHINA))
            )
        }
        binding.cardHabit.setOnClickListener {
            findNavController().navigate(Uri.parse(MomoRoute.HABIT_HOME))
        }
    }

    private fun renderDietCard(logs: List<FoodLog>) {
        binding.tvDietDate.text = getString(
            R.string.home_diet_date, dietDate.monthValue, dietDate.dayOfMonth
        )
        val total = logs.sumOf { it.kcal.toDouble() }.toFloat()
        binding.tvDietTotalKcal.text = getString(R.string.home_diet_kcal, total)

        binding.llDietRows.removeAllViews()
        MealType.entries.forEach { meal ->
            val row = ItemDietMealRowBinding.inflate(
                layoutInflater, binding.llDietRows, false
            )
            row.root.layoutParams = (row.root.layoutParams as LinearLayout.LayoutParams).apply {
                bottomMargin = (8 * resources.displayMetrics.density).toInt()
            }
            val mealLogs = logs.filter { it.meal == meal }
            val mealTotal = mealLogs.sumOf { it.kcal.toDouble() }.toFloat()

            row.tvMealEmoji.text = meal.emoji()
            row.tvMealName.text = meal.label()
            row.tvMealKcal.text = getString(R.string.home_diet_kcal, mealTotal)

            // 默认展开；点餐次行收起/展开
            val collapsed = meal in dietMealCollapsed
            row.llFoods.isVisible = !collapsed && mealLogs.isNotEmpty()
            row.rowMeal.setOnClickListener {
                if (collapsed) dietMealCollapsed.remove(meal)
                else dietMealCollapsed.add(meal)
                renderDietCard(logs)
            }

            // 加号 → 食物库（带日期 + 餐次）
            row.btnMealAdd.setOnClickListener {
                findNavController().navigate(
                    Uri.parse(MomoRoute.foodLibrary(dietDate.toString(), meal.name))
                )
            }

            // 食物明细
            mealLogs.forEach { log ->
                val item = ItemDietFoodRowBinding.inflate(
                    layoutInflater, row.llFoods, false
                )
                item.tvFoodName.text = log.name

                // 食物库存的是「一份」的基准值；能换算成 100g 就按设计稿显示 kcal/100g
                val per100 = log.unit == "g" && log.baseQty > 0f
                val factor = if (per100) 100f / log.baseQty else 1f
                val kcalText = (log.baseKcal * factor).roundToInt().toString()

                item.tvFoodKcalNumber.text = kcalText
                item.tvFoodKcalUnit.text = if (per100) {
                    getString(R.string.diet_kcal_unit)
                } else {
                    getString(R.string.diet_kcal_per_unit, log.unit)
                }
                item.tvFoodCarb.text = getString(R.string.diet_gram, log.baseCarb * factor)
                item.tvFoodProtein.text = getString(R.string.diet_gram, log.baseProtein * factor)
                item.tvFoodFat.text = getString(R.string.diet_gram, log.baseFat * factor)

                row.llFoods.addView(item.root)
            }
            binding.llDietRows.addView(row.root)
        }
    }

    private fun MealType.emoji(): String = when (this) {
        MealType.BREAKFAST -> "🍳"
        MealType.LUNCH -> "🍕"
        MealType.DINNER -> "🍲"
        MealType.SNACK -> "🍎"
    }

    private fun MealType.label(): String = getString(
        when (this) {
            MealType.BREAKFAST -> R.string.diet_meal_breakfast
            MealType.LUNCH -> R.string.diet_meal_lunch
            MealType.DINNER -> R.string.diet_meal_dinner
            MealType.SNACK -> R.string.diet_meal_snack
        }
    )

    private fun ensureTicker() {
        if (fastingTicker?.isActive == true) return
        fastingTicker = viewLifecycleOwner.lifecycleScope.launch {
            viewLifecycleOwner.repeatOnLifecycle(Lifecycle.State.STARTED) {
                while (true) {
                    delay(1_000L)
                    renderFastingCard()  // 只重算这张卡，不动整页数字
                }
            }
        }
    }

    /** 距结束 11:59:58 这种；不足 1 小时也保持 HH:mm:ss 三段，避免宽度跳动 */
    private fun formatSpan(duration: Duration): String {
        val total = duration.seconds.coerceAtLeast(0L)
        return String.format(
            Locale.US,
            "%02d:%02d:%02d",
            total / 3600,
            (total % 3600) / 60,
            total % 60
        )
    }

    private fun stopTicker() {
        fastingTicker?.cancel()
        fastingTicker = null
    }

    /** 160.8、261.76 这种：整数不带小数点，小数最多两位且去掉尾随 0 */
    private fun gram(v: Float): String =
        if (v % 1f == 0f) v.toInt().toString()
        else String.format(Locale.US, "%.2f", v).trimEnd('0').trimEnd('.')

    // ---------------------------------------------------------------- 点击

    private fun bindClicks() {
        binding.cardSummary.setOnClickListener { comingSoon("热量详情", "M5") }
        binding.tvAiChatHint.setOnClickListener { comingSoon("AI 聊天", "M12") }
        binding.btnAiPhoto.setOnClickListener { comingSoon("AI 拍照识别", "M12") }
        binding.cardCanIEat.setOnClickListener { comingSoon("我可以吃吗", "M13") }
        binding.cardFoodPk.setOnClickListener { comingSoon("食物 PK", "M13") }

        val toWeight: () -> Unit = {
            findNavController().navigate(Uri.parse(MomoRoute.WEIGHT_RECORD))
        }
        binding.cardWeight.setOnClickListener { toWeight() }
        binding.btnRecordWeight.setOnClickListener { toWeight() }

        binding.cardSport.setOnClickListener {
            findNavController().navigate(Uri.parse(MomoRoute.SPORT_RECORD))
        }
        binding.btnRecordSport.setOnClickListener {
            findNavController().navigate(Uri.parse(MomoRoute.SPORT_LIBRARY))
        }

        // 断食卡和「记断食」都进同一页：没计划就选计划，有计划就继续/结束
        val toFasting: () -> Unit = {
            findNavController().navigate(Uri.parse(MomoRoute.FASTING_HOME))
        }
        binding.cardFasting.setOnClickListener { toFasting() }
        binding.btnRecordFasting.setOnClickListener { toFasting() }
        binding.layoutFastingPill.setOnClickListener { toFasting() }

        val toWater: () -> Unit = {
            findNavController().navigate(Uri.parse(MomoRoute.WATER_HOME))
        }
        binding.cardWater.setOnClickListener { toWater() }
        binding.btnRecordWater.setOnClickListener { toWater() }

        binding.cardSteps.setOnClickListener {
            findNavController().navigate(Uri.parse(MomoRoute.STEPS_HOME))
        }
    }

    private fun comingSoon(label: String, module: String) {
        Toast.makeText(
            requireContext(),
            getString(R.string.toast_coming_soon, label, module),
            Toast.LENGTH_SHORT
        ).show()
    }

    /** 把左右两列文字推到弧的两个端点正下方（逻辑不变） */
    private fun alignLabelsToArc(binding: FragmentHomeBinding, endDx: Float) {
        val labelL = binding.tvIntakeLabel
        val labelR = binding.tvBurnedLabel
        if (labelL.width == 0 || labelR.width == 0) return

        val cx = binding.arcGauge.width / 2f
        val rowW = binding.llIntake.width + binding.llBurned.width

        val padStart = (cx - endDx - labelL.width / 2f).toInt()
        binding.llIntake.updatePadding(left = padStart.coerceAtLeast(0))

        val padEnd = (rowW - (cx + endDx) - labelR.width / 2f).toInt()
        binding.llBurned.updatePadding(right = padEnd.coerceAtLeast(0))
    }

    private companion object {
        const val DEFAULT_WATER_GOAL_ML = 1650
    }
}