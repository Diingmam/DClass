package com.diing.helper.feature.update

import android.content.Context
import android.widget.Toast
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import com.diing.helper.data.update.ApkDownloader
import com.diing.helper.data.update.ApkInstaller
import com.diing.helper.data.update.UpdateChecker
import com.diing.helper.data.update.UpdateInfo
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File

enum class UpdateStage { Idle, Checking, Prompt, Downloading, NeedPermission, Failed, Result }

/**
 * 更新的唯一状态源。只在用户点“检查更新”时联网，不做任何后台/启动自动检查。
 * 界面只读这里的状态，UpdateHost 负责把状态画成对话框。
 */
object UpdateCenter {

    var stage by mutableStateOf(UpdateStage.Idle)
        private set
    var info by mutableStateOf<UpdateInfo?>(null)
        private set
    var percent by mutableIntStateOf(0)
        private set
    var detail by mutableStateOf("")
        private set
    var message by mutableStateOf("")
        private set
    /** “当前已是最新版本”“网络连接失败，请稍后再试”这类一次性结果文案 */
    var resultText by mutableStateOf("")
        private set
    var downloadedFile by mutableStateOf<File?>(null)
        private set

    private var job: Job? = null

    val isBusy: Boolean
        get() = stage == UpdateStage.Checking || stage == UpdateStage.Downloading

    /** 设置页“检查更新”按钮入口。 */
    fun check(context: Context, scope: CoroutineScope) {
        if (isBusy) return
        Toast.makeText(context, "正在检查更新…", Toast.LENGTH_SHORT).show()
        job?.cancel()
        job = scope.launch {
            stage = UpdateStage.Checking
            when (val result = UpdateChecker.checkNow()) {
                is UpdateChecker.CheckResult.Newer -> {
                    info = result.info
                    stage = UpdateStage.Prompt
                }
                UpdateChecker.CheckResult.Latest -> {
                    resultText = "当前已是最新版本（${UpdateChecker.localVersionName}）"
                    stage = UpdateStage.Result
                }
                is UpdateChecker.CheckResult.Failed -> {
                    resultText = "网络连接失败，请稍后再试"
                    message = result.reason
                    stage = UpdateStage.Result
                }
            }
        }
    }

    fun startDownload(context: Context, scope: CoroutineScope) {
        val target = info ?: return
        if (stage == UpdateStage.Downloading) return
        job?.cancel()
        job = scope.launch {
            stage = UpdateStage.Downloading
            percent = 0
            detail = "正在连接更新服务器…"
            message = ""
            try {
                val file = ApkDownloader.download(context, target.apkUrl, target.versionCode) { p, done, total ->
                    percent = p.coerceAtLeast(0)
                    detail = if (total > 0) {
                        "${formatSize(done)} / ${formatSize(total)}"
                    } else {
                        "已下载 ${formatSize(done)}"
                    }
                }
                detail = "正在校验安装包…"
                val verify = withContext(Dispatchers.Default) { ApkDownloader.verify(context, file) }
                if (!verify.ok) {
                    file.delete()
                    message = verify.reason
                    stage = UpdateStage.Failed
                    return@launch
                }
                downloadedFile = file
                if (ApkInstaller.canInstall(context)) {
                    stage = UpdateStage.Idle
                    ApkInstaller.install(context, file)
                } else {
                    stage = UpdateStage.NeedPermission
                    ApkInstaller.openInstallPermissionSettings(context)
                }
            } catch (t: Throwable) {
                if (t is kotlinx.coroutines.CancellationException) throw t
                message = t.message?.takeIf { it.isNotBlank() } ?: "下载失败，请检查网络后重试"
                stage = UpdateStage.Failed
            }
        }
    }

    /** 授权页返回后点“继续安装”。 */
    fun continueInstall(context: Context) {
        val file = downloadedFile
        if (file != null && file.exists()) {
            if (ApkInstaller.canInstall(context)) {
                stage = UpdateStage.Idle
                ApkInstaller.install(context, file)
            } else {
                ApkInstaller.openInstallPermissionSettings(context)
            }
        } else {
            stage = UpdateStage.Idle
        }
    }

    /** 关掉当前对话框；“暂不更新”也走这里，不记忆任何忽略版本。 */
    fun dismiss() {
        if (stage == UpdateStage.Downloading) job?.cancel()
        stage = UpdateStage.Idle
    }

    fun clearResult() {
        resultText = ""
        message = ""
        stage = UpdateStage.Idle
    }
}

internal fun formatSize(bytes: Long): String {
    if (bytes <= 0) return "0 KB"
    val kb = bytes / 1024.0
    val mb = kb / 1024.0
    return if (mb >= 1.0) String.format("%.1f MB", mb) else String.format("%.0f KB", kb)
}
