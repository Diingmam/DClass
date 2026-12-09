package com.diing.helper.ui

import android.app.ActivityManager
import android.content.Context
import android.os.Build
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsFocusedAsState
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Check
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import dev.chrisbanes.haze.HazeState
import dev.chrisbanes.haze.HazeStyle
import dev.chrisbanes.haze.HazeTint
import dev.chrisbanes.haze.haze
import dev.chrisbanes.haze.hazeChild

/** 整棵界面共享同一个 Haze 状态，避免每个页面重复抓取背景。 */
val LocalHazeState = staticCompositionLocalOf<HazeState?> { null }

/** 低端机 / 旧系统关闭实时模糊，仅保留半透明玻璃层。 */
val LocalGlassEffects = staticCompositionLocalOf { false }

object AppleMotion {
    val spring = spring<Float>(
        dampingRatio = 0.80f,
        stiffness = 420f
    )
    val gentle = spring<Float>(
        dampingRatio = 0.90f,
        stiffness = 260f
    )
    val snappy = spring<Float>(
        dampingRatio = 0.86f,
        stiffness = 560f
    )
}

object AppleShapes {
    val card = RoundedCornerShape(24.dp)
    val panel = RoundedCornerShape(28.dp)
    val control = RoundedCornerShape(16.dp)
    val small = RoundedCornerShape(12.dp)
    val pill = CircleShape
}

/** 判断当前设备是否适合开启实时模糊。 */
@Composable
fun rememberGlassEffectsEnabled(): Boolean {
    val context = LocalContext.current
    return remember(context) {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.S) {
            false
        } else {
            val am = context.getSystemService(Context.ACTIVITY_SERVICE) as? ActivityManager
            am?.isLowRamDevice != true
        }
    }
}

@Composable
fun AppleEffectsProvider(content: @Composable () -> Unit) {
    val hazeState = remember { HazeState() }
    val enabled = rememberGlassEffectsEnabled()
    CompositionLocalProvider(
        LocalHazeState provides hazeState,
        LocalGlassEffects provides enabled,
        content = content
    )
}

/**
 * Apple 风格玻璃表面：真实背景模糊 + 半透明染色 + 顶部高光描边。
 * blur=false 用于弹窗等跨窗口场景，避免跨窗口抓取。
 */
@Composable
fun Modifier.glassSurface(
    shape: Shape = AppleShapes.panel,
    tint: Color = GlassFill,
    blur: Boolean = true,
    blurRadius: Dp = 18.dp,
    fallbackTint: Color? = null
): Modifier {
    val hazeState = LocalHazeState.current
    val effects = LocalGlassEffects.current
    var result = this
        .shadow(
            elevation = 18.dp,
            shape = shape,
            ambientColor = GlassShadow,
            spotColor = GlassShadow
        )
        .clip(shape)

    if (blur && effects && hazeState != null) {
        result = result.hazeChild(
            hazeState,
            HazeStyle(
                backgroundColor = Color.Transparent,
                tints = listOf(
                    HazeTint(
                        if (IsDark) Color.White.copy(alpha = 0.055f)
                        else Color.White.copy(alpha = 0.16f)
                    )
                ),
                blurRadius = blurRadius,
                noiseFactor = 0f,
                fallbackTint = HazeTint(
                    fallbackTint ?: if (IsDark) Color(0xFF1C1C1E).copy(alpha = 0.94f)
                    else Color.White.copy(alpha = 0.92f)
                )
            )
        )
    }

    return result
        .background(
            Brush.linearGradient(
                colors = listOf(
                    tint.copy(alpha = (tint.alpha * 1.06f).coerceAtMost(1f)),
                    tint
                )
            )
        )
        .border(
            width = 1.dp,
            brush = Brush.linearGradient(
                colors = listOf(
                    GlassStroke,
                    GlassStroke.copy(alpha = 0.22f)
                )
            ),
            shape = shape
        )
}

@Composable
fun GlassPanel(
    modifier: Modifier = Modifier,
    shape: Shape = AppleShapes.panel,
    tint: Color = GlassFill,
    blur: Boolean = false,
    contentPadding: PaddingValues = PaddingValues(0.dp),
    content: @Composable BoxScope.() -> Unit
) {
    Box(
        modifier = modifier
            .glassSurface(shape = shape, tint = tint, blur = blur)
            .padding(contentPadding),
        content = content
    )
}

