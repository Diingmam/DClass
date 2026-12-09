@file:OptIn(ExperimentalMaterial3Api::class)

package com.diing.helper.feature.schedule

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.outlined.MoreVert
import androidx.compose.material3.DrawerValue
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.ModalDrawerSheet
import androidx.compose.material3.ModalNavigationDrawer
import androidx.compose.material3.Text
import androidx.compose.material3.rememberDrawerState
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.diing.helper.AppGraph
import com.diing.helper.NotificationNav
import com.diing.helper.domain.CourseCluster
import com.diing.helper.domain.CourseSlot
import com.diing.helper.domain.ConflictResolver
import com.diing.helper.domain.PeriodTime
import com.diing.helper.domain.WeekCalculator
import com.diing.helper.ui.AppleDialog
import com.diing.helper.ui.CardWhite
import com.diing.helper.ui.ConfirmDialog
import com.diing.helper.ui.EmptyView
import com.diing.helper.ui.GlassIconButton
import com.diing.helper.ui.GlassOverlay
import com.diing.helper.ui.Primary
import com.diing.helper.ui.PrimarySoft
import com.diing.helper.ui.TextMain
import com.diing.helper.ui.TextSub
import com.diing.helper.ui.Warn
import com.diing.helper.ui.WarnSoft
import com.diing.helper.ui.glassSurface
import com.diing.helper.ui.pressScale
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import java.time.DayOfWeek
import java.time.LocalDate

private fun parseColor(hex: String): Color = runCatching {
    Color(android.graphics.Color.parseColor("#$hex"))
}.getOrDefault(Primary)

