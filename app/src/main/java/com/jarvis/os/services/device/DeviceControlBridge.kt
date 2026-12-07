package com.jarvis.os.services.device

import android.content.Context
import android.content.Intent
import android.hardware.camera2.CameraCharacteristics
import android.hardware.camera2.CameraManager
import android.media.AudioManager
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.os.StatFs
import android.provider.Settings

data class InstalledAppEntry(val label: String, val packageName: String)

object DeviceControlBridge {
    private var torchState = false

    fun toggleFlashlight(context: Context, enable: Boolean? = null): String {
        return runCatching {
            val cm = context.getSystemService(Context.CAMERA_SERVICE) as CameraManager
            val camId = cm.cameraIdList.firstOrNull { id ->
                cm.getCameraCharacteristics(id).get(CameraCharacteristics.FLASH_INFO_AVAILABLE) == true
            } ?: return "Flashlight hardware not found on this device."
            val target = enable ?: !torchState
            cm.setTorchMode(camId, target)
            torchState = target
            if (target) "Flashlight turned ON." else "Flashlight turned OFF."
        }.getOrElse { "Flashlight error: ${it.message}" }
    }

    fun openSystemSetting(context: Context, target: String): String {
        val action = when (target.lowercase()) {
            "wifi", "wi-fi" -> if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) Settings.Panel.ACTION_WIFI else Settings.ACTION_WIFI_SETTINGS
            "internet", "data", "mobile data" -> if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) Settings.Panel.ACTION_INTERNET_CONNECTIVITY else Settings.ACTION_DATA_ROAMING_SETTINGS
            "bluetooth", "bt" -> Settings.ACTION_BLUETOOTH_SETTINGS
            "volume", "sound" -> if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) Settings.Panel.ACTION_VOLUME else Settings.ACTION_SOUND_SETTINGS
            "display", "brightness" -> Settings.ACTION_DISPLAY_SETTINGS
            "battery" -> Settings.ACTION_BATTERY_SAVER_SETTINGS
            "accessibility" -> Settings.ACTION_ACCESSIBILITY_SETTINGS
            "apps" -> Settings.ACTION_APPLICATION_SETTINGS
            "overlay" -> Settings.ACTION_MANAGE_OVERLAY_PERMISSION
            else -> Settings.ACTION_SETTINGS
        }
        return runCatching {
            val intent = Intent(action).apply { addFlags(Intent.FLAG_ACTIVITY_NEW_TASK) }
            if (action == Settings.ACTION_MANAGE_OVERLAY_PERMISSION) {
                intent.data = Uri.parse("package:${context.packageName}")
            }
            context.startActivity(intent)
            "Opened ${target.uppercase()} control panel."
        }.getOrElse {
            runCatching {
                context.startActivity(Intent(Settings.ACTION_SETTINGS).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
                "Opened main Settings."
            }.getOrElse { "Unable to open settings: ${it.message}" }
        }
    }

    fun adjustVolume(context: Context, direction: String): String {
        return runCatching {
            val am = context.getSystemService(Context.AUDIO_SERVICE) as AudioManager
            when (direction.lowercase()) {
                "up" -> { am.adjustStreamVolume(AudioManager.STREAM_MUSIC, AudioManager.ADJUST_RAISE, AudioManager.FLAG_SHOW_UI); "Volume increased." }
                "down" -> { am.adjustStreamVolume(AudioManager.STREAM_MUSIC, AudioManager.ADJUST_LOWER, AudioManager.FLAG_SHOW_UI); "Volume decreased." }
                "mute" -> { am.adjustStreamVolume(AudioManager.STREAM_MUSIC, AudioManager.ADJUST_MUTE, AudioManager.FLAG_SHOW_UI); "Media muted." }
                else -> { am.adjustStreamVolume(AudioManager.STREAM_MUSIC, AudioManager.ADJUST_UNMUTE, AudioManager.FLAG_SHOW_UI); "Media unmuted." }
            }
        }.getOrElse { "Audio control unavailable: ${it.message}" }
    }

    fun openDialer(context: Context, number: String = ""): String {
        return runCatching {
            val uri = if (number.isBlank()) Uri.parse("tel:") else Uri.parse("tel:${number.trim()}")
            context.startActivity(Intent(Intent.ACTION_DIAL, uri).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
            "Dialer launched."
        }.getOrElse { "Dialer error: ${it.message}" }
    }

    fun listInstalledApps(context: Context): List<InstalledAppEntry> {
        val pm = context.packageManager
        val intent = Intent(Intent.ACTION_MAIN, null).addCategory(Intent.CATEGORY_LAUNCHER)
        return pm.queryIntentActivities(intent, 0)
            .map { InstalledAppEntry(it.loadLabel(pm).toString(), it.activityInfo.packageName) }
            .distinctBy { it.packageName }
            .sortedBy { it.label.lowercase() }
    }

    fun launchAppByName(context: Context, query: String): String {
        val clean = query.trim().lowercase()
        if (clean.isBlank()) return "Specify an app name."
        val match = listInstalledApps(context).firstOrNull {
            it.label.lowercase() == clean || it.label.lowercase().contains(clean) || it.packageName.lowercase().contains(clean)
        } ?: return "App '$query' not found on device."
        val launchIntent = context.packageManager.getLaunchIntentForPackage(match.packageName)
            ?: return "Cannot launch ${match.label}."
        launchIntent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        context.startActivity(launchIntent)
        return "Launching ${match.label}..."
    }

    fun getStorageSummary(): String {
        return runCatching {
            val stat = StatFs(Environment.getDataDirectory().path)
            val freeGb = (stat.availableBlocksLong * stat.blockSizeLong) / (1024.0 * 1024.0 * 1024.0)
            val totalGb = (stat.blockCountLong * stat.blockSizeLong) / (1024.0 * 1024.0 * 1024.0)
            String.format("%.1f GB free / %.1f GB total", freeGb, totalGb)
        }.getOrDefault("Storage telemetry unavailable")
    }
}
