package com.adskipper.app.service

import android.accessibilityservice.AccessibilityService
import android.accessibilityservice.GestureDescription
import android.graphics.Path
import android.graphics.Rect
import android.os.Handler
import android.os.Looper
import android.view.accessibility.AccessibilityEvent
import android.view.accessibility.AccessibilityNodeInfo
import android.widget.Toast
import com.adskipper.app.data.PrefsManager
import com.adskipper.app.data.RuleManager
import com.adskipper.app.model.SkipRule
import java.util.UUID

class SkipAdAccessibilityService : AccessibilityService() {

    companion object {
        @Volatile
        var instance: SkipAdAccessibilityService? = null
            private set

        @Volatile
        var isRunning: Boolean = false
            private set

        private const val SPLASH_WINDOW_DURATION_MS = 6500L
        private const val CLICK_COOLDOWN_MS = 1200L
        private const val MAX_SKIP_TEXT_LENGTH = 12

        private val EXCLUDE_KEYWORDS = listOf(
            "跳过此步", "跳过引导", "跳过登录", "跳过绑定", "跳过验证", "跳过更新"
        )

        private val GENERIC_SKIP_REGEXES = listOf(
            Regex("^跳过(\\s*广告)?$"),
            Regex("^\\d+\\s*[sS秒]?\\s*跳过(\\s*广告)?$"),
            Regex("^跳过(\\s*广告)?\\s*\\(?\\d+\\s*[sS秒]?\\)?$"),
            Regex("^[Ss]kip(\\s*[Aa]d)?$"),
            Regex("^[Ss]kip\\s*\\(?\\d+s?\\)?$"),
            Regex("^关闭广告$")
        )

        private val IGNORED_PACKAGES = setOf(
            "com.adskipper.app",
            "com.android.systemui",
            "com.android.settings",
            "com.miui.home",
            "com.huawei.android.launcher",
            "com.oppo.launcher",
            "com.bbk.launcher2",
            "com.sec.android.app.launcher",
            "com.google.android.apps.nexuslauncher"
        )
    }

    private val mainHandler = Handler(Looper.getMainLooper())
    private var currentPackage: String = ""
    private var packageEnteredAt: Long = 0L
    private var lastClickTime: Long = 0L

    override fun onServiceConnected() {
        super.onServiceConnected()
        instance = this
        isRunning = true
        if (PrefsManager.isKeepAliveEnabled) {
            KeepAliveService.start(this)
        }
    }

    override fun onDestroy() {
        isRunning = false
        instance = null
        super.onDestroy()
    }

    override fun onInterrupt() {}

    override fun onAccessibilityEvent(event: AccessibilityEvent?) {
        event ?: return
        val pkg = event.packageName?.toString() ?: return
        if (pkg in IGNORED_PACKAGES) return

        val now = System.currentTimeMillis()
        if (event.eventType == AccessibilityEvent.TYPE_WINDOW_STATE_CHANGED && pkg != currentPackage) {
            currentPackage = pkg
            packageEnteredAt = now
        }

        if (now - packageEnteredAt > SPLASH_WINDOW_DURATION_MS) return
        if (now - lastClickTime < CLICK_COOLDOWN_MS) return

        val root = rootInActiveWindow ?: return
        val rule = RuleManager.findRuleForPackage(pkg)

        if (rule == null && !PrefsManager.isGenericMatchEnabled) {
            root.recycle()
            return
        }

        try {
            val matchedNode = findSkipNode(root, rule)
            if (matchedNode != null) {
                val label = matchedNode.text?.toString()
                    ?: matchedNode.contentDescription?.toString()
                    ?: matchedNode.viewIdResourceName
                    ?: "广告跳过控件"

                if (performSkipClick(matchedNode)) {
                    onSkipSuccess(pkg, label)
                }
                matchedNode.recycle()
            } else if (rule != null && rule.clickXRatio in 0f..1f && rule.clickYRatio in 0f..1f) {
                val dm = resources.displayMetrics
                if (dispatchTap(dm.widthPixels * rule.clickXRatio, dm.heightPixels * rule.clickYRatio)) {
                    onSkipSuccess(pkg, "坐标规则")
                }
            }
        } finally {
            root.recycle()
        }
    }

    /**
     * 供悬浮窗调用：采集当前前台窗口中疑似“跳过”或位于右上/右下角的控件，自动生成规则
     */
    fun captureCurrentSkipCandidate(): SkipRule? {
        val root = rootInActiveWindow ?: return null
        val pkg = root.packageName?.toString()
        if (pkg.isNullOrBlank() || pkg in IGNORED_PACKAGES) {
            root.recycle()
            return null
        }

        try {
            val dm = resources.displayMetrics
            val allNodes = mutableListOf<AccessibilityNodeInfo>()
            collectNodes(root, allNodes)

            // 优先找包含跳过字样的节点，其次找右上角可点击小控件
            val best = allNodes.firstOrNull { isValidGenericSkipNode(it) }
                ?: allNodes.firstOrNull { node ->
                    if (!node.isVisibleToUser || !node.isClickable) return@firstOrNull false
                    val r = Rect()
                    node.getBoundsInScreen(r)
                    r.right > dm.widthPixels * 0.55f && r.top < dm.heightPixels * 0.25f && r.width() in 30..450
                }

            val rect = Rect()
            best?.getBoundsInScreen(rect)
            val viewId = best?.viewIdResourceName
            val text = best?.text?.toString()?.trim()?.takeIf { it.isNotEmpty() }

            val rule = SkipRule(
                id = "picked_${UUID.randomUUID().toString().take(8)}",
                appName = resolveAppLabel(pkg),
                packageName = pkg,
                keywords = if (text != null) listOf(text, "跳过") else listOf("跳过", "跳过广告"),
                viewIds = if (!viewId.isNullOrBlank()) listOf(viewId) else emptyList(),
                clickXRatio = if (rect.width() > 0) rect.exactCenterX() / dm.widthPixels else -1f,
                clickYRatio = if (rect.height() > 0) rect.exactCenterY() / dm.heightPixels else -1f,
                enabled = true
            )
            RuleManager.addOrUpdateRule(rule)
            allNodes.forEach { it.recycle() }
            return rule
        } finally {
            root.recycle()
        }
    }

