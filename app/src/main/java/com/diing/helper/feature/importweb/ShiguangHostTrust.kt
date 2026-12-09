package com.diing.helper.feature.importweb

import java.net.URI

/**
 * JS Bridge 对所有 frame 可见，只接受当前学校入口及其子域发来的消息。
 *
 * 同一个学校的统一认证、教务、VPN 通常是不同子域（authserver.xxx.edu.cn、
 * jwxt.xxx.edu.cn），所以按可注册域名比较；不把整个 edu.cn 放进来，避免
 * 任意第三方教育站点调用本机 Bridge。
 */
object ShiguangHostTrust {

    fun isTrusted(currentUrl: String?, vararg entryUrls: String?): Boolean {
        val host = hostOf(currentUrl) ?: return false
        return entryUrls.filterNotNull().any { entry ->
            val entryHost = hostOf(entry) ?: return@any false
            host == entryHost || host.endsWith("." + registrableDomain(entryHost))
        }
    }

    internal fun hostOf(url: String?): String? {
        val text = url?.trim().orEmpty()
        if (text.isEmpty() || text == "about:blank") return null
        return runCatching { URI(text).host?.lowercase()?.trimEnd('.') }
            .getOrNull()
            ?.takeIf { it.isNotBlank() }
    }

    /**
     * 取可注册域名：
     * - jwxt.gxtcmu.edu.cn -> gxtcmu.edu.cn
     * - wfw.gdou.edu.cn -> gdou.edu.cn
     * - hdjw.hnu.edu.cn -> hnu.edu.cn
     * - 普通域名 a.b.example.com -> example.com
     * IP 地址原样返回，只允许完全相等。
     */
    internal fun registrableDomain(host: String): String {
        val h = host.lowercase().trimEnd('.')
        if (h.matches(Regex("^\\d{1,3}(\\.\\d{1,3}){3}$"))) return h
        val parts = h.split('.').filter { it.isNotBlank() }
        if (parts.size <= 2) return h
        val lastTwo = parts.takeLast(2).joinToString(".")
        val secondLevel = parts[parts.size - 2]
        val multiPartSuffixes = setOf("edu", "gov", "org", "com", "net", "ac")
        return if (secondLevel in multiPartSuffixes && parts.size >= 3) {
            parts.takeLast(3).joinToString(".")
        } else {
            lastTwo
        }
    }
}
