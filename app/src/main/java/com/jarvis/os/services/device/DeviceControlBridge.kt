package com.jarvis.os.services.device

import android.content.Context
import android.content.Intent
import android.hardware.camera2.CameraManager
import android.os.Environment
import android.os.StatFs
import android.provider.MediaStore
import android.provider.Settings

data class InstalledAppInfo(val label: String, val packageName: String)

object DeviceControlBridge {
    private var torchState = false

    fun toggleFlashlight(context: Context, turnOn: Boolean? = null): String {
        return try {
            val cm = context.getSystemService(Context.CAMERA_SERVICE) as CameraManager
            val camId = cm.cameraIdList.firstOrNull() ?: return "No flash hardware found."
            val target = turnOn ?: !torchState
            cm.setTorchMode(camId, target)
            torchState = target
            if (target) "Flashlight turned ON." else "Flashlight turned OFF."
        } catch (e: Exception) {
            "Flashlight unavailable: ${e.message}"
        }
    }

    fun getStorageSummary(): String {
        val stat = StatFs(Environment.getDataDirectory().path)
        val freeGb = (stat.availableBlocksLong * stat.blockSizeLong) / (1024.0 * 1024.0 * 1024.0)
        val totalGb = (stat.blockCountLong * stat.blockSizeLong) / (1024.0 * 1024.0 * 1024.0)
        return String.format("%.1f GB free / %.1f GB total", freeGb, totalGb)
    }

    fun listLaunchableApps(context: Context): List<InstalledAppInfo> {
        val pm = context.packageManager
        val intent = Intent(Intent.ACTION_MAIN).apply { addCategory(Intent.CATEGORY_LAUNCHER) }
        return pm.queryIntentActivities(intent, 0)
            .map { InstalledAppInfo(it.loadLabel(pm).toString(), it.activityInfo.packageName) }
            .distinctBy { it.packageName }
            .sortedBy { it.label.lowercase() }
    }

    fun launchAppByName(context: Context, query: String): String {
        val q = query.trim().lowercase()
        if ("camera" in q) {
            return runCatching {
                context.startActivity(Intent(MediaStore.INTENT_ACTION_STILL_IMAGE_CAMERA).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
                "Opening Camera."
            }.getOrElse { "Unable to launch Camera." }
        }
        if ("settings" in q) {
            context.startActivity(Intent(Settings.ACTION_SETTINGS).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
            return "Opening Settings."
        }
        val apps = listLaunchableApps(context)
        val match = apps.firstOrNull { it.label.lowercase() == q }
            ?: apps.firstOrNull { it.label.lowercase().contains(q) }
            ?: return "App '$query' not found."
        val launch = context.packageManager.getLaunchIntentForPackage(match.packageName) ?: return "Cannot open ${match.label}."
        launch.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        context.startActivity(launch)
        return "Launching ${match.label}."
    }
}
