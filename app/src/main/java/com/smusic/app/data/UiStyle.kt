package com.smusic.app.data

/** 界面风格（皮肤）。不同风格提供各自的版式、配色与材质。 */
enum class UiStyle(val key: String, val label: String, val desc: String, val tag: String) {
    MATERIAL("material", "Material 3", "Material You 动态取色 · M3 配色与组件", "默认"),
    MIUIX("miuix", "MIUIX", "HyperOS / Miuix · 16dp 卡片、通栏底栏与大标题", "浅色"),
    COUI("coui", "COUI", "ColorOS 17 · 24dp 卡片、分组分隔线与胶囊底栏", "浅色"),
    LIQUID("liquid", "液态玻璃", "Liquid Glass · 深色通透材质、真实背景模糊与可滑动底栏", "深色");

    companion object {
        fun of(key: String?): UiStyle = when (key) {
            "material" -> MATERIAL
            "miuix" -> MIUIX
            "coui" -> COUI
            "liquid" -> LIQUID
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
