package com.klee.volumelockr.ui

import android.app.TimePickerDialog
import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.content.SharedPreferences
import android.os.Bundle
import android.text.format.DateFormat
import android.util.Log
import android.view.LayoutInflater
import android.view.View
import android.view.inputmethod.InputMethodManager
import android.widget.EditText
import android.widget.Toast
import androidx.core.content.edit
import androidx.core.net.toUri
import androidx.preference.Preference
import androidx.preference.PreferenceFragmentCompat
import androidx.preference.SwitchPreferenceCompat
import androidx.security.crypto.EncryptedSharedPreferences
import androidx.security.crypto.MasterKey
import com.google.android.material.dialog.MaterialAlertDialogBuilder
import com.google.android.material.textfield.TextInputLayout
import com.klee.volumelockr.BuildConfig
import com.klee.volumelockr.R
import com.klee.volumelockr.schedule.LockSchedule
import com.klee.volumelockr.service.VolumeService
import java.io.IOException
import java.security.GeneralSecurityException
import java.util.Calendar

class SettingsFragment : PreferenceFragmentCompat() {

    companion object {
        private const val TAG = "SettingsFragment"
        const val PASSWORD_PROTECTED_PREFERENCE = "password_protected"
        const val PASSWORD_CHANGE_PREFERENCE = "password"
        const val ALLOW_LOWER_PREFERENCE = "allow_lower"
        const val PLAY_SOUND_PREVIEW_PREFERENCE = "play_sound_preview"
        const val DISABLE_NOTIFICATION_TAP_PREFERENCE = "disable_notification_tap"
        const val GITHUB_STAR_PREFERENCE = "github_star"
        const val DONATE_PREFERENCE = "donate"
        const val VERSION_PREFERENCE = "version"
        const val DELAY_IN_MS = 100L
        const val MIN_PASSWORD_LENGTH = 6
        private const val ENCRYPTED_PREFS_FILE = "secure_settings"
    }

    private var encryptedPrefs: SharedPreferences? = null

    private lateinit var passwordProtected: SwitchPreferenceCompat
    private lateinit var passwordChange: Preference
    private lateinit var shouldAllowLower: SwitchPreferenceCompat
    private lateinit var disableNotificationTap: SwitchPreferenceCompat
    private lateinit var scheduleEnabled: SwitchPreferenceCompat
    private lateinit var scheduleStart: Preference
    private lateinit var scheduleEnd: Preference

    override fun onCreatePreferences(savedInstanceState: Bundle?, rootKey: String?) {
        setPreferencesFromResource(R.xml.root_preferences, rootKey)
        initializeEncryptedPrefs()

        shouldAllowLower = findPreference(ALLOW_LOWER_PREFERENCE)!!
        disableNotificationTap = findPreference(DISABLE_NOTIFICATION_TAP_PREFERENCE)!!
        passwordChange = findPreference(PASSWORD_CHANGE_PREFERENCE)!!
        passwordProtected = findPreference(PASSWORD_PROTECTED_PREFERENCE)!!

        shouldAllowLower.setOnPreferenceChangeListener { preferences, _ ->
            VolumeService.start(preferences.context)
            true
        }

        disableNotificationTap.setOnPreferenceChangeListener { preferences, _ ->
            VolumeService.start(preferences.context)
            true
        }

        passwordChange.isEnabled = !passwordProtected.isChecked
        passwordChange.setOnPreferenceClickListener {
            showChangePasswordDialog()
            true
        }

        setupSchedulePreferences()

        passwordProtected.setOnPreferenceChangeListener { _, value ->
            if (value == true) {
                passwordChange.isEnabled = false
                setScheduleEditable(false)
                true
            } else {
                // Stay protected until checkPassword() has accepted the password
                askForPassword()
                false
            }
        }
        passwordProtected.isEnabled = isPasswordSet()

        setupLinkPreferences()
        setupVersionPreference()
    }