/** 普通内容卡片：磨砂底色，不使用实时模糊，保证滚动性能。 */
@Composable
fun Modifier.appleCard(
    shape: Shape = AppleShapes.card,
    tint: Color = CardWhite,
    onClick: (() -> Unit)? = null
): Modifier {
    val interaction = remember { MutableInteractionSource() }
    val pressed by interaction.collectIsPressedAsState()
    val scale by animateFloatAsState(
        targetValue = if (pressed) 0.985f else 1f,
        animationSpec = AppleMotion.spring,
        label = "appleCardScale"
    )
    var result = this
        .graphicsLayer { scaleX = scale; scaleY = scale }
        .shadow(
            elevation = if (IsDark) 6.dp else 8.dp,
            shape = shape,
            ambientColor = GlassShadow,
            spotColor = Color.Transparent
        )
        .clip(shape)
        .background(if (IsDark) tint.copy(alpha = 0.96f) else tint.copy(alpha = 0.94f))
        .border(
            width = 1.dp,
            color = if (IsDark) Color.White.copy(alpha = 0.07f) else Color.Black.copy(alpha = 0.035f),
            shape = shape
        )
    if (onClick != null) {
        result = result.clickable(
            interactionSource = interaction,
            indication = null,
            onClick = onClick
        )
    }
    return result
}

@Composable
fun AppleCard(
    modifier: Modifier = Modifier,
    shape: Shape = AppleShapes.card,
    tint: Color = CardWhite,
    contentPadding: PaddingValues = PaddingValues(16.dp),
    onClick: (() -> Unit)? = null,
    content: @Composable () -> Unit
) {
    Box(
        modifier = modifier
            .appleCard(shape = shape, tint = tint, onClick = onClick)
            .padding(contentPadding)
    ) {
        content()
    }
}

@Composable
fun Modifier.pressScale(
    interactionSource: MutableInteractionSource,
    pressedScale: Float = 0.94f
): Modifier {
    val pressed by interactionSource.collectIsPressedAsState()
    val scale by animateFloatAsState(
        targetValue = if (pressed) pressedScale else 1f,
        animationSpec = AppleMotion.snappy,
        label = "pressScale"
    )
    return this.graphicsLayer { scaleX = scale; scaleY = scale }
}

@Composable
fun ApplePrimaryButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    icon: ImageVector? = null,
    background: Color = Primary
) {
    val interaction = remember { MutableInteractionSource() }
    Row(
        modifier = modifier
            .height(52.dp)
            .clip(AppleShapes.pill)
            .background(
                Brush.linearGradient(
                    listOf(background, background.copy(alpha = 0.86f))
                )
            )
            .pressScale(interaction)
            .clickable(
                interactionSource = interaction,
                indication = null,
                enabled = enabled,
                onClick = onClick
            )
            .alpha(if (enabled) 1f else 0.45f)
            .padding(horizontal = 22.dp),
        horizontalArrangement = Arrangement.Center,
        verticalAlignment = Alignment.CenterVertically
    ) {
        if (icon != null) {
            Icon(icon, contentDescription = null, tint = Color.White, modifier = Modifier.size(19.dp))
            Spacer(Modifier.width(8.dp))
        }
        Text(text, color = Color.White, fontSize = 16.sp, fontWeight = FontWeight.SemiBold)
    }
}

@Composable
fun AppleSecondaryButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    icon: ImageVector? = null
) {
    val interaction = remember { MutableInteractionSource() }
    Row(
        modifier = modifier
            .height(52.dp)
            .glassSurface(shape = AppleShapes.pill, tint = GlassFillStrong, blur = false)
            .pressScale(interaction)
            .clickable(
                interactionSource = interaction,
                indication = null,
                enabled = enabled,
                onClick = onClick
            )
            .alpha(if (enabled) 1f else 0.45f)
            .padding(horizontal = 22.dp),
        horizontalArrangement = Arrangement.Center,
        verticalAlignment = Alignment.CenterVertically
    ) {
        if (icon != null) {
            Icon(icon, contentDescription = null, tint = TextMain, modifier = Modifier.size(19.dp))
            Spacer(Modifier.width(8.dp))
        }
        Text(text, color = TextMain, fontSize = 16.sp, fontWeight = FontWeight.SemiBold)
    }
}

@Composable
fun GlassIconButton(
    icon: ImageVector,
    contentDescription: String?,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    tint: Color = TextMain
) {
    val interaction = remember { MutableInteractionSource() }
    Box(
        modifier = modifier
            .size(38.dp)
            .glassSurface(shape = CircleShape, tint = GlassFill, blur = false)
            .pressScale(interaction, 0.90f)
            .clickable(interactionSource = interaction, indication = null, onClick = onClick),
        contentAlignment = Alignment.Center
    ) {
        Icon(icon, contentDescription = contentDescription, tint = tint, modifier = Modifier.size(20.dp))
    }
}

