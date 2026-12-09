@file:OptIn(ExperimentalMaterial3Api::class)

package com.diing.helper.feature.importweb

import android.annotation.SuppressLint
import android.content.Context
import android.content.Intent
import android.os.Handler
import android.os.Looper
import android.webkit.CookieManager
import android.webkit.JavascriptInterface
import android.webkit.WebView
import android.webkit.WebViewClient
import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.automirrored.filled.List
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.content.FileProvider
import com.diing.helper.AppGraph
import com.diing.helper.domain.CourseHtmlParser
import com.diing.helper.domain.CredentialScene
import com.diing.helper.domain.ImportedCourse
import com.diing.helper.domain.RecentSchools
import com.diing.helper.domain.School
import com.diing.helper.domain.SchoolCatalog
import com.diing.helper.domain.ShiguangImport
import com.diing.helper.domain.recentKey
import com.diing.helper.feature.auth.CredentialAssistantHost
import com.diing.helper.ui.AppleConfirmDialog
import com.diing.helper.ui.AppleDialog
import com.diing.helper.ui.ApplePrimaryButton
import com.diing.helper.ui.AppleSecondaryButton
import com.diing.helper.ui.AppleTextField
import com.diing.helper.ui.Bg
import com.diing.helper.ui.CardWhite
import com.diing.helper.ui.CourseColors
import com.diing.helper.ui.GlassFill
import com.diing.helper.ui.GlassShadow
import com.diing.helper.ui.Divider
import com.diing.helper.ui.Primary
import com.diing.helper.ui.PrimarySoft
import com.diing.helper.ui.TextMain
import com.diing.helper.ui.TextSub
import com.diing.helper.ui.appleCard
import com.diing.helper.ui.glassSurface
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.jsonObject
import java.io.File
import java.text.Collator
import java.util.Locale
import java.util.UUID

private const val DESKTOP_UA =
    "Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36 " +
        "(KHTML, like Gecko) Chrome/120.0.0.0 Safari/537.36"

/** 只负责取 HTML 的脚本，解析在 Kotlin 里做 */
private fun grabScript(context: Context): String =
    context.assets.open("grab.js").bufferedReader().use { it.readText() }

class ScrapeBridge(
    private val onHtml: (String) -> Unit,
    private val onSource: (String) -> Unit,
    private val onDiag: (String) -> Unit
) {
    @JavascriptInterface
    fun onHtml(html: String) {
        Handler(Looper.getMainLooper()).post { onHtml(html) }
    }

    @JavascriptInterface
    fun onSource(html: String) {
        Handler(Looper.getMainLooper()).post { onSource(html) }
    }

    /** 页面诊断 JSON：主文档与各 iframe 的表格数、是否出现「星期一」 */
    @JavascriptInterface
    fun onDiag(json: String) {
        Handler(Looper.getMainLooper()).post { onDiag(json) }
    }
}

/** 把 __grabDiag 的 JSON 翻成一行行中文，直接放进失败弹窗 */
private val diagJson = Json { ignoreUnknownKeys = true }

internal fun describeDiag(json: String): String {
    val text = json.trim()
    if (text.isEmpty() || text == "{}" || !text.startsWith("{")) return ""
    val parsed = runCatching { diagJson.parseToJsonElement(text).jsonObject }.getOrNull() ?: return ""

    fun field(obj: JsonObject, key: String): String =
        obj[key]?.toString()?.trim('"') ?: ""

    fun one(o: JsonObject, prefix: String): String {
        val tables = field(o, "tables").toIntOrNull() ?: 0
        val blocks = field(o, "timetableCon").toIntOrNull() ?: 0
        val kb = field(o, "kbTable") == "true"
        val monday = field(o, "monday") == "true"
        val title = field(o, "title").take(24)
        val verdict = when {
            blocks > 0 -> "有课程块，解析规则要按这个结构校"
            kb -> "有课表表格，但没有课程块，可能课表还没渲染完"
            monday -> "页面上有「星期一」，但表格结构不是正方标准课表"
            tables == 0 -> "页面上没有表格，可能还停在登录页或首页"
            else -> "有 $tables 个表格，都不是课表"
        }
        return "${prefix}表格 $tables 个、课程块 $blocks 个、课表表格${if (kb) "有" else "无"}｜$verdict" +
            if (title.isBlank()) "" else "｜标题：$title"
    }

    val sb = StringBuilder()
    parsed["main"]?.let {
        (it as? JsonObject)?.let { o -> sb.append(one(o, "当前页：")) }
    }
    (parsed["frames"] as? JsonArray)?.let { frames ->
        for (i in 0 until minOf(frames.size, 3)) {
            val f = frames[i] as? JsonObject ?: continue
            sb.append("\n内嵌页 ${i + 1}：").append(one(f, ""))
        }
    }
    return sb.toString()
}

private data class ShiguangAlertRequest(
    val title: String,
    val content: String,
    val confirmText: String,
    val reply: (Boolean) -> Unit
)

private data class ShiguangPromptRequest(
    val title: String,
    val tip: String,
    val defaultText: String,
    val validator: String?,
    val reply: (String?) -> Unit
)

private data class ShiguangSelectionRequest(
    val title: String,
    val items: List<String>,
    val defaultIndex: Int,
    val reply: (Int?) -> Unit
)

private enum class SchoolTab(val label: String, val category: String) {
    BACHELOR("本科/专科", "BACHELOR_AND_ASSOCIATE"),
    POSTGRADUATE("研究生", "POSTGRADUATE"),
    TOOL("通用工具", "GENERAL_TOOL")
}

private fun School.tab(): SchoolTab = when (category) {
    SchoolTab.POSTGRADUATE.category -> SchoolTab.POSTGRADUATE
    SchoolTab.TOOL.category -> SchoolTab.TOOL
    else -> SchoolTab.BACHELOR
}

private fun School.displayName(): String = when {
    category == SchoolTab.TOOL.category -> name.ifBlank { schoolName }
    schoolName.isNotBlank() -> schoolName
    else -> name
}

private fun School.letter(): String {
    val raw = initial.trim().uppercase(Locale.ROOT)
    if (raw.length == 1 && raw[0] in 'A'..'Z') return raw
    val first = displayName().trim().firstOrNull()
    return if (first != null && first in 'A'..'Z') first.uppercaseChar().toString() else "#"
}

