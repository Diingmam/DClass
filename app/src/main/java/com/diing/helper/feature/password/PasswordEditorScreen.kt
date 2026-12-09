package com.diing.helper.feature.password

import android.widget.Toast
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.diing.helper.AppGraph
import com.diing.helper.data.repo.PasswordSaveResult
import com.diing.helper.domain.CredentialSites
import com.diing.helper.domain.PasswordMeta
import com.diing.helper.domain.PasswordSource
import com.diing.helper.ui.AppleDialog
import com.diing.helper.ui.ApplePrimaryButton
import com.diing.helper.ui.AppleSecondaryButton
import com.diing.helper.ui.AppleTextField
import com.diing.helper.ui.GlassFill
import com.diing.helper.ui.GlassIconButton
import com.diing.helper.ui.IsDark
import com.diing.helper.ui.Primary
import com.diing.helper.ui.SimpleTopBar
import com.diing.helper.ui.TextMain
import com.diing.helper.ui.TextSub
import com.diing.helper.ui.Warn
import com.diing.helper.ui.glassSurface
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
fun PasswordEditorScreen(
    entryId: String?,
    onBack: () -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var recordId by remember(entryId) { mutableStateOf(entryId) }
    var siteName by remember(entryId) { mutableStateOf("") }
    var url by remember(entryId) { mutableStateOf("") }
    var account by remember(entryId) { mutableStateOf("") }
    var password by remember(entryId) { mutableStateOf("") }
    var note by remember(entryId) { mutableStateOf("") }
    var source by remember(entryId) { mutableStateOf(PasswordSource.MANUAL.key) }
    var createdAt by remember(entryId) { mutableStateOf(0L) }
    var showPassword by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf<String?>(null) }
    var loading by remember { mutableStateOf(entryId != null) }
    var duplicate by remember { mutableStateOf<PasswordMeta?>(null) }

    LaunchedEffect(entryId) {
        if (entryId == null) {
            loading = false
            return@LaunchedEffect
        }
        val record = AppGraph.passwordBookRepo.get(entryId)
        if (record == null) {
            error = "这条密码记录已经不存在"
            loading = false
            return@LaunchedEffect
        }
        recordId = record.id
        siteName = record.siteName
        url = record.url
        account = record.account
        password = record.password
        note = record.note
        source = record.source
        createdAt = record.createdAt
        if (record.decryptFailed) {
            error = "原密码无法解密，请重新输入密码后保存"
        }
        loading = false
    }

    fun performSave(id: String?, created: Long) {
        val cleanSite = siteName.trim()
        val cleanUrl = url.trim()
        val cleanAccount = account.trim()
        if (cleanSite.isEmpty()) {
            error = "请填写网站或应用名称"
            return
        }
        if (cleanUrl.isEmpty()) {
            error = "请填写登录网址；应用账号可填 app://应用名"
            return
        }
        if (cleanAccount.isEmpty()) {
            error = "请填写登录账号"
            return
        }
        if (password.isEmpty()) {
            error = "请填写登录密码"
            return
        }
        error = null
        scope.launch {
            val domain = CredentialSites.hostOf(cleanUrl).ifBlank {
                "app:" + cleanSite.lowercase(Locale.getDefault())
            }
            when (
                val result = AppGraph.passwordBookRepo.save(
                    id = id,
                    siteName = cleanSite,
                    url = cleanUrl,
                    domain = domain,
                    account = cleanAccount,
                    password = password,
                    note = note,
                    source = source,
                    createdAt = created
                )
            ) {
                is PasswordSaveResult.Saved -> {
                    Toast.makeText(context, "密码已保存", Toast.LENGTH_SHORT).show()
                    onBack()
                }
                is PasswordSaveResult.Duplicate -> {
                    duplicate = result.meta
                }
            }
        }
    }

    Column(Modifier.fillMaxSize()) {
        SimpleTopBar(
            title = if (entryId == null) "新增密码" else "编辑密码",
            onBack = onBack,
            actions = {
                GlassIconButton(
                    Icons.Filled.Check,
                    "保存",
                    onClick = { performSave(recordId, createdAt) }
                )
            }
        )

        if (loading) {
            Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                Text("正在读取…", color = TextSub, fontSize = 14.sp)
            }
        } else {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 14.dp, vertical = 4.dp)
                    .padding(bottom = 36.dp),
                verticalArrangement = Arrangement.spacedBy(11.dp)
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .glassSurface(
                            shape = RoundedCornerShape(18.dp),
                            tint = GlassFill,
                            blur = true,
                            blurRadius = 16.dp,
                            fallbackTint = if (IsDark) Color(0xFF1C1C1E).copy(alpha = 0.94f)
                            else Color.White.copy(alpha = 0.92f)
                        )
                        .padding(horizontal = 13.dp, vertical = 11.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(Icons.Filled.Lock, contentDescription = null, tint = Primary, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(9.dp))
                    Text(
                        "密码只保存在本机，使用 AES-GCM 加密，不上传网络。",
                        color = TextSub,
                        fontSize = 12.sp,
                        lineHeight = 18.sp
                    )
                }

                AppleTextField(
                    value = siteName,
                    onValueChange = { siteName = it },
                    modifier = Modifier.fillMaxWidth(),
                    label = { Text("网站或应用名称") },
                    placeholder = { Text("例如：广西中医药大学统一身份认证") },
                    singleLine = true
                )
                AppleTextField(
                    value = url,
                    onValueChange = { url = it },
                    modifier = Modifier.fillMaxWidth(),
                    label = { Text("登录网址") },
                    placeholder = { Text("https://... 或 app://应用名") },
                    keyboardOptions = KeyboardOptions(
                        keyboardType = KeyboardType.Uri,
                        imeAction = ImeAction.Next
                    ),
                    singleLine = true
                )
                AppleTextField(
                    value = account,
                    onValueChange = { account = it },
                    modifier = Modifier.fillMaxWidth(),
                    label = { Text("登录账号") },
                    placeholder = { Text("学号 / 手机号 / 用户名") },
                    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Next),
                    singleLine = true
                )
                AppleTextField(
                    value = password,
                    onValueChange = {
                        password = it
                        if (error?.contains("密码") == true) error = null
                    },
                    modifier = Modifier.fillMaxWidth(),
                    label = { Text("登录密码") },
                    placeholder = { Text("输入密码") },
                    trailingIcon = {
                        GlassIconButton(
                            icon = if (showPassword) Icons.Filled.VisibilityOff else Icons.Filled.Visibility,
                            contentDescription = if (showPassword) "隐藏密码" else "显示密码",
                            onClick = { showPassword = !showPassword },
                            modifier = Modifier.size(34.dp)
                        )
                    },
                    keyboardOptions = KeyboardOptions(
                        keyboardType = KeyboardType.Password,
                        imeAction = ImeAction.Next
                    ),
                    visualTransformation = if (showPassword) VisualTransformation.None
                    else PasswordVisualTransformation(),
                    singleLine = true
                )
                AppleTextField(
                    value = note,
                    onValueChange = { note = it },
                    modifier = Modifier.fillMaxWidth(),
                    label = { Text("备注（可选）") },
                    placeholder = { Text("例如：教务系统学期账号") },
                    singleLine = false,
                    minLines = 3,
                    maxLines = 5,
                    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done)
                )

                if (error != null) {
                    Text(error!!, color = Warn, fontSize = 12.sp, lineHeight = 18.sp)
                }

                Spacer(Modifier.height(4.dp))
                ApplePrimaryButton(
                    text = "保存到密码本",
                    onClick = { performSave(recordId, createdAt) },
                    modifier = Modifier.fillMaxWidth()
                )

                if (entryId != null && createdAt > 0) {
                    Text(
                        "创建于 " + formatTime(createdAt),
                        color = TextSub.copy(alpha = 0.75f),
                        fontSize = 10.sp,
                        modifier = Modifier.align(Alignment.CenterHorizontally)
                    )
                }
            }
        }
    }

    val duplicateTarget = duplicate
    if (duplicateTarget != null) {
        AppleDialog(onDismiss = { duplicate = null }) {
            Text("记录已存在", style = MaterialTheme.typography.titleLarge, color = TextMain)
            Spacer(Modifier.height(8.dp))
            Text(
                "密码本中已经有「${duplicateTarget.siteName} · ${duplicateTarget.account}」。是否用当前内容更新原记录？",
                color = TextSub,
                fontSize = 14.sp,
                lineHeight = 21.sp
            )
            Spacer(Modifier.height(20.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                AppleSecondaryButton(
                    text = "取消",
                    onClick = { duplicate = null },
                    modifier = Modifier.weight(1f)
                )
                ApplePrimaryButton(
                    text = "更新密码",
                    onClick = {
                        val target = duplicateTarget
                        duplicate = null
                        recordId = target.id
                        createdAt = target.createdAt
                        performSave(target.id, target.createdAt)
                    },
                    modifier = Modifier.weight(1f)
                )
            }
        }
    }
}

private fun formatTime(millis: Long): String =
    SimpleDateFormat("yyyy-MM-dd HH:mm", Locale.getDefault()).format(Date(millis))
