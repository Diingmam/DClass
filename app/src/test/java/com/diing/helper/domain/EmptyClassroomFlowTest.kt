package com.diing.helper.domain

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class EmptyClassroomFlowTest {
    @Test
    fun `initial auth page waits for school authentication`() {
        val decision = EmptyClassroomFlow.onPageFinished(
            EmptyClassroomFlow.AUTH_URL,
            EmptyClassroomFlow.Phase.AUTH,
            0
        )
        assertEquals(EmptyClassroomFlow.Phase.AUTH, decision.phase)
        assertFalse(decision.authSucceeded)
        assertNull(decision.loadUrl)
    }

    @Test
    fun `leaving authserver for ehall loads target once`() {
        val decision = EmptyClassroomFlow.onPageFinished(
            "https://ehall.gxtcmu.edu.cn/login",
            EmptyClassroomFlow.Phase.AUTH,
            0
        )
        assertEquals(EmptyClassroomFlow.Phase.TARGET, decision.phase)
        assertTrue(decision.authSucceeded)
        assertEquals(EmptyClassroomFlow.TARGET_URL, decision.loadUrl)
        assertEquals(1, decision.targetAttempts)
    }

    @Test
    fun `target page finishes flow without reloading`() {
        val decision = EmptyClassroomFlow.onPageFinished(
            EmptyClassroomFlow.TARGET_URL,
            EmptyClassroomFlow.Phase.TARGET,
            1
        )
        assertEquals(EmptyClassroomFlow.Phase.DONE, decision.phase)
        assertTrue(decision.authSucceeded)
        assertNull(decision.loadUrl)
        assertEquals(1, decision.targetAttempts)
    }

    @Test
    fun `target redirect back to auth does not loop`() {
        val decision = EmptyClassroomFlow.onPageFinished(
            EmptyClassroomFlow.AUTH_URL,
            EmptyClassroomFlow.Phase.TARGET,
            1
        )
        assertEquals(EmptyClassroomFlow.Phase.AUTH, decision.phase)
        assertFalse(decision.authSucceeded)
        assertNull(decision.loadUrl)
    }

    @Test
    fun `attempt limit stops automatic reload after repeated sso`() {
        val decision = EmptyClassroomFlow.onPageFinished(
            "https://ehall.gxtcmu.edu.cn/login",
            EmptyClassroomFlow.Phase.AUTH,
            3
        )
        assertEquals(EmptyClassroomFlow.Phase.TARGET, decision.phase)
        assertNull(decision.loadUrl)
        assertEquals(3, decision.targetAttempts)
    }

    @Test
    fun `jwxt sso intermediate page waits for the school handshake`() {
        val decision = EmptyClassroomFlow.onPageFinished(
            "https://jwxt.gxtcmu.edu.cn/sso/jziotlogin",
            EmptyClassroomFlow.Phase.AUTH,
            0
        )
        assertEquals(EmptyClassroomFlow.Phase.SSO, decision.phase)
        assertFalse(decision.authSucceeded)
        assertNull(decision.loadUrl)
        assertEquals(0, decision.targetAttempts)
    }

    @Test
    fun `jwxt sso page that never redirects falls back to replacing url`() {
        val decision = EmptyClassroomFlow.onPageFinished(
            "https://jwxt.gxtcmu.edu.cn/sso/jziotlogin",
            EmptyClassroomFlow.Phase.SSO,
            0
        )
        assertEquals(EmptyClassroomFlow.Phase.TARGET, decision.phase)
        assertEquals(EmptyClassroomFlow.TARGET_URL, decision.loadUrl)
        assertEquals(1, decision.targetAttempts)
    }

    @Test
    fun `jwxt login page waits for user login instead of looping to target`() {
        val decision = EmptyClassroomFlow.onPageFinished(
            "https://jwxt.gxtcmu.edu.cn/jwglxt/xtgl/login_slogin.html?time=1",
            EmptyClassroomFlow.Phase.TARGET,
            1
        )
        assertEquals(EmptyClassroomFlow.Phase.JWXT_LOGIN, decision.phase)
        assertFalse(decision.authSucceeded)
        assertNull(decision.loadUrl)
        assertEquals(1, decision.targetAttempts)
    }

    @Test
    fun `jwxt page after successful login replaces url with target`() {
        val decision = EmptyClassroomFlow.onPageFinished(
            "https://jwxt.gxtcmu.edu.cn/jwglxt/xtgl/index_initMenu.html",
            EmptyClassroomFlow.Phase.JWXT_LOGIN,
            0
        )
        assertEquals(EmptyClassroomFlow.Phase.TARGET, decision.phase)
        assertTrue(decision.authSucceeded)
        assertEquals(EmptyClassroomFlow.TARGET_URL, decision.loadUrl)
        assertEquals(1, decision.targetAttempts)
    }

    @Test
    fun `target redirect to jwxt login does not auto reload`() {
        val decision = EmptyClassroomFlow.onPageFinished(
            "https://jwxt.gxtcmu.edu.cn/jwglxt/xtgl/login_slogin.html",
            EmptyClassroomFlow.Phase.TARGET,
            2
        )
        assertEquals(EmptyClassroomFlow.Phase.JWXT_LOGIN, decision.phase)
        assertNull(decision.loadUrl)
        assertEquals(2, decision.targetAttempts)
    }

    @Test
    fun `any non login page after authentication replaces url with target`() {
        // 教务系统登录后可能落在内网 IP 或其他中间页，同样必须替换成空闲教室地址，
        // 否则用户会停在课表页。
        val decision = EmptyClassroomFlow.onPageFinished(
            "http://210.36.98.125/jwglxt/kbcx/xskbcx_cxXskbcxIndex.html?gnmkdm=N2151",
            EmptyClassroomFlow.Phase.JWXT_LOGIN,
            0
        )
        assertEquals(EmptyClassroomFlow.Phase.TARGET, decision.phase)
        assertTrue(decision.authSucceeded)
        assertEquals(EmptyClassroomFlow.TARGET_URL, decision.loadUrl)
        assertEquals(1, decision.targetAttempts)
    }

    @Test
    fun `blank or about blank page does not trigger navigation`() {
        val decision = EmptyClassroomFlow.onPageFinished(
            "about:blank",
            EmptyClassroomFlow.Phase.AUTH,
            0
        )
        assertEquals(EmptyClassroomFlow.Phase.AUTH, decision.phase)
        assertFalse(decision.authSucceeded)
        assertNull(decision.loadUrl)
        assertEquals(0, decision.targetAttempts)
    }

    @Test
    fun `existing session opens classroom page directly`() {
        assertEquals(
            EmptyClassroomFlow.TARGET_URL,
            EmptyClassroomFlow.entryUrl(hasSessionCookie = true)
        )
    }

    @Test
    fun `no session starts at unified auth`() {
        assertEquals(
            EmptyClassroomFlow.AUTH_URL,
            EmptyClassroomFlow.entryUrl(hasSessionCookie = false)
        )
    }

    @Test
    fun `expired session falls back to auth login once`() {
        assertTrue(
            EmptyClassroomFlow.shouldFallBackToAuthLogin(
                EmptyClassroomFlow.Phase.JWXT_LOGIN,
                probingSession = true,
                authEntryTried = false
            )
        )
    }

    @Test
    fun `fallback to auth login never repeats`() {
        assertFalse(
            EmptyClassroomFlow.shouldFallBackToAuthLogin(
                EmptyClassroomFlow.Phase.JWXT_LOGIN,
                probingSession = false,
                authEntryTried = true
            )
        )
    }

    @Test
    fun `target page reached with session needs no fallback`() {
        assertFalse(
            EmptyClassroomFlow.shouldFallBackToAuthLogin(
                EmptyClassroomFlow.Phase.DONE,
                probingSession = true,
                authEntryTried = false
            )
        )
    }
}
