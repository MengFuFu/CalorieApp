package com.mh.calorie.feature.food

import com.mh.calorie.core.designsystem.R as DsR

import android.graphics.Typeface
import android.net.Uri
import android.os.Bundle
import android.view.View
import android.widget.TextView
import android.widget.Toast
import androidx.activity.OnBackPressedCallback
import androidx.core.content.ContextCompat
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.isVisible
import androidx.core.view.updatePadding
import androidx.core.widget.doAfterTextChanged
import androidx.fragment.app.Fragment
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.repeatOnLifecycle
import androidx.navigation.fragment.findNavController
import androidx.recyclerview.widget.LinearLayoutManager
import com.mh.calorie.feature.food.R
import com.mh.calorie.core.model.CustomFood
import com.mh.calorie.core.model.MealType
import com.mh.calorie.feature.food.databinding.FragmentFoodLibraryBinding
import com.mh.calorie.feature.food.databinding.ItemMealRecordRowBinding
import com.mh.calorie.core.ui.labelRes
import dagger.hilt.android.AndroidEntryPoint
import kotlinx.coroutines.launch
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.util.Locale
import javax.inject.Inject
import kotlin.math.roundToInt
import com.mh.calorie.core.domain.repository.FoodLogRepository
import com.mh.calorie.core.model.FoodLog
import com.mh.calorie.core.model.countOf
import com.mh.calorie.core.model.idOf
import com.mh.calorie.core.model.ofMeal
import com.mh.calorie.core.model.totalCount
import com.mh.calorie.core.domain.repository.CustomFoodRepository
import com.mh.calorie.core.navigation.MomoRoute

/**
 * 食物库：左侧分类 + 右侧列表。
 * 底部餐次 chip 可展开餐次面板，切换的餐次就是「往哪一餐里加」。
 */
@AndroidEntryPoint
class FoodLibraryFragment : Fragment(R.layout.fragment_food_library) {

    @Inject
    lateinit var foodRepo: FoodLogRepository

    /** 最新一份快照：adapter 的步进器回调是同步的，用快照算派生值 */
    private var allLogs: List<FoodLog> = emptyList()

    @Inject
    lateinit var customRepo: CustomFoodRepository

    private var customFoods: List<CustomFood> = emptyList()

    private var _binding: FragmentFoodLibraryBinding? = null
    private val binding get() = _binding!!

    private var category: FoodCategory = FoodCategory.STAPLE
    private var query: String = ""

