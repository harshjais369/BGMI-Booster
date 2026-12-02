package com.harshjais369.bgmibooster

import android.content.pm.PackageManager
import android.service.quicksettings.Tile
import android.service.quicksettings.TileService
import rikka.shizuku.Shizuku

class BoostTileService : TileService() {

    private val binderListener = Shizuku.OnBinderReceivedListener {
        updateTile()
    }

    override fun onStartListening() {
        super.onStartListening()
        Shizuku.addBinderReceivedListenerSticky(binderListener)
        updateTile()
    }

    override fun onStopListening() {
        super.onStopListening()
        Shizuku.removeBinderReceivedListener(binderListener)
    }

    // --- THE HACK: Bypass the hidden API restriction using Reflection ---
    private fun runShizukuCommand(command: String): Int {
        return try {
            val method = Shizuku::class.java.getDeclaredMethod(
                "newProcess",
                Array<String>::class.java,
                Array<String>::class.java,
                String::class.java,
            )
            method.isAccessible = true // Forcibly unhide the private method

            val process = method.invoke(null, arrayOf("sh", "-c", command), null, null) as Process
            process.waitFor()
        } catch (e: Exception) {
            e.printStackTrace()
            -1
        }
    }

    override fun onClick() {
        super.onClick()
        if (!Shizuku.pingBinder() || (Shizuku.checkSelfPermission() != PackageManager.PERMISSION_GRANTED)) return

        val isBoosted = checkState()
        
        val prefs = applicationContext.getSharedPreferences("BGMIBoosterPrefs", 0)
        val useCustomScript = prefs.getBoolean("use_custom_script", false)
        val customScriptPath = prefs.getString("custom_script_path", null)
        
        val scriptPath = if (useCustomScript && customScriptPath != null && java.io.File(customScriptPath).exists()) {
            customScriptPath
        } else {
            java.io.File(applicationContext.getExternalFilesDir(null), "bgmi_boost.sh").absolutePath
        }
        
        val command = if (isBoosted) {
            "mkdir -p /sdcard/BGMI_Booster && /system/bin/sh $scriptPath off > /sdcard/BGMI_Booster/bgmi_boost_log.txt 2>&1"
        } else {
            "mkdir -p /sdcard/BGMI_Booster && /system/bin/sh $scriptPath on > /sdcard/BGMI_Booster/bgmi_boost_log.txt 2>&1"
        }

        runShizukuCommand(command)
        updateTile()
    }

    private fun checkState(): Boolean {
        if (!Shizuku.pingBinder() || (Shizuku.checkSelfPermission() != PackageManager.PERMISSION_GRANTED)) return false
        return runShizukuCommand("test -s /sdcard/BGMI_Booster/.bgmi_frozen_state.txt") == 0
    }

    private fun updateTile() {
        val tile = qsTile ?: return

        if (!Shizuku.pingBinder()) {
            tile.state = Tile.STATE_UNAVAILABLE
            tile.label = "Waiting..."
        } else if (Shizuku.checkSelfPermission() != PackageManager.PERMISSION_GRANTED) {
            tile.state = Tile.STATE_UNAVAILABLE
            tile.label = "Need Permission"
        } else {
            val isBoosted = checkState()
            tile.state = if (isBoosted) Tile.STATE_ACTIVE else Tile.STATE_INACTIVE
            tile.label = if (isBoosted) "Boost: ON" else "Boost: OFF"
        }
        tile.updateTile()
    }
}