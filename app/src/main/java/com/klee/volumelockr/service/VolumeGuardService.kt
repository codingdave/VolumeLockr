package com.klee.volumelockr.service

import android.accessibilityservice.AccessibilityService
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.ServiceConnection
import android.os.IBinder
import android.provider.Settings
import android.view.accessibility.AccessibilityEvent

/**
 * Optional accessibility service keeping [VolumeService] alive on devices that stop background
 * apps aggressively: Android binds it permanently and restarts it when its process dies.
 * It neither receives events nor reads the screen.
 */
class VolumeGuardService : AccessibilityService() {

    companion object {
        fun isEnabled(context: Context): Boolean {
            val enabled = Settings.Secure.getString(
                context.contentResolver,
                Settings.Secure.ENABLED_ACCESSIBILITY_SERVICES
            ).orEmpty()
            val self = ComponentName(context, VolumeGuardService::class.java)
            return enabled.split(':').any { ComponentName.unflattenFromString(it) == self }
        }
    }

    private var mIsBound = false

    private val mConnection = object : ServiceConnection {
        override fun onServiceConnected(name: ComponentName?, service: IBinder?) = Unit
        override fun onServiceDisconnected(name: ComponentName?) = Unit
    }

    override fun onServiceConnected() {
        super.onServiceConnected()
        if (!mIsBound) {
            mIsBound = bindService(
                Intent(this, VolumeService::class.java),
                mConnection,
                Context.BIND_AUTO_CREATE
            )
        }
    }

    override fun onAccessibilityEvent(event: AccessibilityEvent?) = Unit

    override fun onInterrupt() = Unit

    override fun onDestroy() {
        if (mIsBound) {
            unbindService(mConnection)
            mIsBound = false
        }
        super.onDestroy()
    }
}
