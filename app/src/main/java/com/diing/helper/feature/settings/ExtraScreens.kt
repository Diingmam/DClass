@file:OptIn(ExperimentalMaterial3Api::class)

package com.diing.helper.feature.settings

import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.diing.helper.AppGraph
import com.diing.helper.data.prefs.AppSettings
import com.diing.helper.ui.ApplePrimaryButton
import com.diing.helper.ui.AppleSecondaryButton
import com.diing.helper.ui.CardWhite
import com.diing.helper.ui.Primary
import com.diing.helper.ui.SimpleTopBar
import com.diing.helper.ui.TextSub
import com.diing.helper.ui.appleCard
import com.diing.helper.ui.glassSurface
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File

private val BG_PRESETS = listOf(
    "F5F6F8" to "默认灰白",
    "FFFFFF" to "纯白",
    "F7F3E8" to "米色",
    "FFF6E5" to "暖黄",
    "EAF3FF" to "淡蓝",
    "EAF7EF" to "淡绿",
    "FDEFEF" to "淡粉",
    "F3EEFB" to "淡紫",
    "E3F2FD" to "天蓝",
    "E8F5E9" to "浅绿",
    "FCE4EC" to "浅玫",
    "F3E5F5" to "浅紫",
    "FFE0B2" to "浅橙",
    "B3E5FC" to "湖蓝",
    "C8E6C9" to "薄荷",
    "D1C4E9" to "丁香",
    "64B5F6" to "亮蓝",
    "66BB6A" to "亮绿",
    "FFD54F" to "亮黄",
    "FF8A65" to "珊瑚",
    "E53935" to "正红",
    "8E24AA" to "深紫",
    "00897B" to "深青",
    "2E7D32" to "深绿"
)