    private fun collectNodes(node: AccessibilityNodeInfo, out: MutableList<AccessibilityNodeInfo>) {
        out.add(AccessibilityNodeInfo.obtain(node))
        for (i in 0 until node.childCount) {
            val child = node.getChild(i) ?: continue
            collectNodes(child, out)
            child.recycle()
        }
    }

    private fun resolveAppLabel(pkg: String): String {
        return runCatching {
            val appInfo = packageManager.getApplicationInfo(pkg, 0)
            packageManager.getApplicationLabel(appInfo).toString()
        }.getOrDefault(pkg)
    }

    private fun onSkipSuccess(pkg: String, label: String) {
        lastClickTime = System.currentTimeMillis()
        PrefsManager.recordSkip(pkg, label.take(20))
        if (PrefsManager.isShowToastEnabled) {
            mainHandler.post {
                Toast.makeText(applicationContext, "已自动跳过广告", Toast.LENGTH_SHORT).show()
            }
        }
    }

    private fun findSkipNode(root: AccessibilityNodeInfo, rule: SkipRule?): AccessibilityNodeInfo? {
        if (rule != null && rule.viewIds.isNotEmpty()) {
            for (viewId in rule.viewIds) {
                val nodes = root.findAccessibilityNodeInfosByViewId(viewId)
                if (!nodes.isNullOrEmpty()) {
                    val target = nodes.first()
                    for (i in 1 until nodes.size) nodes[i].recycle()
                    return target
                }
            }
        }

        if (rule != null && rule.keywords.isNotEmpty()) {
            for (kw in rule.keywords) {
                val nodes = root.findAccessibilityNodeInfosByText(kw)
                if (!nodes.isNullOrEmpty()) {
                    for (node in nodes) {
                        if (isValidSkipCandidate(node, kw)) {
                            nodes.filter { it != node }.forEach { it.recycle() }
                            return node
                        }
                        node.recycle()
                    }
                }
            }
        }

        if (PrefsManager.isGenericMatchEnabled) {
            for (seed in listOf("跳过", "Skip", "skip", "关闭广告")) {
                val nodes = root.findAccessibilityNodeInfosByText(seed)
                if (!nodes.isNullOrEmpty()) {
                    for (node in nodes) {
                        if (isValidGenericSkipNode(node)) {
                            nodes.filter { it != node }.forEach { it.recycle() }
                            return node
                        }
                        node.recycle()
                    }
                }
            }
        }

        return null
    }

    private fun isValidSkipCandidate(node: AccessibilityNodeInfo, keyword: String): Boolean {
        if (!node.isVisibleToUser) return false
        val text = (node.text?.toString() ?: node.contentDescription?.toString() ?: "").trim()
        if (text.isEmpty() || text.length > MAX_SKIP_TEXT_LENGTH) return false
        if (EXCLUDE_KEYWORDS.any { text.contains(it) }) return false
        return text.contains(keyword, ignoreCase = true)
    }

    private fun isValidGenericSkipNode(node: AccessibilityNodeInfo): Boolean {
        if (!node.isVisibleToUser) return false
        val text = (node.text?.toString() ?: node.contentDescription?.toString() ?: "").trim()
        if (text.isEmpty() || text.length > MAX_SKIP_TEXT_LENGTH) return false
        if (EXCLUDE_KEYWORDS.any { text.contains(it) }) return false
        return GENERIC_SKIP_REGEXES.any { it.matches(text) }
    }

    private fun performSkipClick(node: AccessibilityNodeInfo): Boolean {
        var current: AccessibilityNodeInfo? = AccessibilityNodeInfo.obtain(node)
        var depth = 0
        while (current != null && depth < 4) {
            if (current.isClickable && current.performAction(AccessibilityNodeInfo.ACTION_CLICK)) {
                current.recycle()
                return true
            }
            val parent = current.parent
            current.recycle()
            current = parent
            depth++
        }
        current?.recycle()

        val rect = Rect()
        node.getBoundsInScreen(rect)
        if (rect.width() <= 0 || rect.height() <= 0) return false
        return dispatchTap(rect.exactCenterX(), rect.exactCenterY())
    }

    private fun dispatchTap(x: Float, y: Float): Boolean {
        val path = Path().apply { moveTo(x, y) }
        val gesture = GestureDescription.Builder()
            .addStroke(GestureDescription.StrokeDescription(path, 0L, 60L))
            .build()
        return dispatchGesture(gesture, null, null)
    }
}
