package com.harshjais369.bgmibooster

import android.content.pm.ApplicationInfo
import android.content.pm.PackageManager
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.ImageView
import android.widget.TextView
import androidx.recyclerview.widget.RecyclerView
import com.google.android.material.switchmaterial.SwitchMaterial

class WhitelistAdapter(
    private val appList: List<ApplicationInfo>,
    private val packageManager: PackageManager,
    private val whitelistedPackages: MutableSet<String>
) : RecyclerView.Adapter<WhitelistAdapter.ViewHolder>() {

    class ViewHolder(view: View) : RecyclerView.ViewHolder(view) {
        val ivIcon: ImageView = view.findViewById(R.id.ivAppIcon)
        val tvName: TextView = view.findViewById(R.id.tvAppName)
        val tvPackage: TextView = view.findViewById(R.id.tvAppPackage)
        val switch: SwitchMaterial = view.findViewById(R.id.switchWhitelist)
    }

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): ViewHolder {
        val view = LayoutInflater.from(parent.context)
            .inflate(R.layout.item_whitelist_app, parent, false)
        return ViewHolder(view)
    }

    override fun onBindViewHolder(holder: ViewHolder, position: Int) {
        val appInfo = appList[position]
        
        holder.tvName.text = appInfo.loadLabel(packageManager)
        holder.tvPackage.text = appInfo.packageName
        holder.ivIcon.setImageDrawable(appInfo.loadIcon(packageManager))
        
        // Remove previous listener to avoid recycling bugs
        holder.switch.setOnCheckedChangeListener(null)
        holder.switch.isChecked = whitelistedPackages.contains(appInfo.packageName)
        
        holder.switch.setOnCheckedChangeListener { _, isChecked ->
            if (isChecked) {
                whitelistedPackages.add(appInfo.packageName)
            } else {
                whitelistedPackages.remove(appInfo.packageName)
            }
        }
        
        holder.itemView.setOnClickListener {
            holder.switch.isChecked = !holder.switch.isChecked
        }
    }

    override fun getItemCount() = appList.size
    
    fun getWhitelist(): Set<String> {
        return whitelistedPackages
    }

    fun selectAll() {
        appList.forEach { appInfo ->
            whitelistedPackages.add(appInfo.packageName)
        }
        notifyDataSetChanged()
    }

    fun unselectAll() {
        whitelistedPackages.clear()
        notifyDataSetChanged()
    }
}