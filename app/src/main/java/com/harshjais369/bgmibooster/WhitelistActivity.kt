package com.harshjais369.bgmibooster

import android.content.pm.ApplicationInfo
import android.content.pm.PackageManager
import android.os.Bundle
import android.view.Menu
import android.view.MenuItem
import android.view.View
import android.widget.ProgressBar
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity
import androidx.appcompat.widget.Toolbar
import androidx.lifecycle.lifecycleScope
import androidx.recyclerview.widget.LinearLayoutManager
import androidx.recyclerview.widget.RecyclerView
import com.google.android.material.button.MaterialButton
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import rikka.shizuku.Shizuku
import java.io.InputStreamReader

class WhitelistActivity : AppCompatActivity() {

    private lateinit var rvApps: RecyclerView
    private lateinit var progressBar: ProgressBar
    private lateinit var btnSaveWhitelist: MaterialButton
    private lateinit var adapter: WhitelistAdapter
    
    private val whitelistFile = "/sdcard/BGMI_Booster/whitelist.txt"

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_whitelist)

        val toolbar = findViewById<Toolbar>(R.id.toolbar)
        setSupportActionBar(toolbar)
        supportActionBar?.setDisplayHomeAsUpEnabled(true)
        toolbar.setNavigationOnClickListener { finish() }

        rvApps = findViewById(R.id.rvApps)
        progressBar = findViewById(R.id.progressBar)
        btnSaveWhitelist = findViewById(R.id.btnSaveWhitelist)

        rvApps.layoutManager = LinearLayoutManager(this)

        btnSaveWhitelist.setOnClickListener {
            saveWhitelist()
        }

        loadApps()
    }

    private var isAllSelected = false

    override fun onCreateOptionsMenu(menu: Menu): Boolean {
        menuInflater.inflate(R.menu.menu_whitelist, menu)
        return true
    }

    override fun onOptionsItemSelected(item: MenuItem): Boolean {
        return when (item.itemId) {
            R.id.action_toggle_all -> {
                if (::adapter.isInitialized) {
                    isAllSelected = !isAllSelected
                    if (isAllSelected) {
                        adapter.selectAll()
                        item.title = getString(R.string.unselect_all)
                    } else {
                        adapter.unselectAll()
                        item.title = getString(R.string.select_all)
                    }
                }
                true
            }
            else -> super.onOptionsItemSelected(item)
        }
    }

    private fun loadApps() {
        progressBar.visibility = View.VISIBLE
        rvApps.visibility = View.GONE

        lifecycleScope.launch(Dispatchers.IO) {
            val pm = packageManager
            val allApps = pm.getInstalledApplications(PackageManager.GET_META_DATA)
            
            // These packages are permanently whitelisted in the shell script.
            // We hide them from the UI so the user doesn't accidentally think they need to be toggled.
            val defaultMandatoryPackages = setOf(
                "com.harshjais369.bgmibooster",
                "rikka.shizuku.v3.ruban",
                "moe.shizuku.privileged.api",
                "com.pubg.imobile",
                "com.tencent.ig",
                "com.pubg.krmobile",
                "com.vng.pubgmobile",
                "com.rekoo.pubgm"
            )
            
            // Filter non-system apps (or updated system apps) and exclude defaults
            val userApps = allApps.asSequence().filter { appInfo ->
                val isUserApp = ((appInfo.flags and ApplicationInfo.FLAG_SYSTEM) == 0) || 
                                ((appInfo.flags and ApplicationInfo.FLAG_UPDATED_SYSTEM_APP) != 0)
                isUserApp && !defaultMandatoryPackages.contains(appInfo.packageName)
            }.sortedBy { it.loadLabel(pm).toString().lowercase() }.toList()

            // Read existing whitelist from Shizuku
            val existingWhitelist = readExistingWhitelist()

            withContext(Dispatchers.Main) {
                adapter = WhitelistAdapter(userApps, pm, existingWhitelist.toMutableSet())
                rvApps.adapter = adapter
                progressBar.visibility = View.GONE
                rvApps.visibility = View.VISIBLE
            }
        }
    }

    private fun readExistingWhitelist(): Set<String> {
        if (!Shizuku.pingBinder() || Shizuku.checkSelfPermission() != PackageManager.PERMISSION_GRANTED) {
            return emptySet()
        }
        
        return try {
            val method = Shizuku::class.java.getDeclaredMethod(
                "newProcess",
                Array<String>::class.java,
                Array<String>::class.java,
                String::class.java
            )
            method.isAccessible = true
            val process = method.invoke(null, arrayOf("cat", whitelistFile), null, null) as Process
            val reader = InputStreamReader(process.inputStream)
            val output = reader.readText()
            process.waitFor()
            
            output.split("\\s+".toRegex()).filter { it.isNotBlank() }.toSet()
        } catch (e: Exception) {
            e.printStackTrace()
            emptySet()
        }
    }

    private fun saveWhitelist() {
        if (!Shizuku.pingBinder() || Shizuku.checkSelfPermission() != PackageManager.PERMISSION_GRANTED) {
            Toast.makeText(this, "Shizuku permission required to save whitelist!", Toast.LENGTH_SHORT).show()
            return
        }

        btnSaveWhitelist.isEnabled = false
        btnSaveWhitelist.text = getString(R.string.saving)

        lifecycleScope.launch(Dispatchers.IO) {
            val selected = adapter.getWhitelist().joinToString(" ")
            
            try {
                // Ensure directory exists
                runShizukuCommand("mkdir -p /sdcard/BGMI_Booster")
                // Write list
                runShizukuCommand("echo '$selected' > $whitelistFile")
                
                withContext(Dispatchers.Main) {
                    Toast.makeText(this@WhitelistActivity, "Whitelist Saved Successfully!", Toast.LENGTH_SHORT).show()
                    finish()
                }
            } catch (e: Exception) {
                e.printStackTrace()
                withContext(Dispatchers.Main) {
                    btnSaveWhitelist.isEnabled = true
                    btnSaveWhitelist.text = getString(R.string.save_whitelist)
                    Toast.makeText(this@WhitelistActivity, "Error saving: ${e.message}", Toast.LENGTH_LONG).show()
                }
            }
        }
    }
    
    private fun runShizukuCommand(command: String): Int {
        val method = Shizuku::class.java.getDeclaredMethod(
            "newProcess",
            Array<String>::class.java,
            Array<String>::class.java,
            String::class.java
        )
        method.isAccessible = true
        val process = method.invoke(null, arrayOf("sh", "-c", command), null, null) as Process
        return process.waitFor()
    }
}