    private fun setupSchedulePreferences() {
        scheduleEnabled = findPreference(LockSchedule.ENABLED_PREFERENCE)!!
        scheduleStart = findPreference(LockSchedule.START_PREFERENCE)!!
        scheduleEnd = findPreference(LockSchedule.END_PREFERENCE)!!

        scheduleEnabled.setOnPreferenceChangeListener { preference, _ ->
            VolumeService.start(preference.context)
            true
        }
        setupTimePreference(scheduleStart, LockSchedule.DEFAULT_START_MINUTE)
        setupTimePreference(scheduleEnd, LockSchedule.DEFAULT_END_MINUTE)
        setScheduleEditable(!passwordProtected.isChecked)
    }

    private fun setupTimePreference(preference: Preference, defaultMinute: Int) {
        val preferences = preferenceManager.sharedPreferences ?: return
        preference.summary = formatTime(preferences.getInt(preference.key, defaultMinute))
        preference.setOnPreferenceClickListener {
            val current = preferences.getInt(preference.key, defaultMinute)
            TimePickerDialog(
                requireContext(),
                { _, hour, minute ->
                    val selected = hour * LockSchedule.MINUTES_PER_HOUR + minute
                    preferences.edit { putInt(preference.key, selected) }
                    preference.summary = formatTime(selected)
                    VolumeService.start(preference.context)
                },
                current / LockSchedule.MINUTES_PER_HOUR,
                current % LockSchedule.MINUTES_PER_HOUR,
                DateFormat.is24HourFormat(requireContext())
            ).show()
            true
        }
    }

    private fun formatTime(minuteOfDay: Int): String {
        val calendar = Calendar.getInstance().apply {
            set(Calendar.HOUR_OF_DAY, minuteOfDay / LockSchedule.MINUTES_PER_HOUR)
            set(Calendar.MINUTE, minuteOfDay % LockSchedule.MINUTES_PER_HOUR)
        }
        return DateFormat.getTimeFormat(requireContext()).format(calendar.time)
    }

    private fun setScheduleEditable(isEditable: Boolean) {
        scheduleEnabled.isEnabled = isEditable
        scheduleStart.isEnabled = isEditable
        scheduleEnd.isEnabled = isEditable
    }

    private fun setupLinkPreferences() {
        findPreference<Preference>(GITHUB_STAR_PREFERENCE)?.setOnPreferenceClickListener {
            openUrl(getString(R.string.github_url))
            true
        }

        findPreference<Preference>(DONATE_PREFERENCE)?.setOnPreferenceClickListener {
            openUrl(getString(R.string.donate_url))
            true
        }
    }

    private fun setupVersionPreference() {
        findPreference<Preference>(VERSION_PREFERENCE)?.let { version ->
            version.summary = BuildConfig.VERSION_NAME
            version.setOnPreferenceClickListener {
                (requireActivity() as MainActivity).navigateToAbout()
                true
            }
        }
    }

    private fun openUrl(url: String) {
        try {
            startActivity(Intent(Intent.ACTION_VIEW, url.toUri()))
        } catch (e: ActivityNotFoundException) {
            Log.e(TAG, "No activity can open $url", e)
            Toast.makeText(context, R.string.no_browser_error, Toast.LENGTH_SHORT).show()
        }
    }

    private fun initializeEncryptedPrefs() {
        try {
            val masterKey = MasterKey.Builder(requireContext())
                .setKeyScheme(MasterKey.KeyScheme.AES256_GCM)
                .build()

            encryptedPrefs = EncryptedSharedPreferences.create(
                requireContext(),
                ENCRYPTED_PREFS_FILE,
                masterKey,
                EncryptedSharedPreferences.PrefKeyEncryptionScheme.AES256_SIV,
                EncryptedSharedPreferences.PrefValueEncryptionScheme.AES256_GCM
            )
        } catch (e: GeneralSecurityException) {
            Log.e(TAG, "Failed to create encrypted preferences: security error", e)
            Toast.makeText(context, R.string.password_save_error, Toast.LENGTH_LONG).show()
        } catch (e: IOException) {
            Log.e(TAG, "Failed to create encrypted preferences: IO error", e)
            Toast.makeText(context, R.string.password_save_error, Toast.LENGTH_LONG).show()
        }
    }

