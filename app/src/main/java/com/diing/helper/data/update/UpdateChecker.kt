package com.diing.helper.data.update

import com.diing.helper.BuildConfig
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json
import java.net.HttpURLConnection
import java.net.URL

/**
 * 静默检查更新：只读云端 version.json，不做任何下载。
 * 用 HttpURLConnection + kotlinx.serialization，不额外引入网络库。
 */
object UpdateChecker {

    /** 地址来自 app/build.gradle.kts 的 buildConfigField，换域名只改那一处。 */
    val VERSION_URL: String get() = BuildConfig.UPDATE_MANIFEST_URL

    private const val CONNECT_TIMEOUT_MS = 8_000
    private const val READ_TIMEOUT_MS = 8_000

    private val json = Json {
        ignoreUnknownKeys = true
        isLenient = true
    }

    /** 本地 versionCode / versionName，来自构建配置。 */
    val localVersionCode: Int get() = BuildConfig.VERSION_CODE
    val localVersionName: String get() = BuildConfig.VERSION_NAME

    suspend fun fetch(): Result<UpdateInfo> = withContext(Dispatchers.IO) {
        runCatching {
            json.decodeFromString(UpdateInfo.serializer(), httpGet(VERSION_URL))
        }
    }

    /** 云端版本更高才算有新版本；相同或更低一律忽略。 */
    fun hasUpdate(info: UpdateInfo): Boolean = info.versionCode > localVersionCode

    sealed interface CheckResult {
        data class Newer(val info: UpdateInfo) : CheckResult
        data object Latest : CheckResult
        data class Failed(val reason: String) : CheckResult
    }

    /**
     * 用户主动点“检查更新”时调用。失败必须显式返回 Failed，
     * 由界面告诉用户“网络连接失败”，不再静默吞掉。
     */
    suspend fun checkNow(): CheckResult {
        val fetched = fetch()
        val info = fetched.getOrElse { t ->
            return CheckResult.Failed(t.message?.takeIf { it.isNotBlank() } ?: "网络请求异常")
        }
        if (info.apkUrl.isBlank() || !info.apkUrl.startsWith("http", ignoreCase = true)) {
            return CheckResult.Failed("更新文件地址无效")
        }
        return if (hasUpdate(info)) CheckResult.Newer(info) else CheckResult.Latest
    }

    internal fun httpGet(url: String, timeoutMs: Int = CONNECT_TIMEOUT_MS): String {
        val conn = (URL(url).openConnection() as HttpURLConnection).apply {
            requestMethod = "GET"
            connectTimeout = timeoutMs
            readTimeout = READ_TIMEOUT_MS
            instanceFollowRedirects = true
            setRequestProperty("Accept", "application/json")
            setRequestProperty("Cache-Control", "no-cache")
            setRequestProperty("User-Agent", "DClass/${BuildConfig.VERSION_NAME}")
        }
        try {
            val code = conn.responseCode
            if (code !in 200..299) error("HTTP $code")
            return conn.inputStream.bufferedReader(Charsets.UTF_8).use { it.readText() }
        } finally {
            conn.disconnect()
        }
    }
}
