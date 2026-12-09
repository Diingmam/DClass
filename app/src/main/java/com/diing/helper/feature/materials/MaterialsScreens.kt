@file:OptIn(ExperimentalMaterial3Api::class, ExperimentalFoundationApi::class)

package com.diing.helper.feature.materials

import android.content.Intent
import android.net.Uri
import android.os.SystemClock
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.calculatePan
import androidx.compose.foundation.gestures.calculateZoom
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.CameraAlt
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Description
import androidx.compose.material.icons.filled.Image
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.PhotoLibrary
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.FileProvider
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.diing.helper.AppGraph
import com.diing.helper.ShareBus
import com.diing.helper.data.db.DocFileEntity
import com.diing.helper.data.db.PhotoEntity
import com.diing.helper.ui.AppleDialog
import com.diing.helper.ui.ApplePrimaryButton
import com.diing.helper.ui.AppleSecondaryButton
import com.diing.helper.ui.AppleTextField
import com.diing.helper.ui.CardWhite
import com.diing.helper.ui.Divider
import com.diing.helper.ui.EmptyView
import com.diing.helper.ui.FileThumb
import com.diing.helper.ui.GlassFill
import com.diing.helper.ui.GlassIconButton
import com.diing.helper.ui.GlassShadow
import com.diing.helper.ui.Primary
import com.diing.helper.ui.SimpleTopBar
import com.diing.helper.ui.TextMain
import com.diing.helper.ui.TextSub
import com.diing.helper.ui.Warn
import com.diing.helper.ui.appleCard
import com.diing.helper.ui.glassSurface
import kotlinx.coroutines.launch
import java.io.File
import java.util.UUID

@Composable
private fun MaterialsFab(onClick: () -> Unit, description: String, modifier: Modifier = Modifier) {
    Box(
        modifier
            .size(58.dp)
            .shadow(14.dp, CircleShape, ambientColor = GlassShadow, spotColor = Color.Transparent)
            .glassSurface(shape = CircleShape, tint = Primary.copy(alpha = 0.92f), blur = false)
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center
    ) {
        Icon(Icons.Filled.Add, contentDescription = description, tint = Color.White, modifier = Modifier.size(26.dp))
    }
}

@Composable
private fun ActionRow(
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
private fun PasswordBookEntry(
    count: Int,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .glassSurface(shape = RoundedCornerShape(20.dp), tint = GlassFill, blur = true, blurRadius = 16.dp)
            .clickable(onClick = onClick)
            .padding(horizontal = 14.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            Modifier
                .size(40.dp)
                .clip(RoundedCornerShape(12.dp))
                .background(Primary.copy(alpha = 0.12f)),
            contentAlignment = Alignment.Center
        ) {
            Icon(Icons.Filled.Lock, contentDescription = null, tint = Primary, modifier = Modifier.size(20.dp))
        }
        Spacer(Modifier.width(11.dp))
        Column(Modifier.weight(1f)) {
            Text("密码本", fontSize = 15.sp, fontWeight = FontWeight.SemiBold, color = TextMain)
            Text(
                if (count == 0) "统一管理账号密码 · Android Keystore 加密"
                else "$count 条账号密码 · Android Keystore 加密",
                fontSize = 11.sp,
                color = TextSub
            )
        }
        Text("›", fontSize = 22.sp, color = TextSub)
    }
}

