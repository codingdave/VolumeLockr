package com.klee.volumelockr.ui

import android.annotation.SuppressLint
import android.content.ActivityNotFoundException
import android.content.Intent
import android.os.Build
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.provider.Settings
import android.util.Log
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import androidx.annotation.RequiresApi
import androidx.core.net.toUri
import androidx.core.view.isVisible
import androidx.fragment.app.Fragment
import androidx.preference.PreferenceManager
import androidx.recyclerview.widget.LinearLayoutManager
import com.klee.volumelockr.R
import com.klee.volumelockr.databinding.FragmentScheduleBinding
import com.klee.volumelockr.schedule.ScheduleStore
import com.klee.volumelockr.schedule.VolumeSchedule
import com.klee.volumelockr.service.ServiceStatus
import com.klee.volumelockr.service.VolumeGuardService
import com.klee.volumelockr.service.VolumeProvider
import com.klee.volumelockr.service.VolumeService

class ScheduleFragment : Fragment() {

    companion object {
        private const val TAG = "ScheduleFragment"
        private const val STATUS_DELAY_IN_MS = 700L
        private const val REFRESH_PERIOD_IN_MS = 10_000L
    }

    private var _binding: FragmentScheduleBinding? = null
    private val binding get() = _binding!!
    private lateinit var mStore: ScheduleStore
    private lateinit var mAdapter: ScheduleAdapter
    private val mHandler = Handler(Looper.getMainLooper())

    /** Schedules start and end while the screen is open. */
    private val mPeriodicRefresh = object : Runnable {
        override fun run() {
            refresh()
            mHandler.postDelayed(this, REFRESH_PERIOD_IN_MS)
        }
    }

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
            onToggle = { schedule, isEnabled -> toggle(schedule, isEnabled) },
            onClick = { schedule -> edit(schedule, isNew = false) }
        )
        binding.scheduleList.layoutManager = LinearLayoutManager(requireContext())
        binding.scheduleList.adapter = mAdapter
        binding.addSchedule.setOnClickListener { edit(VolumeSchedule(), isNew = true) }
        binding.allowBackground.setOnClickListener {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
                requestBatteryExemption()
            }
        }
        binding.enableGuard.setOnClickListener {
            open(Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS))
        }
    }

    override fun onResume() {
        super.onResume()
        if (VolumeService.isNeeded(requireContext())) {
            VolumeService.start(requireContext())
        }
        mPeriodicRefresh.run()
    }

    override fun onPause() {
        mHandler.removeCallbacks(mPeriodicRefresh)
        super.onPause()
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
            findConflict = { findConflict(it) },
            onSave = { save(it) },
            onDelete = if (isNew) null else ({ delete(schedule) })
        ).show()
    }

    private fun findConflict(schedule: VolumeSchedule): VolumeSchedule? {
        if (!schedule.isEnabled) {
            return null
        }
        return mStore.load().firstOrNull {
            it.id != schedule.id && it.isEnabled && it.overlaps(schedule)
        }
    }

    private fun toggle(schedule: VolumeSchedule, isEnabled: Boolean) {
        val changed = schedule.copy(isEnabled = isEnabled)
        val conflict = findConflict(changed)
        if (conflict == null) {
            save(changed)
        } else {
            ScheduleFormatter.showConflict(requireContext(), conflict)
            postRefresh()
        }
    }

    @SuppressLint("BatteryLife")
    @RequiresApi(Build.VERSION_CODES.M)
    private fun requestBatteryExemption() {
        val uri = "package:${requireContext().packageName}".toUri()
        open(Intent(Settings.ACTION_REQUEST_IGNORE_BATTERY_OPTIMIZATIONS, uri))
    }

    private fun open(intent: Intent) {
        try {
            startActivity(intent)
        } catch (error: ActivityNotFoundException) {
            Log.w(TAG, "No settings screen for $intent", error)
        }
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
        postRefresh()
    }

    /** Not while the list is dispatching the click that led here. */
    private fun postRefresh() {
        _binding?.root?.post { if (_binding != null) refresh() }
    }

    private fun showStatus() {
        val context = context ?: return
        val binding = _binding ?: return
        binding.serviceStatus.text = ServiceStatus.describe(context)
        binding.allowBackground.isVisible = ServiceStatus.isBatteryOptimized(context)
        binding.enableGuard.isVisible = !VolumeGuardService.isEnabled(context)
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
        showStatus()
        // Once more when the service had time to start
        binding.root.postDelayed({ showStatus() }, STATUS_DELAY_IN_MS)
    }
}
