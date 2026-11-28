package com.adskipper.app.model

data class SkipRule(
    val id: String,
    val appName: String,
    val packageName: String,
    val keywords: List<String> = listOf("跳过", "跳过广告"),
    val viewIds: List<String> = emptyList(),
    val clickXRatio: Float = -1f,
    val clickYRatio: Float = -1f,
    var enabled: Boolean = true
)