@Composable
fun MaterialsScreen(
    onOpenAlbumSection: (String) -> Unit,
    onOpenFileSection: (String) -> Unit,
    onOpenPasswordBook: () -> Unit
) {
    var tab by rememberSaveable { mutableIntStateOf(0) }
    val albumSections by AppGraph.materialRepo.albumSections().collectAsStateWithLifecycle(emptyList())
    val allPhotos by AppGraph.materialRepo.allPhotos().collectAsStateWithLifecycle(emptyList())
    val fileSections by AppGraph.materialRepo.fileSections().collectAsStateWithLifecycle(emptyList())
    val allDocs by AppGraph.materialRepo.allDocs().collectAsStateWithLifecycle(emptyList())
    val passwordCount by AppGraph.passwordBookRepo.count.collectAsStateWithLifecycle(0)
    val scope = rememberCoroutineScope()
    val context = LocalContext.current

    var newSection by remember { mutableStateOf(false) }
    var actionTarget by remember { mutableStateOf<Pair<String, Boolean>?>(null) } // id, isAlbum
    var renameTarget by remember { mutableStateOf<Pair<String, Boolean>?>(null) }
    var deleteTarget by remember { mutableStateOf<Pair<String, Boolean>?>(null) }
    var shareMode by remember { mutableStateOf(false) }
    var reopenShareAfterCreate by remember { mutableStateOf(false) }

    LaunchedEffect(ShareBus.shareToken, ShareBus.shareImages) {
        if (ShareBus.pendingUris.isNotEmpty()) {
            tab = if (ShareBus.shareImages) 0 else 1
            shareMode = true
        }
    }

    Column(Modifier.fillMaxSize()) {
        Row(
            Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 16.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text("资料", fontSize = 30.sp, fontWeight = FontWeight.Bold, color = TextMain)
            Spacer(Modifier.weight(1f))
            Row(
                Modifier
                    .glassSurface(shape = RoundedCornerShape(20.dp), tint = GlassFill, blur = false)
                    .padding(3.dp)
            ) {
                listOf("相册", "文件").forEachIndexed { index, label ->
                    Box(
                        Modifier
                            .clip(RoundedCornerShape(17.dp))
                            .background(if (tab == index) Primary else Color.Transparent)
                            .combinedClickable(onClick = { tab = index }, onLongClick = {})
                            .padding(horizontal = 18.dp, vertical = 8.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            label,
                            fontSize = 12.sp,
                            fontWeight = if (tab == index) FontWeight.SemiBold else FontWeight.Medium,
                            color = if (tab == index) Color.White else TextSub
                        )
                    }
                }
            }
        }

        PasswordBookEntry(
            count = passwordCount,
            onClick = onOpenPasswordBook,
            modifier = Modifier.padding(horizontal = 14.dp).padding(bottom = 10.dp)
        )

        Box(Modifier.weight(1f)) {
            if (tab == 0) {
                if (albumSections.isEmpty()) {
                    EmptyView("还没有相册分区\n点右下角 + 新建", Modifier.fillMaxSize())
                } else {
                    LazyVerticalGrid(
                        columns = GridCells.Fixed(2),
                        contentPadding = PaddingValues(horizontal = 14.dp, vertical = 4.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp),
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        items(albumSections, key = { it.id }) { section ->
                            val count = allPhotos.count { it.sectionId == section.id }
                            val cover = allPhotos.firstOrNull { it.sectionId == section.id }
                            Column(
                                Modifier
                                    .shadow(8.dp, RoundedCornerShape(24.dp), ambientColor = GlassShadow, spotColor = Color.Transparent)
                                    .clip(RoundedCornerShape(24.dp))
                                    .background(CardWhite)
                                    .combinedClickable(
                                        onClick = { onOpenAlbumSection(section.id) },
                                        onLongClick = { actionTarget = section.id to true }
                                    )
                            ) {
                                FileThumb(
                                    file = cover?.let { AppGraph.materialRepo.photoFile(it.fileName) },
                                    modifier = Modifier.fillMaxWidth().height(120.dp)
                                )
                                Column(Modifier.padding(12.dp)) {
                                    Text(section.name, fontSize = 14.sp, fontWeight = FontWeight.SemiBold, color = TextMain, maxLines = 1)
                                    Text("$count 张", fontSize = 10.sp, color = TextSub)
                                }
                            }
                        }
                    }
                }
            } else {
                if (fileSections.isEmpty()) {
                    EmptyView("还没有文件分区\n点右下角 + 新建", Modifier.fillMaxSize())
                } else {
                    LazyColumn(
                        contentPadding = PaddingValues(horizontal = 14.dp, vertical = 4.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        items(fileSections, key = { it.id }) { section ->
                            val docs = allDocs.filter { it.sectionId == section.id }
                            Row(
                                Modifier
                                    .fillMaxWidth()
                                    .shadow(8.dp, RoundedCornerShape(22.dp), ambientColor = GlassShadow, spotColor = Color.Transparent)
                                    .clip(RoundedCornerShape(22.dp))
                                    .background(CardWhite)
                                    .combinedClickable(
                                        onClick = { onOpenFileSection(section.id) },
                                        onLongClick = { actionTarget = section.id to false }
                                    )
                                    .padding(15.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Box(
                                    Modifier
                                        .size(44.dp)
                                        .clip(RoundedCornerShape(12.dp))
                                        .background(Primary.copy(alpha = 0.10f)),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Icon(Icons.Filled.Description, contentDescription = null, tint = Primary)
                                }
                                Spacer(Modifier.width(12.dp))
                                Column(Modifier.weight(1f)) {
                                    Text(section.name, fontSize = 15.sp, fontWeight = FontWeight.SemiBold, color = TextMain)
                                    Text(
                                        "${docs.size} 个文件 · ${formatSize(docs.sumOf { it.sizeBytes })}",
                                        fontSize = 11.sp,
                                        color = TextSub
                                    )
                                }
                                Text("›", fontSize = 20.sp, color = TextSub)
                            }
                        }
                    }
                }
            }
            MaterialsFab(
                onClick = { newSection = true },
                description = "新建分区",
                modifier = Modifier.align(Alignment.BottomEnd).padding(20.dp)
            )
        }
    }

    if (newSection) {
        var name by remember { mutableStateOf("") }
        AppleDialog(onDismiss = {
            newSection = false
            reopenShareAfterCreate = false
        }) {
            Text(
                if (tab == 0) "新建相册分区" else "新建文件分区",
                style = MaterialTheme.typography.titleLarge,
                color = TextMain
            )
            Spacer(Modifier.height(14.dp))
            AppleTextField(
                value = name,
                onValueChange = { name = it },
                label = { Text("分区名称") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )
            Spacer(Modifier.height(20.dp))
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                AppleSecondaryButton(
                    text = "取消",
                    onClick = {
                        newSection = false
                        reopenShareAfterCreate = false
                    },
                    modifier = Modifier.weight(1f)
                )
                ApplePrimaryButton(
                    text = "创建",
                    onClick = {
                        if (name.isNotBlank()) {
                            val reopenShare = reopenShareAfterCreate
                            scope.launch {
                                if (tab == 0) {
                                    AppGraph.materialRepo.createAlbumSection(name.trim())
                                } else {
                                    AppGraph.materialRepo.createFileSection(name.trim())
                                }
                                if (reopenShare && ShareBus.pendingUris.isNotEmpty()) {
                                    shareMode = true
                                }
                                reopenShareAfterCreate = false
                            }
                            newSection = false
                        }
                    },
                    enabled = name.isNotBlank(),
                    modifier = Modifier.weight(1f)
                )
            }
        }
    }

    actionTarget?.let { (id, isAlbum) ->
        val name = if (isAlbum) albumSections.firstOrNull { it.id == id }?.name else fileSections.firstOrNull { it.id == id }?.name
        AppleDialog(onDismiss = { actionTarget = null }) {
            Text(name ?: "分区", style = MaterialTheme.typography.titleLarge, color = TextMain)
            Spacer(Modifier.height(4.dp))
            Text("要重命名还是删除这个分区？", fontSize = 12.sp, color = TextSub)
            Spacer(Modifier.height(12.dp))
            ActionRow("重命名") {
                actionTarget = null
                renameTarget = id to isAlbum
            }
            ActionRow("删除", Warn) {
                actionTarget = null
                deleteTarget = id to isAlbum
            }
            ActionRow("取消", TextSub) { actionTarget = null }
        }
    }

    renameTarget?.let { (id, isAlbum) ->
        val name = if (isAlbum) albumSections.firstOrNull { it.id == id }?.name ?: "" else fileSections.firstOrNull { it.id == id }?.name ?: ""
        com.diing.helper.ui.InputDialog(
            title = "重命名分区",
            label = "分区名称",
            initial = name,
            onConfirm = { newName ->
                scope.launch {
                    if (isAlbum) AppGraph.materialRepo.renameAlbumSection(id, newName)
                    else AppGraph.materialRepo.renameFileSection(id, newName)
                }
                renameTarget = null
            },
            onDismiss = { renameTarget = null }
        )
    }

    deleteTarget?.let { (id, isAlbum) ->
        val others: List<Pair<String, String>> = if (isAlbum) {
            albumSections.filter { it.id != id }.map { it.id to it.name }
        } else {
            fileSections.filter { it.id != id }.map { it.id to it.name }
        }
        AppleDialog(onDismiss = { deleteTarget = null }) {
            Text("删除分区", style = MaterialTheme.typography.titleLarge, color = TextMain)
            Spacer(Modifier.height(6.dp))
            Text("分区里的内容怎么处理？", fontSize = 13.sp, color = TextSub)
            Spacer(Modifier.height(10.dp))
            Column(
                Modifier
                    .heightIn(max = 280.dp)
                    .verticalScroll(rememberScrollState())
            ) {
                others.forEach { (targetId, targetName) ->
                    ActionRow("移到「${targetName}」") {
                        scope.launch {
                            if (isAlbum) AppGraph.materialRepo.deleteAlbumSection(id, targetId)
                            else AppGraph.materialRepo.deleteFileSection(id, targetId)
                        }
                        deleteTarget = null
                    }
                }
            }
            Spacer(Modifier.height(8.dp))
            ActionRow("内容一并删除", Warn) {
                scope.launch {
                    if (isAlbum) AppGraph.materialRepo.deleteAlbumSection(id, null)
                    else AppGraph.materialRepo.deleteFileSection(id, null)
                }
                deleteTarget = null
            }
            ActionRow("取消", TextSub) { deleteTarget = null }
        }
    }

    if (shareMode && ShareBus.pendingUris.isNotEmpty()) {
        val isImage = ShareBus.shareImages
        val sections = if (isImage) {
            albumSections.map { it.id to it.name }
        } else {
            fileSections.map { it.id to it.name }
        }
        AppleDialog(onDismiss = {
            shareMode = false
            ShareBus.clear()
        }) {
            Text(
                if (isImage) "保存到哪个相册分区" else "保存到哪个文件分区",
                style = MaterialTheme.typography.titleLarge,
                color = TextMain
            )
            Spacer(Modifier.height(4.dp))
            val count = ShareBus.pendingUris.size
            Text(
                if (isImage) "收到 $count 张图片" else "收到 $count 个文件",
                fontSize = 12.sp,
                color = TextSub
            )
            Spacer(Modifier.height(8.dp))
            if (sections.isEmpty()) {
                Text(
                    if (isImage) "还没有相册分区，先去新建一个" else "还没有文件分区，先去新建一个",
                    fontSize = 12.sp,
                    color = Warn
                )
                if (isImage) {
                    ActionRow("新建相册分区") {
                        shareMode = false
                        reopenShareAfterCreate = true
                        newSection = true
                    }
                }
            }
            Column(
                Modifier
                    .heightIn(max = 280.dp)
                    .verticalScroll(rememberScrollState())
            ) {
                sections.forEach { (sectionId, sectionName) ->
                    ActionRow(sectionName) {
                        val uris = ShareBus.pendingUris.toList()
                        scope.launch {
                            var ok = 0
                            uris.forEach { uri ->
                                runCatching {
                                    if (isImage) {
                                        AppGraph.materialRepo.addPhoto(sectionId, uri)
                                    } else {
                                        AppGraph.materialRepo.importDoc(uri, sectionId, null)
                                    }
                                }.onSuccess { ok++ }
                            }
                            Toast.makeText(
                                context,
                                if (isImage) "已保存 $ok 张图片到「$sectionName」"
                                else "已保存 $ok 个文件到「$sectionName」",
                                Toast.LENGTH_LONG
                            ).show()
                        }
                        ShareBus.clear()
                        shareMode = false
                        if (isImage) onOpenAlbumSection(sectionId) else onOpenFileSection(sectionId)
                    }
                }
            }
            Spacer(Modifier.height(10.dp))
            ApplePrimaryButton(
                text = "存到一个新的分区",
                onClick = {
                    val uris = ShareBus.pendingUris.toList()
                    scope.launch {
                        if (isImage) {
                            val name = nextNewSectionName(
                                AppGraph.materialRepo.getAlbumSectionsNow().map { it.name }
                            )
                            val section = AppGraph.materialRepo.createAlbumSection(name)
                            var ok = 0
                            uris.forEach { uri ->
                                runCatching { AppGraph.materialRepo.addPhoto(section.id, uri) }
                                    .onSuccess { ok++ }
                            }
                            Toast.makeText(context, "已保存 $ok 张图片", Toast.LENGTH_LONG).show()
                        } else {
                            val name = nextNewSectionName(
                                AppGraph.materialRepo.getFileSectionsNow().map { it.name }
                            )
                            val section = AppGraph.materialRepo.createFileSection(name)
                            var ok = 0
                            uris.forEach { uri ->
                                runCatching { AppGraph.materialRepo.importDoc(uri, section.id, null) }
                                    .onSuccess { ok++ }
                            }
                            Toast.makeText(context, "已保存 $ok 个文件", Toast.LENGTH_LONG).show()
                        }
                    }
                    ShareBus.clear()
                    shareMode = false
                },
                modifier = Modifier.fillMaxWidth()
            )
            Spacer(Modifier.height(8.dp))
            AppleSecondaryButton(
                text = "取消",
                onClick = {
                    ShareBus.clear()
                    shareMode = false
                },
                modifier = Modifier.fillMaxWidth()
            )
        }
    }
}

private fun nextNewSectionName(existingNames: List<String>): String {
    var index = 1
    while (existingNames.any { it.trim() == "新的分区$index" }) {
        index++
    }
    return "新的分区$index"
}

private fun formatSize(bytes: Long): String = when {
    bytes >= 1024 * 1024 -> "%.1f MB".format(bytes / 1024.0 / 1024.0)
    bytes >= 1024 -> "%.0f KB".format(bytes / 1024.0)
    else -> "$bytes B"
}

@Composable
fun AlbumSectionScreen(
    sectionId: String,
    onBack: () -> Unit,
    onOpenPhoto: (String, String) -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val photos by AppGraph.materialRepo.photos(sectionId).collectAsStateWithLifecycle(emptyList())
    var sectionName by remember { mutableStateOf("") }
    var cameraFile by remember { mutableStateOf<File?>(null) }
    var actionPhoto by remember { mutableStateOf<PhotoEntity?>(null) }
    var moveTarget by remember { mutableStateOf<PhotoEntity?>(null) }
    var addSheet by remember { mutableStateOf(false) }

    LaunchedEffect(sectionId) {
        sectionName = AppGraph.materialRepo.getAlbumSectionsNow().firstOrNull { it.id == sectionId }?.name ?: "相册"
    }

    val galleryLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.GetMultipleContents()
    ) { uris ->
        if (uris.isNotEmpty()) {
            scope.launch {
                var ok = 0
                uris.forEach { uri ->
                    runCatching { AppGraph.materialRepo.addPhoto(sectionId, uri) }.onSuccess { ok++ }
                }
                Toast.makeText(context, "已添加 $ok 张", Toast.LENGTH_SHORT).show()
            }
        }
    }

    val cameraLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.TakePicture()
    ) { success ->
        val file = cameraFile
        if (success && file != null) {
            scope.launch {
                runCatching { AppGraph.materialRepo.addPhotoFromFile(sectionId, file) }
                cameraFile = null
            }
        } else {
            file?.delete()
            cameraFile = null
        }
    }

    fun takePhoto() {
        val file = File(context.cacheDir, "camera_${UUID.randomUUID()}.jpg")
        cameraFile = file
        val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
        cameraLauncher.launch(uri)
    }

    var fabReady by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) {
        kotlinx.coroutines.delay(280)
        fabReady = true
    }

    Column(Modifier.fillMaxSize()) {
        SimpleTopBar(title = sectionName, onBack = onBack)
        Box(Modifier.weight(1f)) {
            if (photos.isEmpty()) {
                EmptyView("还没有照片", Modifier.fillMaxSize())
            } else {
                LazyVerticalGrid(
                    columns = GridCells.Fixed(3),
                    contentPadding = PaddingValues(12.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp),
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    items(photos, key = { it.id }) { photo ->
                        FileThumb(
                            file = AppGraph.materialRepo.photoFile(photo.fileName),
                            modifier = Modifier
                                .height(110.dp)
                                .clip(RoundedCornerShape(14.dp))
                                .combinedClickable(
                                    onClick = { onOpenPhoto(sectionId, photo.id) },
                                    onLongClick = { actionPhoto = photo }
                                ),
                            contentDescription = "照片"
                        )
                    }
                }
            }
            // 延迟出现，避免从分区返回时误点到上一页的按钮
            if (fabReady) {
                MaterialsFab(
                    onClick = { addSheet = true },
                    description = "添加照片",
                    modifier = Modifier.align(Alignment.BottomEnd).padding(20.dp)
                )
            }
        }
    }

    if (addSheet) {
        AppleDialog(onDismiss = { addSheet = false }) {
            Text("添加照片", style = MaterialTheme.typography.titleLarge, color = TextMain)
            Spacer(Modifier.height(10.dp))
            ActionRow("拍照") {
                addSheet = false
                takePhoto()
            }
            ActionRow("从相册选择") {
                addSheet = false
                galleryLauncher.launch("image/*")
            }
            ActionRow("取消", TextSub) { addSheet = false }
        }
    }

    actionPhoto?.let { photo ->
        AppleDialog(onDismiss = { actionPhoto = null }) {
            Text("照片", style = MaterialTheme.typography.titleLarge, color = TextMain)
            Spacer(Modifier.height(4.dp))
            Text("要删除，还是移动到别的分区？", fontSize = 12.sp, color = TextSub)
            Spacer(Modifier.height(10.dp))
            ActionRow("移动") {
                actionPhoto = null
                moveTarget = photo
            }
            ActionRow("删除", Warn) {
                scope.launch { AppGraph.materialRepo.deletePhoto(photo.id) }
                actionPhoto = null
            }
            ActionRow("取消", TextSub) { actionPhoto = null }
        }
    }

    moveTarget?.let { photo ->
        var sections by remember { mutableStateOf<List<com.diing.helper.data.db.AlbumSectionEntity>>(emptyList()) }
        LaunchedEffect(Unit) { sections = AppGraph.materialRepo.getAlbumSectionsNow().filter { it.id != sectionId } }
        AppleDialog(onDismiss = { moveTarget = null }) {
            Text("移动到", style = MaterialTheme.typography.titleLarge, color = TextMain)
            Spacer(Modifier.height(8.dp))
            if (sections.isEmpty()) {
                Text("还没有其他分区", fontSize = 12.sp, color = TextSub)
            }
            Column(
                Modifier
                    .heightIn(max = 300.dp)
                    .verticalScroll(rememberScrollState())
            ) {
                sections.forEach { target ->
                    ActionRow(target.name) {
                        scope.launch { AppGraph.materialRepo.movePhoto(photo.id, target.id) }
                        moveTarget = null
                    }
                }
            }
            ActionRow("取消", TextSub) { moveTarget = null }
        }
    }
}

