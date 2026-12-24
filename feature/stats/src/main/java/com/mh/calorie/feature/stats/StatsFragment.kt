package com.mh.calorie.feature.stats
import com.mh.calorie.core.navigation.MomoRoute
import com.mh.calorie.core.ui.labelRes
import com.mh.calorie.core.designsystem.R as DsR
import android.graphics.Typeface
import android.net.Uri
import android.os.Bundle
import android.view.View
import android.widget.TextView
import android.widget.Toast
import androidx.core.content.ContextCompat
import androidx.core.os.bundleOf
import androidx.core.view.isNotEmpty
import androidx.core.view.isVisible
import androidx.fragment.app.Fragment
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.repeatOnLifecycle
import androidx.navigation.fragment.findNavController
import androidx.recyclerview.widget.LinearLayoutManager
import com.google.android.material.datepicker.CalendarConstraints
import com.google.android.material.datepicker.MaterialDatePicker
import com.mh.calorie.feature.stats.R
import com.mh.calorie.core.model.MealType
import com.mh.calorie.core.domain.repository.FoodLogRepository
import com.mh.calorie.core.domain.repository.UserProfileRepository
import com.mh.calorie.core.model.FoodLog
import com.mh.calorie.core.model.SportRecord
import com.mh.calorie.core.model.ofDate
import com.mh.calorie.core.model.ofMeal
import com.mh.calorie.core.domain.repository.SportRecordRepository
import com.mh.calorie.core.domain.repository.WeightRecordRepository
import com.mh.calorie.core.model.UserProfile
import com.mh.calorie.core.model.WeightRecord
import com.mh.calorie.feature.stats.databinding.FragmentStatsBinding
import com.mh.calorie.feature.stats.databinding.ItemStatsFoodRowBinding
import com.mh.calorie.feature.stats.databinding.ItemStatsSportRowBinding
import dagger.hilt.android.AndroidEntryPoint
import kotlinx.coroutines.launch
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneOffset
import java.time.format.DateTimeFormatter
import java.util.Locale
import javax.inject.Inject
import kotlin.math.roundToInt

/** 统计页：上半天固定，饮食卡按餐次实时渲染 */
@AndroidEntryPoint
class StatsFragment : Fragment(R.layout.fragment_stats) {
    private var _binding: FragmentStatsBinding? = null
    private val binding get() = _binding!!

    @Inject
    lateinit var foodRepo: FoodLogRepository
    private var allLogs: List<FoodLog> = emptyList()

    @Inject
    lateinit var weightRepo: WeightRecordRepository
    private var weightRecords: List<WeightRecord> = emptyList()

    @Inject
    lateinit var profileRepo: UserProfileRepository
    private var profile: UserProfile = UserProfile()

    @Inject
    lateinit var sportRepo: SportRecordRepository
    private var sportRecords: List<SportRecord> = emptyList()

    private var date: LocalDate = LocalDate.now()
    private var meal: MealType = MealType.BREAKFAST

    private var lifeDate: LocalDate = LocalDate.now()

    private val lifeAdapter = LifeFoodAdapter { position -> openLifeDetail(lifeDate, position) }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        _binding = FragmentStatsBinding.bind(view)
        renderDate()
        renderMealTabs()
        renderLifeWeek() //生成周期日条

        binding.btnPrevDay.setOnClickListener {
            date = date.minusDays(1)
            renderDate()
            renderFood()
            renderLife()
        }
        binding.btnNextDay.setOnClickListener {
            if (date.isBefore(LocalDate.now())) {
                date = date.plusDays(1)
                renderDate()
                renderFood()
                renderLife()
            }
        }

        binding.cardReport.setOnClickListener { comingSoon(R.string.stats_report_title) }

        binding.btnAddFood.setOnClickListener {
            findNavController().navigate(
                Uri.parse(MomoRoute.foodLibrary(date.toString(), meal.name))
            )
        }

        binding.rvLifeFoods.layoutManager =
            LinearLayoutManager(requireContext(), LinearLayoutManager.HORIZONTAL, false)
        binding.rvLifeFoods.adapter = lifeAdapter