data class AppleTabSpec(
    val route: String,
    val label: String,
    val icon: ImageVector,
    val filled: ImageVector
)

@Composable
fun AppleBottomBar(
    items: List<AppleTabSpec>,
    currentRoute: String?,
    onSelect: (AppleTabSpec) -> Unit,
    modifier: Modifier = Modifier
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 18.dp, vertical = 10.dp)
            .height(70.dp)
            .glassSurface(
                shape = RoundedCornerShape(35.dp),
                tint = GlassOverlay,
                blur = false
            )
            .padding(6.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        items.forEach { item ->
            val selected = currentRoute == item.route
            val interaction = remember(item.route) { MutableInteractionSource() }
            val iconScale by animateFloatAsState(
                targetValue = if (selected) 1.08f else 1f,
                animationSpec = AppleMotion.spring,
                label = "tabIconScale"
            )
            val pillColor by animateColorAsState(
                targetValue = if (selected) Primary.copy(alpha = if (IsDark) 0.20f else 0.12f)
                else Color.Transparent,
                animationSpec = tween(220),
                label = "tabPill"
            )
            Column(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxHeight()
                    .clip(RoundedCornerShape(29.dp))
                    .background(pillColor)
                    .pressScale(interaction, 0.94f)
                    .clickable(
                        interactionSource = interaction,
                        indication = null
                    ) { onSelect(item) },
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center
            ) {
                Icon(
                    imageVector = if (selected) item.filled else item.icon,
                    contentDescription = item.label,
                    tint = if (selected) Primary else TextSub,
                    modifier = Modifier
                        .size(23.dp)
                        .graphicsLayer { scaleX = iconScale; scaleY = iconScale }
                )
                Spacer(Modifier.height(2.dp))
                Text(
                    text = item.label,
                    fontSize = 10.5.sp,
                    fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium,
                    color = if (selected) Primary else TextSub
                )
            }
        }
    }
}

@Composable
fun AppleTopBar(
    title: String,
    onBack: (() -> Unit)? = null,
    actions: @Composable RowScope.() -> Unit = {}
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 12.dp, vertical = 8.dp)
            .heightIn(min = 56.dp)
            .glassSurface(shape = RoundedCornerShape(26.dp), tint = GlassFill, blur = false)
            .padding(horizontal = 8.dp, vertical = 7.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        if (onBack != null) {
            GlassIconButton(
                icon = Icons.AutoMirrored.Filled.ArrowBack,
                contentDescription = "返回",
                onClick = onBack
            )
        } else {
            Spacer(Modifier.width(8.dp))
        }
        Text(
            text = title,
            style = MaterialTheme.typography.titleMedium,
            color = TextMain,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier
                .weight(1f)
                .padding(horizontal = 10.dp)
        )
        actions()
    }
}

@Composable
fun AppleTextField(
    value: String,
    onValueChange: (String) -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    readOnly: Boolean = false,
    label: @Composable (() -> Unit)? = null,
    placeholder: @Composable (() -> Unit)? = null,
    leadingIcon: @Composable (() -> Unit)? = null,
    trailingIcon: @Composable (() -> Unit)? = null,
    isError: Boolean = false,
    singleLine: Boolean = true,
    minLines: Int = 1,
    maxLines: Int = if (singleLine) 1 else Int.MAX_VALUE,
    fillHeight: Boolean = false,
    keyboardOptions: KeyboardOptions = KeyboardOptions.Default,
    keyboardActions: KeyboardActions = KeyboardActions.Default,
    visualTransformation: VisualTransformation = VisualTransformation.None
) {
    val interaction = remember { MutableInteractionSource() }
    val focused by interaction.collectIsFocusedAsState()
    val shape = AppleShapes.control
    BasicTextField(
        value = value,
        onValueChange = onValueChange,
        modifier = modifier,
        enabled = enabled,
        readOnly = readOnly,
        textStyle = MaterialTheme.typography.bodyLarge.copy(color = TextMain),
        keyboardOptions = keyboardOptions,
        keyboardActions = keyboardActions,
        singleLine = singleLine,
        minLines = minLines,
        maxLines = maxLines,
        visualTransformation = visualTransformation,
        cursorBrush = SolidColor(Primary),
        interactionSource = interaction,
        decorationBox = { inner ->
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .then(if (fillHeight) Modifier.fillMaxHeight() else Modifier)
                    .clip(shape)
                    .background(
                        if (IsDark) Color.White.copy(alpha = 0.055f)
                        else Color.Black.copy(alpha = 0.035f)
                    )
                    .border(
                        width = 1.dp,
                        color = when {
                            isError -> Warn
                            focused -> Primary.copy(alpha = 0.75f)
                            else -> Divider
                        },
                        shape = shape
                    )
                    .padding(horizontal = 14.dp, vertical = 11.dp)
                    .alpha(if (enabled) 1f else 0.55f)
            ) {
                if (label != null) {
                    label()
                    Spacer(Modifier.height(2.dp))
                }
                Row(verticalAlignment = Alignment.CenterVertically) {
                    if (leadingIcon != null) {
                        leadingIcon()
                        Spacer(Modifier.width(8.dp))
                    }
                    Box(Modifier.weight(1f)) {
                        if (value.isEmpty() && placeholder != null) {
                            placeholder()
                        }
                        inner()
                    }
                    if (trailingIcon != null) {
                        Spacer(Modifier.width(8.dp))
                        trailingIcon()
                    }
                }
            }
        }
    )
}