@Composable
fun ScheduleScreen(
    onAddCourse: () -> Unit,
    onEditCourse: (String) -> Unit,
    onOpenSettings: () -> Unit,
    onImport: () -> Unit
) {
    val courses by AppGraph.courseRepo.courses.collectAsStateWithLifecycle(emptyList())
    val semester by AppGraph.courseRepo.semester.collectAsStateWithLifecycle(null)
    val periods by AppGraph.courseRepo.periods.collectAsStateWithLifecycle(emptyList())
    val conflictPrefsFlow = AppGraph.courseRepo.conflictPrefs
    val prefs by conflictPrefsFlow.collectAsStateWithLifecycle(emptyMap())
    val appSettings by AppGraph.settings.flow.collectAsStateWithLifecycle(com.diing.helper.data.prefs.AppSettings())
    val bgColor = parseColor(appSettings.scheduleBg)

    val s = semester
    if (s == null || periods.isEmpty()) {
        Box(Modifier.fillMaxSize())
        return
    }

    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val today = LocalDate.now()
    var currentWeek by rememberSaveable(s.firstWeekStartEpochDay, s.totalWeeks) {
        mutableIntStateOf(WeekCalculator.effectiveWeek(today, s))
    }
    val pagerState = rememberPagerState(
        initialPage = (currentWeek - 1).coerceIn(0, (s.totalWeeks - 1).coerceAtLeast(0)),
        pageCount = { s.totalWeeks.coerceAtLeast(1) }
    )
    val drawerState = rememberDrawerState(DrawerValue.Closed)

    var menuOpen by remember { mutableStateOf(false) }
    var detailCluster by remember { mutableStateOf<CourseCluster?>(null) }
    var highlightId by remember { mutableStateOf<String?>(null) }

    LaunchedEffect(pagerState.currentPage) {
        currentWeek = pagerState.currentPage + 1
    }

    // 每次进入课程页都回到今天所在的那一周（除通知跳转外）
    LaunchedEffect(Unit) {
        if (NotificationNav.courseId == null) {
            val target = WeekCalculator.effectiveWeek(LocalDate.now(), s)
                .coerceIn(1, s.totalWeeks.coerceAtLeast(1))
            if (pagerState.currentPage + 1 != target) {
                pagerState.scrollToPage(target - 1)
            }
            currentWeek = target
        }
    }

    LaunchedEffect(NotificationNav.courseId) {
        val id = NotificationNav.courseId ?: return@LaunchedEffect
        val day = NotificationNav.dateEpochDay?.let { LocalDate.ofEpochDay(it) }
        if (day != null) {
            val target = WeekCalculator.weekOf(day, s.firstWeekStart).coerceIn(1, s.totalWeeks)
            pagerState.scrollToPage(target - 1)
            currentWeek = target
        }
        highlightId = id
        delay(1600)
        highlightId = null
        NotificationNav.consume()
    }

    val cellH = s.cellHeightDp.dp
    val gridHeight = cellH * periods.size

    ModalNavigationDrawer(
        drawerState = drawerState,
        gesturesEnabled = true,
        drawerContent = {
            ModalDrawerSheet(
                drawerContainerColor = Color.Transparent,
                drawerShape = RoundedCornerShape(0.dp),
                drawerTonalElevation = 0.dp,
                modifier = Modifier.width(320.dp)
            ) {
                Column(
                    Modifier
                        .fillMaxHeight()
                        .padding(10.dp)
                        .glassSurface(
                            shape = RoundedCornerShape(28.dp),
                            tint = com.diing.helper.ui.GlassFillStrong,
                            blur = false
                        )
                ) {
                    WeekPickerContent(
                        totalWeeks = s.totalWeeks,
                        currentWeek = currentWeek,
                        onCancel = { scope.launch { drawerState.close() } },
                        onConfirm = { week ->
                            scope.launch {
                                // 把今天设为第 N 周：学期起点一起挪，课程周次不变
                                val newStart = com.diing.helper.domain.CourseEditing.reanchorStart(today, week)
                                AppGraph.courseRepo.updateSemester(
                                    s.copy(
                                        firstWeekStartEpochDay = newStart.toEpochDay(),
                                        manualCurrentWeek = null
                                    )
                                )
                                pagerState.scrollToPage(week - 1)
                                currentWeek = week
                                drawerState.close()
                            }
                        },
                        onAuto = {
                            scope.launch {
                                AppGraph.courseRepo.updateSemester(s.copy(manualCurrentWeek = null))
                                val auto = WeekCalculator.effectiveWeek(today, s.copy(manualCurrentWeek = null))
                                pagerState.scrollToPage(auto - 1)
                                currentWeek = auto
                                drawerState.close()
                            }
                        }
                    )
                }
            }
        }
    ) {
        Box(Modifier.fillMaxSize()) {
            Column(
                Modifier
                    .fillMaxSize()
                    .verticalScroll(rememberScrollState())
            ) {
                // 让第一屏内容从玻璃栏下方开始；滚动后课程会穿过玻璃栏。
                Spacer(Modifier.height(134.dp))
                Row(Modifier.height(gridHeight)) {
                    AxisColumn(periods = periods, cellH = cellH)
                    HorizontalPager(
                        state = pagerState,
                        modifier = Modifier.weight(1f).fillMaxHeight(),
                        beyondViewportPageCount = 1
                    ) { page ->
                        WeekGrid(
                            week = page + 1,
                            courses = courses,
                            periods = periods,
                            cellH = cellH,
                            prefs = prefs,
                            highlightId = highlightId,
                            onCourseClick = { cluster -> detailCluster = cluster }
                        )
                    }
                }
                Spacer(Modifier.height(120.dp))
            }

            Box(
                Modifier
                    .align(Alignment.TopCenter)
                    .fillMaxWidth()
            ) {
                // 挡住点击，避免点玻璃栏时误触下面的课程
                Box(
                    Modifier
                        .matchParentSize()
                        .clickable(
                            interactionSource = remember { MutableInteractionSource() },
                            indication = null
                        ) {}
                )
                Column {
                    // 顶部悬浮玻璃栏
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 12.dp, vertical = 8.dp)
                            .height(64.dp)
                            .glassSurface(
                                shape = RoundedCornerShape(26.dp),
                                tint = GlassOverlay,
                                blur = false
                            )
                            .padding(horizontal = 8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(
                            modifier = Modifier
                                .weight(1f)
                                .clip(RoundedCornerShape(18.dp))
                                .clickable { scope.launch { drawerState.open() } }
                                .padding(horizontal = 8.dp, vertical = 5.dp)
                        ) {
                            Text(
                                WeekCalculator.fullDateLabel(today),
                                fontSize = 20.sp,
                                fontWeight = FontWeight.Bold,
                                color = TextMain
                            )
                            Text(
                                "第${currentWeek}周 ${WeekCalculator.dayLabelWithWeek(today.dayOfWeek.value)}",
                                fontSize = 12.sp,
                                color = TextSub
                            )
                        }
                        GlassIconButton(
                            icon = Icons.Filled.Settings,
                            contentDescription = "设置",
                            onClick = onOpenSettings
                        )
                        Box {
                            GlassIconButton(
                                icon = Icons.Outlined.MoreVert,
                                contentDescription = "菜单",
                                onClick = { menuOpen = true }
                            )
                            DropdownMenu(
                                expanded = menuOpen,
                                onDismissRequest = { menuOpen = false },
                                shape = RoundedCornerShape(20.dp),
                                containerColor = CardWhite,
                                tonalElevation = 0.dp,
                                shadowElevation = 14.dp
                            ) {
                                DropdownMenuItem(
                                    text = { Text("添加课程", fontSize = 15.sp, fontWeight = FontWeight.Medium, color = TextMain) },
                                    leadingIcon = { Icon(Icons.Filled.Add, null, tint = Primary, modifier = Modifier.size(19.dp)) },
                                    onClick = { menuOpen = false; onAddCourse() }
                                )
                                DropdownMenuItem(
                                    text = { Text("导入课表", fontSize = 15.sp, fontWeight = FontWeight.Medium, color = TextMain) },
                                    leadingIcon = { Icon(Icons.Filled.Download, null, tint = Primary, modifier = Modifier.size(19.dp)) },
                                    onClick = { menuOpen = false; onImport() }
                                )
                            }
                        }
                    }

                    WeekHeader(week = currentWeek, firstWeekStart = s.firstWeekStart, today = today)
                }
            }

            if (courses.isEmpty()) {
                EmptyView(
                    text = "还没有课程\n点右上角 ⋮ 添加或导入",
                    modifier = Modifier.align(Alignment.Center)
                )
            }
        }
    }

    val cluster = detailCluster
    if (cluster != null) {
        val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
        CourseDetailSheet(
            cluster = cluster,
            week = currentWeek,
            preferred = prefs[cluster.key],
            periods = periods,
            sheetState = sheetState,
            onDismiss = { detailCluster = null },
            onSwitch = { courseId ->
                scope.launch { AppGraph.courseRepo.setConflictPref(cluster.key, courseId) }
            },
            onEdit = { course ->
                detailCluster = null
                onEditCourse(course.id)
            },
            onDeleteWeek = { course, week ->
                scope.launch {
                    val updated = com.diing.helper.domain.CourseEditing.removeWeek(course, week)
                    if (updated == null) {
                        AppGraph.courseRepo.deleteCourse(course.id)
                    } else {
                        AppGraph.courseRepo.saveCourse(updated)
                    }
                    detailCluster = null
                }
            },
            onDeleteAll = { course ->
                scope.launch {
                    AppGraph.courseRepo.deleteCourse(course.id)
                    detailCluster = null
                }
            }
        )
    }
}

