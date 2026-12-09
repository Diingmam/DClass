package com.diing.helper.feature.password

import android.content.ClipData
import android.content.ClipDescription
import android.content.ClipboardManager
import android.content.Context
import android.os.PersistableBundle
import android.widget.Toast
import androidx.compose.animation.Crossfade
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Search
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
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.diing.helper.AppGraph
import com.diing.helper.domain.LoginMemory
import com.diing.helper.domain.PasswordMeta
import com.diing.helper.domain.PasswordSource
import com.diing.helper.ui.AppleConfirmDialog
import com.diing.helper.ui.AppleDialog
import com.diing.helper.ui.ApplePrimaryButton
import com.diing.helper.ui.AppleSecondaryButton
import com.diing.helper.ui.AppleTextField
import com.diing.helper.ui.GlassFill
import com.diing.helper.ui.GlassIconButton
import com.diing.helper.ui.GlassOverlay
import com.diing.helper.ui.IsDark
import com.diing.helper.ui.Primary
import com.diing.helper.ui.TextMain
import com.diing.helper.ui.TextSub
import com.diing.helper.ui.Warn
import com.diing.helper.ui.glassSurface
import com.diing.helper.ui.SimpleTopBar
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
fun PasswordBookScreen(
    onBack: () -> Unit,
    onAdd: () -> Unit,
    onEdit: (String) -> Unit
) {
    val records by AppGraph.passwordBookRepo.entries.collectAsStateWithLifecycle(emptyList())
    var query by remember { mutableStateOf("") }
    var deleteTarget by remember { mutableStateOf<PasswordMeta?>(null) }
    var linkedMemories by remember { mutableStateOf<List<LoginMemory>>(emptyList()) }
    val scope = rememberCoroutineScope()
    val context = LocalContext.current

    val filtered = remember(records, query) {
        val q = query.trim()
        if (q.isEmpty()) records else records.filter {
            it.siteName.contains(q, ignoreCase = true) ||
                it.account.contains(q, ignoreCase = true) ||
                it.note.contains(q, ignoreCase = true) ||
                it.url.contains(q, ignoreCase = true)
        }
    }

    Column(Modifier.fillMaxSize()) {
        SimpleTopBar(
            title = "密码本",
            onBack = onBack,
            actions = {
                GlassIconButton(Icons.Filled.Add, "添加密码", onAdd)
            }
        )

        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(start = 14.dp, end = 14.dp, top = 2.dp, bottom = 36.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            item {
                SecuritySummary(count = records.size)
            }
            item {
                AppleTextField(
                    value = query,
                    onValueChange = { query = it },
                    modifier = Modifier.fillMaxWidth(),
                    placeholder = { Text("搜索网站、账号或备注") },
                    leadingIcon = {
                        Icon(Icons.Filled.Search, contentDescription = null, tint = TextSub, modifier = Modifier.size(19.dp))
                    },
                    singleLine = true
                )
            }
            if (filtered.isEmpty()) {
                item {
                    Box(Modifier.fillMaxWidth().padding(top = 70.dp), contentAlignment = Alignment.Center) {
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            Icon(
                                Icons.Filled.Lock,
                                contentDescription = null,
                                tint = TextSub.copy(alpha = 0.55f),
                                modifier = Modifier.size(34.dp)
                            )
                            Spacer(Modifier.height(10.dp))
                            Text(
                                if (records.isEmpty()) "还没有保存的密码\n点右上角 + 手动添加" else "没有找到匹配的记录",
                                color = TextSub,
                                fontSize = 14.sp,
                                lineHeight = 21.sp,
                                style = MaterialTheme.typography.bodyMedium
                            )
                        }
                    }
                }
            } else {
                items(filtered, key = { it.id }) { record ->
                    PasswordCard(
                        record = record,
                        onEdit = { onEdit(record.id) },
                        onDelete = {
                            scope.launch {
                                linkedMemories = AppGraph.loginMemoryRepo.memoriesForEntry(record.id)
                                deleteTarget = record
                            }
                        }
                    )
                }
            }
        }
    }

    val target = deleteTarget
    if (target != null) {
        if (linkedMemories.isEmpty()) {
            AppleConfirmDialog(
                title = "删除密码",
                message = "删除「${target.siteName} · ${target.account}」后无法恢复。",
                confirmText = "删除",
                destructive = true,
                onConfirm = {
                    scope.launch {
                        AppGraph.passwordBookRepo.delete(target.id)
                        deleteTarget = null
                        Toast.makeText(context, "密码已删除", Toast.LENGTH_SHORT).show()
                    }
                },
                onDismiss = { deleteTarget = null }
            )
        } else {
            AppleDialog(onDismiss = { deleteTarget = null }) {
                Text("删除密码", style = MaterialTheme.typography.titleLarge, color = TextMain)
                Spacer(Modifier.height(8.dp))
                Text(
                    "「${target.siteName} · ${target.account}」同时被" +
                        linkedMemories.joinToString("、") { sceneLabel(it.scene) } +
                        "的记住密码使用。是否一并清除这些登录记忆？",
                    color = TextSub,
                    fontSize = 14.sp,
                    lineHeight = 21.sp
                )
                Spacer(Modifier.height(18.dp))
                AppleSecondaryButton(
                    text = "取消",
                    onClick = { deleteTarget = null },
                    modifier = Modifier.fillMaxWidth()
                )
                Spacer(Modifier.height(8.dp))
                ApplePrimaryButton(
                    text = "仅删除密码",
                    onClick = {
                        scope.launch {
                            AppGraph.passwordBookRepo.delete(target.id)
                            deleteTarget = null
                            Toast.makeText(context, "密码已删除，登录记忆保留但会失效", Toast.LENGTH_SHORT).show()
                        }
                    },
                    modifier = Modifier.fillMaxWidth(),
                    background = Warn
                )
                Spacer(Modifier.height(8.dp))
                ApplePrimaryButton(
                    text = "同时清除登录记忆",
                    onClick = {
                        scope.launch {
                            AppGraph.loginMemoryRepo.clearForEntry(target.id)
                            AppGraph.passwordBookRepo.delete(target.id)
                            deleteTarget = null
                            Toast.makeText(context, "密码与关联登录记忆已删除", Toast.LENGTH_SHORT).show()
                        }
                    },
                    modifier = Modifier.fillMaxWidth(),
                    background = Warn
                )
            }
        }
    }
}

