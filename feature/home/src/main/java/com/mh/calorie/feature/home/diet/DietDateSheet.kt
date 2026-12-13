package com.mh.calorie.feature.home.diet

import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import androidx.core.os.bundleOf
import androidx.fragment.app.setFragmentResult
import com.google.android.material.bottomsheet.BottomSheetDialogFragment
import com.mh.calorie.feature.home.R
import com.mh.calorie.feature.home.databinding.SheetDietDateBinding
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.util.Locale

/** 选日期：最近 60 天，最后一项是今天，不能选未来 */
class DietDateSheet : BottomSheetDialogFragment() {

    private var _binding: SheetDietDateBinding? = null
    private val binding get() = _binding!!

    private val dates: List<LocalDate> =
        (59 downTo 0).map { LocalDate.now().minusDays(it.toLong()) }

    private var selected: LocalDate = LocalDate.now()

    override fun getTheme(): Int = com.mh.calorie.core.designsystem.R.style.Theme_Momo_TopSheet

    override fun onCreateView(
        inflater: LayoutInflater, container: ViewGroup?, savedInstanceState: Bundle?
    ): View {
        _binding = SheetDietDateBinding.inflate(inflater, container, false)
        return binding.root
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)

        selected = arguments?.getString(ARG_DATE)
            ?.let { runCatching { LocalDate.parse(it) }.getOrNull() }
            ?: LocalDate.now()

        val formatter = DateTimeFormatter.ofPattern("yyyy年MM月dd日", Locale.CHINA)
        val labels = dates.map { it.format(formatter) }
        val index = dates.indexOf(selected).coerceAtLeast(0) //在日期列表里，找到当前传入的选中日期是第几个
        binding.wheelDate.setItems(labels, index)
        binding.wheelDate.onSelected = { i -> selected = dates[i] }

        binding.btnClose.setOnClickListener { dismiss() }
        binding.btnConfirm.setOnClickListener {
            setFragmentResult(REQUEST_KEY, bundleOf(RESULT_DATE to selected.toString()))
            dismiss()
        }
    }

    override fun onDestroyView() {
        super.onDestroyView()
        _binding = null
    }

    companion object {
        const val REQUEST_KEY = "diet_date_request"
        const val RESULT_DATE = "diet_date_value"
        private const val ARG_DATE = "date"

        fun newInstance(current: LocalDate) = DietDateSheet().apply {
            arguments = bundleOf(ARG_DATE to current.toString())
        }
    }
}