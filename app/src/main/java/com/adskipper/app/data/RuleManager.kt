package com.adskipper.app.data

import android.content.Context
import com.adskipper.app.model.SkipRule
import org.json.JSONArray
import org.json.JSONObject
import java.util.concurrent.CopyOnWriteArrayList

object RuleManager {
    private val rules = CopyOnWriteArrayList<SkipRule>()
    private lateinit var appContext: Context

    fun init(context: Context) {
        appContext = context.applicationContext
        loadRules()
    }

    fun loadRules() {
        val jsonStr = PrefsManager.customRulesJson
            ?: appContext.assets.open("default_rules.json").bufferedReader().use { it.readText() }
        parseAndSet(jsonStr)
    }

    fun resetToDefault() {
        PrefsManager.customRulesJson = null
        loadRules()
    }

    fun getAllRules(): List<SkipRule> = rules.toList()

    fun findRuleForPackage(packageName: String): SkipRule? {
        return rules.firstOrNull { it.enabled && it.packageName == packageName }
    }

    fun addOrUpdateRule(rule: SkipRule) {
        val idx = rules.indexOfFirst { it.id == rule.id || it.packageName == rule.packageName }
        if (idx >= 0) {
            rules[idx] = rule
        } else {
            rules.add(0, rule)
        }
        saveRules()
    }

    fun toggleRule(ruleId: String, enabled: Boolean) {
        val target = rules.firstOrNull { it.id == ruleId } ?: return
        target.enabled = enabled
        saveRules()
    }

    fun exportRulesJson(): String {
        val arr = JSONArray()
        rules.forEach { rule ->
            arr.put(JSONObject().apply {
                put("id", rule.id)
                put("appName", rule.appName)
                put("packageName", rule.packageName)
                put("keywords", JSONArray(rule.keywords))
                put("viewIds", JSONArray(rule.viewIds))
                put("clickXRatio", rule.clickXRatio.toDouble())
                put("clickYRatio", rule.clickYRatio.toDouble())
                put("enabled", rule.enabled)
            })
        }
        return arr.toString(2)
    }

    fun importRulesJson(jsonStr: String): Int {
        val arr = JSONArray(jsonStr)
        val parsed = parseArray(arr)
        if (parsed.isEmpty()) return 0
        parsed.forEach { addOrUpdateRule(it) }
        return parsed.size
    }

    private fun parseAndSet(jsonStr: String) {
        val parsed = parseArray(JSONArray(jsonStr))
        rules.clear()
        rules.addAll(parsed)
    }

    private fun parseArray(arr: JSONArray): List<SkipRule> {
        val parsed = mutableListOf<SkipRule>()
        for (i in 0 until arr.length()) {
            val obj = arr.getJSONObject(i)
            parsed.add(
                SkipRule(
                    id = obj.optString("id", "rule_$i"),
                    appName = obj.optString("appName", "未知应用"),
                    packageName = obj.optString("packageName", ""),
                    keywords = obj.optJSONArray("keywords").toStringList(),
                    viewIds = obj.optJSONArray("viewIds").toStringList(),
                    clickXRatio = obj.optDouble("clickXRatio", -1.0).toFloat(),
                    clickYRatio = obj.optDouble("clickYRatio", -1.0).toFloat(),
                    enabled = obj.optBoolean("enabled", true)
                )
            )
        }
        return parsed
    }

    private fun saveRules() {
        PrefsManager.customRulesJson = exportRulesJson()
    }

    private fun JSONArray?.toStringList(): List<String> {
        if (this == null) return emptyList()
        val list = mutableListOf<String>()
        for (i in 0 until length()) {
            val item = optString(i).trim()
            if (item.isNotEmpty()) list.add(item)
        }
        return list
    }
}
