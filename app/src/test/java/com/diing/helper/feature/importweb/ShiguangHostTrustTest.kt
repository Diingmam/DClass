package com.diing.helper.feature.importweb

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ShiguangHostTrustTest {

    @Test
    fun `学校子域之间互相信任`() {
        assertTrue(
            ShiguangHostTrust.isTrusted(
                "https://authserver.gxtcmu.edu.cn/authserver/login",
                "https://jwxt.gxtcmu.edu.cn/jwglxt/kbcx/xskbcx_cxXskbcxIndex.html"
            )
        )
        assertTrue(
            ShiguangHostTrust.isTrusted(
                "https://wfw.gdou.edu.cn/https://jw.gdou.edu.cn/",
                "https://jw.gdou.edu.cn/"
            )
        )
        assertTrue(
            ShiguangHostTrust.isTrusted(
                "http://hdjw.hnu.edu.cn/",
                "http://hdjw.hnu.edu.cn/"
            )
        )
    }

    @Test
    fun `第三方域名和拼接域名不信任`() {
        assertFalse(
            ShiguangHostTrust.isTrusted(
                "https://evil.com/gxtcmu.edu.cn",
                "https://jwxt.gxtcmu.edu.cn/"
            )
        )
        assertFalse(
            ShiguangHostTrust.isTrusted(
                "https://evilgxtcmu.edu.cn/",
                "https://jwxt.gxtcmu.edu.cn/"
            )
        )
        assertFalse(ShiguangHostTrust.isTrusted(null, "https://jwxt.gxtcmu.edu.cn/"))
        assertFalse(ShiguangHostTrust.isTrusted("about:blank", "https://jwxt.gxtcmu.edu.cn/"))
    }

    @Test
    fun `IP 入口只允许完全相同的主机`() {
        assertTrue(ShiguangHostTrust.isTrusted("http://10.0.0.8/login", "http://10.0.0.8/"))
        assertFalse(ShiguangHostTrust.isTrusted("http://10.0.0.9/login", "http://10.0.0.8/"))
    }
}
