package com.harshjais369.bgmibooster

import android.app.ActivityManager
import android.content.BroadcastReceiver
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.pm.PackageManager
import android.content.res.ColorStateList
import android.os.BatteryManager
import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.TextView
import android.widget.Toast
import android.annotation.SuppressLint
import androidx.appcompat.app.AlertDialog
import androidx.appcompat.app.AppCompatActivity
import androidx.core.content.ContextCompat
import androidx.core.content.edit
import androidx.lifecycle.lifecycleScope
import com.google.android.material.button.MaterialButton
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import rikka.shizuku.Shizuku
import java.io.InputStreamReader
import java.util.Locale
import androidx.activity.result.contract.ActivityResultContracts
import android.net.Uri
import java.io.FileOutputStream

class MainActivity : AppCompatActivity() {

    // Hero Section Views
    private lateinit var statusPill: LinearLayout
    private lateinit var statusIcon: ImageView
    private lateinit var statusBadgeText: TextView
    private lateinit var statusDetailText: TextView
    private lateinit var btnHeroToggle: MaterialButton

    // Whitelist Actions
    private lateinit var btnOpenWhitelist: MaterialButton

    // Custom Script Actions
    private lateinit var switchCustomScript: com.google.android.material.materialswitch.MaterialSwitch
    private lateinit var tvCustomScriptPath: TextView
    private lateinit var btnSelectScript: MaterialButton

    // Shizuku Section Views
    private lateinit var shizukuStatusIndicator: ImageView
    private lateinit var shizukuStatusDescription: TextView
    private lateinit var btnShizukuAction: MaterialButton
    private lateinit var btnRefreshShizuku: MaterialButton

    // Logs Section Views
    private lateinit var btnViewLogs: MaterialButton
    private lateinit var btnRefreshAll: MaterialButton
    
    // Performance Monitor
    private lateinit var tvRamStatus: TextView
    private lateinit var tvBatteryTemp: TextView

    private val binderListener = Shizuku.OnBinderReceivedListener {
        updateState()
    }

    private val permissionListener = Shizuku.OnRequestPermissionResultListener { _, _ ->
        updateState()
    }

