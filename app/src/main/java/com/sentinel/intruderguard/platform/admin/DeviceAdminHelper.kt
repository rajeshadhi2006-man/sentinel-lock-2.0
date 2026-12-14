package com.sentinel.intruderguard.platform.admin

import android.app.admin.DevicePolicyManager
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import com.sentinel.intruderguard.R

class DeviceAdminHelper(private val context: Context) {

    private val devicePolicyManager: DevicePolicyManager?
        get() = context.getSystemService(Context.DEVICE_POLICY_SERVICE) as? DevicePolicyManager

    val adminComponent: ComponentName
        get() = ComponentName(context, IntruderDeviceAdminReceiver::class.java)

    fun isDeviceAdminActive(): Boolean =
        devicePolicyManager?.isAdminActive(adminComponent) == true

    fun getCurrentSystemFailedAttempts(): Int? {
        if (!isDeviceAdminActive()) return null
        return runCatching {
            devicePolicyManager?.currentFailedPasswordAttempts
        }.getOrNull()
    }

    fun isCameraDisabledByPolicy(): Boolean =
        runCatching {
            devicePolicyManager?.getCameraDisabled(null) == true
        }.getOrDefault(false)

    fun createActivateAdminIntent(): Intent =
        Intent(DevicePolicyManager.ACTION_ADD_DEVICE_ADMIN).apply {
            putExtra(DevicePolicyManager.EXTRA_DEVICE_ADMIN, adminComponent)
            putExtra(
                DevicePolicyManager.EXTRA_ADD_EXPLANATION,
                context.getString(R.string.device_admin_description)
            )
        }

    fun deactivateDeviceAdmin(): Boolean {
        if (!isDeviceAdminActive()) return false
        return runCatching {
            devicePolicyManager?.removeActiveAdmin(adminComponent)
            true
        }.getOrDefault(false)
    }
}
