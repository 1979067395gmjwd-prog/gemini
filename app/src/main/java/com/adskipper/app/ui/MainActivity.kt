package com.adskipper.app.ui

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.content.res.ColorStateList
import android.os.Build
import android.os.Bundle
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AppCompatActivity
import androidx.core.content.ContextCompat
import com.adskipper.app.R
import com.adskipper.app.data.PrefsManager
import com.adskipper.app.databinding.ActivityMainBinding
import com.adskipper.app.service.FloatingPickerService
import com.adskipper.app.service.KeepAliveService
import com.adskipper.app.util.KeepAliveHelper

class MainActivity : AppCompatActivity() {

    private lateinit var binding: ActivityMainBinding

    private val notificationPermissionLauncher = registerForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted && PrefsManager.isKeepAliveEnabled) {
            KeepAliveService.start(this)
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        binding = ActivityMainBinding.inflate(layoutInflater)
        setContentView(binding.root)

        setupListeners()
        requestNotificationPermissionIfNeeded()

        if (PrefsManager.isKeepAliveEnabled) {
            KeepAliveService.start(this)
        }
        KeepAliveHelper.setExcludeFromRecents(this, PrefsManager.isExcludeRecents)
    }

    override fun onResume() {
        super.onResume()
        refreshStatus()
    }

    private fun setupListeners() {
        binding.btnToggleAccessibility.setOnClickListener {
            KeepAliveHelper.openAccessibilitySettings(this)
        }

        binding.btnFloatingPicker.setOnClickListener {
            if (KeepAliveHelper.canDrawOverlays(this)) {
                FloatingPickerService.start(this)
            } else {
                KeepAliveHelper.requestOverlayPermission(this)
            }
        }

        binding.btnOpenRules.setOnClickListener {
            startActivity(Intent(this, RulesActivity::class.java))
        }

        binding.switchKeepAlive.setOnCheckedChangeListener { _, isChecked ->
            PrefsManager.isKeepAliveEnabled = isChecked
            if (isChecked) {
                requestNotificationPermissionIfNeeded()
                KeepAliveService.start(this)
            } else {
                KeepAliveService.stop(this)
            }
            refreshStatus()
        }

        binding.btnBatteryOptimize.setOnClickListener {
            KeepAliveHelper.requestIgnoreBatteryOptimizations(this)
        }

        binding.btnAutoStart.setOnClickListener {
            KeepAliveHelper.openVendorAutoStartSettings(this)
        }

        binding.switchExcludeRecents.setOnCheckedChangeListener { _, isChecked ->
            PrefsManager.isExcludeRecents = isChecked
            KeepAliveHelper.setExcludeFromRecents(this, isChecked)
        }

        binding.switchGenericMatch.setOnCheckedChangeListener { _, isChecked ->
            PrefsManager.isGenericMatchEnabled = isChecked
        }

        binding.switchShowToast.setOnCheckedChangeListener { _, isChecked ->
            PrefsManager.isShowToastEnabled = isChecked
        }
    }

    private fun refreshStatus() {
        val accEnabled = KeepAliveHelper.isAccessibilityEnabled(this)
        if (accEnabled) {
            binding.tvStatusPill.text = "守护中"
            binding.tvStatusPill.setTextColor(ContextCompat.getColor(this, R.color.status_ok))
            binding.tvStatusPill.backgroundTintList = ColorStateList.valueOf(
                ContextCompat.getColor(this, R.color.status_ok_bg)
            )
            binding.tvMainStatus.text = "开屏广告跳过运行中"
            binding.btnToggleAccessibility.text = "管理无障碍权限"
        } else {
            binding.tvStatusPill.text = "未激活"
            binding.tvStatusPill.setTextColor(ContextCompat.getColor(this, R.color.status_err))
            binding.tvStatusPill.backgroundTintList = ColorStateList.valueOf(
                ContextCompat.getColor(this, R.color.status_err_bg)
            )
            binding.tvMainStatus.text = "无障碍服务未开启"
            binding.btnToggleAccessibility.text = "开启无障碍服务"
        }

        binding.tvSkipStats.text = "累计已跳过开屏广告 ${PrefsManager.skipCount} 次"

        binding.switchKeepAlive.isChecked = PrefsManager.isKeepAliveEnabled
        binding.switchExcludeRecents.isChecked = PrefsManager.isExcludeRecents
        binding.switchGenericMatch.isChecked = PrefsManager.isGenericMatchEnabled
        binding.switchShowToast.isChecked = PrefsManager.isShowToastEnabled

        val batteryOk = KeepAliveHelper.isIgnoringBatteryOptimizations(this)
        if (batteryOk) {
            binding.tvBatteryStatus.text = "已加入白名单（无限制）"
            binding.tvBatteryStatus.setTextColor(ContextCompat.getColor(this, R.color.status_ok))
            binding.btnBatteryOptimize.text = "已开启"
            binding.btnBatteryOptimize.isEnabled = false
        } else {
            binding.tvBatteryStatus.text = "未加入白名单（建议开启）"
            binding.tvBatteryStatus.setTextColor(ContextCompat.getColor(this, R.color.status_warn))
            binding.btnBatteryOptimize.text = "去开启"
            binding.btnBatteryOptimize.isEnabled = true
        }

        binding.tvVendorHint.text = "设备：${KeepAliveHelper.getDeviceManufacturerLabel()}"

        val logs = PrefsManager.getRecentLogs()
        binding.tvRecentLogs.text = if (logs.isEmpty()) "暂无跳过记录" else logs.joinToString("\n")
    }

    private fun requestNotificationPermissionIfNeeded() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            if (ContextCompat.checkSelfPermission(this, Manifest.permission.POST_NOTIFICATIONS)
                != PackageManager.PERMISSION_GRANTED
            ) {
                notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
            }
        }
    }
}