/** Apple 风格开关：胶囊轨道 + 弹性滑动的白色圆点。 */
@Composable
fun AppleToggle(
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    enabled: Boolean = true,
    modifier: Modifier = Modifier
) {
    val offset by animateDpAsState(
        targetValue = if (checked) 20.dp else 0.dp,
        animationSpec = spring(dampingRatio = 0.82f, stiffness = 520f),
        label = "appleToggleOffset"
    )
    val track by animateColorAsState(
        targetValue = when {
            !enabled -> TextSub.copy(alpha = 0.18f)
            checked -> Primary
            else -> if (IsDark) Color.White.copy(alpha = 0.16f) else Color.Black.copy(alpha = 0.12f)
        },
        animationSpec = tween(180),
        label = "appleToggleTrack"
    )
    val interaction = remember { MutableInteractionSource() }
    Row(
        modifier = modifier
            .size(width = 51.dp, height = 31.dp)
            .clip(CircleShape)
            .background(track)
            .alpha(if (enabled) 1f else 0.7f)
            .toggleable(
                value = checked,
                onValueChange = onCheckedChange,
                enabled = enabled,
                role = Role.Switch,
                interactionSource = interaction,
                indication = null
            )
            .padding(2.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            Modifier
                .offset(x = offset)
                .size(27.dp)
                .shadow(2.dp, CircleShape, ambientColor = Color.Black.copy(alpha = 0.18f))
                .background(Color.White, CircleShape)
        )
    }
}

/** Apple 风格单选圆点。 */
@Composable
fun AppleRadio(
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val dot by animateFloatAsState(
        targetValue = if (selected) 1f else 0f,
        animationSpec = AppleMotion.spring,
        label = "appleRadioDot"
    )
    Box(
        modifier
            .size(22.dp)
            .clip(CircleShape)
            .border(
                width = 2.dp,
                color = if (selected) Primary else TextSub.copy(alpha = 0.40f),
                shape = CircleShape
            )
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center
    ) {
        Box(
            Modifier
                .size(10.dp)
                .graphicsLayer { scaleX = dot; scaleY = dot }
                .background(Primary, CircleShape)
        )
    }
}

@Composable
fun AppleConfirmDialog(
    title: String,
    message: String,
    onDismiss: () -> Unit,
    onConfirm: () -> Unit,
    confirmText: String = "确定",
    dismissText: String = "取消",
    destructive: Boolean = false
) {
    AppleDialog(onDismiss = onDismiss) {
        Text(title, style = MaterialTheme.typography.titleLarge, color = TextMain)
        Spacer(Modifier.height(10.dp))
        Text(message, style = MaterialTheme.typography.bodyMedium, color = TextSub)
        Spacer(Modifier.height(24.dp))
        Row(
            Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            AppleSecondaryButton(
                text = dismissText,
                onClick = onDismiss,
                modifier = Modifier.weight(1f)
            )
            ApplePrimaryButton(
                text = confirmText,
                onClick = onConfirm,
                modifier = Modifier.weight(1f),
                background = if (destructive) Warn else Primary
            )
        }
    }
}

@Composable
fun AppleInputDialog(
    title: String,
    label: String,
    initial: String,
    onDismiss: () -> Unit,
    onConfirm: (String) -> Unit,
    confirmText: String = "确定"
) {
    var value by remember { mutableStateOf(initial) }
    AppleDialog(onDismiss = onDismiss) {
        Text(title, style = MaterialTheme.typography.titleLarge, color = TextMain)
        Spacer(Modifier.height(16.dp))
        AppleTextField(
            value = value,
            onValueChange = { value = it },
            label = { Text(label, style = MaterialTheme.typography.labelMedium, color = TextSub) },
            singleLine = true,
            modifier = Modifier.fillMaxWidth()
        )
        Spacer(Modifier.height(22.dp))
        Row(
            Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            AppleSecondaryButton(
                text = "取消",
                onClick = onDismiss,
                modifier = Modifier.weight(1f)
            )
            ApplePrimaryButton(
                text = confirmText,
                onClick = { if (value.isNotBlank()) onConfirm(value.trim()) },
                enabled = value.isNotBlank(),
                modifier = Modifier.weight(1f)
            )
        }
    }
}