    private fun showChangePasswordDialog() {
        val view = LayoutInflater.from(context).inflate(R.layout.dialog_password, null)
        val inputLayout = view.findViewById<TextInputLayout>(R.id.password_input_layout)
        val editText = view.findViewById<EditText>(android.R.id.edit)

        editText.setOnFocusChangeListener { _, _ ->
            editText.postDelayed({ showKeyboard(editText) }, DELAY_IN_MS)
        }
        editText.requestFocus()

        val dialog = MaterialAlertDialogBuilder(requireContext())
            .setTitle(getString(R.string.change_password))
            .setView(view)
            .setNegativeButton(android.R.string.cancel, null)
            .setPositiveButton(android.R.string.ok, null)
            .create()

        dialog.setOnShowListener {
            dialog.getButton(android.app.AlertDialog.BUTTON_POSITIVE).setOnClickListener {
                val password = editText.text.toString()
                val validationError = validatePassword(password)

                if (validationError != null) {
                    inputLayout.error = validationError
                } else {
                    inputLayout.error = null
                    if (savePassword(password)) {
                        dialog.dismiss()
                    }
                }
            }
        }

        dialog.show()
    }

    private fun validatePassword(password: String): String? {
        if (password.length < MIN_PASSWORD_LENGTH) {
            return getString(R.string.password_too_short, MIN_PASSWORD_LENGTH)
        }
        return null
    }

    private fun savePassword(newPassword: String): Boolean {
        val prefs = encryptedPrefs
        if (prefs == null) {
            Toast.makeText(context, R.string.password_save_error, Toast.LENGTH_SHORT).show()
            return false
        }

        return try {
            prefs.edit()
                .putString(PASSWORD_CHANGE_PREFERENCE, newPassword)
                .apply()
            passwordProtected.isEnabled = newPassword.isNotEmpty()
            true
        } catch (e: GeneralSecurityException) {
            Log.e(TAG, "Failed to save password: security error", e)
            Toast.makeText(context, R.string.password_save_error, Toast.LENGTH_SHORT).show()
            false
        } catch (e: IOException) {
            Log.e(TAG, "Failed to save password: IO error", e)
            Toast.makeText(context, R.string.password_save_error, Toast.LENGTH_SHORT).show()
            false
        }
    }

    private fun getStoredPassword(): String {
        return encryptedPrefs?.getString(PASSWORD_CHANGE_PREFERENCE, "") ?: ""
    }

    private fun askForPassword() {
        val view = LayoutInflater.from(context).inflate(R.layout.dialog_password, null)
        val editText = view.findViewById<EditText>(android.R.id.edit)

        editText.setOnFocusChangeListener { _, _ ->
            editText.postDelayed({ showKeyboard(editText) }, DELAY_IN_MS)
        }
        editText.requestFocus()

        MaterialAlertDialogBuilder(requireContext())
            .setIcon(R.drawable.ic_lock)
            .setTitle(getString(R.string.enter_password))
            .setCancelable(false)
            .setView(view)
            .setPositiveButton(android.R.string.ok) { _, _ ->
                checkPassword(editText.text.toString())
            }
            .show()
    }

    private fun showKeyboard(view: View) {
        val service = context?.getSystemService(Context.INPUT_METHOD_SERVICE) as InputMethodManager
        service.showSoftInput(view, InputMethodManager.SHOW_IMPLICIT)
    }

    private fun checkPassword(challenger: String) {
        val storedPassword = getStoredPassword()
        val isCorrect = storedPassword == challenger
        passwordProtected.isChecked = !isCorrect
        passwordChange.isEnabled = isCorrect
        setScheduleEditable(isCorrect)
    }

    private fun isPasswordSet(): Boolean {
        return getStoredPassword().isNotEmpty()
    }
}
