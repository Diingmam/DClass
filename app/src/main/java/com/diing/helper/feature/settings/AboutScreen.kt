package com.diing.helper.feature.settings

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.widget.Toast
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.automirrored.outlined.OpenInNew
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.outlined.ChatBubbleOutline
import androidx.compose.material.icons.outlined.Code
import androidx.compose.material.icons.outlined.ContentCopy
import androidx.compose.material.icons.outlined.FavoriteBorder
import androidx.compose.material.icons.outlined.Shield
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.diing.helper.BuildConfig
import com.diing.helper.R
import com.diing.helper.ui.AccentPink
import com.diing.helper.ui.AccentPurple
import com.diing.helper.ui.AccentTeal
import com.diing.helper.ui.AppleDialog
import com.diing.helper.ui.AppleMotion
import com.diing.helper.ui.ApplePrimaryButton
import com.diing.helper.ui.Divider
import com.diing.helper.ui.GlassFill
import com.diing.helper.ui.GlassFillStrong
import com.diing.helper.ui.GlassIconButton
import com.diing.helper.ui.GlassStroke
import com.diing.helper.ui.Primary
import com.diing.helper.ui.Success
import com.diing.helper.ui.TextMain
import com.diing.helper.ui.TextSub
import com.diing.helper.ui.glassSurface
import com.diing.helper.ui.pressScale
import java.time.LocalDate

private const val AUTHOR_NAME = "Diingman"
private const val AUTHOR_QQ = "3505536612"
private const val AUTHOR_INTRO = "热爱设计与开发，致力于打造简洁、实用的校园工具。"

private enum class AboutSheet {
    Author,
    OpenSource,
    Feedback,
    Privacy,
    Thanks
}

private data class AboutEntry(
    val title: String,
    val subtitle: String,
    val icon: ImageVector,
    val tint: Color,
    val sheet: AboutSheet
)

