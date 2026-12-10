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
import androidx.recyclerview.widget.RecyclerView
import com.google.android.material.tabs.TabLayout
import com.mh.calorie.core.domain.repository.HabitRepository
import com.mh.calorie.core.model.habit.HabitCategory
import com.mh.calorie.core.model.habit.HabitTemplate
import com.mh.calorie.feature.habit.databinding.FragmentHabitAddBinding
import com.mh.calorie.feature.habit.databinding.ItemHabitCandidateBinding
import dagger.hilt.android.AndroidEntryPoint
import kotlinx.coroutines.launch
import javax.inject.Inject

@AndroidEntryPoint
class HabitAddFragment : Fragment() {

    private var _binding: FragmentHabitAddBinding? = null
    private val binding get() = _binding!!

    @Inject lateinit var habitRepo: HabitRepository

    private val categories = listOf(
        HabitCategory.DIET to R.string.habit_cat_diet,
        HabitCategory.SPORT to R.string.habit_cat_sport,
        HabitCategory.WATER to R.string.habit_cat_water,
        HabitCategory.SLEEP to R.string.habit_cat_sleep,
        HabitCategory.OTHER to R.string.habit_cat_other,
    )

    private var templates: List<HabitTemplate> = emptyList()
    private var addedNames: Set<String> = emptySet()
    private var current: HabitCategory = HabitCategory.DIET

    private val adapter = CandidateAdapter { template ->
        viewLifecycleOwner.lifecycleScope.launch { habitRepo.add(template) }
    }

    override fun onCreateView(
        inflater: LayoutInflater, container: ViewGroup?, savedInstanceState: Bundle?
    ): View {
        _binding = FragmentHabitAddBinding.inflate(inflater, container, false)
        return binding.root
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)

        binding.rvCandidates.layoutManager = LinearLayoutManager(requireContext())
        binding.rvCandidates.adapter = adapter

        categories.forEach { (_, titleRes) ->
            binding.tabs.addTab(binding.tabs.newTab().setText(titleRes))
        }
        binding.tabs.addOnTabSelectedListener(object : TabLayout.OnTabSelectedListener {
            override fun onTabSelected(tab: TabLayout.Tab) {
                current = categories[tab.position].first
                renderList()
            }
            override fun onTabUnselected(tab: TabLayout.Tab) = Unit
            override fun onTabReselected(tab: TabLayout.Tab) = Unit
        })

        binding.btnBack.setOnClickListener { findNavController().navigateUp() }
        binding.btnCreate.setOnClickListener { findNavController().navigateUp() }

        viewLifecycleOwner.lifecycleScope.launch {
            viewLifecycleOwner.repeatOnLifecycle(Lifecycle.State.STARTED) {
                habitRepo.observeTemplates().collect { templates = it; renderList() }
            }
        }
        viewLifecycleOwner.lifecycleScope.launch {
            viewLifecycleOwner.repeatOnLifecycle(Lifecycle.State.STARTED) {
                habitRepo.observeHabits().collect { habits ->
                    addedNames = habits.map { it.name }.toSet()
                    renderList()
                }
            }
        }
    }

    private fun renderList() {
        adapter.submit(
            templates.filter { it.category == current },
            addedNames,
        )
    }

    override fun onDestroyView() {
        super.onDestroyView()
        _binding = null
    }

    private class CandidateAdapter(
        private val onAdd: (HabitTemplate) -> Unit,
    ) : RecyclerView.Adapter<CandidateAdapter.Holder>() {

        private var items: List<HabitTemplate> = emptyList()
        private var added: Set<String> = emptySet()

        fun submit(list: List<HabitTemplate>, addedNames: Set<String>) {
            items = list
            added = addedNames
            notifyDataSetChanged()
        }

        override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): Holder =
            Holder(ItemHabitCandidateBinding.inflate(
                LayoutInflater.from(parent.context), parent, false))

        override fun getItemCount(): Int = items.size

        override fun onBindViewHolder(holder: Holder, position: Int) = holder.bind(items[position])

        inner class Holder(private val binding: ItemHabitCandidateBinding) :
            RecyclerView.ViewHolder(binding.root) {

            fun bind(template: HabitTemplate) {
                val context = binding.root.context
                val isAdded = template.name in added

                binding.tvName.text = template.name
                binding.btnAdd.text = context.getString(
                    if (isAdded) R.string.habit_added else R.string.habit_add
                )
                binding.btnAdd.setBackgroundResource(
                    if (isAdded) R.drawable.bg_habit_added_btn else R.drawable.bg_habit_add_btn
                )
                binding.btnAdd.setTextColor(
                    context.getColor(if (isAdded) R.color.habit_muted_text else R.color.habit_white)
                )
                binding.btnAdd.isEnabled = !isAdded
                binding.btnAdd.setOnClickListener { if (!isAdded) onAdd(template) }
            }
        }
    }
}