/** 放大后拖动时把平移量限制在图片范围内，避免拖出黑边。 */
private fun clampPan(offset: Offset, scale: Float, viewport: IntSize): Offset {
    if (viewport.width <= 0 || viewport.height <= 0) return offset
    val maxX = viewport.width * (scale - 1f) / 2f
    val maxY = viewport.height * (scale - 1f) / 2f
    return Offset(
        offset.x.coerceIn(-maxX, maxX),
        offset.y.coerceIn(-maxY, maxY)
    )
}

@Composable
fun PhotoViewerScreen(sectionId: String, photoId: String, onBack: () -> Unit) {
    val photos by AppGraph.materialRepo.photos(sectionId).collectAsStateWithLifecycle(emptyList())
    val initialPage = photos.indexOfFirst { it.id == photoId }.coerceAtLeast(0)
    val pagerState = androidx.compose.foundation.pager.rememberPagerState(
        initialPage = if (photos.isEmpty()) 0 else initialPage,
        pageCount = { photos.size.coerceAtLeast(1) }
    )
    var scale by remember { mutableFloatStateOf(1f) }
    var offset by remember { mutableStateOf(Offset.Zero) }
    var viewport by remember { mutableStateOf(IntSize.Zero) }
    var zoomed by remember { mutableStateOf(false) }

    LaunchedEffect(photoId, photos.isNotEmpty()) {
        if (photos.isNotEmpty()) {
            val idx = photos.indexOfFirst { it.id == photoId }
            if (idx >= 0 && idx != pagerState.currentPage) pagerState.scrollToPage(idx)
        }
    }

    LaunchedEffect(pagerState.currentPage) {
        scale = 1f
        offset = Offset.Zero
        zoomed = false
    }

    Box(
        Modifier
            .fillMaxSize()
            .background(Color.Black)
            .onSizeChanged { viewport = it }
            // 手势挂在整个预览页最外层，并走 Initial 阶段：先于 HorizontalPager
            // 的翻页处理拿到事件，双指缩放不会被翻页抢走；未放大时单指不消费事件，翻页照旧。
            .pointerInput(Unit) {
                awaitPointerEventScope {
                    var lastTapAt = 0L
                    var lastTapPos = Offset.Zero
                    while (true) {
                        val down = awaitFirstDown(
                            requireUnconsumed = false,
                            pass = PointerEventPass.Initial
                        )
                        val downPos = down.position
                        var moved = 0f
                        var pointers = 1
                        var transforming = false
                        var takenByOthers = false
                        while (true) {
                            val event = awaitPointerEvent(PointerEventPass.Initial)
                            val pressed = event.changes.count { it.pressed }
                            if (pressed == 0) {
                                // 抬起时若事件已被别的控件（按钮等）消费，就不当成点击
                                if (!transforming && scale <= 1.001f &&
                                    event.changes.any { it.isConsumed }
                                ) {
                                    takenByOthers = true
                                }
                                break
                            }
                            pointers = maxOf(pointers, pressed)
                            val zoom = event.calculateZoom()
                            val pan = event.calculatePan()
                            moved += pan.getDistance()
                            if (pressed >= 2) transforming = true
                            if (transforming) {
                                val next = (scale * zoom).coerceIn(1f, 5f)
                                scale = next
                                if (next <= 1.001f) {
                                    offset = Offset.Zero
                                    zoomed = false
                                } else {
                                    zoomed = true
                                    offset = clampPan(offset + pan, next, viewport)
                                }
                                event.changes.forEach { it.consume() }
                            } else if (scale > 1.001f) {
                                offset = clampPan(offset + pan, scale, viewport)
                                event.changes.forEach { it.consume() }
                            }
                        }
                        val now = SystemClock.uptimeMillis()
                        val isTap = pointers == 1 && !transforming && !takenByOthers &&
                            moved < viewConfiguration.touchSlop
                        if (isTap) {
                            val isDoubleTap =
                                now - lastTapAt <= viewConfiguration.doubleTapTimeoutMillis &&
                                    (downPos - lastTapPos).getDistance() <
                                    viewConfiguration.touchSlop * 2
                            if (isDoubleTap) {
                                if (scale > 1.001f) {
                                    scale = 1f
                                    offset = Offset.Zero
                                    zoomed = false
                                } else {
                                    scale = 2.5f
                                    offset = Offset.Zero
                                    zoomed = true
                                }
                                lastTapAt = 0L
                            } else {
                                lastTapAt = now
                                lastTapPos = downPos
                            }
                        } else {
                            lastTapAt = 0L
                        }
                    }
                }
            }
    ) {
        if (photos.isNotEmpty()) {
            androidx.compose.foundation.pager.HorizontalPager(
                state = pagerState,
                modifier = Modifier.fillMaxSize(),
                userScrollEnabled = !zoomed
            ) { page ->
                val photo = photos[page]
                val bitmap = com.diing.helper.ui.rememberFileBitmap(
                    AppGraph.materialRepo.photoFile(photo.fileName), 1600
                )
                if (bitmap != null) {
                    val isCurrent = page == pagerState.currentPage
                    androidx.compose.foundation.Image(
                        bitmap = bitmap,
                        contentDescription = "照片",
                        contentScale = ContentScale.Fit,
                        modifier = Modifier
                            .fillMaxSize()
                            .graphicsLayer(
                                scaleX = if (isCurrent) scale else 1f,
                                scaleY = if (isCurrent) scale else 1f,
                                translationX = if (isCurrent) offset.x else 0f,
                                translationY = if (isCurrent) offset.y else 0f
                            )
                    )
                }
            }
            Text(
                "${pagerState.currentPage + 1}/${photos.size}",
                color = Color.White.copy(alpha = 0.8f),
                fontSize = 12.sp,
                modifier = Modifier.align(Alignment.BottomCenter).padding(bottom = 40.dp)
            )
        }
        GlassIconButton(
            icon = Icons.AutoMirrored.Filled.ArrowBack,
            contentDescription = "返回",
            onClick = onBack,
            tint = if (com.diing.helper.ui.IsDark) Color.White else Color.Black,
            modifier = Modifier.align(Alignment.TopStart).padding(16.dp)
        )
    }
}