@Composable
private fun WeekHeader(week: Int, firstWeekStart: LocalDate, today: LocalDate) {
    val dates = WeekCalculator.datesOfWeek(week, firstWeekStart)
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 0.dp, vertical = 2.dp)
            .height(50.dp)
            .glassSurface(
                shape = RoundedCornerShape(18.dp),
                tint = GlassOverlay,
                blur = false
            ),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Spacer(Modifier.width(38.dp))
        dates.forEachIndexed { index, date ->
            val isToday = date == today
            Column(
                modifier = Modifier.weight(1f),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Text(
                    WeekCalculator.dayLabel(index + 1),
                    fontSize = 13.sp,
                    fontWeight = if (isToday) FontWeight.Bold else FontWeight.Medium,
                    color = if (isToday) Primary else TextMain
                )
                Text(
                    WeekCalculator.dateLabel(date),
                    fontSize = 10.sp,
                    color = if (isToday) Primary else TextSub
                )
            }
        }
    }
}

@Composable
private fun AxisColumn(periods: List<PeriodTime>, cellH: Dp) {
    Column(Modifier.width(38.dp)) {
        periods.forEach { p ->
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(cellH),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center
            ) {
                Text(
                    "${p.index}",
                    fontSize = 13.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = TextMain
                )
                Text(p.startText, fontSize = 9.5.sp, color = TextSub)
                Text(p.endText, fontSize = 9.5.sp, color = TextSub)
            }
        }
    }
}

