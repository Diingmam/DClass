package com.diing.helper.feature.auth

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class CredentialAutofillTest {
    @Test
    fun `script fills controls but never submits or reads secrets`() {
        val script = CredentialAutofill.buildScript("20230001", "Test1234!")
        assertTrue(script.contains("20230001"))
        assertTrue(script.contains("Test1234!"))
        assertTrue(script.contains("setVal("))
        assertFalse(script.contains(".submit("))
        assertFalse(script.contains(".click("))
        assertFalse(script.contains("document.cookie"))
        assertFalse(script.contains("saltPassword"))
        assertFalse(script.contains("window.AndroidScrape"))
    }

    @Test
    fun `password is escaped as a javascript string`() {
        val script = CredentialAutofill.buildScript("a\"b", "line1\nline2\\end")
        assertTrue(script.contains("a\\\"b"))
        assertTrue(script.contains("line1\\nline2\\\\end"))
        assertFalse(script.contains("line1\nline2"))
    }
}
