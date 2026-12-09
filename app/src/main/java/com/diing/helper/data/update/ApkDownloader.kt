package com.diing.helper.data.update

import android.content.Context
import android.content.pm.PackageInfo
import android.content.pm.PackageManager
import android.content.pm.Signature
import android.os.Build
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withContext
import java.io.File
import java.net.HttpURLConnection
import java.net.URL
import java.security.MessageDigest
import java.util.zip.ZipFile
import kotlin.coroutines.coroutineContext

/**
 * 下载新版本 APK 到应用私有缓存目录，并做落地校验。
 * 全程在 IO 线程，回调只回报进度整数，调用方拿到结果再切回主线程。
 */
object ApkDownloader {

    private const val UPDATE_DIR = "updates"
    private const val CONNECT_TIMEOUT_MS = 15_000
    private const val READ_TIMEOUT_MS = 30_000
    private const val BUFFER_SIZE = 64 * 1024
    private const val MAX_REDIRECTS = 5

    /** 校验失败的原因，null 表示通过。 */
    data class VerifyResult(val ok: Boolean, val reason: String = "")

    fun updateDir(context: Context): File =
        File(context.cacheDir, UPDATE_DIR).apply { if (!exists()) mkdirs() }

    /**
     * 保存名强制为纯 ASCII：app-update-<versionCode>.apk。
     * 云端链接里的文件名可能带中文或 %E8%AF%BE%E8%A1%A8 这类编码，
     * 直接沿用会让部分 ROM 的安装器解析失败，所以只用版本号拼文件名。
     */
    fun fileNameFor(versionCode: Int): String =
        "app-update-" + (if (versionCode > 0) versionCode.toString() else "latest") + ".apk"

    /**
     * 下载 apkUrl 到 cacheDir/updates/app-update-<versionCode>.apk。
     * onProgress(percent, bytes, total)：percent 为 -1 表示服务器没给 Content-Length。
     */
    suspend fun download(
        context: Context,
        apkUrl: String,
        versionCode: Int,
        onProgress: (percent: Int, downloaded: Long, total: Long) -> Unit = { _, _, _ -> }
    ): File = withContext(Dispatchers.IO) {
        val dir = updateDir(context)
        // 清掉上一次失败留下的半成品
        dir.listFiles()?.forEach { it.delete() }
        val fileName = fileNameFor(versionCode)
        val target = File(dir, fileName)
        val temp = File(dir, "$fileName.part")

        var conn: HttpURLConnection? = null
        try {
            conn = openFollowingRedirects(apkUrl)
            val code = conn.responseCode
            if (code !in 200..299) error("下载地址返回 HTTP $code")
            val total = conn.contentLengthLong
            conn.inputStream.use { input ->
                temp.outputStream().use { output ->
                    val buffer = ByteArray(BUFFER_SIZE)
                    var downloaded = 0L
                    var lastPercent = -2
                    while (true) {
                        coroutineContext.ensureActive()
                        val read = input.read(buffer)
                        if (read <= 0) break
                        output.write(buffer, 0, read)
                        downloaded += read
                        val percent = if (total > 0) ((downloaded * 100) / total).toInt() else -1
                        if (percent != lastPercent) {
                            lastPercent = percent
                            onProgress(percent, downloaded, total)
                        }
                    }
                    output.flush()
                }
            }
            if (total > 0 && temp.length() != total) {
                temp.delete()
                error("下载不完整（${temp.length()}/$total 字节）")
            }
            if (!temp.renameTo(target)) {
                temp.copyTo(target, overwrite = true)
                temp.delete()
            }
            target
        } catch (t: Throwable) {
            temp.delete()
            target.delete()
            throw t
        } finally {
            conn?.disconnect()
        }
    }

