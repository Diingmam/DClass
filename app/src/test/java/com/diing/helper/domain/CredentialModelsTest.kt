package com.diing.helper.domain

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class CredentialModelsTest {
    @Test
    fun `authserver is login page and ehall login route is not`() {
        val authUrl = EmptyClassroomFlow.AUTH_URL
        assertTrue(CredentialSites.isLoginPage(authUrl))
        assertFalse(CredentialSites.isLoginPage("https://ehall.gxtcmu.edu.cn/login"))
        assertFalse(CredentialSites.isLoginPage(EmptyClassroomFlow.TARGET_URL))
    }

    @Test
    fun `site names are bound to known domains`() {
        val auth = CredentialSites.resolve(EmptyClassroomFlow.AUTH_URL, CredentialScene.EMPTY_CLASSROOM, "空闲教室")
        assertEquals("authserver.gxtcmu.edu.cn", auth.domain)
        assertEquals("广西中医药大学统一身份认证", auth.siteName)
        assertTrue(auth.isLoginPage)

        val target = CredentialSites.resolve(EmptyClassroomFlow.TARGET_URL, CredentialScene.EMPTY_CLASSROOM, "空闲教室")
        assertEquals("jwxt.gxtcmu.edu.cn", target.domain)
        assertEquals("广西中医药大学教务系统", target.siteName)
        assertFalse(target.isLoginPage)
    }

    @Test
    fun `domain match allows subdomains but not other schools`() {
        assertTrue(CredentialSites.domainMatches("gxtcmu.edu.cn", "authserver.gxtcmu.edu.cn"))
        assertTrue(CredentialSites.domainMatches("authserver.gxtcmu.edu.cn", "authserver.gxtcmu.edu.cn"))
        assertFalse(CredentialSites.domainMatches("authserver.gxtcmu.edu.cn", "jwxt.gxtcmu.edu.cn"))
        assertFalse(CredentialSites.domainMatches("gxtcmu.edu.cn", "example.edu.cn"))
    }

    @Test
    fun `success page only matches target for empty classroom`() {
        assertTrue(CredentialSites.isSuccessPage(EmptyClassroomFlow.TARGET_URL, CredentialScene.EMPTY_CLASSROOM))
        assertFalse(CredentialSites.isSuccessPage(EmptyClassroomFlow.AUTH_URL, CredentialScene.EMPTY_CLASSROOM))
        assertTrue(
            CredentialSites.isSuccessPage(
                "https://jwxt.gxtcmu.edu.cn/jwglxt/kbcx/xskbcx_cxXskbcxIndex.html?gnmkdm=N2151",
                CredentialScene.IMPORT
            )
        )
    }

    @Test
    fun `school sso domains share one login account`() {
        // 导入课表存的是统一认证域名，空闲教室页面在教务域名下，同样要用同一条记录。
        assertTrue(
            CredentialSites.sameLoginSite("authserver.gxtcmu.edu.cn", "jwxt.gxtcmu.edu.cn")
        )
        assertTrue(
            CredentialSites.sameLoginSite("ehall.gxtcmu.edu.cn", "authserver.gxtcmu.edu.cn")
        )
        assertTrue(
            CredentialSites.sameLoginSite("jwxt.gxtcmu.edu.cn", "jwxt.gxtcmu.edu.cn")
        )
    }

    @Test
    fun `other schools keep strict domain matching`() {
        assertFalse(
            CredentialSites.sameLoginSite("authserver.example.edu.cn", "jwxt.example.edu.cn")
        )
        assertFalse(
            CredentialSites.sameLoginSite("authserver.gxtcmu.edu.cn", "jwxt.other.edu.cn")
        )
        assertFalse(CredentialSites.sameLoginSite("", "jwxt.gxtcmu.edu.cn"))
    }

    @Test
    fun `password source labels are stable`() {
        assertEquals("手动添加", PasswordSource.fromKey("manual").label)
        assertEquals("导入课表", PasswordSource.fromKey("import").label)
        assertEquals("空闲教室", PasswordSource.fromKey("empty_classroom").label)
        assertEquals("手动添加", PasswordSource.fromKey("unknown").label)
    }
}
