package com.klee.volumelockr.ui

import android.app.TimePickerDialog
import android.content.Context
import android.content.DialogInterface
import android.media.AudioManager
import android.text.format.DateFormat
import android.view.LayoutInflater
import android.widget.Toast
import androidx.appcompat.app.AlertDialog
import com.google.android.material.button.MaterialButton
import com.google.android.material.chip.Chip
import com.google.android.material.dialog.MaterialAlertDialogBuilder
import com.klee.volumelockr.R
import com.klee.volumelockr.databinding.DialogScheduleBinding
import com.klee.volumelockr.databinding.ScheduleDayChipBinding
import com.klee.volumelockr.databinding.ScheduleStreamRowBinding
import com.klee.volumelockr.schedule.VolumeSchedule
import com.klee.volumelockr.service.VolumeProvider

/** Dialog creating or changing one schedule. */
class ScheduleEditor(
    private val mContext: Context,
    private val mSchedule: VolumeSchedule,
    private val findConflict: (VolumeSchedule) -> VolumeSchedule?,
    private val onSave: (VolumeSchedule) -> Unit,
    private val onDelete: (() -> Unit)?
) {

    companion object {
        /** A new limit starts at this fraction of the range, whatever the current volume is. */
        private const val DEFAULT_LIMIT_DIVISOR = 3
    }

    private val mInflater = LayoutInflater.from(mContext)
    private val mBinding = DialogScheduleBinding.inflate(mInflater)
    private val mDayChips = HashMap<Int, Chip>()
    private val mStreamRows = HashMap<Int, ScheduleStreamRowBinding>()
    private var mStartMinute = mSchedule.startMinute
    private var mEndMinute = mSchedule.endMinute

    fun show() {
        mBinding.scheduleNameInput.setText(mSchedule.name)
        setupTimes()
        ScheduleFormatter.orderedDays().forEach { addDay(it) }
        VolumeProvider(mContext).getVolumes().forEach { addStream(it) }

        val builder = MaterialAlertDialogBuilder(mContext)
            .setTitle(if (onDelete == null) R.string.schedule_add else R.string.schedule_edit)
            .setView(mBinding.root)
            .setNegativeButton(android.R.string.cancel, null)
            .setPositiveButton(android.R.string.ok, null)
        onDelete?.let { delete ->
            builder.setNeutralButton(R.string.schedule_delete) { _, _ -> delete() }
        }

        val dialog = builder.create()
        dialog.setOnShowListener {
            dialog.getButton(DialogInterface.BUTTON_POSITIVE).setOnClickListener { submit(dialog) }
        }
        dialog.show()
    }

    private fun setupTimes() {
        showTime(mBinding.scheduleStart, R.string.schedule_start, mStartMinute)
        showTime(mBinding.scheduleEnd, R.string.schedule_end, mEndMinute)

        mBinding.scheduleStart.setOnClickListener {
            pickTime(mStartMinute) {
                mStartMinute = it
                showTime(mBinding.scheduleStart, R.string.schedule_start, it)
            }
        }
        mBinding.scheduleEnd.setOnClickListener {
            pickTime(mEndMinute) {
                mEndMinute = it
                showTime(mBinding.scheduleEnd, R.string.schedule_end, it)
            }
        }
    }

    private fun showTime(button: MaterialButton, label: Int, minuteOfDay: Int) {
        button.text = mContext.getString(label, ScheduleFormatter.formatTime(mContext, minuteOfDay))
    }

    private fun pickTime(current: Int, onPicked: (Int) -> Unit) {
        TimePickerDialog(
            mContext,
            { _, hour, minute -> onPicked(hour * VolumeSchedule.MINUTES_PER_HOUR + minute) },
            current / VolumeSchedule.MINUTES_PER_HOUR,
            current % VolumeSchedule.MINUTES_PER_HOUR,
            DateFormat.is24HourFormat(mContext)
        ).show()
    }

    private fun addDay(day: Int) {
        val chip = ScheduleDayChipBinding.inflate(mInflater, mBinding.scheduleDays, false).root
        chip.text = ScheduleFormatter.formatDay(day)
        chip.isChecked = day in mSchedule.days
        mBinding.scheduleDays.addView(chip)
        mDayChips[day] = chip
    }

    private fun addStream(volume: Volume) {
        val row = ScheduleStreamRowBinding.inflate(mInflater, mBinding.scheduleStreams, false)
        val isNew = onDelete == null
        val limit = mSchedule.maxVolumes[volume.stream]
        val isLimited = limit != null || (isNew && volume.stream == AudioManager.STREAM_MUSIC)

        row.streamSlider.valueFrom = volume.min.toFloat()
        row.streamSlider.valueTo = volume.max.toFloat()
        row.streamSlider.value = (limit ?: (volume.max / DEFAULT_LIMIT_DIVISOR))
            .coerceIn(volume.min, volume.max)
            .toFloat()
        setLimitEnabled(row, isLimited)
        row.streamDecrease.setOnClickListener { stepLimit(row, -1) }
        row.streamIncrease.setOnClickListener { stepLimit(row, 1) }
        row.streamCheck.text = volume.name
        row.streamCheck.isChecked = isLimited
        row.streamCheck.setOnCheckedChangeListener { _, isChecked ->
            setLimitEnabled(row, isChecked)
        }

        val showValue = { value: Float ->
            row.streamValue.text = mContext.getString(R.string.schedule_max, value.toInt(), volume.max)
        }
        showValue(row.streamSlider.value)
        row.streamSlider.addOnChangeListener { _, value, _ -> showValue(value) }

        mBinding.scheduleStreams.addView(row.root)
        mStreamRows[volume.stream] = row
    }

    private fun setLimitEnabled(row: ScheduleStreamRowBinding, isEnabled: Boolean) {
        row.streamSlider.isEnabled = isEnabled
        row.streamDecrease.isEnabled = isEnabled
        row.streamIncrease.isEnabled = isEnabled
    }

    private fun stepLimit(row: ScheduleStreamRowBinding, step: Int) {
        val slider = row.streamSlider
        slider.value = (slider.value + step).coerceIn(slider.valueFrom, slider.valueTo)
    }

    private fun submit(dialog: AlertDialog) {
        val days = mDayChips.filterValues { it.isChecked }.keys.toSet()
        val limits = mStreamRows.filterValues { it.streamCheck.isChecked }
            .mapValues { it.value.streamSlider.value.toInt() }

        if (days.isEmpty() || limits.isEmpty()) {
            Toast.makeText(mContext, R.string.schedule_incomplete, Toast.LENGTH_LONG).show()
            return
        }

        val schedule = mSchedule.copy(
            name = mBinding.scheduleNameInput.text.toString().trim(),
            startMinute = mStartMinute,
            endMinute = mEndMinute,
            days = days,
            maxVolumes = limits
        )
        val conflict = findConflict(schedule)
        if (conflict != null) {
            ScheduleFormatter.showConflict(mContext, conflict)
            return
        }

        onSave(schedule)
        dialog.dismiss()
    }
}