@Composable
fun AboutScreen(onBack: () -> Unit) {
    val context = LocalContext.current
    val haptics = LocalHapticFeedback.current
    val scroll = rememberScrollState()
    var entered by remember { mutableStateOf(false) }
    var activeSheet by remember { mutableStateOf<AboutSheet?>(null) }
    val density = LocalDensity.current
    val showTopLabel by remember(density) {
        derivedStateOf {
            scroll.value > with(density) { 82.dp.toPx() }
        }
    }

    LaunchedEffect(Unit) { entered = true }

    val entries = listOf(
        AboutEntry(
            title = "开源项目",
            subtitle = "看看 D课表 使用了哪些开源项目",
            icon = Icons.Outlined.Code,
            tint = Primary,
            sheet = AboutSheet.OpenSource
        ),
        AboutEntry(
            title = "意见反馈",
            subtitle = "通过 QQ 告诉我你的想法",
            icon = Icons.Outlined.ChatBubbleOutline,
            tint = AccentTeal,
            sheet = AboutSheet.Feedback
        ),
        AboutEntry(
            title = "隐私政策",
            subtitle = "数据只保存在这台手机上",
            icon = Icons.Outlined.Shield,
            tint = Success,
            sheet = AboutSheet.Privacy
        ),
        AboutEntry(
            title = "致谢",
            subtitle = "感谢每一次使用与建议",
            icon = Icons.Outlined.FavoriteBorder,
            tint = AccentPink,
            sheet = AboutSheet.Thanks
        )
    )

    Box(Modifier.fillMaxSize()) {
        Column(
            Modifier
                .fillMaxSize()
                .verticalScroll(scroll)
        ) {
            Spacer(Modifier.height(58.dp))
            Column(Modifier.padding(horizontal = 20.dp)) {
                AnimatedVisibility(
                    visible = entered,
                    enter = fadeIn(tween(420, delayMillis = 40)) + slideInVertically(
                        animationSpec = tween(640, delayMillis = 40, easing = FastOutSlowInEasing),
                        initialOffsetY = { it / 14 }
                    )
                ) {
                    DeveloperHero(
                        scroll = scroll,
                        onAvatarClick = {
                            haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                            activeSheet = AboutSheet.Author
                        }
                    )
                }

                Spacer(Modifier.height(16.dp))

                AnimatedVisibility(
                    visible = entered,
                    enter = fadeIn(tween(450, delayMillis = 140)) + slideInVertically(
                        animationSpec = tween(620, delayMillis = 140, easing = FastOutSlowInEasing),
                        initialOffsetY = { it / 18 }
                    )
                ) {
                    AppInfoCard()
                }

                Spacer(Modifier.height(24.dp))

                AnimatedVisibility(
                    visible = entered,
                    enter = fadeIn(tween(450, delayMillis = 230)) + slideInVertically(
                        animationSpec = tween(620, delayMillis = 230, easing = FastOutSlowInEasing),
                        initialOffsetY = { it / 18 }
                    )
                ) {
                    Column {
                        Text(
                            "探索与支持",
                            fontSize = 12.sp,
                            color = TextSub,
                            fontWeight = FontWeight.Medium,
                            letterSpacing = 0.6.sp,
                            modifier = Modifier.padding(start = 4.dp, bottom = 9.dp)
                        )
                        Column(
                            Modifier
                                .fillMaxWidth()
                                .glassSurface(
                                    shape = RoundedCornerShape(24.dp),
                                    tint = GlassFillStrong,
                                    blur = false
                                )
                        ) {
                            entries.forEachIndexed { index, entry ->
                                AboutEntryRow(entry = entry, onClick = { activeSheet = entry.sheet })
                                if (index != entries.lastIndex) {
                                    Box(
                                        Modifier
                                            .fillMaxWidth()
                                            .padding(start = 64.dp, end = 18.dp)
                                            .height(1.dp)
                                            .background(Divider.copy(alpha = 0.55f))
                                    )
                                }
                            }
                        }
                    }
                }

                Spacer(Modifier.height(30.dp))

                AnimatedVisibility(
                    visible = entered,
                    enter = fadeIn(tween(500, delayMillis = 320))
                ) {
                    AboutFooter()
                }

                Spacer(Modifier.height(34.dp))
            }
        }

        Row(
            Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            GlassIconButton(
                icon = Icons.AutoMirrored.Filled.ArrowBack,
                contentDescription = "返回",
                onClick = onBack
            )
            Spacer(Modifier.weight(1f))
            AnimatedVisibility(
                visible = showTopLabel,
                enter = fadeIn(tween(180)),
                exit = fadeOut(tween(120))
            ) {
                Box(
                    Modifier
                        .glassSurface(shape = CircleShape, tint = GlassFill, blur = false)
                        .padding(horizontal = 14.dp, vertical = 8.dp)
                ) {
                    Text(
                        "关于 D课表",
                        fontSize = 12.sp,
                        color = TextMain,
                        fontWeight = FontWeight.Medium
                    )
                }
            }
        }
    }

    activeSheet?.let { sheet ->
        AboutSheetDialog(
            sheet = sheet,
            onDismiss = { activeSheet = null }
        )
    }
}

