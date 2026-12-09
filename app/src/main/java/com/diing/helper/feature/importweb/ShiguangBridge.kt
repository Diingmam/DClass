/*
 * 移植自拾光课程表（ShiGuangSchedule）
 * https://github.com/ShiGuangSchedule/shiguangschedule
 * Copyright (C) 2025 XingHeYuZhuan
 * Licensed under the Apache License, Version 2.0
 */
package com.diing.helper.feature.importweb

import android.webkit.JavascriptInterface

/**
 * 拾光课程表（ShiGuangSchedule，Apache-2.0）JS Bridge 协议。
 *
 * 原实现：
 * shared/src/commonMain/kotlin/com/xingheyuzhuan/shiguangschedule/
 *   ui/schoolselection/web/WebBridgeProtocol.kt
 *
 * 这里保留 JS 侧的 window.shiguangBridgePromise / window.shiguangBridge 接口、
 * action 名称与 payload 结构，适配脚本可以不改一行直接运行；
 * Native 侧只实现本应用需要的动作（课程、作息、课表配置），
 * 组合作息（saveComboSchedule）没有对应数据模型，明确拒绝。
 */
object ShiguangBridgeProtocol {

    val JS_INIT = """
(function() {
    if (window._shiguangBridgeInjected) return;
    window._shiguangBridgeInjected = true;

    var callbacks = {};
    var callbackCounter = 0;

    function postRawMessage(msg) {
        if (window._shiguangNativeBridge && typeof window._shiguangNativeBridge.postMessage === 'function') {
            window._shiguangNativeBridge.postMessage(msg);
            return;
        }
        if (window.webkit && window.webkit.messageHandlers && window.webkit.messageHandlers.shiguangBridge) {
            window.webkit.messageHandlers.shiguangBridge.postMessage(msg);
            return;
        }
        if (typeof window.cefQuery === 'function') {
            window.cefQuery({ request: msg });
            return;
        }
        console.warn("[ShiguangBridge] Native bridge unavailable:", msg);
    }

    function postMessageToNative(action, payload, callbackId) {
        var msg = JSON.stringify({
            action: action,
            callbackId: callbackId || null,
            payload: payload ? JSON.stringify(payload) : null
        });
        postRawMessage(msg);
    }

    window._shiguangNativeCallback = function(callbackId, isSuccess, result) {
        var cb = callbacks[callbackId];
        if (cb) {
            if (isSuccess) {
                cb.resolve(result);
            } else {
                cb.reject(result);
            }
            delete callbacks[callbackId];
        }
    };

    var shiguangBridgePromise = {
        showAlert: function(titleText, contentText, confirmText) {
            return new Promise(function(resolve, reject) {
                var id = 'cb_' + (++callbackCounter) + '_' + Date.now();
                callbacks[id] = { resolve: resolve, reject: reject };
                postMessageToNative('showAlert', {
                    titleText: titleText || '',
                    contentText: contentText || '',
                    confirmText: confirmText || null
                }, id);
            });
        },
        showPrompt: function(titleText, tipText, defaultText, validatorJsFunction) {
            return new Promise(function(resolve, reject) {
                var id = 'cb_' + (++callbackCounter) + '_' + Date.now();
                callbacks[id] = { resolve: resolve, reject: reject };
                postMessageToNative('showPrompt', {
                    titleText: titleText || '',
                    tipText: tipText || '',
                    defaultText: defaultText || '',
                    validatorJsFunction: validatorJsFunction || ''
                }, id);
            });
        },
        showSingleSelection: function(titleText, items, defaultSelectedIndex) {
            return new Promise(function(resolve, reject) {
                var id = 'cb_' + (++callbackCounter) + '_' + Date.now();
                callbacks[id] = { resolve: resolve, reject: reject };
                var itemsJson = (typeof items === 'string') ? items : JSON.stringify(items || []);
                postMessageToNative('showSingleSelection', {
                    titleText: titleText || '',
                    itemsJsonString: itemsJson,
                    defaultSelectedIndex: defaultSelectedIndex !== undefined ? defaultSelectedIndex : -1
                }, id);
            });
        },
        saveImportedCourses: function(coursesJsonString) {
            return new Promise(function(resolve, reject) {
                var id = 'cb_' + (++callbackCounter) + '_' + Date.now();
                callbacks[id] = { resolve: resolve, reject: reject };
                postMessageToNative('saveImportedCourses', { coursesJsonString: coursesJsonString }, id);
            });
        },
        saveCourseConfig: function(configJsonString) {
            return new Promise(function(resolve, reject) {
                var id = 'cb_' + (++callbackCounter) + '_' + Date.now();
                callbacks[id] = { resolve: resolve, reject: reject };
                postMessageToNative('saveCourseConfig', { configJsonString: configJsonString }, id);
            });
        },
        savePresetTimeSlots: function(timeSlotsJsonString) {
            return new Promise(function(resolve, reject) {
                var id = 'cb_' + (++callbackCounter) + '_' + Date.now();
                callbacks[id] = { resolve: resolve, reject: reject };
                postMessageToNative('savePresetTimeSlots', { timeSlotsJsonString: timeSlotsJsonString }, id);
            });
        },
        saveComboSchedule: function(comboScheduleJsonString) {
            return new Promise(function(resolve, reject) {
                var id = 'cb_' + (++callbackCounter) + '_' + Date.now();
                callbacks[id] = { resolve: resolve, reject: reject };
                var comboJson = (typeof comboScheduleJsonString === 'string') ? comboScheduleJsonString : JSON.stringify(comboScheduleJsonString || {});
                postMessageToNative('saveComboSchedule', { comboScheduleJsonString: comboJson }, id);
            });
        }
    };

    var shiguangBridge = {
        showToast: function(message) {
            postMessageToNative('showToast', { message: message });
        },
        notifyTaskCompletion: function() {
            postMessageToNative('notifyTaskCompletion');
        }
    };

    window.shiguangBridgePromise = shiguangBridgePromise;
    window.shiguangBridge = shiguangBridge;
    window.AndroidBridgePromise = shiguangBridgePromise;
    window.AndroidBridge = shiguangBridge;
})();
""".trimIndent()

    /** 与拾光 wrapAdapterScript 相同的沙箱：异常转 toast，不让脚本静默失败 */
    fun wrapAdapter(rawJsCode: String): String = """
(function() {
    try {
        $rawJsCode
    } catch (e) {
        try { window.shiguangBridge.showToast("适配脚本执行出错: " + e.message); } catch (_) {}
        console.error("[ShiguangBridge] 适配脚本执行异常: ", e);
    }
})();
""".trimIndent()

    fun callbackScript(callbackId: String, success: Boolean, resultRawJs: String): String {
        val safeId = callbackId.replace(Regex("[^A-Za-z0-9_]"), "")
        if (safeId.isBlank()) return ""
        return "window._shiguangNativeCallback('$safeId', $success, $resultRawJs);"
    }

    fun stringLiteral(value: String): String =
        kotlinx.serialization.json.JsonPrimitive(value).toString()
}
class ShiguangBridge(private val onMessage: (String) -> Unit) {

    @JavascriptInterface
    fun postMessage(jsonMessage: String) {
        onMessage(jsonMessage)
    }
}
