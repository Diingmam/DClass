package com.diing.helper.domain

/** 主题三态：system / light / dark */
object ThemeModeResolver {
    fun isDark(mode: String, systemDark: Boolean): Boolean = when (mode) {
        "dark" -> true
        "light" -> false
        else -> systemDark
    }

    fun label(mode: String): String = when (mode) {
        "dark" -> "深色"
        "light" -> "浅色"
        else -> "跟随系统"
    }
}

/** 地址栏输入补全协议，避免把 "ehall.gxtcmu.edu.cn" 当搜索词 */
object ImportUrl {
    fun normalize(raw: String): String {
        val t = raw.trim()
        if (t.isEmpty()) return ""
        return if (t.startsWith("http://") || t.startsWith("https://")) t else "https://$t"
    }

    /** 只比较主机名，路径不同也算同一所学校 */
    fun hostOf(url: String): String {
        val t = normalize(url)
        if (t.isEmpty()) return ""
        val noScheme = t.substringAfter("://", t)
        return noScheme.substringBefore('/').substringBefore('?').lowercase()
    }

    /**
     * 进某所学校时地址栏该显示什么。
     * 上一次浏览的地址属于另一所学校时必须丢掉，否则会带着上一所学校的页面进来
     * ——v1.5 就是这里出的错：进了广西中医药大学再进湖南大学，加载的还是广西的页面。
     */
    fun initialAddress(schoolUrl: String, cachedAddress: String): String {
        val target = normalize(schoolUrl)
        if (target.isEmpty()) return ""
        val cached = normalize(cachedAddress)
        if (cached.isEmpty()) return target
        return if (hostOf(cached) == hostOf(target)) cached else target
    }
}

/** 背景图/背景色只作用于课程表页；深色主题下不再使用浅色预设，避免白底白字 */
object BackgroundRules {
    fun useScheduleImage(route: String?, hasImage: Boolean): Boolean =
        route == "schedule" && hasImage

    fun useScheduleColor(route: String?, dark: Boolean): Boolean =
        route == "schedule" && !dark
}