@Composable
private fun DeveloperHero(
    scroll: androidx.compose.foundation.ScrollState,
    onAvatarClick: () -> Unit
) {
    Box(
        Modifier
            .fillMaxWidth()
            .graphicsLayer {
                val collapse = (
                    scroll.value / with(this) { 240.dp.toPx() }
                    ).coerceIn(0f, 1f)
                val scale = 1f - collapse * 0.035f
                scaleX = scale
                scaleY = scale
                alpha = 1f - collapse * 0.12f
                translationY = -collapse * 6.dp.toPx()
            }
            .glassSurface(
                shape = RoundedCornerShape(30.dp),
                tint = GlassFillStrong,
                blur = false
            )
    ) {
        Box(
            Modifier
                .matchParentSize()
                .background(
                    Brush.linearGradient(
                        listOf(
                            Primary.copy(alpha = if (com.diing.helper.ui.IsDark) 0.14f else 0.10f),
                            Color.Transparent,
                            AccentPurple.copy(alpha = if (com.diing.helper.ui.IsDark) 0.16f else 0.07f)
                        )
                    )
                )
        )
        Box(
            Modifier
                .matchParentSize()
                .drawBehind {
                    drawCircle(
                        brush = Brush.radialGradient(
                            colors = listOf(
                                Primary.copy(alpha = if (com.diing.helper.ui.IsDark) 0.24f else 0.18f),
                                Color.Transparent
                            ),
                            center = Offset(size.width * 0.84f, size.height * 0.10f),
                            radius = size.width * 0.58f
                        ),
                        radius = size.width * 0.58f,
                        center = Offset(size.width * 0.84f, size.height * 0.10f)
                    )
                    drawCircle(
                        brush = Brush.radialGradient(
                            colors = listOf(
                                AccentPurple.copy(alpha = if (com.diing.helper.ui.IsDark) 0.18f else 0.11f),
                                Color.Transparent
                            ),
                            center = Offset(size.width * 0.04f, size.height * 0.98f),
                            radius = size.width * 0.52f
                        ),
                        radius = size.width * 0.52f,
                        center = Offset(size.width * 0.04f, size.height * 0.98f)
                    )
                }
        )
        Box(
            Modifier
                .matchParentSize()
                .border(
                    width = 1.dp,
                    color = GlassStroke.copy(alpha = 0.52f),
                    shape = RoundedCornerShape(30.dp)
                )
        )
        Row(
            Modifier.padding(22.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            DeveloperAvatar(
                size = 116.dp,
                onClick = onAvatarClick
            )
            Spacer(Modifier.width(16.dp))
            Column(Modifier.weight(1f)) {
                Text(
                    AUTHOR_NAME,
                    fontSize = 27.sp,
                    fontWeight = FontWeight.Bold,
                    letterSpacing = (-0.5).sp,
                    color = TextMain
                )
                Spacer(Modifier.height(6.dp))
                AuthorBadge("D课表 作者")
                Spacer(Modifier.height(10.dp))
                Text(
                    AUTHOR_INTRO,
                    fontSize = 12.sp,
                    color = TextSub,
                    lineHeight = 18.sp
                )
            }
        }
    }
}

@Composable
private fun DeveloperAvatar(
    size: Dp,
    onClick: (() -> Unit)? = null
) {
    val interaction = remember { MutableInteractionSource() }
    val pressed by interaction.collectIsPressedAsState()
    val scale by animateFloatAsState(
        targetValue = if (pressed) 0.955f else 1f,
        animationSpec = AppleMotion.spring,
        label = "aboutAvatarScale"
    )
    Box(
        modifier = Modifier
            .size(size)
            .graphicsLayer {
                scaleX = scale
                scaleY = scale
            }
            .then(
                if (onClick != null) {
                    Modifier.clickable(
                        interactionSource = interaction,
                        indication = null,
                        onClick = onClick
                    )
                } else {
                    Modifier
                }
            ),
        contentAlignment = Alignment.Center
    ) {
        Box(
            Modifier
                .matchParentSize()
                .background(
                    Brush.radialGradient(
                        colors = listOf(
                            Primary.copy(alpha = if (com.diing.helper.ui.IsDark) 0.26f else 0.20f),
                            Color.Transparent
                        )
                    ),
                    CircleShape
                )
        )
        Box(
            Modifier
                .size(size * 0.92f)
                .glassSurface(
                    shape = CircleShape,
                    tint = GlassFillStrong,
                    blur = false
                ),
            contentAlignment = Alignment.Center
        ) {
            Image(
                painter = painterResource(R.drawable.avatar_dm),
                contentDescription = "$AUTHOR_NAME 头像",
                modifier = Modifier
                    .size(size * 0.79f)
                    .clip(CircleShape),
                contentScale = ContentScale.Crop
            )
            Box(
                Modifier
                    .size(size * 0.79f)
                    .border(1.dp, Color.White.copy(alpha = 0.34f), CircleShape)
            )
        }
    }
}

@Composable
private fun AuthorBadge(text: String) {
    Box(
        Modifier
            .clip(CircleShape)
            .background(Primary.copy(alpha = 0.10f))
            .border(1.dp, Primary.copy(alpha = 0.14f), CircleShape)
            .padding(horizontal = 9.dp, vertical = 4.dp)
    ) {
        Text(
            text,
            fontSize = 10.sp,
            color = Primary,
            fontWeight = FontWeight.SemiBold,
            letterSpacing = 0.2.sp
        )
    }
}

@Composable
private fun AppInfoCard() {
    Row(
        Modifier
            .fillMaxWidth()
            .glassSurface(
                shape = RoundedCornerShape(24.dp),
                tint = GlassFillStrong,
                blur = false
            )
            .padding(18.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            Modifier
                .size(62.dp)
                .shadow(
                    elevation = 9.dp,
                    shape = RoundedCornerShape(16.dp),
                    ambientColor = Primary.copy(alpha = 0.22f),
                    spotColor = Primary.copy(alpha = 0.20f)
                )
                .clip(RoundedCornerShape(16.dp))
                .background(Color.White)
        ) {
            Image(
                painter = painterResource(R.drawable.ic_launcher_foreground_image),
                contentDescription = "D课表 应用图标",
                modifier = Modifier.fillMaxSize(),
                contentScale = ContentScale.Crop
            )
        }
        Spacer(Modifier.width(14.dp))
        Column(Modifier.weight(1f)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    "D课表",
                    fontSize = 20.sp,
                    fontWeight = FontWeight.Bold,
                    letterSpacing = (-0.2).sp,
                    color = TextMain
                )
                Spacer(Modifier.width(8.dp))
                VersionBadge("v" + BuildConfig.VERSION_NAME)
            }
            Spacer(Modifier.height(5.dp))
            Text(
                "让每一堂课，都井然有序。",
                fontSize = 12.sp,
                color = TextSub,
                lineHeight = 17.sp
            )
            Spacer(Modifier.height(4.dp))
            Text(
                "本地存储 · 无需登录",
                fontSize = 10.sp,
                color = TextSub.copy(alpha = 0.78f)
            )
        }
    }
}

