package com.diing.helper.feature.auth

import android.webkit.WebView
import android.widget.Toast
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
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
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.diing.helper.AppGraph
import com.diing.helper.data.repo.PasswordSaveResult
import com.diing.helper.domain.CredentialScene
import com.diing.helper.domain.CredentialSites
import com.diing.helper.domain.LoginMemory
import com.diing.helper.domain.PasswordMeta
import com.diing.helper.domain.PasswordRecord
import com.diing.helper.domain.SiteIdentity
import com.diing.helper.ui.AppleDialog
import com.diing.helper.ui.ApplePrimaryButton
import com.diing.helper.ui.AppleSecondaryButton
import com.diing.helper.ui.AppleTextField
import com.diing.helper.ui.AppleToggle
import com.diing.helper.ui.GlassFill
import com.diing.helper.ui.GlassIconButton
import com.diing.helper.ui.GlassOverlay
import com.diing.helper.ui.IsDark
import com.diing.helper.ui.Primary
import com.diing.helper.ui.Success
import com.diing.helper.ui.TextMain
import com.diing.helper.ui.TextSub
import com.diing.helper.ui.Warn
import com.diing.helper.ui.glassSurface
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlin.coroutines.resume

/**
 * 两个 WebView 场景共用的原生登录助手。
 *
 * 边界：
 * - 只在用户显式打开面板或开启记住密码后，向当前可信域名的账号/密码控件写入值；
 * - 不读取网页密码、DOM 文本、Cookie 或认证票据；
 * - 不自动点击网页登录按钮，不代填验证码；
 * - 密码仅在用户主动查看、复制、填充或保存时短暂解密到内存。
 */