@Composable
fun AppearanceScreen(onBack: () -> Unit) {
    val scope = rememberCoroutineScope()
    val context = LocalContext.current
    val settings by AppGraph.settings.flow.collectAsStateWithLifecycle(AppSettings())
    val current = settings.scheduleBg
    val imageFile = remember(settings.scheduleBgImage) {
        if (settings.scheduleBgImage.isBlank()) null else File(settings.scheduleBgImage)
    }
    val imageBitmap = com.diing.helper.ui.rememberFileBitmap(imageFile, 1600)

    val picker = rememberLauncherForActivityResult(ActivityResultContracts.GetContent()) { uri ->
        if (uri == null) return@rememberLauncherForActivityResult
        scope.launch {
            val path = withContext(Dispatchers.IO) {
                runCatching {
                    val dir = File(context.filesDir, "bg").apply { mkdirs() }
                    dir.listFiles()?.forEach { it.delete() }
                    val f = File(dir, "schedule_${System.currentTimeMillis()}.jpg")
                    context.contentResolver.openInputStream(uri)!!.use { input ->
                        f.outputStream().use { out -> input.copyTo(out) }
                    }
                    f.absolutePath
                }.getOrNull()
            }
            if (path != null) {
                AppGraph.settings.setScheduleBgImage(path)
                Toast.makeText(context, "背景已更换", Toast.LENGTH_SHORT).show()
            } else {
                Toast.makeText(context, "图片读取失败，换一张试试", Toast.LENGTH_SHORT).show()
            }
        }
    }

    Column(Modifier.fillMaxSize()) {
        SimpleTopBar(title = "外观与主题", onBack = onBack)
        Column(
            Modifier
                .weight(1f)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp)
        ) {
            Text("主题", fontSize = 12.sp, fontWeight = FontWeight.Medium, color = TextSub)
            Spacer(Modifier.height(8.dp))
            Row(
                Modifier
                    .fillMaxWidth()
                    .glassSurface(
                        shape = RoundedCornerShape(22.dp),
                        tint = com.diing.helper.ui.GlassFill,
                        blur = false
                    )
                    .padding(4.dp),
                horizontalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                listOf("light" to "浅色", "dark" to "深色", "system" to "跟随系统").forEach { (value, label) ->
                    val selected = settings.themeMode == value
                    Box(
                        Modifier
                            .weight(1f)
                            .height(40.dp)
                            .clip(RoundedCornerShape(18.dp))
                            .background(if (selected) Primary else Color.Transparent)
                            .clickable {
                                scope.launch {
                                    AppGraph.settings.setThemeMode(value)
                                }
                            },
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            label,
                            fontSize = 12.sp,
                            fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium,
                            color = if (selected) Color.White else TextSub
                        )
                    }
                }
            }
            Spacer(Modifier.height(18.dp))
            Text("用自己的图片做背景，铺满整个课程表（含顶部）", fontSize = 12.sp, color = TextSub)
            Spacer(Modifier.height(10.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                ApplePrimaryButton(
                    text = "从相册选图片",
                    onClick = { picker.launch("image/*") },
                    modifier = Modifier.weight(1f)
                )
                if (imageFile != null) {
                    AppleSecondaryButton(
                        text = "移除背景图",
                        onClick = {
                            scope.launch {
                                AppGraph.settings.setScheduleBgImage("")
                                withContext(Dispatchers.IO) {
                                    runCatching { File(context.filesDir, "bg").deleteRecursively() }
                                }
                            }
                        },
                        modifier = Modifier.weight(1f)
                    )
                }
            }
            if (imageBitmap != null) {
                Spacer(Modifier.height(10.dp))
                Box(Modifier.fillMaxWidth().height(150.dp).clip(RoundedCornerShape(18.dp))) {
                    Image(
                        bitmap = imageBitmap,
                        contentDescription = "背景预览",
                        modifier = Modifier.fillMaxSize(),
                        contentScale = ContentScale.Crop
                    )
                    Box(Modifier.fillMaxSize().background(Color.White.copy(alpha = 0.28f)))
                }
            }
            Spacer(Modifier.height(18.dp))
            Text("或者用纯色背景", fontSize = 12.sp, color = TextSub)
            Spacer(Modifier.height(10.dp))
            Column(
                Modifier
                    .fillMaxWidth()
                    .appleCard(shape = RoundedCornerShape(22.dp))
                    .padding(12.dp)
            ) {
                BG_PRESETS.chunked(4).forEach { row ->
                    Row(
                        Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        row.forEach { (hex, name) ->
                            val swatchColor = parseColorOr(hex, CardWhite)
                            Column(
                                Modifier
                                    .weight(1f)
                                    .clickable {
                                        scope.launch {
                                            AppGraph.settings.setScheduleBg(hex)
                                            if (settings.scheduleBgImage.isNotBlank()) {
                                                AppGraph.settings.setScheduleBgImage("")
                                                withContext(Dispatchers.IO) {
                                                    runCatching { File(context.filesDir, "bg").deleteRecursively() }
                                                }
                                            }
                                        }
                                    },
                                horizontalAlignment = Alignment.CenterHorizontally
                            ) {
                                Box(
                                    Modifier
                                        .fillMaxWidth()
                                        .height(52.dp)
                                        .clip(RoundedCornerShape(14.dp))
                                        .background(swatchColor)
                                        .border(
                                            width = if (hex == current && imageFile == null) 2.5.dp else 1.dp,
                                            color = if (hex == current && imageFile == null) Primary
                                            else if (swatchColor.luminance() < 0.35f) Color.White.copy(alpha = 0.28f)
                                            else Color.Black.copy(alpha = 0.08f),
                                            shape = RoundedCornerShape(14.dp)
                                        ),
                                    contentAlignment = Alignment.Center
                                ) {
                                    if (hex == current && imageFile == null) {
                                        Icon(
                                            Icons.Filled.Check,
                                            contentDescription = null,
                                            tint = if (swatchColor.luminance() < 0.55f) Color.White else Primary,
                                            modifier = Modifier.size(18.dp)
                                        )
                                    }
                                }
                                Spacer(Modifier.height(4.dp))
                                Text(name, fontSize = 10.sp, color = TextSub)
                            }
                        }
                        if (row.size < 4) {
                            repeat(4 - row.size) { Spacer(Modifier.weight(1f)) }
                        }
                    }
                    Spacer(Modifier.height(12.dp))
                }
            }
            Spacer(Modifier.height(30.dp))
        }
    }
}

private fun parseColorOr(hex: String, fallback: Color): Color = runCatching {
    Color(android.graphics.Color.parseColor("#$hex"))
}.getOrDefault(fallback)