@Composable
private fun VersionBadge(version: String) {
    Box(
        Modifier
            .clip(CircleShape)
            .background(Primary.copy(alpha = 0.10f))
            .padding(horizontal = 8.dp, vertical = 3.dp)
    ) {
        Text(
            version,
            fontSize = 10.sp,
            color = Primary,
            fontWeight = FontWeight.SemiBold
        )
    }
}

@Composable
private fun AboutEntryRow(
    entry: AboutEntry,
    onClick: () -> Unit
) {
    val interaction = remember { MutableInteractionSource() }
    val pressed by interaction.collectIsPressedAsState()
    val background by androidx.compose.animation.animateColorAsState(
        targetValue = if (pressed) Primary.copy(alpha = 0.055f) else Color.Transparent,
        animationSpec = tween(120),
        label = "aboutEntryBg"
    )
    Row(
        Modifier
            .fillMaxWidth()
            .pressScale(interaction, 0.988f)
            .background(background)
            .clickable(
                interactionSource = interaction,
                indication = null,
                onClick = onClick
            )
            .padding(horizontal = 16.dp, vertical = 13.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            Modifier
                .size(34.dp)
                .clip(RoundedCornerShape(11.dp))
                .background(entry.tint.copy(alpha = 0.13f))
                .border(1.dp, entry.tint.copy(alpha = 0.10f), RoundedCornerShape(11.dp)),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                entry.icon,
                contentDescription = null,
                tint = entry.tint,
                modifier = Modifier.size(18.dp)
            )
        }
        Spacer(Modifier.width(14.dp))
        Column(Modifier.weight(1f)) {
            Text(
                entry.title,
                fontSize = 15.sp,
                color = TextMain,
                fontWeight = FontWeight.SemiBold
            )
            Spacer(Modifier.height(2.dp))
            Text(
                entry.subtitle,
                fontSize = 11.sp,
                color = TextSub,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
        Icon(
            Icons.AutoMirrored.Filled.KeyboardArrowRight,
            contentDescription = null,
            tint = TextSub.copy(alpha = 0.62f),
            modifier = Modifier.size(18.dp)
        )
    }
}

@Composable
private fun AboutFooter() {
    Column(
        Modifier.fillMaxWidth(),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(
                Modifier
                    .size(24.dp)
                    .clip(RoundedCornerShape(7.dp))
            ) {
                Image(
                    painter = painterResource(R.drawable.ic_launcher_foreground_image),
                    contentDescription = null,
                    modifier = Modifier.fillMaxSize(),
                    contentScale = ContentScale.Crop
                )
            }
            Spacer(Modifier.width(8.dp))
            Text(
                "D课表",
                fontSize = 13.sp,
                color = TextMain,
                fontWeight = FontWeight.SemiBold
            )
        }
        Spacer(Modifier.height(8.dp))
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(
                "Made with care.",
                fontSize = 11.sp,
                color = TextSub
            )
            Spacer(Modifier.width(4.dp))
            Icon(
                Icons.Filled.Favorite,
                contentDescription = null,
                tint = AccentPink.copy(alpha = 0.82f),
                modifier = Modifier.size(11.dp)
            )
        }
        Spacer(Modifier.height(6.dp))
        Text(
            "v${BuildConfig.VERSION_NAME} · © ${LocalDate.now().year} $AUTHOR_NAME",
            fontSize = 10.sp,
            color = TextSub.copy(alpha = 0.66f)
        )
    }
}