@Composable
private fun SecuritySummary(count: Int) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .glassSurface(
                shape = RoundedCornerShape(22.dp),
                tint = GlassOverlay,
                blur = true,
                blurRadius = 18.dp,
                fallbackTint = if (IsDark) Color(0xFF1C1C1E).copy(alpha = 0.94f) else Color.White.copy(alpha = 0.92f)
            )
            .padding(horizontal = 16.dp, vertical = 14.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            Modifier.size(42.dp).background(Primary.copy(alpha = 0.13f), CircleShape),
            contentAlignment = Alignment.Center
        ) {
            Icon(Icons.Filled.Lock, contentDescription = null, tint = Primary, modifier = Modifier.size(21.dp))
        }
        Spacer(Modifier.width(12.dp))
        Column(Modifier.weight(1f)) {
            Text("$count 条账号密码", fontSize = 15.sp, fontWeight = FontWeight.SemiBold, color = TextMain)
            Text("AES-GCM 加密 · 密钥由 Android Keystore 保护", fontSize = 11.sp, color = TextSub)
        }
    }
}

@Composable
private fun PasswordCard(
    record: PasswordMeta,
    onEdit: () -> Unit,
    onDelete: () -> Unit
) {
    var visible by remember(record.id, record.updatedAt) { mutableStateOf(false) }
    var plain by remember(record.id, record.updatedAt) { mutableStateOf<String?>(null) }
    var decryptFailed by remember(record.id, record.updatedAt) { mutableStateOf(false) }
    val scope = rememberCoroutineScope()
    val context = LocalContext.current

    fun loadPassword(onLoaded: (String) -> Unit) {
        scope.launch {
            val item = AppGraph.passwordBookRepo.get(record.id)
            if (item == null || item.decryptFailed) {
                decryptFailed = true
                Toast.makeText(context, "无法解密，请重新保存这条密码", Toast.LENGTH_SHORT).show()
            } else {
                plain = item.password
                onLoaded(item.password)
            }
        }
    }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .glassSurface(
                shape = RoundedCornerShape(22.dp),
                tint = GlassFill,
                blur = true,
                blurRadius = 18.dp,
                fallbackTint = if (IsDark) Color(0xFF1C1C1E).copy(alpha = 0.94f) else Color.White.copy(alpha = 0.92f)
            )
            .padding(16.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(
                Modifier.size(40.dp).background(Primary.copy(alpha = 0.11f), RoundedCornerShape(12.dp)),
                contentAlignment = Alignment.Center
            ) {
                Icon(Icons.Filled.Lock, contentDescription = null, tint = Primary, modifier = Modifier.size(19.dp))
            }
            Spacer(Modifier.width(11.dp))
            Column(Modifier.weight(1f)) {
                Text(
                    record.siteName,
                    fontSize = 15.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = TextMain,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    record.url.ifBlank { record.domain },
                    fontSize = 10.sp,
                    color = TextSub,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            Text(
                PasswordSource.fromKey(record.source).label,
                fontSize = 10.sp,
                color = Primary,
                modifier = Modifier
                    .background(Primary.copy(alpha = 0.10f), RoundedCornerShape(8.dp))
                    .padding(horizontal = 7.dp, vertical = 3.dp)
            )
        }

        Spacer(Modifier.height(12.dp))
        CredentialRow(
            label = "账号",
            value = record.account,
            onCopy = { copyCredential(context, "账号", record.account, sensitive = false) }
        )
        Spacer(Modifier.height(7.dp))
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text("密码", fontSize = 11.sp, color = TextSub, modifier = Modifier.width(38.dp))
            Box(Modifier.weight(1f)) {
                Crossfade(
                    targetState = visible,
                    animationSpec = tween(180),
                    label = "passwordVisibility"
                ) { shown ->
                    Text(
                        if (shown) (plain ?: "••••••••") else "••••••••",
                        fontSize = 14.sp,
                        color = TextMain,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
            if (decryptFailed) {
                Text("需重存", fontSize = 10.sp, color = Warn)
            } else {
                GlassIconButton(
                    icon = if (visible) Icons.Filled.VisibilityOff else Icons.Filled.Visibility,
                    contentDescription = if (visible) "隐藏密码" else "显示密码",
                    onClick = {
                        if (visible) {
                            visible = false
                        } else {
                            visible = true
                            if (plain == null) loadPassword { }
                        }
                    },
                    modifier = Modifier.size(32.dp)
                )
            }
            GlassIconButton(
                icon = Icons.Filled.ContentCopy,
                contentDescription = "复制密码",
                onClick = {
                    val cached = plain
                    if (cached != null) {
                        copyCredential(context, "密码", cached, sensitive = true)
                    } else {
                        loadPassword { copyCredential(context, "密码", it, sensitive = true) }
                    }
                },
                modifier = Modifier.size(32.dp)
            )
        }

        if (record.note.isNotBlank()) {
            Spacer(Modifier.height(8.dp))
            Text(record.note, fontSize = 12.sp, color = TextSub, lineHeight = 18.sp, maxLines = 3, overflow = TextOverflow.Ellipsis)
        }

        Spacer(Modifier.height(9.dp))
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(
                "更新于 " + formatTime(record.updatedAt),
                fontSize = 10.sp,
                color = TextSub.copy(alpha = 0.78f),
                modifier = Modifier.weight(1f)
            )
            GlassIconButton(Icons.Filled.Edit, "编辑密码", onEdit, modifier = Modifier.size(32.dp))
            Spacer(Modifier.width(2.dp))
            GlassIconButton(
                Icons.Filled.Delete,
                "删除密码",
                onDelete,
                modifier = Modifier.size(32.dp),
                tint = Warn
            )
        }
    }
}

@Composable
private fun CredentialRow(
    label: String,
    value: String,
    onCopy: () -> Unit
) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Text(label, fontSize = 11.sp, color = TextSub, modifier = Modifier.width(38.dp))
        Text(
            value,
            fontSize = 14.sp,
            color = TextMain,
            modifier = Modifier.weight(1f),
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
        GlassIconButton(
            icon = Icons.Filled.ContentCopy,
            contentDescription = "复制$label",
            onClick = onCopy,
            modifier = Modifier.size(32.dp)
        )
    }
}

private fun copyCredential(context: Context, label: String, value: String, sensitive: Boolean) {
    if (value.isEmpty()) return
    val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
    val clip = ClipData.newPlainText(label, value)
    if (sensitive) {
        clip.description.extras = PersistableBundle().apply {
            putBoolean(ClipDescription.EXTRA_IS_SENSITIVE, true)
        }
    }
    clipboard.setPrimaryClip(clip)
    Toast.makeText(context, "${label}已复制", Toast.LENGTH_SHORT).show()
}

private fun formatTime(millis: Long): String =
    SimpleDateFormat("yyyy-MM-dd HH:mm", Locale.getDefault()).format(Date(millis))

private fun sceneLabel(scene: String): String = when (scene) {
    "import" -> "导入课表"
    "empty_classroom" -> "空闲教室"
    else -> scene
}
