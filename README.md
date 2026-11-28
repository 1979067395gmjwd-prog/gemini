# 净界跳广告（AdSkipper Android）

极简高颜值、纯本地运行的 Android 开屏广告自动跳过工具（Kotlin + Material 3），采用仿 Gemini 四芒星渐变图标与零阴影细描边极简界面，原生适配浅色/深色模式。

## 核心特性

1. **极简高级感 UI & 仿 Gemini 图标**
   - 仿 Gemini 四芒星蓝紫粉渐变 Adaptive Icon（`ic_gemini_star.xml`）。
   - 大面积留白、1dp 极细描边卡片、状态胶囊标签，原生适配 Dark Mode。
2. **开屏广告跳过引擎 (`SkipAdAccessibilityService`)**
   - 前台切换后 6.5 秒窗口期扫描，日常零额外耗电。
   - 三层匹配（View ID → 关键字 → 通用正则）+ 坐标规则兜底 + 误触词过滤。
   - 悬浮窗一键采集控件 (`FloatingPickerService`) + JSON 规则导入/导出。
3. **后台防清理保活**
   - `KeepAliveService` (`specialUse`) + `START_STICKY` + `WorkManager` 巡检 + `BootReceiver` 自启。
   - 一键忽略电池优化、直达小米/华为/荣耀/OPPO/vivo/魅族自启动与后台无限制设置。