@Composable
private fun AboutSheetDialog(
    sheet: AboutSheet,
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    val bodyScroll = rememberScrollState()
    AppleDialog(onDismiss = onDismiss) {
        Column(
            Modifier
                .heightIn(max = 400.dp)
                .verticalScroll(bodyScroll)
        ) {
            when (sheet) {
                AboutSheet.Author -> AuthorSheet(onDismiss)
                AboutSheet.OpenSource -> OpenSourceSheet(context, onDismiss)
                AboutSheet.Feedback -> FeedbackSheet(context, onDismiss)
                AboutSheet.Privacy -> PrivacySheet(onDismiss)
                AboutSheet.Thanks -> ThanksSheet(onDismiss)
            }
        }
    }
}

@Composable
private fun AuthorSheet(onDismiss: () -> Unit) {
    Column(
        Modifier.fillMaxWidth(),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        DeveloperAvatar(size = 92.dp)
        Spacer(Modifier.height(12.dp))
        Text(
            AUTHOR_NAME,
            fontSize = 24.sp,
            fontWeight = FontWeight.Bold,
            letterSpacing = (-0.3).sp,
            color = TextMain
        )
        Spacer(Modifier.height(4.dp))
        Text(
            "独立开发者 · D课表作者",
            fontSize = 11.sp,
            color = TextSub
        )
        Spacer(Modifier.height(14.dp))
        Text(
            AUTHOR_INTRO,
            fontSize = 12.sp,
            color = TextSub,
            lineHeight = 18.sp,
            textAlign = TextAlign.Center
        )
        Spacer(Modifier.height(18.dp))
        QqCard()
        Spacer(Modifier.height(18.dp))
        ApplePrimaryButton(
            text = "完成",
            onClick = onDismiss,
            modifier = Modifier.fillMaxWidth()
        )
    }
}