@Composable
private fun WeekGrid(
    week: Int,
    courses: List<CourseSlot>,
    periods: List<PeriodTime>,
    cellH: Dp,
    prefs: Map<String, String>,
    highlightId: String?,
    onCourseClick: (CourseCluster) -> Unit
) {
    BoxWithConstraints(Modifier.fillMaxSize()) {
        val colWidth = maxWidth / 7
        for (day in 1..7) {
            val clusters = ConflictResolver.clustersForDay(courses, day, week)
            clusters.forEach { cluster ->
                val displayed = ConflictResolver.displayed(cluster, prefs[cluster.key])
                val top = cellH * (displayed.startPeriod - 1)
                val blockHeight = cellH * (displayed.endPeriod - displayed.startPeriod + 1) - 2.dp
                CourseBlock(
                    course = displayed,
                    hasConflict = cluster.hasConflict,
                    highlighted = displayed.id == highlightId,
                    onClick = { onCourseClick(cluster) },
                    modifier = Modifier
                        .offset(x = colWidth * (day - 1) + 1.dp, y = top + 1.dp)
                        .width(colWidth - 2.dp)
                        .height(blockHeight)
                )
            }
        }
    }
}

@Composable
private fun CourseBlock(
    course: CourseSlot,
    hasConflict: Boolean,
    highlighted: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val color = parseColor(course.color)
    val interaction = remember { MutableInteractionSource() }
    BoxWithConstraints(
        modifier = modifier
            .clip(RoundedCornerShape(10.dp))
            .background(
                color.copy(alpha = if (com.diing.helper.ui.IsDark) 0.40f else 0.22f)
            )
            .then(
                if (highlighted) Modifier.background(Primary.copy(alpha = 0.22f)) else Modifier
            )
            .border(
                width = 1.dp,
                color = color.copy(alpha = if (com.diing.helper.ui.IsDark) 0.34f else 0.24f),
                shape = RoundedCornerShape(10.dp)
            )
            .pressScale(interaction, 0.96f)
            .clickable(
                interactionSource = interaction,
                indication = null,
                onClick = onClick
            )
    ) {
        val blockWidth = maxWidth
        val blockHeight = maxHeight
        Row(Modifier.fillMaxSize()) {
            val density = LocalDensity.current
            val measurer = rememberTextMeasurer()
            val maxTextWidth = with(density) { (blockWidth - 10.dp).roundToPx() }.coerceAtLeast(1)
            val maxTextHeight = with(density) { (blockHeight - 5.dp).roundToPx() }.coerceAtLeast(1)
            val layout = remember(course.name, course.location, course.teacher, maxTextWidth, maxTextHeight) {
                var size = 13.5f
                var result = measurer.measure(
                    text = courseAnnotatedText(course, size),
                    style = TextStyle(lineHeight = (size * 1.16f).sp),
                    constraints = Constraints(maxWidth = maxTextWidth)
                )
                while (result.size.height > maxTextHeight && size > 5.5f) {
                    size = (size - 0.5f).coerceAtLeast(5.5f)
                    result = measurer.measure(
                        text = courseAnnotatedText(course, size),
                        style = TextStyle(lineHeight = (size * 1.16f).sp),
                        constraints = Constraints(maxWidth = maxTextWidth)
                    )
                }
                result
            }
            Canvas(
                Modifier
                    .weight(1f)
                    .fillMaxHeight()
                    .padding(start = 7.dp, end = 3.dp, top = 2.dp, bottom = 2.dp)
            ) {
                drawText(layout)
            }
        }
        if (hasConflict) {
            Box(
                Modifier
                    .align(Alignment.BottomCenter)
                    .fillMaxWidth()
                    .height(3.dp)
                    .background(Warn)
            )
        }
    }
}

