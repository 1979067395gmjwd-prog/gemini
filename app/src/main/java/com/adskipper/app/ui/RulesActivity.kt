package com.adskipper.app.ui

import android.os.Bundle
import android.view.LayoutInflater
import android.view.ViewGroup
import android.widget.Toast
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AppCompatActivity
import androidx.recyclerview.widget.LinearLayoutManager
import androidx.recyclerview.widget.RecyclerView
import com.adskipper.app.data.RuleManager
import com.adskipper.app.databinding.ActivityRulesBinding
import com.adskipper.app.databinding.DialogAddRuleBinding
import com.adskipper.app.databinding.ItemRuleBinding
import com.adskipper.app.model.SkipRule
import com.google.android.material.dialog.MaterialAlertDialogBuilder
import java.util.UUID

class RulesActivity : AppCompatActivity() {

    private lateinit var binding: ActivityRulesBinding
    private lateinit var adapter: RulesAdapter

    private val exportLauncher = registerForActivityResult(
        ActivityResultContracts.CreateDocument("application/json")
    ) { uri ->
        uri ?: return@registerForActivityResult
        runCatching {
            contentResolver.openOutputStream(uri)?.use { out ->
                out.write(RuleManager.exportRulesJson().toByteArray(Charsets.UTF_8))
            }
            Toast.makeText(this, "规则已导出为 JSON", Toast.LENGTH_SHORT).show()
        }.onFailure {
            Toast.makeText(this, "导出失败: ${it.message}", Toast.LENGTH_SHORT).show()
        }
    }

    private val importLauncher = registerForActivityResult(
        ActivityResultContracts.OpenDocument()
    ) { uri ->
        uri ?: return@registerForActivityResult
        runCatching {
            val json = contentResolver.openInputStream(uri)?.bufferedReader()?.use { it.readText() } ?: ""
            val count = RuleManager.importRulesJson(json)
            adapter.submitList(RuleManager.getAllRules())
            Toast.makeText(this, "成功导入 $count 条规则", Toast.LENGTH_SHORT).show()
        }.onFailure {
            Toast.makeText(this, "导入失败，请检查 JSON 格式", Toast.LENGTH_SHORT).show()
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        binding = ActivityRulesBinding.inflate(layoutInflater)
        setContentView(binding.root)

        binding.toolbar.setNavigationOnClickListener { finish() }

        adapter = RulesAdapter(RuleManager.getAllRules()) { rule, enabled ->
            RuleManager.toggleRule(rule.id, enabled)
        }
        binding.recyclerRules.layoutManager = LinearLayoutManager(this)
        binding.recyclerRules.adapter = adapter

        binding.btnAddRule.setOnClickListener { showAddRuleDialog() }
        binding.btnExportJson.setOnClickListener { exportLauncher.launch("adskipper_rules.json") }
        binding.btnImportJson.setOnClickListener { importLauncher.launch(arrayOf("application/json", "text/plain")) }
        binding.btnResetRules.setOnClickListener {
            RuleManager.resetToDefault()
            adapter.submitList(RuleManager.getAllRules())
            Toast.makeText(this, "已恢复默认规则", Toast.LENGTH_SHORT).show()
        }
    }

    private fun showAddRuleDialog() {
        val dialogBinding = DialogAddRuleBinding.inflate(LayoutInflater.from(this))
        MaterialAlertDialogBuilder(this)
            .setTitle("新增自定义跳过规则")
            .setView(dialogBinding.root)
            .setPositiveButton("保存") { _, _ ->
                val appName = dialogBinding.etAppName.text?.toString()?.trim().orEmpty()
                val pkg = dialogBinding.etPackageName.text?.toString()?.trim().orEmpty()
                val keywords = dialogBinding.etKeywords.text?.toString()
                    ?.split(",")?.map { it.trim() }?.filter { it.isNotEmpty() }
                    ?: listOf("跳过", "跳过广告")
                val viewIds = dialogBinding.etViewIds.text?.toString()
                    ?.split(",")?.map { it.trim() }?.filter { it.isNotEmpty() }
                    ?: emptyList()

                if (appName.isEmpty() || pkg.isEmpty()) {
                    Toast.makeText(this, "软件名称和包名不能为空", Toast.LENGTH_SHORT).show()
                    return@setPositiveButton
                }

                val newRule = SkipRule(
                    id = "custom_${UUID.randomUUID().toString().take(8)}",
                    appName = appName,
                    packageName = pkg,
                    keywords = keywords,
                    viewIds = viewIds,
                    enabled = true
                )
                RuleManager.addOrUpdateRule(newRule)
                adapter.submitList(RuleManager.getAllRules())
            }
            .setNegativeButton("取消", null)
            .show()
    }

    private class RulesAdapter(
        private var items: List<SkipRule>,
        private val onToggle: (SkipRule, Boolean) -> Unit
    ) : RecyclerView.Adapter<RulesAdapter.RuleViewHolder>() {

        fun submitList(newItems: List<SkipRule>) {
            items = newItems
            notifyDataSetChanged()
        }

        override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): RuleViewHolder {
            val itemBinding = ItemRuleBinding.inflate(
                LayoutInflater.from(parent.context), parent, false
            )
            return RuleViewHolder(itemBinding)
        }

        override fun onBindViewHolder(holder: RuleViewHolder, position: Int) {
            holder.bind(items[position], onToggle)
        }

        override fun getItemCount(): Int = items.size

        class RuleViewHolder(private val b: ItemRuleBinding) : RecyclerView.ViewHolder(b.root) {
            fun bind(rule: SkipRule, onToggle: (SkipRule, Boolean) -> Unit) {
                b.tvAppName.text = rule.appName
                b.tvPackageName.text = rule.packageName
                val idInfo = if (rule.viewIds.isNotEmpty()) " · ID ${rule.viewIds.size}个" else ""
                val coordInfo = if (rule.clickXRatio >= 0f) " · 已绑坐标" else ""
                b.tvRuleDetail.text = "关键字: ${rule.keywords.joinToString("/")}$idInfo$coordInfo"
                b.switchRuleEnabled.setOnCheckedChangeListener(null)
                b.switchRuleEnabled.isChecked = rule.enabled
                b.switchRuleEnabled.setOnCheckedChangeListener { _, isChecked ->
                    onToggle(rule, isChecked)
                }
            }
        }
    }
}