@Composable
private fun OpenSourceSheet(context: Context, onDismiss: () -> Unit) {
    SheetTitle(
        title = "开源项目",
        subtitle = "D课表 站在这些开源项目的肩膀上。"
    )
    Spacer(Modifier.height(12.dp))
    OpenSourceLink(
        name = "Jetpack Compose",
        description = "Android 官方声明式 UI 工具包",
        url = "https://developer.android.com/jetpack/compose",
        context = context
    )
    OpenSourceLink(
        name = "Haze",
        description = "真实背景模糊与玻璃材质",
        url = "https://github.com/chrisbanes/haze",
        context = context
    )
    OpenSourceLink(
        name = "Material Icons",
        description = "界面图标",
        url = "https://github.com/google/material-design-icons",
        context = context
    )
    OpenSourceLink(
        name = "拾光课程表",
        description = "教务导入协议参考",
        url = "https://github.com/ShiGuangSchedule/shiguangschedule",
        context = context
    )
    Spacer(Modifier.height(16.dp))
    ApplePrimaryButton(
        text = "完成",
        onClick = onDismiss,
        modifier = Modifier.fillMaxWidth()
    )
}

@Composable
private fun FeedbackSheet(context: Context, onDismiss: () -> Unit) {
    SheetTitle(
        title = "意见反馈",
        subtitle = "遇到问题、想要新功能，或只是想聊聊设计，都可以通过 QQ 找到我。"
    )
    Spacer(Modifier.height(18.dp))
    QqCard()
    Spacer(Modifier.height(8.dp))
    Text(
        "复制 QQ 号后，在 QQ 中搜索添加即可。",
        fontSize = 10.sp,
        color = TextSub.copy(alpha = 0.78f),
        modifier = Modifier.padding(horizontal = 4.dp)
    )
    Spacer(Modifier.height(20.dp))
    ApplePrimaryButton(
        text = "完成",
        onClick = onDismiss,
        modifier = Modifier.fillMaxWidth()
    )
}

@Composable
private fun PrivacySheet(onDismiss: () -> Unit) {
    SheetTitle(
        title = "隐私政策",
        subtitle = "最后更新：2026年12月"
    )
    Spacer(Modifier.height(14.dp))
    PrivacyPoint(
        title = "数据留在本机",
        body = "课程、计划、资料、照片、备份和设置都保存在应用私有目录，不需要登录账号。"
    )
    PrivacyPoint(
        title = "不做云端上传",
        body = "D课表不会把课程表、成绩或个人资料上传到服务器。"
    )
    PrivacyPoint(
        title = "导入时的网络访问",
        body = "只有在导入教务系统时，WebView 才会访问你选择的学校网站；导入结果只保存在本机。"
    )
    PrivacyPoint(
        title = "卸载与备份",
        body = "卸载应用会删除本机数据。建议定期在「设置 - 数据备份」导出备份。"
    )
    Spacer(Modifier.height(18.dp))
    ApplePrimaryButton(
        text = "我知道了",
        onClick = onDismiss,
        modifier = Modifier.fillMaxWidth()
    )
}

@Composable
private fun ThanksSheet(onDismiss: () -> Unit) {
    SheetTitle(
        title = "致谢",
        subtitle = "感谢所有使用 D课表 的同学，你们的反馈让这个小工具变得更好。"
    )
    Spacer(Modifier.height(14.dp))
    PrivacyPoint(
        title = "开源社区",
        body = "Jetpack Compose、Haze、Material Icons，以及所有让 Android 开发更简单的开源项目。"
    )
    PrivacyPoint(
        title = "拾光课程表",
        body = "感谢在教务导入协议上的参考与启发。"
    )
    PrivacyPoint(
        title = "每一位用户",
        body = "感谢你愿意把每天的课程安排交给 D课表。"
    )
    Spacer(Modifier.height(18.dp))
    ApplePrimaryButton(
        text = "完成",
        onClick = onDismiss,
        modifier = Modifier.fillMaxWidth()
    )
}

