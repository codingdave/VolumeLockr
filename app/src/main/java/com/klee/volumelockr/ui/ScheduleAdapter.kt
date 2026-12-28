package com.klee.volumelockr.ui

import android.view.LayoutInflater
import android.view.ViewGroup
import androidx.annotation.MainThread
import androidx.core.view.isVisible
import androidx.recyclerview.widget.RecyclerView
import com.google.android.material.color.MaterialColors
import com.klee.volumelockr.R
import com.klee.volumelockr.databinding.ScheduleCardBinding
import com.klee.volumelockr.schedule.VolumeSchedule
import java.util.Calendar
import com.google.android.material.R as MaterialR

class ScheduleAdapter(
    private val mVolumes: List<Volume>,
    private val onToggle: (VolumeSchedule, Boolean) -> Unit,
    private val onClick: (VolumeSchedule) -> Unit
) : RecyclerView.Adapter<ScheduleAdapter.ViewHolder>() {

    private var mSchedules: List<VolumeSchedule> = emptyList()
    private var mIsEditable = true

    inner class ViewHolder(val binding: ScheduleCardBinding) : RecyclerView.ViewHolder(binding.root)

    @MainThread
    fun update(schedules: List<VolumeSchedule>, isEditable: Boolean) {
        mSchedules = schedules
        mIsEditable = isEditable
        notifyDataSetChanged()
    }

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): ViewHolder =
        ViewHolder(ScheduleCardBinding.inflate(LayoutInflater.from(parent.context), parent, false))

    override fun onBindViewHolder(holder: ViewHolder, position: Int) {
        val schedule = mSchedules[position]
        val context = holder.binding.root.context
        val period = ScheduleFormatter.formatPeriod(context, schedule)

        holder.binding.scheduleName.text = schedule.name.ifBlank { period }
        holder.binding.schedulePeriod.text = context.getString(
            R.string.schedule_period_days,
            period,
            ScheduleFormatter.formatDays(context, schedule.days)
        )
        holder.binding.scheduleLimits.text = mVolumes
            .filter { schedule.maxVolumes.containsKey(it.stream) }
            .joinToString("\n") {
                context.getString(R.string.schedule_limit, it.name, schedule.maxVolumes[it.stream], it.max)
            }

        highlight(holder, schedule.isActive(Calendar.getInstance()))

        holder.binding.scheduleSwitch.setOnCheckedChangeListener(null)
        holder.binding.scheduleSwitch.isChecked = schedule.isEnabled
        holder.binding.scheduleSwitch.isEnabled = mIsEditable
        holder.binding.scheduleSwitch.setOnCheckedChangeListener { _, isChecked ->
            onToggle(schedule, isChecked)
        }
        holder.binding.scheduleCard.isEnabled = mIsEditable
        holder.binding.scheduleCard.setOnClickListener { onClick(schedule) }
    }

    private fun highlight(holder: ViewHolder, isActive: Boolean) {
        val card = holder.binding.scheduleCard
        val background = if (isActive) {
            MaterialR.attr.colorPrimaryContainer
        } else {
            MaterialR.attr.colorSurfaceContainerHighest
        }
        card.setCardBackgroundColor(MaterialColors.getColor(card, background))
        card.strokeColor = MaterialColors.getColor(card, android.R.attr.colorPrimary)
        card.strokeWidth = if (isActive) {
            card.resources.getDimensionPixelSize(R.dimen.active_schedule_stroke)
        } else {
            0
        }
        holder.binding.scheduleActive.isVisible = isActive
    }

    override fun getItemCount(): Int = mSchedules.size
}