private fun courseAnnotatedText(course: CourseSlot, size: Float): AnnotatedString =
    buildAnnotatedString {
        withStyle(
            SpanStyle(
                color = TextMain,
                fontSize = size.sp,
                fontWeight = FontWeight.SemiBold
            )
        ) { append(course.name) }
        if (course.location.isNotBlank()) {
            withStyle(
                SpanStyle(
                    color = TextMain,
                    fontSize = (size * 0.86f).sp
                )
            ) {
                append('\n')
                append(course.location)
            }
        }
        if (course.teacher.isNotBlank()) {
            withStyle(
                SpanStyle(
                    color = TextMain,
                    fontSize = (size * 0.86f).sp
                )
            ) {
                append('\n')
                append(course.teacher)
            }
        }
    }

@Composable
private fun ScheduleActionRow(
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
private fun WeekPickerContent(
    totalWeeks: Int,
    currentWeek: Int,
    onCancel: () -> Unit,
    onConfirm: (Int) -> Unit,
    onAuto: () -> Unit
) {
    var selected by remember { mutableIntStateOf(currentWeek) }
    Column(Modifier.fillMaxSize().padding(16.dp)) {
        Text("修改当前周", style = MaterialTheme.typography.titleMedium)
        Spacer(Modifier.height(4.dp))
        Text(
            "点一下直接生效并回到课表；学期起点会一起调整，课程周次不变",
            fontSize = 11.sp,
            color = TextSub
        )
        Spacer(Modifier.height(14.dp))
        val rows = (totalWeeks + 3) / 4
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            for (r in 0 until rows) {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    for (c in 0 until 4) {
                        val week = r * 4 + c + 1
                        if (week <= totalWeeks) {
                            val isSelected = week == selected
                            Box(
                                modifier = Modifier
                                    .weight(1f)
                                    .height(38.dp)
                                    .clip(RoundedCornerShape(8.dp))
                                    .background(if (isSelected) Primary else PrimarySoft)
                                    .clickable {
                                        selected = week
                                        onConfirm(week)
                                    },
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    "$week",
                                    fontSize = 13.sp,
                                    color = if (isSelected) Color.White else Primary,
                                    fontWeight = FontWeight.Medium
                                )
                            }
                        } else {
                            Spacer(Modifier.weight(1f))
                        }
                    }
                }
            }
        }
        Spacer(Modifier.weight(1f))
        ScheduleActionRow("按日期自动计算", TextSub, onAuto)
        ScheduleActionRow("取消", TextSub, onCancel)
    }
}

