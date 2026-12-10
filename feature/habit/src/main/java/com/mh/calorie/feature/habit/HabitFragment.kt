package com.mh.calorie.feature.habit

import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import androidx.fragment.app.Fragment
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.repeatOnLifecycle
import androidx.navigation.fragment.findNavController
import androidx.recyclerview.widget.LinearLayoutManager
import com.google.android.material.dialog.MaterialAlertDialogBuilder
import com.mh.calorie.core.domain.repository.HabitRepository
import com.mh.calorie.core.model.habit.Habit
import com.mh.calorie.core.navigation.MomoRoute
import com.mh.calorie.feature.habit.databinding.FragmentHabitBinding
import dagger.hilt.android.AndroidEntryPoint
import kotlinx.coroutines.launch
import java.time.LocalDate
import javax.inject.Inject

@AndroidEntryPoint
class HabitFragment : Fragment() {

    private var _binding: FragmentHabitBinding? = null
    private val binding get() = _binding!!

    @Inject lateinit var habitRepo: HabitRepository

    private lateinit var adapter: HabitAdapter

    override fun onCreateView(
        inflater: LayoutInflater, container: ViewGroup?, savedInstanceState: Bundle?
    ): View {
        _binding = FragmentHabitBinding.inflate(inflater, container, false)
        return binding.root
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)

        adapter = HabitAdapter(
            onClick = { habit -> toggle(habit) },
            onLongClick = { habit -> confirmRemove(habit) },
        )
        binding.rvHabits.layoutManager = LinearLayoutManager(requireContext())
        binding.rvHabits.adapter = adapter

        binding.btnBack.setOnClickListener { findNavController().navigateUp() }
        binding.btnEdit.setOnClickListener { findNavController().navigateUp() } // 编辑功能下一步补
        binding.rowAddHabit.setOnClickListener {
            findNavController().navigate(android.net.Uri.parse(MomoRoute.HABIT_ADD))
        }

        // 打开页面即视为"每日打卡"完成
        viewLifecycleOwner.lifecycleScope.launch { habitRepo.markAutoCheckIn() }

        viewLifecycleOwner.lifecycleScope.launch {
            viewLifecycleOwner.repeatOnLifecycle(Lifecycle.State.STARTED) {
                habitRepo.observeHabits().collect { adapter.submit(it, LocalDate.now()) }
            }
        }
    }

    private fun toggle(habit: Habit) {
        if (habit.auto) return
        viewLifecycleOwner.lifecycleScope.launch { habitRepo.toggle(habit.id) }
    }

    private fun confirmRemove(habit: Habit) {
        if (habit.auto) return
        MaterialAlertDialogBuilder(requireContext())
            .setTitle(habit.name)
            .setMessage(R.string.habit_remove)
            .setPositiveButton(R.string.habit_remove) { _, _ -> /* 下一步补删除接口 */ }
            .setNegativeButton(android.R.string.cancel, null)
            .show()
    }

    override fun onDestroyView() {
        super.onDestroyView()
        _binding = null
    }
}