package com.mh.calorie.feature.steps

import android.os.Bundle
import android.view.View
import android.widget.Toast
import androidx.core.os.bundleOf
import androidx.core.view.isVisible
import com.google.android.material.bottomsheet.BottomSheetDialogFragment
import com.mh.calorie.feature.steps.databinding.SheetStepsGoalBinding

/**
 * 每日步数目标输入弹窗。
 *
 * 为什么不用普通 MaterialAlertDialog + EditText：软键盘会盖住对话框、输入体验和
 * 记录体重那套不一致；这里复用 designsystem 的 KeypadKey 样式，和体重输入弹窗同款。
 *
 * 结果通过 FragmentResult 回传，弹窗自身不碰仓储（数据写入由 StepsFragment 负责），
 * 这样弹窗可以被复用在别处（比如以后的目标设置页）。
 */
class StepsGoalSheet : BottomSheetDialogFragment() {

    private var _binding: SheetStepsGoalBinding? = null
    private val binding get() = _binding!!

    /** 当前输入串；空串表示还没输入 */
    private var input: String = ""

    private var initial: Int = DEFAULT_GOAL

    override fun onCreateView(
        inflater: android.view.LayoutInflater,
        container: android.view.ViewGroup?,
        savedInstanceState: Bundle?
    ): View {
        _binding = SheetStepsGoalBinding.inflate(inflater, container, false)
        return binding.root
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)

        initial = arguments?.getInt(ARG_GOAL, DEFAULT_GOAL) ?: DEFAULT_GOAL
        input = initial.toString()
        updateValue()

        listOf(
            binding.key1, binding.key2, binding.key3,
            binding.key4, binding.key5, binding.key6,
            binding.key7, binding.key8, binding.key9
        ).forEachIndexed { index, key ->
            key.setOnClickListener { append((index + 1).toString()) }
        }
        binding.key0.setOnClickListener { append("0") }
        binding.key00.setOnClickListener { append("00") }
        binding.keyDel.setOnClickListener { deleteOne() }
        binding.keyDel.setOnLongClickListener {
            input = ""
            updateValue()
            true
        }

        binding.btnClose.setOnClickListener { dismiss() }
        binding.btnSave.setOnClickListener { save() }
    }

    override fun onDestroyView() {
        super.onDestroyView()
        _binding = null
    }

    /** 追加数字；限制 5 位、也不允许前导 0（"0500" 这种没有意义） */
    private fun append(digit: String) {
        if (input == "0") input = ""
        if (input.length + digit.length > MAX_DIGITS) return
        input += digit
        updateValue()
    }

    private fun deleteOne() {
        if (input.isNotEmpty()) input = input.dropLast(1)
        updateValue()
    }

    private fun updateValue() {
        binding.tvValue.text = if (input.isEmpty()) "0" else input
        val value = input.toIntOrNull() ?: 0
        val valid = value in MIN_GOAL..MAX_GOAL
        binding.btnSave.isEnabled = valid
        binding.btnSave.alpha = if (valid) 1f else 0.4f
    }

    private fun save() {
        val value = input.toIntOrNull()
        if (value == null || value !in MIN_GOAL..MAX_GOAL) {
            Toast.makeText(
                requireContext(),
                getString(R.string.steps_goal_sheet_invalid, MIN_GOAL, MAX_GOAL),
                Toast.LENGTH_SHORT
            ).show()
            return
        }
        parentFragmentManager.setFragmentResult(REQUEST_KEY, bundleOf(RESULT_GOAL to value))
        dismiss()
    }

    companion object {
        const val TAG = "StepsGoalSheet"
        const val REQUEST_KEY = "steps_goal_request"
        const val RESULT_GOAL = "steps_goal_value"

        private const val ARG_GOAL = "arg_goal"
        private const val DEFAULT_GOAL = 5000
        private const val MIN_GOAL = 1000
        private const val MAX_GOAL = 50000
        private const val MAX_DIGITS = 5

        fun newInstance(currentGoal: Int): StepsGoalSheet = StepsGoalSheet().apply {
            arguments = bundleOf(ARG_GOAL to currentGoal)
        }
    }
}