@Composable
fun AppleDialog(
    onDismiss: () -> Unit,
    content: @Composable ColumnScope.() -> Unit
) {
    var visible by remember { mutableStateOf(false) }
    val scale by animateFloatAsState(
        targetValue = if (visible) 1f else 0.92f,
        animationSpec = AppleMotion.spring,
        label = "dialogScale"
    )
    val alpha by animateFloatAsState(
        targetValue = if (visible) 1f else 0f,
        animationSpec = AppleMotion.gentle,
        label = "dialogAlpha"
    )
    LaunchedEffect(Unit) { visible = true }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Box(
            Modifier
                .fillMaxSize()
                .padding(horizontal = 28.dp),
            contentAlignment = Alignment.Center
        ) {
            Column(
                modifier = Modifier
                    .widthIn(max = 360.dp)
                    .fillMaxWidth()
                    .graphicsLayer {
                        scaleX = scale
                        scaleY = scale
                        this.alpha = alpha
                    }
                    .glassSurface(
                        shape = AppleShapes.panel,
                        tint = if (IsDark) Color(0xFF1C1C1E).copy(alpha = 0.94f)
                        else Color.White.copy(alpha = 0.94f),
                        blur = false
                    )
                    .padding(22.dp),
                content = content
            )
        }
    }
}

/** Apple 风格圆形勾选，替代 Material Checkbox 的方块视觉。 */
@Composable
fun AppleCheck(
    checked: Boolean,
    onCheckedChange: ((Boolean) -> Unit)?,
    modifier: Modifier = Modifier
) {
    val bg by animateColorAsState(
        targetValue = if (checked) Primary else Color.Transparent,
        animationSpec = tween(180),
        label = "appleCheckBg"
    )
    Box(
        modifier
            .size(24.dp)
            .clip(CircleShape)
            .background(bg)
            .border(
                width = if (checked) 0.dp else 1.5.dp,
                color = if (checked) Color.Transparent else TextSub.copy(alpha = 0.45f),
                shape = CircleShape
            )
            .then(
                if (onCheckedChange != null) {
                    Modifier.clickable { onCheckedChange(!checked) }
                } else Modifier
            ),
        contentAlignment = Alignment.Center
    ) {
        if (checked) {
            Icon(
                Icons.Filled.Check,
                contentDescription = null,
                tint = Color.White,
                modifier = Modifier.size(14.dp)
            )
        }
    }
}

/** 非课表页的柔和网格渐变背景，静态绘制，不产生持续动画开销。 */
@Composable
fun AppleMeshBackground(
    modifier: Modifier = Modifier,
    base: Color = Bg
) {
    androidx.compose.foundation.Canvas(modifier.fillMaxSize()) {
        drawRect(base)
        val radius = size.maxDimension * 0.78f
        drawCircle(
            brush = Brush.radialGradient(
                colors = listOf(
                    Primary.copy(alpha = if (IsDark) 0.22f else 0.12f),
                    Color.Transparent
                ),
                center = Offset(size.width * 0.92f, size.height * 0.06f),
                radius = radius
            ),
            radius = radius,
            center = Offset(size.width * 0.92f, size.height * 0.06f)
        )
        drawCircle(
            brush = Brush.radialGradient(
                colors = listOf(
                    AccentPurple.copy(alpha = if (IsDark) 0.16f else 0.08f),
                    Color.Transparent
                ),
                center = Offset(size.width * 0.04f, size.height * 0.42f),
                radius = radius * 0.8f
            ),
            radius = radius * 0.8f,
            center = Offset(size.width * 0.04f, size.height * 0.42f)
        )
        drawCircle(
            brush = Brush.radialGradient(
                colors = listOf(
                    AccentTeal.copy(alpha = if (IsDark) 0.14f else 0.07f),
                    Color.Transparent
                ),
                center = Offset(size.width * 0.55f, size.height * 1.02f),
                radius = radius * 0.9f
            ),
            radius = radius * 0.9f,
            center = Offset(size.width * 0.55f, size.height * 1.02f)
        )
    }
}
