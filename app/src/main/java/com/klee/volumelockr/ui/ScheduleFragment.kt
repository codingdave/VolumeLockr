package com.klee.volumelockr.ui

import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import androidx.core.view.isVisible
import androidx.fragment.app.Fragment
import androidx.preference.PreferenceManager
import androidx.recyclerview.widget.LinearLayoutManager
import com.klee.volumelockr.R
import com.klee.volumelockr.databinding.FragmentScheduleBinding
import com.klee.volumelockr.schedule.ScheduleStore
import com.klee.volumelockr.schedule.VolumeSchedule
import com.klee.volumelockr.service.VolumeProvider
import com.klee.volumelockr.service.VolumeService

class ScheduleFragment : Fragment() {

    private var _binding: FragmentScheduleBinding? = null
    private val binding get() = _binding!!
    private lateinit var mStore: ScheduleStore
    private lateinit var mAdapter: ScheduleAdapter

    override fun onCreateView(
        inflater: LayoutInflater,
        container: ViewGroup?,
        savedInstanceState: Bundle?
    ): View {
        _binding = FragmentScheduleBinding.inflate(inflater, container, false)
        return binding.root
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)
        mStore = ScheduleStore(requireContext())
        mAdapter = ScheduleAdapter(
            VolumeProvider(requireContext()).getVolumes(),
            onToggle = { schedule, isEnabled -> save(schedule.copy(isEnabled = isEnabled)) },
            onClick = { schedule -> edit(schedule, isNew = false) }
        )
        binding.scheduleList.layoutManager = LinearLayoutManager(requireContext())
        binding.scheduleList.adapter = mAdapter
        binding.addSchedule.setOnClickListener { edit(VolumeSchedule(), isNew = true) }
    }

    override fun onResume() {
        super.onResume()
        refresh()
    }

    override fun onDestroyView() {
        binding.scheduleList.adapter = null
        _binding = null
        super.onDestroyView()
    }

    private fun edit(schedule: VolumeSchedule, isNew: Boolean) {
        ScheduleEditor(
            requireContext(),
            schedule,
            onSave = { save(it) },
            onDelete = if (isNew) null else ({ delete(schedule) })
        ).show()
    }

    private fun save(schedule: VolumeSchedule) {
        val schedules = mStore.load().toMutableList()
        val index = schedules.indexOfFirst { it.id == schedule.id }
        if (index >= 0) {
            schedules[index] = schedule
        } else {
            schedules.add(schedule)
        }
        store(schedules)
    }

    private fun delete(schedule: VolumeSchedule) {
        store(mStore.load().filterNot { it.id == schedule.id })
    }

    private fun store(schedules: List<VolumeSchedule>) {
        mStore.save(schedules)
        VolumeService.start(requireContext())
        // Not while the list is dispatching the click that led here
        _binding?.scheduleList?.post { if (_binding != null) refresh() }
    }

    private fun refresh() {
        val isProtected = PreferenceManager.getDefaultSharedPreferences(requireContext())
            .getBoolean(SettingsFragment.PASSWORD_PROTECTED_PREFERENCE, false)
        val schedules = mStore.load()

        mAdapter.update(schedules, isEditable = !isProtected)
        binding.addSchedule.isVisible = !isProtected
        binding.scheduleHint.isVisible = isProtected || schedules.isEmpty()
        binding.scheduleHint.setText(
            if (isProtected) R.string.schedule_protected else R.string.schedule_empty
        )
    }
}
