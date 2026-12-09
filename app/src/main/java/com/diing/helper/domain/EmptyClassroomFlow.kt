package com.diing.helper.domain

import java.net.URI

/**
 * 空闲教室流程：先在同一个应用内 WebView 里登录教务系统，
 * 登录成功离开登录页后，直接把当前页面地址替换成空闲教室地址。
 * 不新开浏览器，不跨域复制 Cookie；登录页会停下来等用户，不循环跳转。
 *
 * 第三阶段：进入页面时先看应用内是否还保留教务系统的会话 Cookie。
 * 有会话就直接打开空闲教室地址（学校服务器认可就免登录，且数据是本次现取的）；
 * 没有会话才走统一认证登录页。会话失效时教务系统会自己把页面退回登录页，
 * 这里只是跟着学校的认证流程走，不伪造、不搬运任何 Cookie。
 */
object EmptyClassroomFlow {
    // 入口直接走教务系统的统一认证，一次登录就能建立教务系统会话，
    // 避免先登录门户、再被教务系统要求二次登录。
    const val AUTH_URL =
        "https://authserver.gxtcmu.edu.cn/authserver/login" +
            "?service=https%3A%2F%2Fjwxt.gxtcmu.edu.cn%2Fsso%2Fjziotlogin"
    const val TARGET_URL =
        "https://jwxt.gxtcmu.edu.cn/jwglxt/cdjy/cdjy_cxKxcdlb.html?gnmkdm=N2155&layout=default"

    private const val MAX_TARGET_ATTEMPTS = 3

    /**
     * 进入空闲教室时加载的第一个地址。
     *
     * 应用内还留着教务系统 Cookie 时直接打开空闲教室地址：
     * 学校服务器如果认可这个会话，就不会再要求输入账号密码和验证码，
     * 而且这个地址每次都是重新请求，拿到的是当前最新数据。
     * 没有 Cookie（首次使用或系统清理过）才去统一认证登录。
     */
    fun entryUrl(hasSessionCookie: Boolean): String =
        if (hasSessionCookie) TARGET_URL else AUTH_URL

    /**
     * 直接打开空闲教室地址时，如果学校把页面退回了教务系统自带的账号密码页，
     * 说明会话确实失效了，改走一次统一认证登录（只改走一次，避免来回跳）。
     */
    fun shouldFallBackToAuthLogin(
        phase: Phase,
        probingSession: Boolean,
        authEntryTried: Boolean
    ): Boolean = probingSession && !authEntryTried && phase == Phase.JWXT_LOGIN

    enum class Phase { AUTH, SSO, JWXT_LOGIN, TARGET, DONE }

    data class Decision(
        val phase: Phase,
        val authSucceeded: Boolean,
        val loadUrl: String? = null,
        val targetAttempts: Int
    )

    fun onPageFinished(
        url: String,
        previousPhase: Phase,
        targetAttempts: Int
    ): Decision {
        if (url.isBlank()) {
            return Decision(previousPhase, false, null, targetAttempts)
        }
        if (isTarget(url)) {
            return Decision(Phase.DONE, true, null, targetAttempts)
        }
        val host = CredentialSites.hostOf(url)
        if (host.isBlank()) {
            // about:blank 之类的中间页，不做任何判断。
            return Decision(previousPhase, false, null, targetAttempts)
        }
        if (isLoginPage(url, host)) {
            // 账号密码页必须等用户自己登录，不能在这里替换地址。
            val phase = if (host == CredentialSites.GXTCMU_AUTH_HOST) {
                Phase.AUTH
            } else {
                Phase.JWXT_LOGIN
            }
            return Decision(phase, false, null, targetAttempts)
        }
        if (isSsoIntermediate(url, host)) {
            // 教务系统 SSO 中转页：先让学校自己完成票据交换，不要抢着替换地址。
            // 如果它没有继续跳转（连续两次停在同一中转页），再替换地址。
            if (previousPhase != Phase.SSO) {
                return Decision(Phase.SSO, false, null, targetAttempts)
            }
        }
        // 已经离开登录页：说明教务系统会话已建立，
        // 直接在同一个 WebView 里把地址替换成空闲教室地址。
        if (targetAttempts >= MAX_TARGET_ATTEMPTS) {
            return Decision(Phase.TARGET, true, null, targetAttempts)
        }
        return Decision(
            phase = Phase.TARGET,
            authSucceeded = true,
            loadUrl = TARGET_URL,
            targetAttempts = targetAttempts + 1
        )
    }

    fun isTarget(url: String): Boolean =
        url.contains("cdjy_cxKxcdlb.html", ignoreCase = true)

    /** 教务系统 SSO 中转页：不是登录页，但票据还没交换完。 */
    private fun isSsoIntermediate(url: String, host: String): Boolean {
        if (host != CredentialSites.GXTCMU_JWXT_HOST) return false
        val path = runCatching { URI(url).path.orEmpty() }.getOrDefault("").lowercase()
        return path.contains("/sso/") || path.contains("jziotlogin")
    }

    /**
     * 只判断“当前页是不是账号密码登录页”。
     * 教务系统 SSO 中转页和门户路由不算登录页，避免卡在中间页。
     */
    private fun isLoginPage(url: String, host: String): Boolean {
        if (host == CredentialSites.GXTCMU_AUTH_HOST) return true
        // ehall 的 /login 只是门户路由，真正的账号密码表单在 authserver。
        if (host == CredentialSites.GXTCMU_EHALL_HOST) return false
        if (isSsoIntermediate(url, host)) return false
        val path = runCatching { URI(url).path.orEmpty() }.getOrDefault("").lowercase()
        return path.contains("login") ||
            path.contains("authserver") ||
            path.contains("/cas/")
    }
}