@Composable
private fun SheetTitle(title: String, subtitle: String) {
    Text(
        title,
        fontSize = 24.sp,
        fontWeight = FontWeight.Bold,
        letterSpacing = (-0.3).sp,
        color = TextMain
    )
    Spacer(Modifier.height(6.dp))
    Text(
        subtitle,
        fontSize = 12.sp,
        color = TextSub,
        lineHeight = 18.sp
    )
}

@Composable
private fun PrivacyPoint(title: String, body: String) {
    Row(
        Modifier
            .fillMaxWidth()
            .padding(vertical = 7.dp),
        verticalAlignment = Alignment.Top
    ) {
        Box(
            Modifier
                .padding(top = 5.dp)
                .size(5.dp)
                .background(Primary.copy(alpha = 0.72f), CircleShape)
        )
        Spacer(Modifier.width(9.dp))
        Column {
            Text(
                title,
                fontSize = 13.sp,
                color = TextMain,
                fontWeight = FontWeight.SemiBold
            )
            Spacer(Modifier.height(3.dp))
            Text(
                body,
                fontSize = 11.sp,
                color = TextSub,
                lineHeight = 17.sp
            )
        }
    }
}

@Composable
private fun OpenSourceLink(
    name: String,
    description: String,
    url: String,
    context: Context
) {
    Row(
        Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .clickable { openUrl(context, url) }
            .padding(horizontal = 4.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(Modifier.weight(1f)) {
            Text(
                name,
                fontSize = 13.sp,
                color = TextMain,
                fontWeight = FontWeight.SemiBold
            )
            Spacer(Modifier.height(2.dp))
            Text(
                description,
                fontSize = 10.sp,
                color = TextSub
            )
        }
        Icon(
            Icons.AutoMirrored.Outlined.OpenInNew,
            contentDescription = "打开链接",
            tint = TextSub.copy(alpha = 0.66f),
            modifier = Modifier.size(15.dp)
        )
    }
}

@Composable
private fun QqCard() {
    val context = LocalContext.current
    Row(
        Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .background(Primary.copy(alpha = 0.08f))
            .border(1.dp, Primary.copy(alpha = 0.12f), RoundedCornerShape(16.dp))
            .padding(horizontal = 14.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(Modifier.weight(1f)) {
            Text(
                "QQ",
                fontSize = 10.sp,
                color = TextSub
            )
            Spacer(Modifier.height(2.dp))
            Text(
                AUTHOR_QQ,
                fontSize = 17.sp,
                color = TextMain,
                fontWeight = FontWeight.SemiBold,
                letterSpacing = 0.4.sp
            )
        }
        Row(
            Modifier
                .clip(CircleShape)
                .background(Primary.copy(alpha = 0.12f))
                .clickable { copyQq(context) }
                .padding(horizontal = 10.dp, vertical = 7.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(
                Icons.Outlined.ContentCopy,
                contentDescription = null,
                tint = Primary,
                modifier = Modifier.size(14.dp)
            )
            Spacer(Modifier.width(4.dp))
            Text(
                "复制",
                fontSize = 10.sp,
                color = Primary,
                fontWeight = FontWeight.SemiBold
            )
        }
    }
}

private fun copyQq(context: Context) {
    val manager = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
    manager.setPrimaryClip(ClipData.newPlainText("QQ", AUTHOR_QQ))
    Toast.makeText(context, "QQ 号已复制", Toast.LENGTH_SHORT).show()
}

private fun openUrl(context: Context, url: String) {
    runCatching {
        context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url)))
    }.onFailure {
        Toast.makeText(context, "没有可打开链接的应用", Toast.LENGTH_SHORT).show()
    }
}