        binding.btnAddSport.setOnClickListener { comingSoon(R.string.stats_sport_title) }

        // 「全部」→ 选一个日期 → 进照片详情页
        binding.chipLifeAll.setOnClickListener { pickLifeDate() }

        // 仓库一变就重绘（食物库保存后回到这页能立刻看到）
        viewLifecycleOwner.lifecycleScope.launch {
            viewLifecycleOwner.repeatOnLifecycle(Lifecycle.State.STARTED) {
                foodRepo.observeAll().collect { snapshot ->
                    allLogs = snapshot
                    renderFood()
                    renderLife()
                }
            }
        }
        // 体重记录一变（体重页保存后）立刻重算体重卡
        viewLifecycleOwner.lifecycleScope.launch {
            viewLifecycleOwner.repeatOnLifecycle(Lifecycle.State.STARTED) {
                weightRepo.observeAll().collect { snapshot ->
                    weightRecords = snapshot
                    renderWeight()
                }
            }
        }
        // 初始体重 / 目标体重变了（体重页设目标），进度条也要跟着变
        viewLifecycleOwner.lifecycleScope.launch {
            viewLifecycleOwner.repeatOnLifecycle(Lifecycle.State.STARTED) {
                profileRepo.observe().collect { snapshot ->
                    profile = snapshot
                    renderWeight()
                }
            }
        }
        viewLifecycleOwner.lifecycleScope.launch {
            viewLifecycleOwner.repeatOnLifecycle(Lifecycle.State.STARTED) {
                // 运动记录一变（记运动页保存后）立刻刷新
                sportRepo.observeAll().collect { snapshot ->
                    sportRecords = snapshot
                    renderSport()
                }
            }
        }
    }

    private fun renderDate() {
        binding.tvDate.text = date.format(DATE_FORMAT)
    }

    /** 四个 tab：选中换绿底白字，没选中清背景变灰 */
    private fun renderMealTabs() {
        val tabs = listOf(
            MealType.BREAKFAST to binding.tvMealBreakfast,
            MealType.LUNCH to binding.tvMealLunch,
            MealType.DINNER to binding.tvMealDinner,
            MealType.SNACK to binding.tvMealSnack
        )
        tabs.forEach { (type, tab) ->
            val selected = type == meal
            tab.setBackgroundResource(if (selected) R.drawable.bg_stat_tab_selected else 0)
            tab.setTextColor(color(if (selected) DsR.color.white else DsR.color.text_secondary))
            tab.setTypeface(null, if (selected) Typeface.BOLD else Typeface.NORMAL)
            tab.setOnClickListener {
                if (meal == type) return@setOnClickListener
                meal = type
                renderMealTabs()
                renderFood()
            }
        }
    }

    /** 上面的总量与三大宏量按「全天」统计；只有下面的食物卡片跟随餐次 tab */
    private fun renderFood() {
        // 全天合计：切换早/午/晚/加餐都不应该动
        val dayLogs = allLogs.ofDate(date)
        val kcal = dayLogs.sumOf { it.kcal.toDouble() }.toFloat()
        val carb = dayLogs.sumOf { it.carbGram.toDouble() }.toFloat()
        val protein = dayLogs.sumOf { it.proteinGram.toDouble() }.toFloat()
        val fat = dayLogs.sumOf { it.fatGram.toDouble() }.toFloat()

        // 百分比用「三大宏量供能之和」做分母，三项加起来正好 100%
        val macroEnergy = carb * 4f + protein * 4f + fat * 9f
        fun share(part: Float): Int =
            if (macroEnergy <= 0f) 0
            else (part / macroEnergy * 100f).roundToInt().coerceIn(0, 100)

        val carbPercent = share(carb * 4f)
        val proteinPercent = share(protein * 4f)
        val fatPercent = share(fat * 9f)

        binding.tvIntakeKcal.text = String.format(Locale.US, "%dkcal", kcal.roundToInt())

        binding.tvCarbPercent.text = getString(R.string.stats_carb_percent, carbPercent)
        binding.tvProteinPercent.text = getString(R.string.stats_protein_percent, proteinPercent)
        binding.tvFatPercent.text = getString(R.string.stats_fat_percent, fatPercent)

        binding.pbCarb.progress = carbPercent
        binding.pbProtein.progress = proteinPercent
        binding.pbFat.progress = fatPercent

        binding.tvCarbGram.text = formatGram(carb)
        binding.tvProteinGram.text = formatGram(protein)
        binding.tvFatGram.text = formatGram(fat)

        // 食物卡片仍然只属于当前餐次
        val logs = allLogs.ofMeal(date, meal)
        binding.containerFoods.removeAllViews()
        logs.forEach { log ->
            val row = ItemStatsFoodRowBinding.inflate(layoutInflater, binding.containerFoods, false)
            row.tvName.text = log.name
            row.tvKcal.text = log.kcal.roundToInt().toString()
            row.tvQty.text = log.quantityText
            row.tvCarb.text = formatGram(log.carbGram)
            row.tvProtein.text = formatGram(log.proteinGram)
            row.tvFat.text = formatGram(log.fatGram)
            binding.containerFoods.addView(row.root)
        }

        binding.containerFoods.isVisible = logs.isNotEmpty()
        binding.groupFoodEmpty.isVisible = logs.isEmpty()
    }

    /** 体重卡：当前 = 最新一条记录，进度 = (当前-初始)/(目标-初始) */
    private fun renderWeight() {
        val start = profile.startWeightKg
        val target = profile.targetWeightKg
        val current = weightRecords.maxByOrNull { it.recordedAt }?.weightKg ?: start
        val changed = current - start

        binding.tvGoalPercent.text = "${progressPercent(current, start, target)}%"
        binding.tvChanged.text = formatSignedKg(changed)
        binding.tvChanged.setTextColor(
            ContextCompat.getColor(requireContext(), changedColor(changed, start, target))
        )
        binding.tvCurrentWeight.text = formatKg(current)
        binding.tvTargetWeight.text = formatKg(target)
        binding.tvStartWeight.text = formatKg(start)
    }

    /** 运动卡：当天合计 + 按运动名去重计数 + 逐条列表 */
    private fun renderSport() {
        val logs = sportRecords.filter { it.date == date }
        val totalKcal = logs.sumOf { it.kcal.toDouble() }.toFloat()
        val kinds = logs.map { it.name }.distinct().size

        binding.tvSportKcal.text = String.format(Locale.US, "%.1fkcal", totalKcal)
        binding.tvSportKind.text= getString(R.string.stats_sport_kind_value, kinds)

        binding.containerSports.removeAllViews()
        logs.forEach { log ->
            val row = ItemStatsSportRowBinding.inflate(layoutInflater, binding.containerSports, false)
            row.tvName.text = log.name
            row.tvDetail.text = "${formatOne(log.quantity)}${log.unitLabel}"
            row.tvKcal.text = log.kcal.roundToInt().toString()
            binding.containerSports.addView(row.root)
        }

        binding.containerSports.isVisible = logs.isNotEmpty()
        binding.groupSportEmpty.isVisible = logs.isEmpty()
    }

    /** 周日期条：本周一到周日，点哪天就切到哪天 */
    private fun renderLifeWeek() {
        val container = binding.containerLifeWeek
        container.removeAllViews()

        val monday = lifeDate.minusDays((lifeDate.dayOfWeek.value - 1).toLong())
        repeat(7) { i ->
            val day = monday.plusDays(i.toLong())
            val isFuture = day.isAfter(LocalDate.now())
            val cell = layoutInflater.inflate(R.layout.item_life_week_day, container, false)
            cell.isEnabled = !isFuture
            cell.alpha = if (isFuture) 0.35f else 1f
            cell.findViewById<TextView>(R.id.tvWeekLabel).text = WEEK_LABELS[i]
            cell.findViewById<TextView>(R.id.tvDayNumber).text = day.dayOfMonth.toString()
            cell.isSelected = day == lifeDate
            cell.setOnClickListener {
                lifeDate = day
                renderLifeWeek()
                renderLife()
            }
            container.addView(cell)
        }
    }

    /** 生活美食横滑条：按 lifeDate 取当天的记录 */
    private fun renderLife() {
        val logs = allLogs.ofDate(lifeDate).sortedBy { it.recordedAt }
        lifeAdapter.submitList(logs)
        binding.rvLifeFoods.isVisible = logs.isNotEmpty()
        binding.groupLifeEmpty.isVisible = logs.isEmpty()
    }

    /** 「全部」→ MaterialDatePicker 选日期 → 跳详情页 */
    private fun pickLifeDate() {
        // 只允许选「今天及以前」：结束日期卡在今天零点的 UTC 毫秒
        val constraints = CalendarConstraints.Builder()
            .setEnd(MaterialDatePicker.todayInUtcMilliseconds())
            .build()

        val picker = MaterialDatePicker.Builder.datePicker()
            .setTitleText(getString(R.string.stats_life_pick_date))
            .setSelection(MaterialDatePicker.todayInUtcMilliseconds())
            .setCalendarConstraints(constraints)
            .build()

        picker.addOnPositiveButtonClickListener { millis ->
            // MaterialDatePicker 给的是 UTC 零点毫秒，必须按 UTC 转，否则会差一天
            val picked = Instant.ofEpochMilli(millis).atZone(ZoneOffset.UTC).toLocalDate()
            openLifeDetail(picked, 0)
        }
        picker.show(childFragmentManager, "life_date_picker")
    }

    private fun openLifeDetail(date: LocalDate, index: Int) {
        findNavController().navigate(
            Uri.parse(MomoRoute.LIFE_FOOD_DETAIL + "/" + date + "/" + index)
        )
    }


    private fun progressPercent(current: Float, start: Float, target: Float): Int {
        val total = target - start
        if (total == 0f) return if (current >= target) 100 else 0
        return ((current - start) / total * 100f).roundToInt().coerceIn(0, 100)
    }

    private fun formatKg(v: Float) = String.format(Locale.US, "%.1fkg", v)

    private fun formatSignedKg(v: Float): String = when {
        v > 0.05f -> String.format(Locale.US, "+%.1fkg", v)
        v < -0.05f -> String.format(Locale.US, "%.1fkg", v)
        else -> "0kg"
    }

    private fun formatOne(v: Float): String =
        if (v % 1f == 0f) v.toInt().toString() else String.format(Locale.US, "%.1f", v)

    /** 朝目标方向变化是好事：减重目标变轻=绿，增重目标变重=绿 */
    private fun changedColor(v: Float, start: Float, target: Float): Int {
        if (kotlin.math.abs(v) < 0.05f) return DsR.color.text_secondary
        val losing = target < start
        val good = if (losing) v < 0f else v > 0f
        return if (good) DsR.color.brand_green_dark else DsR.color.state_error
    }

    /** 某宏量提供的热量占总热量的百分比，夹在 0..100 */
    private fun percentOf(partKcal: Float, totalKcal: Float): Int =
        if (totalKcal <= 0f) 0 else (partKcal / totalKcal * 100f).roundToInt().coerceIn(0, 100)

    private fun formatGram(v: Float): String =
        String.format(Locale.US, "%.2fg", v)

    private fun color(resId: Int): Int = ContextCompat.getColor(requireContext(), resId)

    private fun comingSoon(titleRes: Int) {
        Toast.makeText(
            requireContext(),
            getString(R.string.toast_coming_soon, getString(titleRes), getString(R.string.page_title_stats)),
            Toast.LENGTH_SHORT
        ).show()
    }

    override fun onResume() {
        super.onResume()
        // 数据源已是 Flow，切回本页由 collect 自动重绘；这里只补一次兜底
        renderWeight()
        renderSport()
        renderLife()
    }

    override fun onDestroyView() {
        super.onDestroyView()
        _binding = null
    }

    private companion object {
        val DATE_FORMAT: DateTimeFormatter = DateTimeFormatter.ofPattern("yyyy年M月d日", Locale.CHINA)

        private val WEEK_LABELS = listOf("周一", "周二", "周三", "周四", "周五", "周六", "周日")
    }
}