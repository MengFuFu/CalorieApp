package com.mh.calorie.feature.fasting

import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import androidx.core.os.bundleOf
import androidx.recyclerview.widget.LinearLayoutManager
import com.google.android.material.bottomsheet.BottomSheetDialogFragment
import com.mh.calorie.core.model.FastingPlan
import com.mh.calorie.feature.fasting.databinding.SheetFastingPlanBinding

/**
 * 断食方案选择面板。
 * 用 parentFragmentManager 弹出并回传结果：宿主 Fragment 的 setFragmentResultListener
 * 监听的就是 parentFragmentManager，用 childFragmentManager 会收不到。
 */
class FastingPlanSheet : BottomSheetDialogFragment() {

    private var _binding: SheetFastingPlanBinding? = null
    private val binding get() = _binding!!

    override fun onCreateView(
        inflater: LayoutInflater,
        container: ViewGroup?,
        savedInstanceState: Bundle?
    ): View {
        _binding = SheetFastingPlanBinding.inflate(inflater, container, false)
        return binding.root
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        val adapter = FastingPlanAdapter { plan ->
            parentFragmentManager.setFragmentResult(
                REQUEST_KEY,
                bundleOf(RESULT_PLAN to plan.name)
            )
            dismiss()
        }
        binding.rvPlans.layoutManager = LinearLayoutManager(requireContext())
        binding.rvPlans.adapter = adapter
        adapter.submit(FastingPlan.entries)

        binding.btnClose.setOnClickListener { dismiss() }
    }

    override fun onStart() {
        super.onStart()
        // 固定成 80% 屏高：内容 8 条，太矮会出现「滚一半」的尴尬位置
        dialog?.findViewById<View>(com.google.android.material.R.id.design_bottom_sheet)?.apply {
            setBackgroundResource(R.drawable.bg_sheet_white)
            layoutParams.height =
                (resources.displayMetrics.heightPixels * BOTTOM_SHEET_HEIGHT_RATIO).toInt()
            requestLayout()
        }
    }

    override fun onDestroyView() {
        super.onDestroyView()
        _binding = null
    }

    companion object {
        const val TAG = "FastingPlanSheet"
        const val REQUEST_KEY = "fasting_plan_request"
        const val RESULT_PLAN = "fasting_plan_value"

        private const val BOTTOM_SHEET_HEIGHT_RATIO = 0.8f
    }
}