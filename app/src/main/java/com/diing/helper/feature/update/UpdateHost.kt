package com.diing.helper.feature.update

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.diing.helper.data.update.UpdateChecker
import com.diing.helper.ui.AppleDialog
import com.diing.helper.ui.ApplePrimaryButton
import com.diing.helper.ui.AppleSecondaryButton
import com.diing.helper.ui.TextMain
import com.diing.helper.ui.TextSub
import com.diing.helper.ui.Warn

/**
 * 只负责把 UpdateCenter 的状态画成对话框。
 * 不联网、不在启动时做任何检查，只有用户点“检查更新”才会进入这里的状态。
 */
@Composable
fun UpdateHost() {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val info = UpdateCenter.info

    when (UpdateCenter.stage) {
        UpdateStage.Idle, UpdateStage.Checking -> Unit

        UpdateStage.Prompt -> {
            val current = info ?: return
            AppleDialog(onDismiss = { UpdateCenter.dismiss() }) {
                Text("发现新版本", color = TextMain, fontSize = 20.sp, fontWeight = FontWeight.SemiBold)
                Spacer(Modifier.height(6.dp))
                Text(
                    "${current.versionName}（${current.versionCode}）　当前 ${UpdateChecker.localVersionName}（${UpdateChecker.localVersionCode}）",
                    color = TextSub,
                    fontSize = 12.sp
                )
                Spacer(Modifier.height(14.dp))
                Text(
                    current.updateLog.ifBlank { "本次更新包含问题修复与体验改进。" },
                    color = TextMain,
                    fontSize = 14.sp,
                    lineHeight = 20.sp,
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(max = 240.dp)
                        .verticalScroll(rememberScrollState())
                )
                Spacer(Modifier.height(20.dp))
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    AppleSecondaryButton(
                        text = "暂不更新",
                        onClick = { UpdateCenter.dismiss() },
                        modifier = Modifier.weight(1f)
                    )
                    ApplePrimaryButton(
                        text = "立即更新",
                        onClick = { UpdateCenter.startDownload(context, scope) },
                        modifier = Modifier.weight(1f)
                    )
                }
            }
        }

        UpdateStage.Downloading -> AppleDialog(onDismiss = {}) {
            Text("正在下载新版本", color = TextMain, fontSize = 18.sp, fontWeight = FontWeight.SemiBold)
            Spacer(Modifier.height(14.dp))
            LinearProgressIndicator(
                progress = { UpdateCenter.percent / 100f },
                modifier = Modifier.fillMaxWidth()
            )
            Spacer(Modifier.height(10.dp))
            Text(
                if (UpdateCenter.percent >= 0) {
                    "${UpdateCenter.percent}%　${UpdateCenter.detail}"
                } else {
                    UpdateCenter.detail
                },
                color = TextSub,
                fontSize = 12.sp
            )
            Spacer(Modifier.height(18.dp))
            AppleSecondaryButton(
                text = "取消",
                onClick = { UpdateCenter.dismiss() },
                modifier = Modifier.fillMaxWidth()
            )
        }

        UpdateStage.NeedPermission -> AppleDialog(onDismiss = { UpdateCenter.dismiss() }) {
            Text("需要安装权限", color = TextMain, fontSize = 18.sp, fontWeight = FontWeight.SemiBold)
            Spacer(Modifier.height(10.dp))
            Text(
                "安装包已下载并通过校验。请在系统设置里允许 D课表 安装未知应用，然后回来点“继续安装”。",
                color = TextSub,
                fontSize = 13.sp,
                lineHeight = 19.sp
            )
            Spacer(Modifier.height(18.dp))
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                AppleSecondaryButton(
                    text = "取消",
                    onClick = { UpdateCenter.dismiss() },
                    modifier = Modifier.weight(1f)
                )
                ApplePrimaryButton(
                    text = "继续安装",
                    onClick = { UpdateCenter.continueInstall(context) },
                    modifier = Modifier.weight(1f)
                )
            }
        }

        UpdateStage.Failed -> AppleDialog(onDismiss = { UpdateCenter.dismiss() }) {
            Text("更新没有完成", color = TextMain, fontSize = 18.sp, fontWeight = FontWeight.SemiBold)
            Spacer(Modifier.height(10.dp))
            Text(
                UpdateCenter.message.ifBlank { "下载失败，请稍后重试。" },
                color = Warn,
                fontSize = 13.sp,
                lineHeight = 19.sp
            )
            Spacer(Modifier.height(18.dp))
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                AppleSecondaryButton(
                    text = "关闭",
                    onClick = { UpdateCenter.dismiss() },
                    modifier = Modifier.weight(1f)
                )
                ApplePrimaryButton(
                    text = "重试",
                    onClick = { UpdateCenter.startDownload(context, scope) },
                    modifier = Modifier.weight(1f)
                )
            }
        }

        UpdateStage.Result -> AppleDialog(onDismiss = { UpdateCenter.clearResult() }) {
            Text("检查更新", color = TextMain, fontSize = 18.sp, fontWeight = FontWeight.SemiBold)
            Spacer(Modifier.height(10.dp))
            Text(
                UpdateCenter.resultText.ifBlank { "已完成检查" },
                color = TextMain,
                fontSize = 14.sp,
                lineHeight = 20.sp
            )
            if (UpdateCenter.message.isNotBlank()) {
                Spacer(Modifier.height(6.dp))
                Text(
                    UpdateCenter.message,
                    color = TextSub,
                    fontSize = 11.sp,
                    lineHeight = 17.sp
                )
            }
            Spacer(Modifier.height(18.dp))
            ApplePrimaryButton(
                text = "知道了",
                onClick = { UpdateCenter.clearResult() },
                modifier = Modifier.fillMaxWidth()
            )
        }
    }
}