private fun compareSchools(a: School, b: School): Int {
    val la = if (a.letter() == "#") "~" else a.letter()
    val lb = if (b.letter() == "#") "~" else b.letter()
    val byLetter = la.compareTo(lb)
    if (byLetter != 0) return byLetter
    val byName = Collator.getInstance(Locale.CHINA).compare(a.displayName(), b.displayName())
    return if (byName != 0) byName else a.displayName().compareTo(b.displayName())
}

@Composable
private fun ImportActionRow(
    text: String,
    color: Color = Primary,
    onClick: () -> Unit
) {
    Row(
        Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .clickable(onClick = onClick)
            .padding(horizontal = 12.dp, vertical = 13.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(text, fontSize = 14.sp, fontWeight = FontWeight.Medium, color = color)
    }
}

@Composable
private fun SchoolPicker(
    onBack: () -> Unit,
    shiguangSchools: List<School>,
    onPick: (School) -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val keyboard = LocalSoftwareKeyboardController.current
    val listState = rememberLazyListState()
    val searchFocus = remember { FocusRequester() }
    val allSchools = remember(shiguangSchools) { SchoolCatalog.schools + shiguangSchools }

    var recentKeys by remember { mutableStateOf(RecentSchools.load(context)) }
    var selectedTab by remember {
        mutableStateOf(
            recentKeys.firstOrNull()
                ?.let { key -> allSchools.firstOrNull { it.recentKey() == key }?.tab() }
                ?: SchoolTab.BACHELOR
        )
    }
    var query by remember { mutableStateOf("") }
    var searchActive by remember { mutableStateOf(false) }

    val recent = remember(recentKeys, allSchools) {
        recentKeys.mapNotNull { key -> allSchools.firstOrNull { it.recentKey() == key } }
    }
    val recentForTab = remember(recent, selectedTab) {
        recent.filter { it.tab() == selectedTab }
    }
    val duplicateNames = remember(allSchools) {
        allSchools.groupBy { it.displayName() }
            .filterValues { it.size > 1 }
            .keys
    }
    val visible = remember(query, selectedTab, allSchools) {
        val q = query.trim()
        allSchools
            .filter { it.tab() == selectedTab }
            .filter { item ->
                q.isBlank() ||
                    item.name.contains(q, ignoreCase = true) ||
                    item.schoolName.contains(q, ignoreCase = true) ||
                    item.adapterId.contains(q, ignoreCase = true) ||
                    item.description.contains(q, ignoreCase = true)
            }
            .sortedWith { a, b -> compareSchools(a, b) }
    }
    val sections = remember(visible) {
        val map = linkedMapOf<String, MutableList<School>>()
        visible.forEach { map.getOrPut(it.letter()) { mutableListOf() }.add(it) }
        map
    }
    val showRecent = query.isBlank() && recentForTab.isNotEmpty()
    val letterIndexes = linkedMapOf<String, Int>()
    var itemIndex = 0
    if (showRecent) itemIndex += 2 + recentForTab.size // 标题 + 最近访问行 + 分隔线
    sections.forEach { (letter, schools) ->
        letterIndexes[letter] = itemIndex
        itemIndex += 1 + schools.size
    }
    val indexLetters = letterIndexes.keys.filter { it != "#" }
    val keyboardActions = KeyboardActions(onSearch = {
        keyboard?.hide()
        scope.launch { listState.animateScrollToItem(0) }
    })

    LaunchedEffect(searchActive) {
        if (searchActive) {
            searchFocus.requestFocus()
        } else {
            keyboard?.hide()
        }
    }
    LaunchedEffect(selectedTab, query) {
        runCatching { listState.scrollToItem(0) }
    }

    fun pickSchool(item: School) {
        recentKeys = RecentSchools.remember(context, item)
        keyboard?.hide()
        onPick(item)
    }

    fun removeRecent(item: School) {
        recentKeys = RecentSchools.remove(context, item.recentKey())
    }

    Column(Modifier.fillMaxSize().background(Bg)) {
        Row(
            Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 10.dp)
                .height(54.dp)
                .glassSurface(shape = RoundedCornerShape(27.dp), tint = GlassFill, blur = false)
                .padding(horizontal = 4.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            IconButton(onClick = onBack, modifier = Modifier.size(42.dp)) {
                Icon(
                    Icons.AutoMirrored.Filled.ArrowBack,
                    contentDescription = "返回",
                    tint = TextMain,
                    modifier = Modifier.size(22.dp)
                )
            }
            if (searchActive) {
                BasicTextField(
                    value = query,
                    onValueChange = { query = it },
                    singleLine = true,
                    textStyle = androidx.compose.ui.text.TextStyle(fontSize = 14.sp, color = TextMain),
                    cursorBrush = SolidColor(Primary),
                    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                    keyboardActions = keyboardActions,
                    modifier = Modifier.weight(1f).focusRequester(searchFocus),
                    decorationBox = { inner ->
                        Box(contentAlignment = Alignment.CenterStart) {
                            if (query.isBlank()) {
                                Text("搜索学校 / 适配入口", fontSize = 13.sp, color = TextSub)
                            }
                            inner()
                        }
                    }
                )
            } else {
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxHeight()
                        .clickable { searchActive = true },
                    contentAlignment = Alignment.CenterStart
                ) {
                    Text(
                        "选择学校",
                        fontSize = 18.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = TextMain,
                        modifier = Modifier.padding(start = 4.dp)
                    )
                }
            }
            IconButton(
                onClick = {
                    if (searchActive) {
                        query = ""
                        searchActive = false
                    } else {
                        searchActive = true
                    }
                }
            ) {
                Icon(
                    Icons.Filled.Search,
                    contentDescription = if (searchActive) "关闭搜索" else "搜索",
                    tint = if (searchActive) Primary else TextMain,
                    modifier = Modifier.size(22.dp)
                )
            }
            IconButton(
                onClick = {
                    if (recentForTab.isEmpty()) {
                        Toast.makeText(context, "还没有最近访问的学校", Toast.LENGTH_SHORT).show()
                    } else {
                        scope.launch { listState.animateScrollToItem(0) }
                    }
                }
            ) {
                Text("↺", fontSize = 25.sp, color = TextMain)
            }
        }

        Row(
            Modifier.fillMaxWidth().padding(horizontal = 18.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            SchoolTab.values().forEach { tab ->
                Column(
                    Modifier
                        .weight(1f)
                        .clickable {
                            selectedTab = tab
                            query = ""
                            searchActive = false
                        }
                        .padding(top = 6.dp, bottom = 2.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Text(
                        tab.label,
                        fontSize = 14.sp,
                        fontWeight = if (selectedTab == tab) FontWeight.SemiBold else FontWeight.Normal,
                        color = if (selectedTab == tab) Primary else TextSub
                    )
                    Spacer(Modifier.height(6.dp))
                    Box(
                        Modifier
                            .width(30.dp)
                            .height(3.dp)
                            .clip(RoundedCornerShape(2.dp))
                            .background(if (selectedTab == tab) Primary else Color.Transparent)
                    )
                }
            }
        }
        Spacer(Modifier.height(2.dp))

        Box(Modifier.weight(1f)) {
            LazyColumn(
                state = listState,
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(start = 18.dp, end = 30.dp, bottom = 24.dp),
                verticalArrangement = androidx.compose.foundation.layout.Arrangement.spacedBy(8.dp)
            ) {
                if (showRecent) {
                    item(key = "recent_header") {
                        PickerSectionLabel("最近访问")
                    }
                    items(recentForTab, key = { "recent_${it.recentKey()}" }) { item ->
                        SchoolPickerRow(
                            item = item,
                            onPick = ::pickSchool,
                            onRemove = { removeRecent(item) },
                            detail = if (item.displayName() in duplicateNames) {
                                item.name.takeIf { it != item.displayName() }
                            } else {
                                null
                            }
                        )
                    }
                    item(key = "recent_divider") {
                        HorizontalDivider(
                            color = TextSub.copy(alpha = 0.25f),
                            modifier = Modifier.padding(top = 4.dp, bottom = 2.dp)
                        )
                    }
                }

                sections.forEach { (letter, schools) ->
                    item(key = "header_$letter") {
                        PickerLetterHeader(letter)
                    }
                    items(schools, key = { "school_${it.recentKey()}" }) { item ->
                        SchoolPickerRow(
                            item = item,
                            onPick = ::pickSchool,
                            detail = if (item.displayName() in duplicateNames) {
                                item.name.takeIf { it != item.displayName() }
                            } else {
                                null
                            }
                        )
                    }
                }

                if (visible.isEmpty()) {
                    item(key = "empty") {
                        Text(
                            "没有匹配的学校，换个关键词或切换分类试试。",
                            fontSize = 12.sp,
                            color = TextSub,
                            modifier = Modifier.padding(vertical = 28.dp)
                        )
                    }
                }
                item(key = "bottom_space") { Spacer(Modifier.height(20.dp)) }
            }

            if (indexLetters.isNotEmpty()) {
                Column(
                    Modifier
                        .align(Alignment.CenterEnd)
                        .padding(end = 2.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    indexLetters.forEach { letter ->
                        Text(
                            letter,
                            fontSize = 10.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = Primary,
                            modifier = Modifier
                                .clip(RoundedCornerShape(4.dp))
                                .clickable {
                                    letterIndexes[letter]?.let { target ->
                                        scope.launch { listState.animateScrollToItem(target) }
                                    }
                                }
                                .padding(horizontal = 4.dp, vertical = 2.dp)
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun PickerSectionLabel(text: String) {
    Text(
        text,
        fontSize = 13.sp,
        fontWeight = FontWeight.SemiBold,
        color = Primary,
        modifier = Modifier.padding(top = 4.dp, bottom = 2.dp)
    )
}

@Composable
private fun PickerLetterHeader(letter: String) {
    Text(
        letter,
        fontSize = 13.sp,
        fontWeight = FontWeight.SemiBold,
        color = Primary,
        modifier = Modifier.padding(top = 4.dp, bottom = 2.dp)
    )
}

@Composable
private fun SchoolPickerRow(
    item: School,
    onPick: (School) -> Unit,
    onRemove: (() -> Unit)? = null,
    detail: String? = null
) {
    Row(
        Modifier
            .fillMaxWidth()
            .appleCard(shape = RoundedCornerShape(17.dp), onClick = { onPick(item) })
            .padding(horizontal = 14.dp, vertical = 13.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            Modifier
                .size(34.dp)
                .clip(RoundedCornerShape(10.dp))
                .background(Primary.copy(alpha = 0.10f)),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                Icons.AutoMirrored.Filled.List,
                contentDescription = null,
                tint = Primary,
                modifier = Modifier.size(18.dp)
            )
        }
        Spacer(Modifier.width(12.dp))
        Column(Modifier.weight(1f)) {
            Text(
                item.displayName(),
                fontSize = 14.sp,
                fontWeight = FontWeight.Medium,
                color = TextMain,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            if (!detail.isNullOrBlank()) {
                Text(
                    detail,
                    fontSize = 10.sp,
                    color = TextSub,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
        if (onRemove != null) {
            IconButton(onClick = onRemove, modifier = Modifier.size(28.dp)) {
                Icon(
                    Icons.Filled.Close,
                    contentDescription = "从最近访问中移除",
                    tint = TextSub,
                    modifier = Modifier.size(16.dp)
                )
            }
        }
    }
}

@SuppressLint("SetJavaScriptEnabled")
@OptIn(androidx.compose.foundation.ExperimentalFoundationApi::class)
@Composable
fun ImportScreen(onBack: () -> Unit) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val shiguangSchools = remember {
        runCatching { com.diing.helper.domain.SchoolCatalog.loadShiguang(context) }.getOrDefault(emptyList())
    }
    var school by remember { mutableStateOf<School?>(null) }
    var started by remember { mutableStateOf(false) }
    var webViewRef by remember { mutableStateOf<WebView?>(null) }
    var scraping by remember { mutableStateOf(false) }
    var attempts by remember { mutableStateOf(0) }
    var progress by remember { androidx.compose.runtime.mutableIntStateOf(0) }
    var failInfo by remember { mutableStateOf<String?>(null) }
    var failHtml by remember { mutableStateOf("") }
    var diag by remember { mutableStateOf("") }
    var urlText by remember { mutableStateOf("") }
    var finishedUrl by remember { mutableStateOf("") }
    var pageToken by remember { androidx.compose.runtime.mutableIntStateOf(0) }
    var loadedFor by remember { mutableStateOf("") }
    var pendingGrab by remember { mutableStateOf(false) }
    var adapterImported by remember { mutableStateOf(false) }
    var alertRequest by remember { mutableStateOf<ShiguangAlertRequest?>(null) }
    var promptRequest by remember { mutableStateOf<ShiguangPromptRequest?>(null) }
    var promptError by remember { mutableStateOf("") }
    var selectionRequest by remember { mutableStateOf<ShiguangSelectionRequest?>(null) }
    var urlPromptSchool by remember { mutableStateOf<School?>(null) }
    var urlPromptInput by remember { mutableStateOf("") }
    var urlPromptError by remember { mutableStateOf("") }
    var autoRunGeneric by remember { mutableStateOf(false) }

    fun normalizeUrl(raw: String): String = com.diing.helper.domain.ImportUrl.normalize(raw)

    /** 通用工具没有固定网址的，先让用户输入教务地址；有固定网址的，进入后自动执行适配器。 */
    fun openSchool(picked: School) {
        if (picked.needsUrl) {
            urlPromptInput = ""
            urlPromptError = ""
            urlPromptSchool = picked
            // 先进入导入页，才能在它上面显示网址弹窗；此时 WebView 只是 about:blank。
            school = picked
            started = true
            autoRunGeneric = false
        } else {
            school = picked
            started = true
            autoRunGeneric = picked.category == SchoolTab.TOOL.category
        }
    }

    fun confirmUrlPrompt() {
        val picked = urlPromptSchool ?: return
        val normalized = normalizeUrl(urlPromptInput)
        if (normalized.isBlank() || !normalized.substringAfter("://").contains('.')) {
            urlPromptError = "请输入有效的教务网址，例如 https://jw.example.edu.cn"
            return
        }
        urlPromptSchool = null
        urlPromptError = ""
        school = picked.copy(url = normalized)
        started = true
    }

    fun cancelUrlPrompt() {
        urlPromptSchool = null
        urlPromptError = ""
        if (school?.needsUrl == true) {
            school = null
            started = false
        }
    }

    // 只在换学校时 loadUrl；WebView 不重建，免得每次进学校都把整站资源重下一遍
    LaunchedEffect(school?.url) {
        val target = school?.url ?: return@LaunchedEffect
        if (target == loadedFor) return@LaunchedEffect
        finishedUrl = ""
        if (target == "about:blank") {
            loadedFor = target
            urlText = ""
            webViewRef?.loadUrl("about:blank")
            return@LaunchedEffect
        }
        val next = com.diing.helper.domain.ImportUrl.initialAddress(target, urlText)
        loadedFor = target
        urlText = next
        webViewRef?.loadUrl(next)
    }

    if (!started) {
        SchoolPicker(onBack = onBack, shiguangSchools = shiguangSchools, onPick = { picked -> openSchool(picked) })
        return
    }

    BackHandler {
        val wv = webViewRef
        when {
            wv != null && wv.canGoBack() -> wv.goBack()
            school != null -> school = null
            else -> onBack()
        }
    }

    suspend fun persistCourses(courses: List<ImportedCourse>): Int {
        val existing = AppGraph.courseRepo.getCoursesNow()
        val imported = com.diing.helper.domain.CourseImport.merge(
            existing = existing,
            incoming = courses,
            colors = CourseColors,
            idGen = { UUID.randomUUID().toString() },
            now = System.currentTimeMillis()
        )
        if (imported.isNotEmpty()) {
            AppGraph.courseRepo.saveCourses(imported)
        }
        return imported.size
    }

    fun importCourses(courses: List<ImportedCourse>) {
        scope.launch {
            val count = persistCourses(courses)
            if (count > 0) {
                Toast.makeText(context, "已导入 $count 门课程", Toast.LENGTH_LONG).show()
                onBack()
            } else {
                val msg = if (courses.isNotEmpty()) {
                    "识别到 ${courses.size} 门课，课表里已经有了，没有新增"
                } else {
                    "没有识别到课程"
                }
                Toast.makeText(context, msg, Toast.LENGTH_LONG).show()
            }
            scraping = false
        }
    }

    /** 取当前页 HTML，交给 CourseHtmlParser 解析 */
    fun grab() {
        val script = runCatching { grabScript(context) }.getOrNull()
        if (script.isNullOrBlank()) {
            scraping = false
            Toast.makeText(context, "抓取脚本缺失，请重新安装 App", Toast.LENGTH_LONG).show()
            return
        }
        val call = script + "\n;(function(){var s=window.__grabHtml?window.__grabHtml():'';" +
            "if(window.AndroidScrape&&window.AndroidScrape.onHtml){window.AndroidScrape.onHtml(s);}" +
            "return s.length;})()"
        webViewRef?.evaluateJavascript(call, null)
    }

    fun replyJs(callbackId: String?, success: Boolean, resultRawJs: String) {
        if (callbackId.isNullOrBlank()) return
        val script = ShiguangBridgeProtocol.callbackScript(callbackId, success, resultRawJs)
        if (script.isBlank()) return
        webViewRef?.evaluateJavascript(script, null)
    }

    fun jsStringValue(raw: String?): String {
        val text = raw?.trim().orEmpty()
        if (text.isEmpty() || text == "null") return ""
        return runCatching {
            ShiguangImport.json.decodeFromString<String>(text)
        }.getOrElse { text.trim('"') }
    }

    /** 拾光协议消息路由：适配脚本 -> Native */
    fun handleShiguangMessage(json: String) {
        // JS Bridge 对所有 frame 可见，只接受当前学校入口及其子域发来的消息。
        // 通用适配器没有固定域名，由用户自己输入学校网址，因此放行任意当前页。
        val trusted = school?.needsUrl == true ||
            ShiguangHostTrust.isTrusted(webViewRef?.url, school?.url, school?.kbUrl)
        if (!trusted) return

        val message = runCatching {
            ShiguangImport.json.decodeFromString<ShiguangImport.Message>(json)
        }.getOrNull() ?: return
        val callbackId = message.callbackId
        val payload = message.payload

        fun toast(text: String) {
            Toast.makeText(context, text, Toast.LENGTH_LONG).show()
        }

        when (message.action) {
            "showToast" -> {
                val data = payload?.let {
                    runCatching { ShiguangImport.json.decodeFromString<ShiguangImport.ToastPayload>(it) }.getOrNull()
                }
                if (!data?.message.isNullOrBlank()) toast(data!!.message)
            }

            "showAlert" -> {
                val data = payload?.let {
                    runCatching { ShiguangImport.json.decodeFromString<ShiguangImport.AlertPayload>(it) }.getOrNull()
                } ?: return
                alertRequest = ShiguangAlertRequest(
                    title = data.titleText,
                    content = data.contentText,
                    confirmText = data.confirmText ?: "确定",
                    reply = { ok -> replyJs(callbackId, true, if (ok) "true" else "false") }
                )
            }

            "showPrompt" -> {
                val data = payload?.let {
                    runCatching { ShiguangImport.json.decodeFromString<ShiguangImport.PromptPayload>(it) }.getOrNull()
                } ?: return
                promptError = ""
                promptRequest = ShiguangPromptRequest(
                    title = data.titleText,
                    tip = data.tipText,
                    defaultText = data.defaultText,
                    validator = data.validatorJsFunction,
                    reply = { value ->
                        if (value == null) replyJs(callbackId, true, "null")
                        else replyJs(callbackId, true, ShiguangBridgeProtocol.stringLiteral(value))
                    }
                )
            }

            "showSingleSelection" -> {
                val data = payload?.let {
                    runCatching { ShiguangImport.json.decodeFromString<ShiguangImport.SelectionPayload>(it) }.getOrNull()
                } ?: return
                val items = runCatching {
                    ShiguangImport.json.decodeFromString<List<String>>(data.itemsJsonString)
                }.getOrElse { emptyList() }
                if (items.isEmpty()) {
                    replyJs(callbackId, false, ShiguangBridgeProtocol.stringLiteral("选项为空"))
                    return
                }
                selectionRequest = ShiguangSelectionRequest(
                    title = data.titleText,
                    items = items,
                    defaultIndex = data.defaultSelectedIndex,
                    reply = { index ->
                        replyJs(callbackId, true, index?.toString() ?: "null")
                    }
                )
            }

            "saveImportedCourses" -> {
                val data = payload?.let {
                    runCatching { ShiguangImport.json.decodeFromString<ShiguangImport.CoursesPayload>(it) }.getOrNull()
                } ?: return
                val parsed = ShiguangImport.parseCourses(data.coursesJsonString)
                if (parsed.courses.isEmpty()) {
                    replyJs(callbackId, false, ShiguangBridgeProtocol.stringLiteral("没有解析到可用的课程"))
                    return
                }
                scope.launch {
                    val count = persistCourses(parsed.courses)
                    adapterImported = true
                    replyJs(callbackId, true, "true")
                    val skipped = if (parsed.skipped > 0) "，跳过 ${parsed.skipped} 条无效记录" else ""
                    if (count > 0) {
                        toast("已导入 $count 门课程$skipped")
                    } else {
                        toast("识别到 ${parsed.courses.size} 门课，课表里已经有了$skipped")
                    }
                }
            }

            "saveCourseConfig" -> {
                val data = payload?.let {
                    runCatching { ShiguangImport.json.decodeFromString<ShiguangImport.ConfigPayload>(it) }.getOrNull()
                } ?: return
                val patch = ShiguangImport.parseConfig(data.configJsonString)
                if (patch == null) {
                    replyJs(callbackId, false, ShiguangBridgeProtocol.stringLiteral("课表配置格式不正确"))
                    return
                }
                scope.launch {
                    val current = AppGraph.courseRepo.getSemesterNow()
                    if (current == null) {
                        replyJs(callbackId, false, ShiguangBridgeProtocol.stringLiteral("还没有初始化学期"))
                    } else {
                        AppGraph.courseRepo.updateSemester(
                            current.copy(
                                firstWeekStartEpochDay = patch.firstWeekStartEpochDay
                                    ?: current.firstWeekStartEpochDay,
                                totalWeeks = patch.totalWeeks ?: current.totalWeeks,
                                configured = true
                            )
                        )
                        replyJs(callbackId, true, "true")
                    }
                }
            }

            "savePresetTimeSlots" -> {
                val data = payload?.let {
                    runCatching { ShiguangImport.json.decodeFromString<ShiguangImport.TimeSlotsPayload>(it) }.getOrNull()
                } ?: return
                val periods = ShiguangImport.parseTimeSlots(data.timeSlotsJsonString)
                if (periods.isEmpty()) {
                    replyJs(callbackId, false, ShiguangBridgeProtocol.stringLiteral("作息时间格式不正确"))
                    return
                }
                scope.launch {
                    AppGraph.courseRepo.savePeriods(periods)
                    replyJs(callbackId, true, "true")
                }
            }

            "saveComboSchedule" -> {
                // 本应用只支持一套固定作息，没有“按日期切换作息”的数据模型
                replyJs(callbackId, false, ShiguangBridgeProtocol.stringLiteral("本应用不支持组合作息"))
            }

            "notifyTaskCompletion" -> {
                scraping = false
                if (adapterImported) onBack()
            }
        }
    }

    fun submitPrompt(request: ShiguangPromptRequest, value: String) {
        val validator = request.validator
        if (validator.isNullOrBlank()) {
            promptRequest = null
            promptError = ""
            request.reply(value)
            return
        }
        // 拾光协议里 validator 传的是函数名，结果为空/false 视为通过，其余文本作为错误提示
        if (!Regex("^[A-Za-z_][A-Za-z0-9_]*$").matches(validator)) {
            promptRequest = null
            request.reply(value)
            return
        }
        val literal = ShiguangBridgeProtocol.stringLiteral(value)
        webViewRef?.evaluateJavascript("(typeof $validator === 'function' ? $validator($literal) : '')") { raw ->
            val error = jsStringValue(raw)
            if (error.isBlank() || error.equals("false", ignoreCase = true)) {
                promptRequest = null
                promptError = ""
                request.reply(value)
            } else {
                promptError = error
            }
        }
    }

    fun runAdapter(asset: String) {
        val code = runCatching {
            context.assets.open("adapters/$asset").bufferedReader().use { it.readText() }
        }.getOrNull()
        if (code.isNullOrBlank()) {
            Toast.makeText(context, "适配脚本缺失：$asset", Toast.LENGTH_LONG).show()
            scraping = false
            return
        }
        adapterImported = false
        scraping = true
        val script = ShiguangBridgeProtocol.JS_INIT + "\n" + ShiguangBridgeProtocol.wrapAdapter(code)
        webViewRef?.evaluateJavascript(script, null)
        Handler(Looper.getMainLooper()).postDelayed({
            if (scraping) scraping = false
        }, 30000)
    }

    /** 点导入：不在课表页就先把课表页打开，加载完再抓，免得停在首页读不到 */
    fun startImport() {
        scraping = true
        attempts = 0
        val adapter = school?.adapterAsset.orEmpty()
        if (adapter.isNotBlank()) {
            runAdapter(adapter)
            return
        }
        val kbUrl = school?.kbUrl.orEmpty()
        val current = webViewRef?.url.orEmpty()
        if (kbUrl.isNotBlank() && !current.contains("kbcx")) {
            pendingGrab = true
            urlText = kbUrl
            webViewRef?.loadUrl(kbUrl)
        } else {
            grab()
        }
        Handler(Looper.getMainLooper()).postDelayed({
            pendingGrab = false
            if (scraping) scraping = false
        }, 20000)
    }

    LaunchedEffect(started, school?.adapterId, webViewRef) {
        val picked = school ?: return@LaunchedEffect
        if (!started || !autoRunGeneric || webViewRef == null) return@LaunchedEffect
        autoRunGeneric = false
        if (picked.category != SchoolTab.TOOL.category || picked.needsUrl || picked.url == "about:blank") {
            return@LaunchedEffect
        }
        // WakeUp / 星链等分享码工具页面本身是空白或极简页，进入后直接执行适配器，
        // 让适配器立即弹出“输入分享码”的提示，而不是停在空白 WebView。
        delay(600)
        startImport()
    }

    fun exportHtml(html: String) {
        runCatching {
            val file = File(context.cacheDir, "课表页.html")
            file.writeText(html)
            val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
            val intent = Intent(Intent.ACTION_SEND).apply {
                type = "text/html"
                putExtra(Intent.EXTRA_STREAM, uri)
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            }
            context.startActivity(Intent.createChooser(intent, "导出课表页"))
        }.onFailure {
            Toast.makeText(context, "导出失败：${it.message}", Toast.LENGTH_LONG).show()
        }
    }

    /** 长按导入按钮：把当前页面源码复制到剪贴板 */
    fun copyPageSource() {
        webViewRef?.evaluateJavascript(
            "(function(){var s=(window.__grabHtml?window.__grabHtml():'');" +
                "if(window.AndroidScrape&&window.AndroidScrape.onSource){window.AndroidScrape.onSource(s);}" +
                "return s.length;})()"
        ) { len ->
            if (len == null || len == "null" || len == "0") {
                Toast.makeText(context, "页面还没加载完，等课表出来再长按", Toast.LENGTH_SHORT).show()
            }
        }
    }

    DisposableEffect(Unit) {
        onDispose {
            webViewRef?.let { view ->
                runCatching {
                    view.stopLoading()
                    view.loadUrl("about:blank")
                    view.destroy()
                }
            }
            webViewRef = null
        }
    }

    Box(Modifier.fillMaxSize()) {
        Column(Modifier.fillMaxSize()) {
            Row(
                Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 8.dp, vertical = 6.dp)
                    .height(50.dp)
                    .glassSurface(shape = RoundedCornerShape(20.dp), tint = GlassFill, blur = false)
                    .padding(horizontal = 2.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                IconButton(onClick = { school = null }) {
                    Icon(Icons.Filled.Close, contentDescription = "关闭", tint = TextMain, modifier = Modifier.size(20.dp))
                }
                Row(
                    Modifier
                        .weight(1f)
                        .height(34.dp)
                        .glassSurface(shape = RoundedCornerShape(17.dp), tint = Bg.copy(alpha = 0.55f), blur = false)
                        .padding(horizontal = 12.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    androidx.compose.foundation.text.BasicTextField(
                        value = urlText,
                        onValueChange = { urlText = it },
                        singleLine = true,
                        textStyle = androidx.compose.ui.text.TextStyle(fontSize = 11.sp, color = TextMain),
                        cursorBrush = androidx.compose.ui.graphics.SolidColor(Primary),
                        keyboardOptions = androidx.compose.foundation.text.KeyboardOptions(
                            imeAction = androidx.compose.ui.text.input.ImeAction.Go
                        ),
                        keyboardActions = androidx.compose.foundation.text.KeyboardActions(
                            onGo = { webViewRef?.loadUrl(normalizeUrl(urlText)) }
                        ),
                        modifier = Modifier.weight(1f)
                    )
                }
                // 直达课表页：省掉在教务系统里一层层点菜单，也避免停在别的页面读不到
                val kbUrl = school?.kbUrl.orEmpty()
                if (kbUrl.isNotBlank()) {
                    Text(
                        "课表",
                        fontSize = 12.sp,
                        color = Primary,
                        modifier = Modifier
                            .clip(RoundedCornerShape(12.dp))
                            .clickable {
                                urlText = kbUrl
                                webViewRef?.loadUrl(kbUrl)
                            }
                            .padding(horizontal = 8.dp, vertical = 6.dp)
                    )
                }
                IconButton(onClick = { webViewRef?.loadUrl(normalizeUrl(urlText)) }) {
                    Icon(Icons.AutoMirrored.Filled.ArrowForward, contentDescription = "打开", tint = TextMain, modifier = Modifier.size(20.dp))
                }
                IconButton(onClick = { webViewRef?.reload() }) {
                    Icon(Icons.Filled.Refresh, contentDescription = "刷新", tint = TextMain, modifier = Modifier.size(20.dp))
                }
            }
            if (progress in 1..99) {
                Box(
                    Modifier
                        .padding(horizontal = 18.dp)
                        .fillMaxWidth()
                        .height(3.dp)
                        .clip(RoundedCornerShape(2.dp))
                        .background(Divider)
                ) {
                    Box(
                        Modifier
                            .fillMaxWidth(progress / 100f)
                            .height(3.dp)
                            .background(Primary)
                    )
                }
            }
            AndroidView(
                modifier = Modifier.fillMaxSize(),
                factory = { ctx: Context ->
                    WebView(ctx).apply {
                        // 统一认证/多因子页面跨域依赖第三方 Cookie，不开会白屏
                        CookieManager.getInstance().setAcceptCookie(true)
                        CookieManager.getInstance().setAcceptThirdPartyCookies(this, true)
                        settings.javaScriptEnabled = true
                        settings.domStorageEnabled = true
                        // 教务系统只有电脑版页面可用，手机版会白屏，固定按电脑版渲染
                        settings.useWideViewPort = true
                        settings.loadWithOverviewMode = true
                        settings.javaScriptCanOpenWindowsAutomatically = true
                        // 关掉多窗口：window.open 在当前 WebView 里打开，登录后的跳转不会丢
                        settings.setSupportMultipleWindows(false)
                        settings.mixedContentMode = android.webkit.WebSettings.MIXED_CONTENT_ALWAYS_ALLOW
                        settings.cacheMode = android.webkit.WebSettings.LOAD_DEFAULT
                        settings.userAgentString = DESKTOP_UA
                        // 让渲染进程常驻，来回切页面不用重新起
                        setRendererPriorityPolicy(WebView.RENDERER_PRIORITY_IMPORTANT, false)
                        webViewClient = object : WebViewClient() {
                            override fun shouldOverrideUrlLoading(
                                view: WebView?,
                                request: android.webkit.WebResourceRequest?
                            ): Boolean = false

                            override fun onPageStarted(view: WebView?, url: String?, favicon: android.graphics.Bitmap?) {
                                super.onPageStarted(view, url, favicon)
                                progress = 20
                                finishedUrl = ""
                                if (!url.isNullOrBlank() && url != "about:blank") urlText = url
                            }

                            override fun onPageFinished(view: WebView?, url: String?) {
                                super.onPageFinished(view, url)
                                progress = 100
                                finishedUrl = url.orEmpty()
                                pageToken++
                                // 把 target=_blank 的链接改成当前窗口打开，避免点了没反应
                                view?.evaluateJavascript(
                                    "(function(){var as=document.querySelectorAll('a[target=_blank]');" +
                                        "for(var i=0;i<as.length;i++){as[i].target='_self';}})()",
                                    null
                                )
                                if (pendingGrab) {
                                    pendingGrab = false
                                    // 给页面渲染留一点时间，再抓一次
                                    Handler(Looper.getMainLooper()).postDelayed({ grab() }, 800)
                                }
                            }

                            override fun onReceivedError(
                                view: WebView?,
                                request: android.webkit.WebResourceRequest?,
                                error: android.webkit.WebResourceError?
                            ) {
                                progress = 100
                            }
                        }
                        webChromeClient = object : android.webkit.WebChromeClient() {
                            override fun onProgressChanged(view: WebView?, newProgress: Int) {
                                progress = newProgress
                            }
                        }
                        addJavascriptInterface(ScrapeBridge(
                            onHtml = { html ->
                                scope.launch {
                                    val report = withContext(Dispatchers.Default) {
                                        CourseHtmlParser.parse(html)
                                    }
                                    when {
                                        report.courses.isNotEmpty() -> importCourses(report.courses)
                                        attempts < 2 -> {
                                            attempts++
                                            delay(1200)
                                            grab()
                                        }
                                        else -> {
                                            scraping = false
                                            failHtml = html
                                            diag = ""
                                            webViewRef?.evaluateJavascript(
                                                "(function(){if(window.AndroidScrape&&window.AndroidScrape.onDiag){" +
                                                    "window.AndroidScrape.onDiag(window.__grabDiag?window.__grabDiag():'{}');}})()",
                                                null
                                            )
                                            failInfo = buildString {
                                                append("没读到课表。\n\n")
                                                append("表格 ${report.tables} 个，识别到表头 ${report.headerTables} 个，")
                                                append("课程格 ${report.dayCells} 个，课程块 ${report.blocks} 个，")
                                                append("网页 ${html.length} 字。\n\n")
                                                append("请确认已登录，并停在「个人课表查询」页面、课表已经显示出来。")
                                            }
                                        }
                                    }
                                }
                            },
                            onSource = { html ->
                                val cm = context.getSystemService(Context.CLIPBOARD_SERVICE)
                                    as? android.content.ClipboardManager
                                cm?.setPrimaryClip(
                                    android.content.ClipData.newPlainText("课表页源码", html)
                                )
                                Toast.makeText(
                                    context,
                                    "页面源码已复制（${html.length} 字），粘贴发我就能按真实页面校准",
                                    Toast.LENGTH_LONG
                                ).show()
                            },
                            onDiag = { json -> diag = describeDiag(json) }
                        ), "AndroidScrape")
                        addJavascriptInterface(
                            ShiguangBridge { json ->
                                Handler(Looper.getMainLooper()).post {
                                    handleShiguangMessage(json)
                                }
                            },
                            "_shiguangNativeBridge"
                        )
                        val initial = school?.url.orEmpty()
                        urlText = if (school?.needsUrl == true) "" else initial
                        loadedFor = initial
                        loadUrl(if (initial.isBlank()) "about:blank" else initial)
                        webViewRef = this
                    }
                }
            )
        }

        // 下载（导入）按钮
        if (school != null) {
            Box(
                Modifier
                    .align(Alignment.BottomStart)
                    .padding(start = 12.dp, end = 84.dp, bottom = 16.dp)
            ) {
                androidx.compose.runtime.key(school?.url) {
                    CredentialAssistantHost(
                        scene = CredentialScene.IMPORT,
                        currentUrl = urlText,
                        finishedUrl = finishedUrl,
                        pageToken = pageToken,
                        siteNameHint = school?.displayName().orEmpty(),
                        webView = webViewRef,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            }
        }

        if (school != null) {
            Box(
                Modifier
                    .align(Alignment.BottomEnd)
                    .padding(20.dp)
                    .size(58.dp)
                    .shadow(14.dp, CircleShape, ambientColor = GlassShadow, spotColor = Color.Transparent)
                    .glassSurface(shape = CircleShape, tint = Primary.copy(alpha = 0.92f), blur = false)
                    .combinedClickable(
                        enabled = !scraping,
                        onClick = { startImport() },
                        onLongClick = { copyPageSource() }
                    ),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    Icons.Filled.Download,
                    contentDescription = "导入课表",
                    tint = Color.White,
                    modifier = Modifier.size(28.dp)
                )
                if (scraping) {
                    Box(
                        Modifier
                            .fillMaxSize()
                            .background(Color(0x66000000)),
                        contentAlignment = Alignment.Center
                    ) {
                        Text("读取中", fontSize = 9.sp, color = Color.White)
                    }
                }
            }
        }

        // 返回学校列表时盖在上面，底下的 WebView 不销毁，再进来不用重新加载
        if (school == null) {
            val interaction = remember { androidx.compose.foundation.interaction.MutableInteractionSource() }
            Box(
                Modifier
                    .fillMaxSize()
                    .background(Bg)
                    // 吃掉点击，避免点到下面那层看不见的网页
                    .clickable(interactionSource = interaction, indication = null) { }
            ) {
                SchoolPicker(
                    onBack = onBack,
                    shiguangSchools = shiguangSchools,
                    onPick = { picked -> openSchool(picked) }
                )
            }
        }
    }

    urlPromptSchool?.let { target ->
        AppleDialog(onDismiss = {
            cancelUrlPrompt()
        }) {
            Text(
                "输入教务网址",
                style = androidx.compose.material3.MaterialTheme.typography.titleLarge,
                color = TextMain
            )
            Spacer(Modifier.height(8.dp))
            Text(
                "${target.displayName()} 是通用入口，没有固定网址。请输入学校教务系统地址，登录后进入个人课表页面，再点右下角导入按钮。",
                fontSize = 12.sp,
                color = TextSub
            )
            Spacer(Modifier.height(12.dp))
            AppleTextField(
                value = urlPromptInput,
                onValueChange = {
                    urlPromptInput = it
                    urlPromptError = ""
                },
                singleLine = true,
                isError = urlPromptError.isNotBlank(),
                placeholder = {
                    Text("https://jw.example.edu.cn", fontSize = 13.sp, color = TextSub)
                },
                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Go),
                keyboardActions = KeyboardActions(onGo = { confirmUrlPrompt() }),
                modifier = Modifier.fillMaxWidth()
            )
            if (urlPromptError.isNotBlank()) {
                Spacer(Modifier.height(6.dp))
                Text(urlPromptError, fontSize = 11.sp, color = Color(0xFFFF453A))
            }
            Spacer(Modifier.height(20.dp))
            Row(
                Modifier.fillMaxWidth(),
                horizontalArrangement = androidx.compose.foundation.layout.Arrangement.spacedBy(10.dp)
            ) {
                AppleSecondaryButton(
                    text = "取消",
                    onClick = {
                        cancelUrlPrompt()
                    },
                    modifier = Modifier.weight(1f)
                )
                ApplePrimaryButton(
                    text = "打开",
                    onClick = { confirmUrlPrompt() },
                    modifier = Modifier.weight(1f)
                )
            }
        }
    }

    alertRequest?.let { request ->
        AppleConfirmDialog(
            title = request.title,
            message = request.content,
            confirmText = request.confirmText,
            onDismiss = {
                alertRequest = null
                request.reply(false)
            },
            onConfirm = {
                alertRequest = null
                request.reply(true)
            }
        )
    }

    promptRequest?.let { request ->
        var input by remember(request) { mutableStateOf(request.defaultText) }
        AppleDialog(onDismiss = {
            promptRequest = null
            promptError = ""
            request.reply(null)
        }) {
            Text(request.title, style = androidx.compose.material3.MaterialTheme.typography.titleLarge, color = TextMain)
            if (request.tip.isNotBlank()) {
                Spacer(Modifier.height(6.dp))
                Text(request.tip, fontSize = 12.sp, color = TextSub)
            }
            Spacer(Modifier.height(12.dp))
            AppleTextField(
                value = input,
                onValueChange = {
                    input = it
                    promptError = ""
                },
                singleLine = true,
                isError = promptError.isNotBlank(),
                modifier = Modifier.fillMaxWidth()
            )
            if (promptError.isNotBlank()) {
                Spacer(Modifier.height(6.dp))
                Text(promptError, fontSize = 11.sp, color = Color(0xFFFF453A))
            }
            Spacer(Modifier.height(20.dp))
            Row(Modifier.fillMaxWidth(), horizontalArrangement = androidx.compose.foundation.layout.Arrangement.spacedBy(10.dp)) {
                AppleSecondaryButton(
                    text = "取消",
                    onClick = {
                        promptRequest = null
                        promptError = ""
                        request.reply(null)
                    },
                    modifier = Modifier.weight(1f)
                )
                ApplePrimaryButton(
                    text = "确定",
                    onClick = { submitPrompt(request, input) },
                    modifier = Modifier.weight(1f)
                )
            }
        }
    }

    selectionRequest?.let { request ->
        AppleDialog(onDismiss = {
            selectionRequest = null
            request.reply(null)
        }) {
            Text(request.title, style = androidx.compose.material3.MaterialTheme.typography.titleLarge, color = TextMain)
            Spacer(Modifier.height(8.dp))
            Column(
                Modifier
                    .heightIn(max = 360.dp)
                    .verticalScroll(rememberScrollState())
            ) {
                request.items.forEachIndexed { index, item ->
                    Row(
                        Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(14.dp))
                            .background(
                                if (index == request.defaultIndex) PrimarySoft else Color.Transparent
                            )
                            .clickable {
                                selectionRequest = null
                                request.reply(index)
                            }
                            .padding(horizontal = 12.dp, vertical = 12.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(item, fontSize = 14.sp, color = TextMain)
                    }
                }
            }
            Spacer(Modifier.height(8.dp))
            ImportActionRow("取消", TextSub) {
                selectionRequest = null
                request.reply(null)
            }
        }
    }

    failInfo?.let { info ->
        AppleDialog(onDismiss = { failInfo = null }) {
            Text("没读到课表", style = androidx.compose.material3.MaterialTheme.typography.titleLarge, color = TextMain)
            Spacer(Modifier.height(8.dp))
            Column(
                Modifier
                    .heightIn(max = 360.dp)
                    .verticalScroll(rememberScrollState())
            ) {
                Text(
                    if (diag.isBlank()) info else "$info\n\n$diag",
                    fontSize = 11.sp,
                    lineHeight = 17.sp,
                    color = TextSub
                )
            }
            Spacer(Modifier.height(16.dp))
            ApplePrimaryButton(
                text = "复制诊断",
                onClick = {
                    val cm = context.getSystemService(Context.CLIPBOARD_SERVICE)
                        as? android.content.ClipboardManager
                    cm?.setPrimaryClip(
                        android.content.ClipData.newPlainText(
                            "课表诊断",
                            if (diag.isBlank()) info else "$info\n\n$diag"
                        )
                    )
                    Toast.makeText(context, "已复制", Toast.LENGTH_SHORT).show()
                },
                modifier = Modifier.fillMaxWidth()
            )
            Spacer(Modifier.height(8.dp))
            AppleSecondaryButton(
                text = "导出网页",
                onClick = { if (failHtml.isNotBlank()) exportHtml(failHtml) },
                modifier = Modifier.fillMaxWidth()
            )
            Spacer(Modifier.height(4.dp))
            ImportActionRow("关闭", TextSub) { failInfo = null }
        }
    }
}
