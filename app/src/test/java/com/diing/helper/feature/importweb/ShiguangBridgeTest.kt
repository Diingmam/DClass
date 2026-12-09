package com.diing.helper.feature.importweb

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.jsonPrimitive

class ShiguangBridgeTest {

    @Test
    fun `初始化脚本暴露拾光 Promise 与回调入口`() {
        assertTrue(ShiguangBridgeProtocol.JS_INIT.contains("window.shiguangBridgePromise"))
        assertTrue(ShiguangBridgeProtocol.JS_INIT.contains("window.shiguangBridge"))
        assertTrue(ShiguangBridgeProtocol.JS_INIT.contains("_shiguangNativeCallback"))
        assertTrue(ShiguangBridgeProtocol.JS_INIT.contains("_shiguangNativeBridge.postMessage"))
    }

    @Test
    fun `适配脚本被包进可执行函数并保留原文`() {
        val wrapped = ShiguangBridgeProtocol.wrapAdapter("var a = 1;")
        assertTrue(wrapped.contains("var a = 1;"))
        assertTrue(wrapped.trimStart().startsWith("(function()"))
    }

    @Test
    fun `回调脚本按 callbackId 回传成功与结果`() {
        val script = ShiguangBridgeProtocol.callbackScript("cb_1", true, "true")
        assertTrue(script.contains("'cb_1'"))
        assertTrue(script.contains("true"))
        assertTrue(script.contains("_shiguangNativeCallback"))
    }

    @Test
    fun `回调 ID 会过滤注入字符`() {
        val script = ShiguangBridgeProtocol.callbackScript("cb_1');alert(1)//", true, "true")
        assertTrue(script.contains("'cb_1alert1'"))
        assertTrue(!script.contains("alert(1)"))
    }

    @Test
    fun `字符串字面量会转义引号和换行`() {
        assertEquals("\"a\\\"b\\nc\"", ShiguangBridgeProtocol.stringLiteral("a\"b\nc"))
    }

    @Test
    fun `字符串字面量不会产生裸 JS 注入`() {
        val value = "x\");alert(1);//\nnext"
        val literal = ShiguangBridgeProtocol.stringLiteral(value)
        assertTrue(literal.startsWith("\""))
        assertTrue(literal.endsWith("\""))
        assertTrue(literal.contains("\\\""))
        assertTrue(!literal.contains("\n"))
        assertEquals(
            value,
            Json.parseToJsonElement(literal).jsonPrimitive.content
        )
    }
}