@Composable
fun CredentialAssistantHost(
    scene: CredentialScene,
    currentUrl: String,
    finishedUrl: String,
    pageToken: Int,
    siteNameHint: String,
    webView: WebView?,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val pageUrl = finishedUrl
    val page = remember(pageUrl, scene, siteNameHint) {
        CredentialSites.resolve(pageUrl, scene, siteNameHint)
    }

    var memory by remember(scene.key) { mutableStateOf<LoginMemory?>(null) }
    var record by remember(scene.key) { mutableStateOf<PasswordRecord?>(null) }
    var refresh by remember(scene.key) { mutableIntStateOf(0) }
    var autoFilled by remember(scene.key) { mutableStateOf(false) }
    // 已经填过的页面地址：同一个地址只填一次，换页（登录页重新进来）再填。
    var filledUrl by remember(scene.key) { mutableStateOf("") }
    var autoFillStatus by remember(scene.key) { mutableStateOf<String?>(null) }
    var lastLoginSite by remember(scene.key) { mutableStateOf<SiteIdentity?>(null) }
    var lastAccount by remember(scene.key) { mutableStateOf("") }
    var wasLoginPage by remember(scene.key) { mutableStateOf(false) }
    var success by remember(scene.key) { mutableStateOf(false) }
    var successAccount by remember(scene.key) { mutableStateOf("") }
    var sheetOpen by remember(scene.key) { mutableStateOf(false) }
    var sheetRememberDefault by remember(scene.key) { mutableStateOf(false) }
    var disableOpen by remember(scene.key) { mutableStateOf(false) }
    var linkedScenes by remember(scene.key) { mutableStateOf<List<String>>(emptyList()) }

    LaunchedEffect(scene.key, page.domain, pageToken, refresh) {
        memory = AppGraph.loginMemoryRepo.get(scene.key)
        record = memory?.passwordEntryId?.let { AppGraph.passwordBookRepo.get(it) }
        // “已关闭自动填充”的标记是 enabled=false 且不指向任何记录；
        // enabled=false 却仍绑着记录，是旧版本保存时误写下的，这里纠正回开启。
        val staleOff = memory?.let { !it.enabled && it.passwordEntryId != null } == true
        if (staleOff) {
            val saved = record
            if (saved != null) {
                AppGraph.loginMemoryRepo.set(
                    scene = scene.key,
                    enabled = true,
                    siteName = saved.siteName,
                    url = saved.url,
                    domain = saved.domain,
                    account = saved.account,
                    passwordEntryId = saved.id
                )
                memory = AppGraph.loginMemoryRepo.get(scene.key)
            }
        }
        // 本场景还没绑定记录时，直接复用密码本里同一登录站点的记录：
        // 导入课表存过的学校账号，进空闲教室也能自动填充，反过来也一样。
        if (record == null && page.domain.isNotBlank()) {
            val shared = AppGraph.passwordBookRepo.findRecordByDomain(page.domain)
            if (shared != null && !shared.decryptFailed) {
                record = shared
                if (memory == null) {
                    // 从未设置过记住密码：把这条记录同步给当前场景，两边保持一致。
                    AppGraph.loginMemoryRepo.set(
                        scene = scene.key,
                        enabled = true,
                        siteName = shared.siteName,
                        url = shared.url,
                        domain = shared.domain,
                        account = shared.account,
                        passwordEntryId = shared.id
                    )
                    memory = AppGraph.loginMemoryRepo.get(scene.key)
                }
            }
        }
        if (memory?.account?.isNotBlank() == true) lastAccount = memory?.account.orEmpty()
    }

    LaunchedEffect(pageToken, page.url, page.isLoginPage) {
        // 页面切换后不能沿用上一页的“已自动填充”状态。
        autoFillStatus = null
        if (page.isLoginPage && page.domain.isNotBlank()) {
            lastLoginSite = page
            wasLoginPage = true
            if (success) success = false
        } else if (wasLoginPage && CredentialSites.isSuccessPage(page.url, scene)) {
            success = true
            successAccount = lastAccount.ifBlank { memory?.account.orEmpty() }
            wasLoginPage = false
            // 下一次真正退出登录、重新进入登录页时，允许再自动填充一次。
            autoFilled = false
            filledUrl = ""
        }
    }

    LaunchedEffect(
        pageToken,
        page.url,
        page.isLoginPage,
        page.domain,
        memory?.enabled,
        memory?.passwordEntryId,
        record?.id,
        record?.updatedAt,
        webView,
        refresh
    ) {
        // 不再只认“URL 看起来是登录页”：正方/统一认证的登录表单地址各不相同，
        // 能不能填交给脚本判断（页面上没有密码框时脚本什么都不做）。
        if (page.domain.isBlank()) return@LaunchedEffect
        if (filledUrl == page.url) return@LaunchedEffect
        val item = record ?: return@LaunchedEffect
        // 用户显式关闭过自动填充（enabled=false 且不再指向记录）才保持关闭。
        val autoFillOff = memory?.let { !it.enabled && it.passwordEntryId == null } == true
        if (autoFillOff) return@LaunchedEffect
        if (item.decryptFailed) return@LaunchedEffect
        if (!CredentialSites.sameLoginSite(item.domain, page.domain)) return@LaunchedEffect
        val target = webView ?: return@LaunchedEffect
        autoFilled = true
        filledUrl = page.url
        lastAccount = item.account
        val script = CredentialAutofill.buildScript(item.account, item.password)
        // 页面里的登录框有可能是脚本渲染出来的，晚于 onPageFinished，
        // 所以没填上时再试几次，填上就停。
        var filled = false
        var attempt = 0
        while (!filled && attempt < 4) {
            filled = suspendCancellableCoroutine { cont ->
                target.evaluateJavascript(script) { result ->
                    if (cont.isActive) cont.resume(result?.contains("filled") == true)
                }
            }
            if (!filled) {
                attempt++
                delay(700)
            }
        }
        autoFillStatus = when {
            filled -> "已自动填充"
            page.isLoginPage -> "未自动填充，可点“填入登录页”"
            else -> null
        }
    }

    val loginSite = if (page.isLoginPage) page else lastLoginSite
    val showLoginBar = page.isLoginPage && page.domain.isNotBlank() && !success
    val showSuccessBar = success && !page.isLoginPage
    // 登录成功页通常已经跳到教务域名，但登录记忆仍绑定在认证页域名上。
    // 统一按“最近登录页”匹配，避免成功保存时把记住密码误显示为关闭并清掉记忆。
    val manageSite = loginSite
    val activeMemory = memory?.takeIf {
        manageSite != null && manageSite.domain.isNotBlank() &&
            CredentialSites.sameLoginSite(it.domain, manageSite.domain)
    }
    val activeRecord = record?.takeIf {
        manageSite != null && manageSite.domain.isNotBlank() &&
            CredentialSites.sameLoginSite(it.domain, manageSite.domain)
    }
    val rememberEnabled = activeMemory?.enabled == true && activeRecord != null

    Column(modifier = modifier.widthIn(max = 380.dp)) {
        if (showSuccessBar) {
            CredentialSuccessBar(
                account = successAccount,
                onOpen = {
                    sheetRememberDefault = rememberEnabled
                    sheetOpen = true
                }
            )
        } else if (showLoginBar) {
            CredentialLoginBar(
                status = autoFillStatus ?: statusText(activeMemory, activeRecord),
                remember = rememberEnabled,
                onOpen = {
                    sheetRememberDefault = rememberEnabled
                    sheetOpen = true
                },
                onToggle = { checked ->
                    if (checked) {
                        val saved = activeRecord
                        if (saved != null) {
                            scope.launch {
                                AppGraph.loginMemoryRepo.set(
                                    scene = scene.key,
                                    enabled = true,
                                    siteName = saved.siteName,
                                    url = saved.url,
                                    domain = saved.domain,
                                    account = saved.account,
                                    passwordEntryId = saved.id
                                )
                                refresh++
                                Toast.makeText(context, "已开启记住密码", Toast.LENGTH_SHORT).show()
                            }
                        } else {
                            sheetRememberDefault = true
                            sheetOpen = true
                        }
                    } else if (activeMemory?.enabled == true) {
                        scope.launch {
                            linkedScenes = record?.let {
                                AppGraph.loginMemoryRepo.memoriesForEntry(it.id)
                                    .map { item -> sceneLabel(item.scene) }
                            }.orEmpty()
                            disableOpen = true
                        }
                    }
                }
            )
        }
    }

    val siteForSheet = loginSite
    val sheetRecord = if (siteForSheet != null) {
        record?.takeIf { CredentialSites.sameLoginSite(it.domain, siteForSheet.domain) }
    } else {
        null
    }
    if (sheetOpen && siteForSheet != null && siteForSheet.domain.isNotBlank()) {
        CredentialSheet(
            scene = scene,
            site = siteForSheet,
            initialAccount = sheetRecord?.account ?: lastAccount,
            initialPassword = sheetRecord?.password.orEmpty(),
            initialNote = sheetRecord?.note.orEmpty(),
            initialRemember = sheetRememberDefault,
            canFill = page.isLoginPage,
            onDismiss = { sheetOpen = false },
            onFill = { account, password ->
                webView?.evaluateJavascript(CredentialAutofill.buildScript(account, password)) {
                    Toast.makeText(context, "已填入登录页，请点击网页登录按钮", Toast.LENGTH_SHORT).show()
                }
            },
            onSaved = { meta ->
                lastAccount = meta.account
                successAccount = meta.account
                refresh++
                Toast.makeText(context, "已保存到密码本", Toast.LENGTH_SHORT).show()
            }
        )
    }

    if (disableOpen) {
        AppleDialog(onDismiss = { disableOpen = false }) {
            Text("关闭记住密码", style = MaterialTheme.typography.titleLarge, color = TextMain)
            Spacer(Modifier.height(8.dp))
            Text(
                "关闭后，当前场景不再自动填充，密码本中的记录仍然保留。" +
                    if (linkedScenes.size > 1) "该密码同时被${linkedScenes.joinToString("、")}使用，删除会影响这些场景。" else "",
                color = TextSub,
                fontSize = 14.sp,
                lineHeight = 21.sp
            )
            Spacer(Modifier.height(18.dp))
            AppleSecondaryButton(
                text = "取消",
                onClick = { disableOpen = false },
                modifier = Modifier.fillMaxWidth()
            )
            Spacer(Modifier.height(8.dp))
            ApplePrimaryButton(
                text = "仅关闭自动填充",
                onClick = {
                    scope.launch {
                        val saved = record
                        if (saved != null) {
                            // 保留“已关闭”这条状态（不指向记录），
                            // 下次进入不会被自动打开，也不会再自动写回开启。
                            AppGraph.loginMemoryRepo.set(
                                scene = scene.key,
                                enabled = false,
                                siteName = saved.siteName,
                                url = saved.url,
                                domain = saved.domain,
                                account = saved.account,
                                passwordEntryId = null
                            )
                        } else {
                            AppGraph.loginMemoryRepo.clear(scene.key)
                        }
                        disableOpen = false
                        refresh++
                        Toast.makeText(context, "已关闭记住密码", Toast.LENGTH_SHORT).show()
                    }
                },
                modifier = Modifier.fillMaxWidth()
            )
            if (record != null) {
                Spacer(Modifier.height(8.dp))
                ApplePrimaryButton(
                    text = "关闭并删除密码记录",
                    onClick = {
                        scope.launch {
                            val saved = record ?: return@launch
                            AppGraph.loginMemoryRepo.clearForEntry(saved.id)
                            AppGraph.passwordBookRepo.delete(saved.id)
                            disableOpen = false
                            refresh++
                            Toast.makeText(context, "已关闭并删除密码记录", Toast.LENGTH_SHORT).show()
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
private fun CredentialLoginBar(
    status: String,
    remember: Boolean,
    onOpen: () -> Unit,
    onToggle: (Boolean) -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .glassSurface(
                shape = RoundedCornerShape(20.dp),
                tint = GlassOverlay,
                blur = true,
                blurRadius = 18.dp,
                fallbackTint = if (IsDark) Color(0xFF1C1C1E).copy(alpha = 0.94f)
                else Color.White.copy(alpha = 0.92f)
            )
            .clickable(onClick = onOpen)
            .padding(horizontal = 12.dp, vertical = 9.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            Modifier.size(34.dp).background(Primary.copy(alpha = 0.13f), CircleShape),
            contentAlignment = Alignment.Center
        ) {
            Icon(Icons.Filled.Lock, contentDescription = null, tint = Primary, modifier = Modifier.size(17.dp))
        }
        Spacer(Modifier.width(9.dp))
        Column(Modifier.weight(1f)) {
            Text("登录助手", fontSize = 12.sp, fontWeight = FontWeight.SemiBold, color = TextMain)
            Text(status, fontSize = 10.sp, color = TextSub, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
        AppleToggle(checked = remember, onCheckedChange = onToggle)
    }
}

@Composable
private fun CredentialSuccessBar(
    account: String,
    onOpen: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .glassSurface(
                shape = RoundedCornerShape(20.dp),
                tint = GlassOverlay,
                blur = true,
                blurRadius = 18.dp,
                fallbackTint = if (IsDark) Color(0xFF1C1C1E).copy(alpha = 0.94f)
                else Color.White.copy(alpha = 0.92f)
            )
            .padding(horizontal = 12.dp, vertical = 9.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(Icons.Filled.CheckCircle, contentDescription = null, tint = Success, modifier = Modifier.size(26.dp))
        Spacer(Modifier.width(9.dp))
        Column(Modifier.weight(1f)) {
            Text("登录成功", fontSize = 12.sp, fontWeight = FontWeight.SemiBold, color = TextMain)
            Text(
                if (account.isBlank()) "可保存本次登录到密码本" else maskAccount(account) + " · 可保存到密码本",
                fontSize = 10.sp,
                color = TextSub,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
        Box(
            Modifier
                .background(Primary, RoundedCornerShape(10.dp))
                .clickable(onClick = onOpen)
                .padding(horizontal = 11.dp, vertical = 7.dp)
        ) {
            Text("保存", fontSize = 11.sp, fontWeight = FontWeight.SemiBold, color = Color.White)
        }
    }
}

@Composable
private fun CredentialSheet(
    scene: CredentialScene,
    site: SiteIdentity,
    initialAccount: String,
    initialPassword: String,
    initialNote: String,
    initialRemember: Boolean,
    canFill: Boolean,
    onDismiss: () -> Unit,
    onFill: (String, String) -> Unit,
    onSaved: (PasswordMeta) -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var account by remember(site.domain, initialAccount) { mutableStateOf(initialAccount) }
    var password by remember(site.domain, initialPassword) { mutableStateOf(initialPassword) }
    var note by remember(site.domain, initialNote) { mutableStateOf(initialNote) }
    var remember by remember(site.domain, initialRemember) { mutableStateOf(initialRemember) }
    var showPassword by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf<String?>(null) }
    var duplicate by remember { mutableStateOf<PasswordMeta?>(null) }
    var duplicateFillAfter by remember { mutableStateOf(false) }
    var saving by remember { mutableStateOf(false) }

    fun saveWith(id: String?, createdAt: Long? = null, fillAfter: Boolean = false) {
        val cleanAccount = account.trim()
        if (cleanAccount.isEmpty()) {
            error = "请填写账号"
            return
        }
        if (password.isEmpty()) {
            error = "请填写密码"
            return
        }
        error = null
        saving = true
        scope.launch {
            fun finish(meta: PasswordMeta) {
                saving = false
                onSaved(meta)
                if (fillAfter && canFill) {
                    onFill(meta.account, password)
                }
                onDismiss()
            }

            when (
                val result = AppGraph.passwordBookRepo.save(
                    id = id,
                    siteName = site.siteName,
                    url = site.url,
                    domain = site.domain,
                    account = cleanAccount,
                    password = password,
                    note = note,
                    source = scene.source,
                    createdAt = createdAt
                )
            ) {
                is PasswordSaveResult.Saved -> {
                    rememberForScene(scene, result.meta, remember)
                    finish(result.meta)
                }
                is PasswordSaveResult.Duplicate -> {
                    val existing = AppGraph.passwordBookRepo.get(result.meta.id)
                    if (existing != null && !existing.decryptFailed && existing.password == password) {
                        // 同一站点、同一账号、密码也一致：直接沿用密码本里的那条，
                        // 不再追问“是否更新原记录”。
                        rememberForScene(scene, result.meta, remember)
                        finish(result.meta)
                    } else {
                        saving = false
                        duplicateFillAfter = fillAfter
                        duplicate = result.meta
                    }
                }
            }
        }
    }

    fun fillOnly() {
        val cleanAccount = account.trim()
        if (cleanAccount.isEmpty()) {
            error = "请填写账号"
            return
        }
        if (password.isEmpty()) {
            error = "请填写密码"
            return
        }
        error = null
        if (remember) {
            saveWith(id = null, fillAfter = true)
        } else {
            onFill(cleanAccount, password)
            onDismiss()
        }
    }

    AppleDialog(onDismiss = { if (!saving) onDismiss() }) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(
                text = if (duplicate != null) "记录已存在" else "登录信息",
                style = MaterialTheme.typography.titleLarge,
                color = TextMain,
                modifier = Modifier.weight(1f)
            )
            GlassIconButton(
                icon = Icons.Filled.Close,
                contentDescription = "关闭",
                onClick = { if (!saving) onDismiss() },
                modifier = Modifier.size(32.dp)
            )
        }
        Spacer(Modifier.height(6.dp))
        if (duplicate != null) {
            Text(
                "密码本中已经有「${duplicate!!.siteName} · ${duplicate!!.account}」。是否更新原记录？",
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
                        val target = duplicate
                        if (target != null) {
                            duplicate = null
                            saveWith(target.id, target.createdAt, duplicateFillAfter)
                        }
                    },
                    modifier = Modifier.weight(1f)
                )
            }
            return@AppleDialog
        }

        Column(
            modifier = Modifier
                .heightIn(max = 560.dp)
                .verticalScroll(rememberScrollState())
        ) {
            Text(site.siteName, fontSize = 12.sp, color = Primary, fontWeight = FontWeight.SemiBold)
            Text(
                site.url.ifBlank { site.domain },
                fontSize = 10.sp,
                color = TextSub,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )
            Spacer(Modifier.height(14.dp))
            AppleTextField(
                value = account,
                onValueChange = { account = it; error = null },
                modifier = Modifier.fillMaxWidth(),
                label = { Text("账号") },
                placeholder = { Text("学号 / 用户名") },
                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Next),
                singleLine = true
            )
            Spacer(Modifier.height(9.dp))
            AppleTextField(
                value = password,
                onValueChange = { password = it; error = null },
                modifier = Modifier.fillMaxWidth(),
                label = { Text("密码") },
                placeholder = { Text("输入密码") },
                trailingIcon = {
                    GlassIconButton(
                        icon = if (showPassword) Icons.Filled.VisibilityOff else Icons.Filled.Visibility,
                        contentDescription = if (showPassword) "隐藏密码" else "显示密码",
                        onClick = { showPassword = !showPassword },
                        modifier = Modifier.size(32.dp)
                    )
                },
                keyboardOptions = KeyboardOptions(
                    keyboardType = KeyboardType.Password,
                    imeAction = ImeAction.Done
                ),
                visualTransformation = if (showPassword) VisualTransformation.None
                else PasswordVisualTransformation(),
                singleLine = true
            )
            Spacer(Modifier.height(9.dp))
            AppleTextField(
                value = note,
                onValueChange = { note = it },
                modifier = Modifier.fillMaxWidth(),
                label = { Text("备注（可选）") },
                placeholder = { Text("例如：学校统一认证") },
                singleLine = true
            )
            Spacer(Modifier.height(8.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text("记住密码", fontSize = 13.sp, fontWeight = FontWeight.Medium, color = TextMain)
                    Text("下次自动填充，不自动提交", fontSize = 10.sp, color = TextSub)
                }
                AppleToggle(checked = remember, onCheckedChange = { remember = it })
            }
            if (error != null) {
                Spacer(Modifier.height(6.dp))
                Text(error!!, color = Warn, fontSize = 11.sp)
            }
            Spacer(Modifier.height(14.dp))
            ApplePrimaryButton(
                text = if (saving) "保存中…" else "保存到密码本",
                onClick = { saveWith(id = null) },
                enabled = !saving,
                modifier = Modifier.fillMaxWidth()
            )
            if (canFill) {
                Spacer(Modifier.height(8.dp))
                AppleSecondaryButton(
                    text = "填入登录页",
                    onClick = { fillOnly() },
                    enabled = !saving,
                    modifier = Modifier.fillMaxWidth()
                )
            }
            Spacer(Modifier.height(8.dp))
            Text(
                "密码仅保存在本机，使用 Android Keystore 加密。",
                color = TextSub,
                fontSize = 10.sp,
                modifier = Modifier.align(Alignment.CenterHorizontally)
            )
        }
    }
}

private fun statusText(memory: LoginMemory?, record: PasswordRecord?): String = when {
    memory?.enabled == true && record != null -> "已记住 " + maskAccount(record.account)
    record != null -> "已保存账号 · 可开启记住密码"
    else -> "填写账号并记住密码"
}

private fun maskAccount(account: String): String {
    if (account.length <= 4) return account
    return account.take(3) + "***" + account.takeLast(2)
}

/**
 * 把密码本记录绑定到当前场景的“记住密码”。
 * 未勾选记住密码时只保存到密码本、清掉本场景的绑定（交给下次进入时自动绑定），
 * 不能写成 enabled=false，否则这一场景会一直被当成“用户已关闭自动填充”。
 */
private suspend fun rememberForScene(
    scene: CredentialScene,
    meta: PasswordMeta,
    remember: Boolean
) {
    if (!remember) {
        AppGraph.loginMemoryRepo.clear(scene.key)
        return
    }
    AppGraph.loginMemoryRepo.set(
        scene = scene.key,
        enabled = true,
        siteName = meta.siteName,
        url = meta.url,
        domain = meta.domain,
        account = meta.account,
        passwordEntryId = meta.id
    )
}

private fun sceneLabel(scene: String): String = when (scene) {
    "import" -> "导入课表"
    "empty_classroom" -> "空闲教室"
    else -> scene
}