    private val batteryReceiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context?, intent: Intent?) {
            intent?.let {
                val temp = it.getIntExtra(BatteryManager.EXTRA_TEMPERATURE, 0)
                val tempC = temp / 10f
                tvBatteryTemp.text = String.format(Locale.US, "%.1f °C", tempC)
                
                // Color Code Temperature
                when {
                    tempC < 35f -> tvBatteryTemp.setTextColor(ContextCompat.getColor(this@MainActivity, R.color.status_green))
                    tempC < 40f -> tvBatteryTemp.setTextColor(ContextCompat.getColor(this@MainActivity, R.color.status_amber))
                    else -> tvBatteryTemp.setTextColor(ContextCompat.getColor(this@MainActivity, R.color.status_red))
                }
            }
        }
    }

    private val filePickerLauncher = registerForActivityResult(ActivityResultContracts.OpenDocument()) { uri: Uri? ->
        uri?.let {
            handleSelectedScript(it)
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_main)

        // Bind Views
        statusPill = findViewById(R.id.statusPill)
        statusIcon = findViewById(R.id.statusIcon)
        statusBadgeText = findViewById(R.id.statusBadgeText)
        statusDetailText = findViewById(R.id.statusDetailText)
        btnHeroToggle = findViewById(R.id.btnHeroToggle)

        btnOpenWhitelist = findViewById(R.id.btnOpenWhitelist)

        switchCustomScript = findViewById(R.id.switchCustomScript)
        tvCustomScriptPath = findViewById(R.id.tvCustomScriptPath)
        btnSelectScript = findViewById(R.id.btnSelectScript)

        shizukuStatusIndicator = findViewById(R.id.shizukuStatusIndicator)
        shizukuStatusDescription = findViewById(R.id.shizukuStatusDescription)
        btnShizukuAction = findViewById(R.id.btnShizukuAction)
        btnRefreshShizuku = findViewById(R.id.btnRefreshShizuku)

        btnViewLogs = findViewById(R.id.btnViewLogs)
        btnRefreshAll = findViewById(R.id.btnRefreshAll)
        
        tvRamStatus = findViewById(R.id.tvRamStatus)
        tvBatteryTemp = findViewById(R.id.tvBatteryTemp)

        // Shizuku listeners
        Shizuku.addBinderReceivedListenerSticky(binderListener)
        Shizuku.addRequestPermissionResultListener(permissionListener)

        // Listeners
        btnHeroToggle.setOnClickListener {
            handleHeroToggle()
        }
        
        btnOpenWhitelist.setOnClickListener {
            startActivity(Intent(this, WhitelistActivity::class.java))
        }

        switchCustomScript.setOnCheckedChangeListener { _, isChecked ->
            btnSelectScript.visibility = if (isChecked) View.VISIBLE else View.GONE
            val prefs = getSharedPreferences("BGMIBoosterPrefs", MODE_PRIVATE)
            prefs.edit { putBoolean("use_custom_script", isChecked) }
            
            if (isChecked) {
                val customPath = prefs.getString("custom_script_path", null)
                tvCustomScriptPath.text = customPath ?: getString(R.string.no_custom_script)
            } else {
                tvCustomScriptPath.text = getString(R.string.using_builtin_script)
            }
        }
        
        btnSelectScript.setOnClickListener {
            filePickerLauncher.launch(arrayOf("*/*"))
        }

        val prefs = getSharedPreferences("BGMIBoosterPrefs", MODE_PRIVATE)
        val isCustomEnabled = prefs.getBoolean("use_custom_script", false)
        switchCustomScript.isChecked = isCustomEnabled
        if (isCustomEnabled) {
            val customPath = prefs.getString("custom_script_path", null)
            tvCustomScriptPath.text = customPath ?: getString(R.string.no_custom_script)
            btnSelectScript.visibility = View.VISIBLE
        } else {
            tvCustomScriptPath.text = getString(R.string.using_builtin_script)
            btnSelectScript.visibility = View.GONE
        }

        btnShizukuAction.setOnClickListener {
            handleShizukuAction()
        }

        btnRefreshShizuku.setOnClickListener {
            updateState()
            Toast.makeText(this, "Shizuku Status Refreshed", Toast.LENGTH_SHORT).show()
        }

        btnViewLogs.setOnClickListener {
            showLogsDialog()
        }

        btnRefreshAll.setOnClickListener {
            updateState()
            Toast.makeText(this, "Status Refreshed", Toast.LENGTH_SHORT).show()
        }

        registerReceiver(batteryReceiver, IntentFilter(Intent.ACTION_BATTERY_CHANGED))
        startRamMonitor()

        updateState()
    }

    override fun onDestroy() {
        super.onDestroy()
        Shizuku.removeBinderReceivedListener(binderListener)
        Shizuku.removeRequestPermissionResultListener(permissionListener)
        unregisterReceiver(batteryReceiver)
    }

    private fun startRamMonitor() {
        val activityManager = getSystemService(ACTIVITY_SERVICE) as ActivityManager
        val memoryInfo = ActivityManager.MemoryInfo()
        
        lifecycleScope.launch {
            while (isActive) {
                activityManager.getMemoryInfo(memoryInfo)
                val availMB = memoryInfo.availMem / (1024 * 1024)
                val totalMB = memoryInfo.totalMem / (1024 * 1024)
                tvRamStatus.text = String.format(Locale.US, "%d MB", availMB)
                
                val ratio = availMB.toFloat() / totalMB.toFloat()
                when {
                    ratio > 0.4f -> tvRamStatus.setTextColor(ContextCompat.getColor(this@MainActivity, R.color.status_green))
                    ratio > 0.2f -> tvRamStatus.setTextColor(ContextCompat.getColor(this@MainActivity, R.color.status_amber))
                    else -> tvRamStatus.setTextColor(ContextCompat.getColor(this@MainActivity, R.color.status_red))
                }
                delay(2000)
            }
        }
    }

    private fun handleHeroToggle() {
        if (!Shizuku.pingBinder()) {
            Toast.makeText(this, "Shizuku service is not running!", Toast.LENGTH_SHORT).show()
            return
        }
        if (Shizuku.checkSelfPermission() != PackageManager.PERMISSION_GRANTED) {
            Shizuku.requestPermission(0)
            return
        }

        btnHeroToggle.isEnabled = false
        btnHeroToggle.text = getString(R.string.executing)

        val prefs = getSharedPreferences("BGMIBoosterPrefs", MODE_PRIVATE)
        val useCustomScript = prefs.getBoolean("use_custom_script", false)
        val customScriptPath = prefs.getString("custom_script_path", null)

        val scriptPath = if ((useCustomScript && customScriptPath != null) && java.io.File(customScriptPath).exists()) {
            customScriptPath
        } else {
            java.io.File(getExternalFilesDir(null), "bgmi_boost.sh").absolutePath
        }

        lifecycleScope.launch(Dispatchers.IO) {
            val isBoosted = isBoostActive()
            
            val command = if (isBoosted) {
                "mkdir -p /sdcard/BGMI_Booster && /system/bin/sh $scriptPath off > /sdcard/BGMI_Booster/bgmi_boost_log.txt 2>&1"
            } else {
                // Drop caches and kill background apps before freezing
                "am kill-all && echo 3 > /proc/sys/vm/drop_caches; mkdir -p /sdcard/BGMI_Booster && /system/bin/sh $scriptPath on > /sdcard/BGMI_Booster/bgmi_boost_log.txt 2>&1"
            }

            runShizukuCommand(command)

            withContext(Dispatchers.Main) {
                btnHeroToggle.isEnabled = true
                updateState()
                val msg = if (isBoosted) "Boost Deactivated!" else "Gaming Boost Activated + RAM Cleaned!"
                Toast.makeText(this@MainActivity, msg, Toast.LENGTH_SHORT).show()
                if (!isBoosted) {
                    finish()
                }
            }
        }
    }

    private fun handleShizukuAction() {
        if (!Shizuku.pingBinder()) {
            launchShizukuApp()
        } else if (Shizuku.checkSelfPermission() != PackageManager.PERMISSION_GRANTED) {
            Shizuku.requestPermission(0)
        } else {
            launchShizukuApp()
        }
    }

    private fun launchShizukuApp() {
        var intent = packageManager.getLaunchIntentForPackage("moe.shizuku.privileged.api")
        if (intent == null) {
            intent = packageManager.getLaunchIntentForPackage("rikka.shizuku.v3.ruban")
        }
        if (intent != null) {
            startActivity(intent)
        } else {
            Toast.makeText(this, "Shizuku app is not installed", Toast.LENGTH_SHORT).show()
        }
    }

    private var isScriptDeployed = false

    @SuppressLint("SetWorldReadable")
    private fun deployScript() {
        if (isScriptDeployed) return
        try {
            val scriptContent = assets.open("bgmi_boost.sh").bufferedReader().use { it.readText() }
            val scriptFile = java.io.File(getExternalFilesDir(null), "bgmi_boost.sh")
            scriptFile.writeText(scriptContent)
            scriptFile.setReadable(true, false) // Make readable by Shizuku (shell user)
            isScriptDeployed = true
        } catch (e: Exception) {
            e.printStackTrace()
        }
    }

    private fun updateState() {
        lifecycleScope.launch(Dispatchers.IO) {
            val isShizukuRunning = Shizuku.pingBinder()
            val isPermissionGranted = isShizukuRunning && (Shizuku.checkSelfPermission() == PackageManager.PERMISSION_GRANTED)
            
            if (isPermissionGranted) {
                deployScript()
            }

            val isBoosted = isPermissionGranted && isBoostActive()
            val frozenCount = if (isPermissionGranted && isBoosted) getFrozenPackageCount() else 0

            withContext(Dispatchers.Main) {
                // Update Shizuku Card
                when {
                    !isShizukuRunning -> {
                        shizukuStatusIndicator.setImageResource(R.drawable.ic_error)
                        shizukuStatusIndicator.imageTintList = ColorStateList.valueOf(ContextCompat.getColor(this@MainActivity, R.color.status_red))
                        shizukuStatusDescription.text = "Shizuku service is disconnected. Start Shizuku app."
                        btnShizukuAction.text = "Launch Shizuku"
                    }
                    !isPermissionGranted -> {
                        shizukuStatusIndicator.setImageResource(R.drawable.ic_warning)
                        shizukuStatusIndicator.imageTintList = ColorStateList.valueOf(ContextCompat.getColor(this@MainActivity, R.color.status_amber))
                        shizukuStatusDescription.text = "Shizuku connected! Permission required."
                        btnShizukuAction.text = "Grant Permission"
                    }
                    else -> {
                        shizukuStatusIndicator.setImageResource(R.drawable.ic_check_circle)
                        shizukuStatusIndicator.imageTintList = ColorStateList.valueOf(ContextCompat.getColor(this@MainActivity, R.color.status_green))
                        shizukuStatusDescription.text = "Shizuku active & authorized (Root/ADB Mode)."
                        btnShizukuAction.text = "Open Shizuku"
                    }
                }

                // Update Hero Card
                if (isBoosted) {
                    statusPill.background = ContextCompat.getDrawable(this@MainActivity, R.drawable.bg_status_active)
                    statusIcon.setImageResource(R.drawable.ic_rocket)
                    statusIcon.imageTintList = ColorStateList.valueOf(ContextCompat.getColor(this@MainActivity, R.color.primary_emerald))
                    statusBadgeText.text = "BOOST ACTIVE"
                    statusBadgeText.setTextColor(ContextCompat.getColor(this@MainActivity, R.color.primary_emerald))
                    
                    val detail = if (frozenCount > 0) "🔥 Gaming mode active! $frozenCount packages frozen." else "🔥 Gaming mode active!"
                    statusDetailText.text = detail

                    btnHeroToggle.text = "DEACTIVATE BOOST"
                    btnHeroToggle.backgroundTintList = ColorStateList.valueOf(ContextCompat.getColor(this@MainActivity, R.color.status_amber))
                    btnHeroToggle.setIconResource(R.drawable.ic_refresh)
                    btnHeroToggle.iconTint = ColorStateList.valueOf(ContextCompat.getColor(this@MainActivity, R.color.bg_main))
                } else {
                    statusPill.background = ContextCompat.getDrawable(this@MainActivity, R.drawable.bg_status_inactive)
                    statusIcon.setImageResource(R.drawable.ic_rocket)
                    statusIcon.imageTintList = ColorStateList.valueOf(ContextCompat.getColor(this@MainActivity, R.color.text_muted))
                    statusBadgeText.text = "BOOST INACTIVE"
                    statusBadgeText.setTextColor(ContextCompat.getColor(this@MainActivity, R.color.text_secondary))
                    statusDetailText.text = "System operating normally. Tap below to optimize for gaming."

                    btnHeroToggle.text = "ACTIVATE BOOST"
                    btnHeroToggle.backgroundTintList = ColorStateList.valueOf(ContextCompat.getColor(this@MainActivity, R.color.primary_emerald))
                    btnHeroToggle.setIconResource(R.drawable.ic_rocket)
                    btnHeroToggle.iconTint = ColorStateList.valueOf(ContextCompat.getColor(this@MainActivity, R.color.bg_main))
                }
            }
        }
    }

    private fun isBoostActive(): Boolean {
        return runShizukuCommand("test -s /sdcard/BGMI_Booster/.bgmi_frozen_state.txt") == 0
    }

    private fun getFrozenPackageCount(): Int {
        return try {
            val output = readShizukuOutput("wc -l < /sdcard/BGMI_Booster/.bgmi_frozen_state.txt")
            output.trim().toIntOrNull() ?: 0
        } catch (_: Exception) {
            0
        }
    }

    private fun runShizukuCommand(command: String): Int {
        return try {
            val method = Shizuku::class.java.getDeclaredMethod(
                "newProcess",
                Array<String>::class.java,
                Array<String>::class.java,
                String::class.java,
            )
            method.isAccessible = true
            val process = method.invoke(null, arrayOf("sh", "-c", command), null, null) as Process
            process.waitFor()
        } catch (e: Exception) {
            e.printStackTrace()
            -1
        }
    }

    private fun readShizukuOutput(command: String): String {
        return try {
            val method = Shizuku::class.java.getDeclaredMethod(
                "newProcess",
                Array<String>::class.java,
                Array<String>::class.java,
                String::class.java
            )
            method.isAccessible = true
            val process = method.invoke(null, arrayOf("sh", "-c", command), null, null) as Process
            val reader = InputStreamReader(process.inputStream)
            val output = reader.readText()
            process.waitFor()
            output
        } catch (e: Exception) {
            e.printStackTrace()
            "Error: ${e.message}"
        }
    }

    private fun showLogsDialog() {
        if (!Shizuku.pingBinder() || Shizuku.checkSelfPermission() != PackageManager.PERMISSION_GRANTED) {
            Toast.makeText(this, "Shizuku permission required to read logs!", Toast.LENGTH_SHORT).show()
            return
        }

        val dialogView = LayoutInflater.from(this).inflate(R.layout.dialog_logs, null)
        val tvLogs = dialogView.findViewById<TextView>(R.id.dialogLogTextView)
        val btnRefresh = dialogView.findViewById<MaterialButton>(R.id.btnRefreshLogs)
        val btnCopy = dialogView.findViewById<MaterialButton>(R.id.btnCopyLogs)
        val btnClose = dialogView.findViewById<MaterialButton>(R.id.btnCloseLogs)

        val dialog = AlertDialog.Builder(this)
            .setView(dialogView)
            .create()

        dialog.window?.setBackgroundDrawableResource(android.R.color.transparent)

        fun loadLogs() {
            tvLogs.text = "Loading logs..."
            lifecycleScope.launch(Dispatchers.IO) {
                // First ensure directory exists so the file can be read without crashing Shizuku process
                runShizukuCommand("mkdir -p /sdcard/BGMI_Booster && touch /sdcard/BGMI_Booster/bgmi_boost_log.txt")
                
                val logText = readShizukuOutput("cat /sdcard/BGMI_Booster/bgmi_boost_log.txt")
                val formattedLog = logText.trim().ifBlank { "Log file is empty or does not exist yet.\nActivate the boost to generate logs." }
                withContext(Dispatchers.Main) {
                    tvLogs.text = formattedLog
                }
            }
        }

        btnRefresh.setOnClickListener {
            loadLogs()
            Toast.makeText(this, "Logs refreshed", Toast.LENGTH_SHORT).show()
        }

        btnCopy.setOnClickListener {
            val clipboard = getSystemService(CLIPBOARD_SERVICE) as ClipboardManager
            val clip = ClipData.newPlainText("BGMI Booster Logs", tvLogs.text)
            @Suppress("UsePropertyAccessSyntax")
            clipboard.setPrimaryClip(clip)
            Toast.makeText(this, "Logs copied to clipboard!", Toast.LENGTH_SHORT).show()
        }

        btnClose.setOnClickListener {
            dialog.dismiss()
        }
        
        loadLogs()
        dialog.show()
    }

    @SuppressLint("SetWorldReadable")
    private fun handleSelectedScript(uri: Uri) {
        lifecycleScope.launch(Dispatchers.IO) {
            try {
                // Copy the selected file to our external storage so Shizuku (ADB shell) can read it
                val inputStream = contentResolver.openInputStream(uri)
                val customFile = java.io.File(getExternalFilesDir(null), "custom_bgmi_boost.sh")
                val outputStream = FileOutputStream(customFile)
                
                inputStream?.use { input ->
                    outputStream.use { output ->
                        input.copyTo(output)
                    }
                }
                
                customFile.setReadable(true, false)
                
                withContext(Dispatchers.Main) {
                    val prefs = getSharedPreferences("BGMIBoosterPrefs", MODE_PRIVATE)
                    prefs.edit { putString("custom_script_path", customFile.absolutePath) }
                    tvCustomScriptPath.text = customFile.absolutePath
                    Toast.makeText(this@MainActivity, "Custom script loaded!", Toast.LENGTH_SHORT).show()
                }
            } catch (e: Exception) {
                e.printStackTrace()
                withContext(Dispatchers.Main) {
                    Toast.makeText(this@MainActivity, "Failed to read custom script.", Toast.LENGTH_SHORT).show()
                }
            }
        }
    }
}