@Composable
fun FileSectionScreen(sectionId: String, onBack: () -> Unit) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val docs by AppGraph.materialRepo.docs(sectionId).collectAsStateWithLifecycle(emptyList())
    var sectionName by remember { mutableStateOf("") }
    var showActions by remember { mutableStateOf<DocFileEntity?>(null) }
    var renameTarget by remember { mutableStateOf<DocFileEntity?>(null) }
    var moveTarget by remember { mutableStateOf<DocFileEntity?>(null) }

    LaunchedEffect(sectionId) {
        sectionName = AppGraph.materialRepo.getFileSectionsNow().firstOrNull { it.id == sectionId }?.name ?: "文件"
    }

    val picker = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) {
            scope.launch {
                runCatching { AppGraph.materialRepo.importDoc(uri, sectionId, null) }
                    .onSuccess { Toast.makeText(context, "已添加", Toast.LENGTH_SHORT).show() }
                    .onFailure { Toast.makeText(context, "添加失败：${it.message}", Toast.LENGTH_LONG).show() }
            }
        }
    }

    fun openDoc(doc: DocFileEntity) {
        val file = AppGraph.materialRepo.docFile(doc.fileName)
        if (!file.exists()) {
            Toast.makeText(context, "文件已丢失", Toast.LENGTH_SHORT).show()
            return
        }
        val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
        val intent = Intent(Intent.ACTION_VIEW)
            .setDataAndType(uri, doc.mimeType)
            .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_ACTIVITY_NEW_TASK)
        runCatching { context.startActivity(intent) }
            .onFailure { Toast.makeText(context, "手机上没有能打开这个文件的应用", Toast.LENGTH_LONG).show() }
    }

    var fabReady by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) {
        kotlinx.coroutines.delay(280)
        fabReady = true
    }

    Column(Modifier.fillMaxSize()) {
        SimpleTopBar(title = sectionName, onBack = onBack)
        Box(Modifier.weight(1f)) {
            if (docs.isEmpty()) {
                EmptyView("还没有文件\n点右下角 + 上传", Modifier.fillMaxSize())
            } else {
                LazyColumn(
                    contentPadding = PaddingValues(14.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    items(docs, key = { it.id }) { doc ->
                        Row(
                            Modifier
                                .fillMaxWidth()
                                .shadow(8.dp, RoundedCornerShape(20.dp), ambientColor = GlassShadow, spotColor = Color.Transparent)
                                .clip(RoundedCornerShape(20.dp))
                                .background(CardWhite)
                                .combinedClickable(
                                    onClick = { openDoc(doc) },
                                    onLongClick = { showActions = doc }
                                )
                                .padding(14.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Box(
                                Modifier
                                    .size(42.dp)
                                    .clip(RoundedCornerShape(12.dp))
                                    .background(Primary.copy(alpha = 0.10f)),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(Icons.Filled.Description, contentDescription = null, tint = Primary)
                            }
                            Spacer(Modifier.width(12.dp))
                            Column(Modifier.weight(1f)) {
                                Text(doc.displayName, fontSize = 14.sp, fontWeight = FontWeight.Medium, color = TextMain, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                Text(formatSize(doc.sizeBytes), fontSize = 10.sp, color = TextSub)
                            }
                        }
                    }
                }
            }
            if (fabReady) {
                MaterialsFab(
                    onClick = {
                        picker.launch(
                            arrayOf(
                                "application/pdf",
                                "application/vnd.ms-powerpoint",
                                "application/vnd.openxmlformats-officedocument.presentationml.presentation",
                                "application/msword",
                                "application/vnd.openxmlformats-officedocument.wordprocessingml.document",
                                "text/plain",
                                "*/*"
                            )
                        )
                    },
                    description = "上传文件",
                    modifier = Modifier.align(Alignment.BottomEnd).padding(20.dp)
                )
            }
        }
    }

    showActions?.let { doc ->
        AppleDialog(onDismiss = { showActions = null }) {
            Text(doc.displayName, style = MaterialTheme.typography.titleLarge, color = TextMain, maxLines = 2, overflow = TextOverflow.Ellipsis)
            Spacer(Modifier.height(4.dp))
            Text("重命名、移动，或者删除", fontSize = 12.sp, color = TextSub)
            Spacer(Modifier.height(10.dp))
            ActionRow("重命名") {
                showActions = null
                renameTarget = doc
            }
            ActionRow("移动") {
                showActions = null
                moveTarget = doc
            }
            ActionRow("删除", Warn) {
                scope.launch { AppGraph.materialRepo.deleteDoc(doc.id) }
                showActions = null
            }
            ActionRow("取消", TextSub) { showActions = null }
        }
    }

    renameTarget?.let { doc ->
        com.diing.helper.ui.InputDialog(
            title = "重命名文件",
            label = "显示名称",
            initial = doc.displayName,
            onConfirm = { name ->
                scope.launch { AppGraph.materialRepo.renameDoc(doc.id, name) }
                renameTarget = null
            },
            onDismiss = { renameTarget = null }
        )
    }

    moveTarget?.let { doc ->
        var sections by remember { mutableStateOf<List<com.diing.helper.data.db.FileSectionEntity>>(emptyList()) }
        LaunchedEffect(Unit) { sections = AppGraph.materialRepo.getFileSectionsNow().filter { it.id != sectionId } }
        AppleDialog(onDismiss = { moveTarget = null }) {
            Text("移动到", style = MaterialTheme.typography.titleLarge, color = TextMain)
            Spacer(Modifier.height(8.dp))
            if (sections.isEmpty()) Text("还没有其他分区", fontSize = 12.sp, color = TextSub)
            Column(
                Modifier
                    .heightIn(max = 300.dp)
                    .verticalScroll(rememberScrollState())
            ) {
                sections.forEach { target ->
                    ActionRow(target.name) {
                        scope.launch { AppGraph.materialRepo.moveDoc(doc.id, target.id) }
                        moveTarget = null
                    }
                }
            }
            ActionRow("取消", TextSub) { moveTarget = null }
        }
    }
}