@Composable
private fun CourseDetailSheet(
    cluster: CourseCluster,
    week: Int,
    preferred: String?,
    periods: List<PeriodTime>,
    sheetState: androidx.compose.material3.SheetState,
    onDismiss: () -> Unit,
    onSwitch: (String) -> Unit,
    onEdit: (CourseSlot) -> Unit,
    onDeleteWeek: (CourseSlot, Int) -> Unit,
    onDeleteAll: (CourseSlot) -> Unit
) {
    var current = ConflictResolver.displayed(cluster, preferred)
    var deleteOptions by remember { mutableStateOf(false) }
    val period = periods.firstOrNull { it.index == current.startPeriod }
    val endPeriod = periods.firstOrNull { it.index == current.endPeriod }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = CardWhite,
        shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp),
        dragHandle = {
            Box(
                Modifier
                    .padding(top = 10.dp, bottom = 4.dp)
                    .width(38.dp)
                    .height(5.dp)
                    .clip(CircleShape)
                    .background(TextSub.copy(alpha = 0.34f))
            )
        }
    ) {
        Column(Modifier.fillMaxWidth().padding(horizontal = 20.dp).padding(bottom = 28.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(
                    Modifier
                        .width(5.dp)
                        .height(28.dp)
                        .clip(RoundedCornerShape(3.dp))
                        .background(parseColor(current.color))
                )
                Spacer(Modifier.width(10.dp))
                Text(
                    current.name,
                    style = MaterialTheme.typography.titleLarge,
                    modifier = Modifier.weight(1f)
                )
                GlassIconButton(
                    icon = Icons.Filled.Edit,
                    contentDescription = "修改",
                    onClick = { onEdit(current) },
                    tint = TextSub
                )
                Spacer(Modifier.width(6.dp))
                GlassIconButton(
                    icon = Icons.Filled.Delete,
                    contentDescription = "删除",
                    onClick = { deleteOptions = true },
                    tint = Warn
                )
            }
            Spacer(Modifier.height(12.dp))
            InfoLine("周次", current.weeksSummary())
            InfoLine(
                "时间",
                "周${WeekCalculator.dayLabel(current.dayOfWeek)} 第${current.startPeriod}-${current.endPeriod}节 " +
                    "${period?.startText ?: ""}-${endPeriod?.endText ?: ""}"
            )
            if (current.location.isNotBlank()) InfoLine("地点", current.location)
            if (current.teacher.isNotBlank()) InfoLine("老师", current.teacher)

            if (cluster.hasConflict) {
                Spacer(Modifier.height(14.dp))
                Box(
                    Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(14.dp))
                        .background(com.diing.helper.ui.WarnSoft)
                        .border(
                            1.dp,
                            Warn.copy(alpha = 0.16f),
                            RoundedCornerShape(14.dp)
                        )
                        .padding(12.dp)
                ) {
                    Text(
                        "与其他课程时间冲突，课表上先显示下面选中的那门",
                        fontSize = 11.sp,
                        color = Warn
                    )
                }
                Spacer(Modifier.height(10.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    cluster.courses.forEach { course ->
                        val selected = course.id == current.id
                        Box(
                            Modifier
                                .clip(RoundedCornerShape(20.dp))
                                .background(if (selected) Primary else PrimarySoft)
                                .clickable {
                                    current = course
                                    onSwitch(course.id)
                                }
                                .padding(horizontal = 14.dp, vertical = 7.dp)
                        ) {
                            Text(
                                course.name,
                                fontSize = 12.sp,
                                color = if (selected) Color.White else Primary
                            )
                        }
                    }
                }
            }
        }
    }

    if (deleteOptions) {
        AppleDialog(onDismiss = { deleteOptions = false }) {
            Text("删除《${current.name}》", style = MaterialTheme.typography.titleLarge, color = TextMain)
            Spacer(Modifier.height(8.dp))
            Text(
                "这门课排在第 ${current.weeks.sorted().joinToString("、")} 周。\n" +
                    "只删第 $week 周这一节，还是所有周一起删掉？",
                fontSize = 12.sp,
                lineHeight = 18.sp,
                color = TextSub
            )
            Spacer(Modifier.height(12.dp))
            ScheduleActionRow("只删第${week}周") {
                deleteOptions = false
                onDeleteWeek(current, week)
            }
            ScheduleActionRow("删除整门课", Warn) {
                deleteOptions = false
                onDeleteAll(current)
            }
            ScheduleActionRow("取消", TextSub) { deleteOptions = false }
        }
    }
}

@Composable
private fun InfoLine(label: String, value: String) {
    Row(Modifier.fillMaxWidth().padding(vertical = 5.dp)) {
        Text(label, fontSize = 12.sp, color = TextSub, modifier = Modifier.width(52.dp))
        Text(value, fontSize = 13.sp, color = TextMain)
    }
}
