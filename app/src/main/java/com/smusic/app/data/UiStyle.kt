package com.smusic.app.data

/** 界面风格（皮肤）。三套风格分别基于各自真实组件库的版式、配色与组件。 */
enum class UiStyle(val key: String, val label: String, val desc: String, val tag: String) {
    MATERIAL("material", "Material 3", "Material 3 极简界面 · 中性蓝配色、动态取色与 M3 组件", "默认"),
    MIUIX("miuix", "Miuix", "Miuix 专属界面 · 整套界面由 HyperOS 组件库搭建：大标题折叠顶栏、16dp 卡片、通栏底栏与偏好项", "Miuix"),
    COUI("coui", "COUI", "COUI 专属界面 · 整套界面由 ColorOS 17 组件库搭建：24dp 卡片、CardListGroup 偏好项分组与通栏底栏", "COUI");

    companion object {
        /** 旧版本中「液态玻璃」是独立风格，现已改为可叠加在任意风格上的开关。 */
        const val LEGACY_LIQUID_KEY = "liquid"

        fun of(key: String?): UiStyle = when (key) {
            "material", LEGACY_LIQUID_KEY -> MATERIAL
            "miuix" -> MIUIX
            "coui" -> COUI
            // 已移除的 LX 风格及旧皮肤键统一回落到默认风格
            "lx", "green", "smusic", "oled", null -> DEFAULT
            else -> entries.firstOrNull { it.key == key } ?: DEFAULT
        }

        val DEFAULT: UiStyle = MATERIAL
    }
}

/** 播放地址解析策略。 */
enum class ResolveMode(val key: String, val label: String, val desc: String) {
    AUTO("auto", "智能模式", "应用内直连解析优先，失败时回退内置落雪音源"),
    SCRIPT("script", "音源脚本优先", "优先使用当前落雪音源，失败时回退直连解析"),
    DIRECT("direct", "仅直连解析", "只使用应用内直连解析与跨平台匹配");

    companion object {
        fun of(key: String?): ResolveMode = entries.firstOrNull { it.key == key } ?: AUTO
    }
}