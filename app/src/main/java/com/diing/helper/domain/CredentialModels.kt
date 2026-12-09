package com.diing.helper.domain

import java.net.URI

/** 两个登录场景必须各自保存独立的登录记忆。 */
enum class CredentialScene(val key: String, val label: String, val source: String) {
    IMPORT("import", "导入课表", "import"),
    EMPTY_CLASSROOM("empty_classroom", "空闲教室", "empty_classroom");

    companion object {
        fun fromKey(key: String): CredentialScene? = entries.firstOrNull { it.key == key }
    }
}

enum class PasswordSource(val key: String, val label: String) {
    MANUAL("manual", "手动添加"),
    IMPORT("import", "导入课表"),
    EMPTY_CLASSROOM("empty_classroom", "空闲教室");

    companion object {
        fun fromKey(key: String): PasswordSource =
            entries.firstOrNull { it.key == key } ?: MANUAL
    }
}

/** 列表只携带元信息，密码密文在需要查看/复制/填充时才解密。 */
data class PasswordMeta(
    val id: String,
    val siteName: String,
    val url: String,
    val domain: String,
    val account: String,
    val note: String,
    val source: String,
    val createdAt: Long,
    val updatedAt: Long
)

/** 只在用户主动查看、复制或填充时短暂存在于内存。 */
data class PasswordRecord(
    val id: String,
    val siteName: String,
    val url: String,
    val domain: String,
    val account: String,
    val password: String,
    val note: String,
    val source: String,
    val createdAt: Long,
    val updatedAt: Long,
    val decryptFailed: Boolean = false
)

data class LoginMemory(
    val scene: String,
    val enabled: Boolean,
    val siteName: String,
    val url: String,
    val domain: String,
    val account: String,
    val passwordEntryId: String?,
    val updatedAt: Long
)

data class SiteIdentity(
    val url: String,
    val domain: String,
    val siteName: String,
    val isLoginPage: Boolean
)

object CredentialSites {
    const val GXTCMU_AUTH_HOST = "authserver.gxtcmu.edu.cn"
    const val GXTCMU_JWXT_HOST = "jwxt.gxtcmu.edu.cn"
    const val GXTCMU_EHALL_HOST = "ehall.gxtcmu.edu.cn"
    const val GXTCMU_AUTH_NAME = "广西中医药大学统一身份认证"
    const val GXTCMU_JWXT_NAME = "广西中医药大学教务系统"

    fun hostOf(url: String): String {
        val raw = url.trim()
        if (raw.isBlank()) return ""
        val candidate = if ("://" in raw) raw else "https://$raw"
        return runCatching {
            URI(candidate).host?.lowercase()?.removeSuffix(".").orEmpty()
        }.getOrDefault("")
    }

    fun normalizeUrl(url: String): String = url.trim()

    fun siteNameFor(url: String, hint: String): String {
        val host = hostOf(url)
        return when {
            host == GXTCMU_AUTH_HOST -> GXTCMU_AUTH_NAME
            host == GXTCMU_JWXT_HOST -> GXTCMU_JWXT_NAME
            host == GXTCMU_EHALL_HOST -> "广西中医药大学网上办事大厅"
            hint.isNotBlank() -> hint.trim()
            host.isNotBlank() -> host
            else -> "网站账号"
        }
    }

    fun resolve(url: String, scene: CredentialScene, siteNameHint: String): SiteIdentity {
        val normalized = normalizeUrl(url)
        val host = hostOf(normalized)
        return SiteIdentity(
            url = normalized,
            domain = host,
            siteName = siteNameFor(normalized, siteNameHint),
            isLoginPage = isLoginPage(normalized, host)
        )
    }

    fun isLoginPage(url: String, host: String = hostOf(url)): Boolean {
        if (url.isBlank() || host.isBlank()) return false
        if (host == GXTCMU_AUTH_HOST) return true
        // ehall 的 /login 只是门户路由，真正的账号密码表单在 authserver。
        if (host == GXTCMU_EHALL_HOST) return false
        val lower = url.lowercase()
        val path = runCatching { URI(if ("://" in url) url else "https://$url").path.orEmpty() }
            .getOrDefault("")
            .lowercase()
        if (host == GXTCMU_JWXT_HOST &&
            (path.contains("/sso/") || path.contains("jziotlogin"))
        ) return false
        return path.contains("login") ||
            path.contains("authserver") ||
            path.contains("/cas/") ||
            lower.contains("service=") && (path.contains("sso") || path.contains("auth"))
    }

    fun isSuccessPage(url: String, scene: CredentialScene): Boolean {
        val host = hostOf(url)
        if (host.isBlank() || isLoginPage(url, host)) return false
        return when (scene) {
            CredentialScene.EMPTY_CLASSROOM ->
                url.contains("cdjy_cxKxcdlb.html", ignoreCase = true)
            CredentialScene.IMPORT ->
                host != GXTCMU_AUTH_HOST && host != GXTCMU_EHALL_HOST
        }
    }

    fun domainMatches(savedDomain: String, currentHost: String): Boolean {
        val saved = savedDomain.trim().lowercase().removeSuffix(".")
        val current = currentHost.trim().lowercase().removeSuffix(".")
        if (saved.isBlank() || current.isBlank()) return false
        return current == saved || current.endsWith(".$saved")
    }

    /** 同一个学校登录体系的域名：统一认证、教务系统、办事大厅共用一套账号。 */
    private val GXTCMU_LOGIN_FAMILY = setOf(
        GXTCMU_AUTH_HOST,
        GXTCMU_JWXT_HOST,
        GXTCMU_EHALL_HOST
    )

    /**
     * 判断两条记录是不是同一个登录站点。
     * 学校里统一认证和教务系统是同一个账号，导入课表与空闲教室要能共用一条记录，
     * 所以这三个域名视为同一站点；其他学校仍按域名严格匹配。
     */
    fun sameLoginSite(savedDomain: String, currentHost: String): Boolean {
        val saved = savedDomain.trim().lowercase().removeSuffix(".")
        val current = currentHost.trim().lowercase().removeSuffix(".")
        if (saved.isBlank() || current.isBlank()) return false
        if (domainMatches(saved, current) || domainMatches(current, saved)) return true
        return saved in GXTCMU_LOGIN_FAMILY && current in GXTCMU_LOGIN_FAMILY
    }
}
