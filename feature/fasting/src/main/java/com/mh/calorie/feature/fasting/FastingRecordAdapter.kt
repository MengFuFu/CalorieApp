package com.mh.calorie.feature.fasting

import android.content.Context
import android.content.res.ColorStateList
import android.graphics.Typeface
import android.text.SpannableStringBuilder
import android.text.Spanned
import android.text.style.ForegroundColorSpan
import android.text.style.RelativeSizeSpan
import android.text.style.StyleSpan
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import androidx.core.content.ContextCompat
import androidx.recyclerview.widget.RecyclerView
import com.mh.calorie.core.model.FastingSession
import com.mh.calorie.feature.fasting.databinding.ItemFastingRecordBinding
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.format.DateTimeFormatter
import java.util.Locale
import com.mh.calorie.core.designsystem.R as DsR

/**
 * 断食记录列表。
 *
 * 一行 = 一个会话，日期头只在「这一天第一条」时显示（headerDate != null）。
 * 会话状态由 isSuccess(now) 推，不存字段；进行中的那条 isSuccess 为 false 但
 * 状态要显示「断食中」，所以判断顺序是：未结束 → 断食中；已结束且达成 → 完成；否则中断。
 */
class FastingRecordAdapter(
    private val onDelete: (FastingSession) -> Unit
) : RecyclerView.Adapter<FastingRecordAdapter.RecordViewHolder>() {

    data class Row(val headerDate: LocalDate?, val session: FastingSession)

    private val rows = mutableListOf<Row>()

    fun submit(newRows: List<Row>) {
        rows.clear()
        rows.addAll(newRows)
        notifyDataSetChanged()
    }

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): RecordViewHolder {
        val binding = ItemFastingRecordBinding.inflate(
            LayoutInflater.from(parent.context), parent, false
        )
        return RecordViewHolder(binding)
    }

    override fun getItemCount(): Int = rows.size

    override fun onBindViewHolder(holder: RecordViewHolder, position: Int) {
        holder.bind(rows[position])
    }

    inner class RecordViewHolder(
        private val binding: ItemFastingRecordBinding
    ) : RecyclerView.ViewHolder(binding.root) {

        fun bind(row: Row) {
            val context = binding.root.context
            val session = row.session
            val now = LocalDateTime.now()

            // ---- 日期头 ----
            val header = row.headerDate
            binding.headerRow.visibility = if (header == null) View.GONE else View.VISIBLE
            if (header != null) binding.tvDateHeader.text = dayHeader(header)

            // ---- 方案 + 星级 ----
            binding.tvPlanLabel.text = session.plan.label
            val stars = listOf(
                binding.ivStar1, binding.ivStar2, binding.ivStar3,
                binding.ivStar4, binding.ivStar5
            )
            val on = ContextCompat.getColor(context, R.color.fasting_star_on)
            val off = ContextCompat.getColor(context, R.color.fasting_star_off)
            stars.forEachIndexed { index, view ->
                view.imageTintList =
                    ColorStateList.valueOf(if (index < session.plan.stars) on else off)
            }

            // ---- 状态胶囊 ----
            val finished = session.endedAt != null
            val success = session.isSuccess(now)
            when {
                !finished -> applyChip(context, R.string.fasting_state_running, done = false)
                success -> applyChip(context, R.string.fasting_state_done, done = true)
                else -> applyChip(context, R.string.fasting_record_status_broken, done = false)
            }

            // ---- 时长 / 时间 ----
            binding.tvDuration.text = durationText(context, session.actualMinutes(now))
            binding.tvStartTime.text = timeText(session.startedAt)
            binding.tvEndTime.text = session.endedAt?.let { timeText(it) }
                ?: context.getString(R.string.fasting_stats_empty)

            binding.btnDelete.setOnClickListener { onDelete(session) }
        }

        private fun applyChip(context: Context, textRes: Int, done: Boolean) {
            binding.chipStatus.setBackgroundResource(
                if (done) R.drawable.bg_fasting_chip_done else R.drawable.bg_fasting_chip_broken
            )
            val textColor = ContextCompat.getColor(
                context,
                if (done) R.color.fasting_green_deep else R.color.fasting_coral_text
            )
            binding.tvStatus.setText(textRes)
            binding.tvStatus.setTextColor(textColor)
            binding.ivStatus.imageTintList = ColorStateList.valueOf(textColor)
        }
    }

    /** "总时长 3小时 33分"：标签小灰字，数字放大加粗 —— 用 span 拼，不额外加 View */
    private fun durationText(context: Context, minutes: Long): CharSequence {
        val hours = minutes / 60
        val mins = minutes % 60
        val raw = buildString {
            append(context.getString(R.string.fasting_record_duration_label))
            append(' ')
            append(hours).append(context.getString(R.string.fasting_record_hour_unit))
            append(' ')
            append(mins).append(context.getString(R.string.fasting_record_min_unit))
        }
        val spannable = SpannableStringBuilder(raw)
        val big = ContextCompat.getColor(context, DsR.color.text_primary)
        // 逐个数字区间加样式：从头开始找数字，遇到非数字就收一段
        var i = 0
        while (i < raw.length) {
            if (raw[i].isDigit()) {
                var j = i
                while (j < raw.length && raw[j].isDigit()) j++
                spannable.setSpan(
                    RelativeSizeSpan(1.5f), i, j, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE
                )
                spannable.setSpan(
                    StyleSpan(Typeface.BOLD), i, j, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE
                )
                spannable.setSpan(
                    ForegroundColorSpan(big), i, j, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE
                )
                i = j
            } else {
                i++
            }
        }
        return spannable
    }

    /** 12月03日 17:34 */
    private fun timeText(at: LocalDateTime): String =
        at.format(TIME_FORMATTER)

    /** 12月03日 周四 */
    private fun dayHeader(day: LocalDate): String = day.format(DAY_FORMATTER)

    companion object {
        private val TIME_FORMATTER: DateTimeFormatter =
            DateTimeFormatter.ofPattern("M月dd日 HH:mm", Locale.CHINA)

        /** EEE 在中文 locale 下就是「周四」这种短名 */
        private val DAY_FORMATTER: DateTimeFormatter =
            DateTimeFormatter.ofPattern("M月dd日 EEE", Locale.CHINA)
    }
}