    /** 当前餐次：底部 chip、餐次面板、新加记录都用它 */
    private var meal: MealType = MealType.BREAKFAST
    private var date: LocalDate = LocalDate.now()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        arguments?.getString("date")?.let { raw ->
            runCatching { LocalDate.parse(raw) }.onSuccess { date = it }
        }
        arguments?.getString("meal")?.let { raw ->
            MealType.entries.firstOrNull { it.name == raw }?.let { meal = it }
        }
    }

    private val foodAdapter = FoodItemAdapter(
        unitOf = { item -> item.unitText?.let { "/$it" } ?: category.unit },
        countOf = { item -> allLogs.countOf(date, meal, item.name) },
        onAdd = { item -> openPortion(item) },
        onPlus = { item ->
            allLogs.idOf(date, meal, item.name)?.let { id ->
                viewLifecycleOwner.lifecycleScope.launch { foodRepo.increase(id) }
            }
        },
        onMinus = { item ->
            allLogs.idOf(date, meal, item.name)?.let { id ->
                viewLifecycleOwner.lifecycleScope.launch { foodRepo.decrease(id) }
            }
        }
    )

    private val categoryAdapter = FoodCategoryAdapter { picked ->
        category = picked
        renderList()
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        _binding = FragmentFoodLibraryBinding.bind(view)

        binding.tvDate.text = date.format(DATE_FORMAT)

        // 底部条避开导航条
        ViewCompat.setOnApplyWindowInsetsListener(binding.groupBottom) { v, insets ->
            v.updatePadding(bottom = insets.getInsets(WindowInsetsCompat.Type.systemBars()).bottom)
            insets
        }

        binding.rvCategory.layoutManager = LinearLayoutManager(requireContext())
        binding.rvCategory.adapter = categoryAdapter
        categoryAdapter.select(category)

        binding.rvFood.layoutManager = LinearLayoutManager(requireContext())
        binding.rvFood.adapter = foodAdapter

        binding.btnBack.setOnClickListener { findNavController().navigateUp() }
        binding.groupDate.setOnClickListener { toast(R.string.food_title) }
        binding.btnDone.setOnClickListener { findNavController().navigateUp() }

        binding.etSearch.doAfterTextChanged { text ->
            query = text?.toString()?.trim().orEmpty()
            renderList()
        }

        // 餐次 chip：展开 / 收起面板
        binding.tvMeal.setOnClickListener { setPanelOpen(!binding.groupMealPanel.isVisible) }

        // 点面板外的遮罩收起
        binding.scrimMealPanel.setOnClickListener { setPanelOpen(false) }

        // 返回键：面板开着就先收面板，否则正常退出页面
        requireActivity().onBackPressedDispatcher.addCallback(
            viewLifecycleOwner,
            object : OnBackPressedCallback(true) {
                override fun handleOnBackPressed() {
                    if (binding.groupMealPanel.isVisible) {
                        setPanelOpen(false)
                    } else {
                        isEnabled = false   // 交还给系统，否则会拦掉后续返回
                        requireActivity().onBackPressedDispatcher.onBackPressed()
                    }
                }
            }
        )

        binding.tvPanelBreakfast.setOnClickListener { selectMeal(MealType.BREAKFAST) }
        binding.tvPanelLunch.setOnClickListener { selectMeal(MealType.LUNCH) }
        binding.tvPanelDinner.setOnClickListener { selectMeal(MealType.DINNER) }
        binding.tvPanelSnack.setOnClickListener { selectMeal(MealType.SNACK) }

        // 自定义食物增删/改收藏后重画当前列表
        viewLifecycleOwner.lifecycleScope.launch {
            viewLifecycleOwner.repeatOnLifecycle(Lifecycle.State.STARTED) {
                customRepo.observeAll().collect { renderList() }
            }
        }

        binding.btnCustomAdd.setOnClickListener {
            findNavController().navigate(Uri.parse(MomoRoute.CUSTOM_FOOD))
        }

        // 份量面板回传 → 落到当前餐次
        childFragmentManager.setFragmentResultListener(
            FoodPortionSheet.REQUEST_KEY, viewLifecycleOwner
        ) { _, bundle ->
            val name = bundle.getString(FoodPortionSheet.RESULT_NAME)
                ?: return@setFragmentResultListener
            val kcal = bundle.getInt(FoodPortionSheet.RESULT_KCAL).toFloat()
            val qtyText = bundle.getString(FoodPortionSheet.RESULT_QTY).orEmpty()
            val unit = bundle.getString(FoodPortionSheet.RESULT_UNIT).orEmpty()
            val qty = qtyText.toFloatOrNull() ?: 1f

            val (c, p, f) = MacroEstimator.split(category, kcal)
            // 写入是 suspend，必须在协程里
            viewLifecycleOwner.lifecycleScope.launch {
                foodRepo.addOrIncrease(date, meal, name, qty, unit, kcal, c, p, f)
            }

            Toast.makeText(
                requireContext(),
                getString(R.string.food_added_kcal_hint, name, kcal.roundToInt()),
                Toast.LENGTH_SHORT
            ).show()
        }

        // 数据一变：快照、步进器、角标、面板记录一起刷新
        viewLifecycleOwner.lifecycleScope.launch {
            viewLifecycleOwner.repeatOnLifecycle(Lifecycle.State.STARTED) {
                foodRepo.observeAll().collect { snapshot ->
                    allLogs = snapshot
                    foodAdapter.notifyDataSetChanged()
                    renderMealChip()
                    renderBadge()
                    renderMealPanel()
                }
            }
        }

        renderList()
        renderMealChip()
        renderBadge()
    }

    private fun selectMeal(target: MealType) {
        if (meal == target) return
        meal = target
        renderMealChip()
        renderBadge()
        renderMealPanel()
        foodAdapter.notifyDataSetChanged()   // 步进器是「这个餐次的数量」，要重画
    }

    /** 面板与遮罩同开同关，避免出现「面板在、点外面没反应」 */
    private fun setPanelOpen(open: Boolean) {
        binding.groupMealPanel.isVisible = open
        binding.scrimMealPanel.isVisible = open
        if (open) renderMealPanel()
    }

    private fun renderMealChip() {
        binding.tvMeal.text = getString(meal.labelRes)
    }

    /** 角标 = 当前餐次一共几份 */
    private fun renderBadge() {
        val total = allLogs.totalCount(date, meal)
        binding.tvBadge.isVisible = total > 0
        binding.tvBadge.text = if (total > 99) "99+" else total.toString()
    }

    /** 左侧四个餐次 + 右侧该餐次的记录 */
    private fun renderMealPanel() {
        val tabs = listOf(
            MealType.BREAKFAST to binding.tvPanelBreakfast,
            MealType.LUNCH to binding.tvPanelLunch,
            MealType.DINNER to binding.tvPanelDinner,
            MealType.SNACK to binding.tvPanelSnack
        )
        tabs.forEach { (type, tab) -> styleMealTab(tab, type == meal) }

        val logs = allLogs.ofMeal(date, meal)
        val totalKcal = logs.sumOf { it.kcal.toDouble() }.roundToInt()
        binding.tvPanelTotal.text = getString(
            R.string.food_meal_records_total,
            logs.sumOf { it.count },
            totalKcal
        )

        binding.containerPanelRows.removeAllViews()
        logs.forEach { log ->
            val row =
                ItemMealRecordRowBinding.inflate(layoutInflater, binding.containerPanelRows, false)
            row.tvName.text = log.name
            row.tvKcal.text = getString(
                R.string.food_meal_record_kcal,
                log.kcal.roundToInt(),
                com.mh.calorie.core.model.FoodLog.format(log.baseQty) + log.unit
            )
            row.tvCount.text = log.count.toString()
            row.btnPlus.setOnClickListener {
                viewLifecycleOwner.lifecycleScope.launch {
                    foodRepo.increase(
                        log.id
                    )
                }
            }
            row.btnMinus.setOnClickListener {
                viewLifecycleOwner.lifecycleScope.launch {
                    foodRepo.decrease(
                        log.id
                    )
                }
            }
            binding.containerPanelRows.addView(row.root)
        }

        binding.scrollPanelRows.isVisible = logs.isNotEmpty()
        binding.groupPanelEmpty.isVisible = logs.isEmpty()
    }

    private fun styleMealTab(tab: TextView, selected: Boolean) {
        tab.setBackgroundResource(if (selected) R.drawable.bg_category_selected else 0)
        tab.setTextColor(
            ContextCompat.getColor(
                requireContext(),
                if (selected) DsR.color.text_primary else DsR.color.text_secondary
            )
        )
        tab.setTypeface(null, if (selected) Typeface.BOLD else Typeface.NORMAL)
    }

    private fun openPortion(item: FoodItem) {
        FoodPortionSheet.newInstance(
            item = item,
            mode = category.portionMode,
            date = date.toString()
        ).show(childFragmentManager, FoodPortionSheet.TAG)
    }

    private fun renderList() {
        val source = sourceOf(category)
        val list = if (query.isEmpty()) source
        else source.filter { it.name.contains(query, ignoreCase = true) }
        foodAdapter.submitList(list)
        binding.tvEmpty.isVisible = list.isEmpty()
        binding.rvFood.isVisible = list.isNotEmpty()
    }

    private fun toast(resId: Int) {
        Toast.makeText(
            requireContext(),
            getString(R.string.toast_coming_soon, getString(resId), getString(R.string.food_title)),
            Toast.LENGTH_SHORT
        ).show()
    }

    private fun sourceOf(target: FoodCategory): List<FoodItem> = when (target) {
        FoodCategory.CUSTOM -> customFoods.map { it.toFoodItem() }
        FoodCategory.FAVORITE -> customFoods.filter { it.favorite }.map { it.toFoodItem() }
        else -> FoodCatalog.itemsOf(target)
    }

    private fun CustomFood.toFoodItem() = FoodItem(
        name = name,
        kcal = kcal.roundToInt(),
        unitText = "${com.mh.calorie.core.model.FoodLog.format(qty)}$unit",
        favorite = favorite
    )

    override fun onDestroyView() {
        super.onDestroyView()
        binding.rvCategory.adapter = null
        binding.rvFood.adapter = null
        _binding = null
    }

    private companion object {
        val DATE_FORMAT: DateTimeFormatter = DateTimeFormatter.ofPattern("M月d日", Locale.CHINA)
    }
}