    /**
     * 手动跟 301/302/303/307/308，最多 5 跳。
     * Gitee 的 releases 下载会跳一次到签名地址，自己跟可以保留 UA / Accept 头。
     */
    private fun openFollowingRedirects(rawUrl: String): HttpURLConnection {
        var current = rawUrl
        var hop = 0
        while (true) {
            val conn = (URL(current).openConnection() as HttpURLConnection).apply {
                requestMethod = "GET"
                connectTimeout = CONNECT_TIMEOUT_MS
                readTimeout = READ_TIMEOUT_MS
                instanceFollowRedirects = false
                setRequestProperty("Accept", "application/vnd.android.package-archive,*/*")
                setRequestProperty("Accept-Encoding", "identity")
                setRequestProperty("User-Agent", "DClass/${UpdateChecker.localVersionName}")
            }
            val code = conn.responseCode
            if (code == HttpURLConnection.HTTP_MOVED_PERM ||
                code == HttpURLConnection.HTTP_MOVED_TEMP ||
                code == HttpURLConnection.HTTP_SEE_OTHER ||
                code == 307 || code == 308
            ) {
                val location = conn.getHeaderField("Location")
                conn.disconnect()
                if (location.isNullOrBlank()) error("下载地址重定向缺少 Location（HTTP $code）")
                hop++
                if (hop > MAX_REDIRECTS) error("下载地址重定向次数过多")
                current = URL(URL(current), location).toString()
                continue
            }
            return conn
        }
    }

    /**
     * 校验：是不是能解析的 APK、包名是否为本应用、versionCode 是否更高、签名是否与已安装版本一致。
     * 签名不一致说明不是用同一把钥匙签的，装上去只会失败，提前拦掉并且不丢已下载的文件。
     */
    fun verify(context: Context, file: File): VerifyResult {
        if (!file.exists() || file.length() <= 0L) {
            return VerifyResult(false, "文件不存在或为空")
        }
        val zipOk = runCatching {
            ZipFile(file).use { zip ->
                zip.getEntry("AndroidManifest.xml") != null && zip.getEntry("classes.dex") != null
            }
        }.getOrDefault(false)
        if (!zipOk) return VerifyResult(false, "文件不是完整的 APK")

        val pm = context.packageManager
        val archive = runCatching {
            pm.getPackageArchiveInfo(file.absolutePath, archiveFlags())
        }.getOrNull() ?: return VerifyResult(false, "APK 信息读取失败")

        val archivePackage = archive.packageName
        if (archivePackage != context.packageName) {
            return VerifyResult(false, "包名不一致（$archivePackage）")
        }

        val archiveCode = archiveVersionCode(archive)
        val installed = runCatching { installedInfo(context) }.getOrNull()
        val installedCode = installed?.let { archiveVersionCode(it) } ?: 0
        if (installedCode > 0 && archiveCode <= installedCode) {
            return VerifyResult(false, "下载到的版本号不高于当前版本")
        }

        val archiveSigners = signerDigests(archive)
        val installedSigners = installed?.let { signerDigests(it) }.orEmpty()
        if (archiveSigners.isEmpty()) return VerifyResult(false, "APK 没有签名")
        if (installedSigners.isNotEmpty() && archiveSigners != installedSigners) {
            return VerifyResult(false, "签名与已安装版本不一致，系统会拒绝安装")
        }
        return VerifyResult(true)
    }

    fun describeInstalled(context: Context): String = runCatching {
        val info = installedInfo(context)
        val name = info.versionName.orEmpty()
        val code = archiveVersionCode(info)
        "$name($code)"
    }.getOrDefault("")

    private fun installedInfo(context: Context): PackageInfo =
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            context.packageManager.getPackageInfo(
                context.packageName,
                PackageManager.PackageInfoFlags.of(archiveFlags().toLong())
            )
        } else {
            @Suppress("DEPRECATION")
            context.packageManager.getPackageInfo(context.packageName, archiveFlags())
        }

    private fun archiveFlags(): Int =
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            PackageManager.GET_SIGNING_CERTIFICATES
        } else {
            @Suppress("DEPRECATION")
            PackageManager.GET_SIGNATURES
        }

    private fun archiveVersionCode(info: PackageInfo): Int =
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            info.longVersionCode.toInt()
        } else {
            @Suppress("DEPRECATION")
            info.versionCode
        }

    @Suppress("DEPRECATION")
    private fun signerDigests(info: PackageInfo): Set<String> {
        val signatures: List<Signature> =
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                val signers = info.signingInfo
                when {
                    signers == null -> emptyList()
                    signers.hasMultipleSigners() -> signers.apkContentsSigners.toList()
                    else -> signers.signingCertificateHistory?.toList().orEmpty()
                }
            } else {
                info.signatures?.toList().orEmpty()
            }
        return signatures
            .map { sig ->
                MessageDigest.getInstance("SHA-256").digest(sig.toByteArray())
                    .joinToString("") { "%02x".format(it) }
            }
            .toSortedSet()
    }
}
