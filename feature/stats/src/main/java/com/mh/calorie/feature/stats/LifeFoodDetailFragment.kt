package com.mh.calorie.feature.stats

import android.os.Bundle
import android.view.View
import android.widget.Toast
import androidx.fragment.app.Fragment
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.repeatOnLifecycle
import androidx.navigation.fragment.findNavController
import androidx.viewpager2.widget.ViewPager2
import com.mh.calorie.feature.stats.R
import com.mh.calorie.core.domain.repository.FoodLogRepository
import com.mh.calorie.core.model.FoodLog
import com.mh.calorie.core.model.ofDate
import com.mh.calorie.feature.stats.databinding.FragmentLifeFoodDetailBinding
import com.mh.calorie.core.ui.labelRes
import dagger.hilt.android.AndroidEntryPoint
import kotlinx.coroutines.launch
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.util.Locale
import javax.inject.Inject

/** 生活美食「全部」：选一天，横滑看这天的每一餐 */
@AndroidEntryPoint
class LifeFoodDetailFragment : Fragment(R.layout.fragment_life_food_detail) {

    @Inject
    lateinit var foodRepo: FoodLogRepository

    private var _binding: FragmentLifeFoodDetailBinding? = null
    private val binding get() = _binding!!

    private val adapter = LifeFoodCardAdapter()
    private lateinit var date: LocalDate
    private var logs: List<FoodLog> = emptyList()

    private var startIndex = 0
    /** 是否已经把第一份数据交给 adapter（区分“首次加载”和“后续变化”） */
    private var submitted = false

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        _binding = FragmentLifeFoodDetailBinding.bind(view)

        startIndex = arguments?.getInt(ARG_INDEX) ?: 0
        date = arguments?.getString(ARG_DATE)?.let { LocalDate.parse(it) } ?: LocalDate.now()

        binding.btnBack.setOnClickListener { findNavController().navigateUp() }
        binding.btnMore.setOnClickListener {
            Toast.makeText(requireContext(), R.string.stats_life_more_coming, Toast.LENGTH_SHORT).show()
        }

        binding.pager.adapter = adapter
        binding.pager.registerOnPageChangeCallback(object : ViewPager2.OnPageChangeCallback() {
            override fun onPageSelected(position: Int) = renderHeader(position)
        })

        viewLifecycleOwner.lifecycleScope.launch {
            viewLifecycleOwner.repeatOnLifecycle(Lifecycle.State.STARTED) {
                foodRepo.observeAll().collect { snapshot ->
                    val newLogs = snapshot.ofDate(date).sortedBy { it.recordedAt }

                    // 首次一定要提交（哪怕是空列表），否则 adapter 永远拿不到数据
                    if (!submitted || newLogs != logs) {
                        val firstLoad = logs.isEmpty() && newLogs.isNotEmpty()
                        logs = newLogs
                        adapter.submit(logs)
                        submitted = true

                        // 只有「第一次拿到数据」才定位到入口页；
                        // 之后别处 +1/−1 引起的变化不能把用户翻到的页拽回去
                        if (firstLoad) {
                            binding.pager.setCurrentItem(startIndex.coerceIn(0, logs.lastIndex), false)
                        }
                    }

                    // 标题/页码每次都要渲染：空数据的那天也要显示「2026.11.23」
                    val pos = binding.pager.currentItem.coerceIn(0, (logs.size - 1).coerceAtLeast(0))
                    renderHeader(pos)
                }
            }
        }
    }

    /** 标题跟着当前卡变成「2026.11.23加餐」，底部页码同步 */
    private fun renderHeader(position: Int) {
        val current = logs.getOrNull(position)
        binding.tvTitle.text = buildString {
            append(date.format(HEADER_FORMAT))
            current?.let { append(getString(it.meal.labelRes)) }
        }
        binding.tvIndicator.text =
            getString(R.string.stats_life_page, position + 1, logs.size)
        binding.tvIndicator.visibility = if (logs.isEmpty()) View.GONE else View.VISIBLE
    }

    override fun onDestroyView() {
        super.onDestroyView()
        binding.pager.adapter = null
        _binding = null
    }

    companion object {
        const val ARG_DATE = "life_detail_date"
        const val ARG_INDEX = "life_index"
        private val HEADER_FORMAT = DateTimeFormatter.ofPattern("yyyy.MM.dd", Locale.US)
    }
}