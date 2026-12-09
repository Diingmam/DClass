@file:OptIn(ExperimentalMaterial3Api::class)

package com.diing.helper.feature.plan

import android.app.DatePickerDialog
import android.widget.Toast
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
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
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.outlined.StarBorder
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CheckboxDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilledIconButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.diing.helper.AppGraph
import com.diing.helper.R
import com.diing.helper.data.db.MemoEntity
import com.diing.helper.data.db.StarEntity
import com.diing.helper.data.db.TodoEntity
import com.diing.helper.domain.WeekCalculator
import com.diing.helper.domain.WorkoutActionSnapshot
import com.diing.helper.domain.WorkoutHistory
import com.diing.helper.domain.WorkoutMonthSummary
import com.diing.helper.domain.WorkoutPlanResolver
import com.diing.helper.domain.WorkoutSession
import com.diing.helper.ui.AccentTeal
import com.diing.helper.ui.AppleCheck
import com.diing.helper.ui.AppleDialog
import com.diing.helper.ui.ApplePrimaryButton
import com.diing.helper.ui.AppleSecondaryButton
import com.diing.helper.ui.AppleTextField
import com.diing.helper.ui.CardWhite
import com.diing.helper.ui.Divider
import com.diing.helper.ui.EmptyView
import com.diing.helper.ui.GlassFill
import com.diing.helper.ui.GlassIconButton
import com.diing.helper.ui.GlassOverlay
import com.diing.helper.ui.IsDark
import com.diing.helper.ui.Primary
import com.diing.helper.ui.PrimarySoft
import com.diing.helper.ui.SimpleTopBar
import com.diing.helper.ui.TextMain
import com.diing.helper.ui.TextSub
import com.diing.helper.ui.Warn
import com.diing.helper.ui.appleCard
import com.diing.helper.ui.glassSurface
import kotlinx.coroutines.launch
import java.time.LocalDate
import java.time.YearMonth

@Composable
internal fun EmptyClassroomCard(
    onClick: () -> Unit,
    title: String = "广西中医药大学空闲教室",
    subtitle: String = "查询当前可用教室"
) {
    val interaction = remember { MutableInteractionSource() }
    val pressed by interaction.collectIsPressedAsState()
    val scale by animateFloatAsState(
        targetValue = if (pressed) 0.985f else 1f,
        animationSpec = spring(dampingRatio = 0.86f, stiffness = 520f),
        label = "emptyClassroomScale"
    )
    val highlight by animateFloatAsState(
        targetValue = if (pressed) {
            if (IsDark) 0.01f else 0.06f
        } else {
            if (IsDark) 0.02f else 0.12f
        },
        animationSpec = spring(dampingRatio = 0.90f, stiffness = 360f),
        label = "emptyClassroomHighlight"
    )
    val arrowShift by animateDpAsState(
        targetValue = if (pressed) 2.dp else 0.dp,
        animationSpec = spring(dampingRatio = 0.86f, stiffness = 520f),
        label = "emptyClassroomArrow"
    )

    Box(
        Modifier
            .fillMaxWidth()
            .graphicsLayer {
                scaleX = scale
                scaleY = scale
            }
            .glassSurface(
                shape = RoundedCornerShape(24.dp),
                tint = if (IsDark) Color.White.copy(alpha = 0.04f) else GlassOverlay,
                blur = true,
                blurRadius = 22.dp,
                fallbackTint = if (IsDark) Color(0xFF0B1220).copy(alpha = 0.55f)
                else Color.White.copy(alpha = 0.10f)
            )
            .clickable(
                interactionSource = interaction,
                indication = null,
                role = Role.Button
            ) { onClick() }
    ) {
        // 玻璃表面的柔和高光：上缘提亮，底部带一点蓝色折射。
        Box(
            Modifier
                .matchParentSize()
                .background(
                    Brush.verticalGradient(
                        listOf(
                            Color.White.copy(alpha = highlight),
                            Color.Transparent,
                            Primary.copy(alpha = 0.035f)
                        )
                    )
                )
        )
        Box(
            Modifier
                .fillMaxWidth()
                .height(1.dp)
                .align(Alignment.TopCenter)
                .background(
                    Brush.horizontalGradient(
                        listOf(
                            Color.Transparent,
                            Color.White.copy(alpha = if (IsDark) 0.10f else 0.55f),
                            Color.Transparent
                        )
                    )
                )
        )

        Row(
            Modifier
                .fillMaxWidth()
                .padding(horizontal = 18.dp, vertical = 16.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                Modifier
                    .size(50.dp)
                    .clip(RoundedCornerShape(17.dp))
                    .background(
                        Brush.linearGradient(
                            listOf(
                                Primary.copy(alpha = 0.17f),
                                AccentTeal.copy(alpha = 0.10f)
                            )
                        )
                    )
                    .border(
                        width = 1.dp,
                        color = Color.White.copy(alpha = if (IsDark) 0.10f else 0.36f),
                        shape = RoundedCornerShape(17.dp)
                    ),
                contentAlignment = Alignment.Center
            ) {
                Image(
                    painter = painterResource(R.drawable.ic_empty_classroom),
                    contentDescription = null,
                    contentScale = ContentScale.Fit,
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(5.dp)
                )
            }

            Column(
                Modifier
                    .weight(1f)
                    .padding(horizontal = 14.dp)
            ) {
                Text(
                    title,
                    fontSize = 15.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = TextMain,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
                Spacer(Modifier.height(3.dp))
                Text(
                    subtitle,
                    fontSize = 11.sp,
                    color = TextSub,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }

            Box(
                Modifier
                    .size(30.dp)
                    .clip(CircleShape)
                    .background(
                        if (IsDark) Color.White.copy(alpha = 0.08f)
                        else Color.White.copy(alpha = 0.42f)
                    )
                    .border(
                        width = 1.dp,
                        color = Color.White.copy(alpha = if (IsDark) 0.12f else 0.46f),
                        shape = CircleShape
                    ),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    Icons.AutoMirrored.Filled.KeyboardArrowRight,
                    contentDescription = "打开空闲教室",
                    tint = Primary,
                    modifier = Modifier
                        .size(18.dp)
                        .offset(x = arrowShift)
                )
            }
        }
    }
}

@Composable
private fun PillAction(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Box(
        modifier
            .glassSurface(
                shape = RoundedCornerShape(14.dp),
                tint = Primary.copy(alpha = 0.12f),
                blur = false
            )
            .clickable(onClick = onClick)
            .padding(horizontal = 14.dp, vertical = 8.dp),
        contentAlignment = Alignment.Center
    ) {
        Text(text, fontSize = 12.sp, fontWeight = FontWeight.SemiBold, color = Primary)
    }
}

@Composable
private fun CircleAction(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    content: @Composable () -> Unit
) {
    Box(
        modifier
            .size(44.dp)
            .clip(CircleShape)
            .background(Primary)
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center
    ) {
        content()
    }
}

@Composable
fun PlanScreen(
    onOpenTodos: () -> Unit,
    onOpenWorkout: () -> Unit,
    onOpenMemo: (String) -> Unit,
    onOpenMemos: () -> Unit,
    onOpenStars: () -> Unit,
    onOpenEmptyClassroom: () -> Unit
) {
    val today = LocalDate.now()
    val todos by AppGraph.planRepo.todosOf(today).collectAsStateWithLifecycle(emptyList())
    val memos by AppGraph.planRepo.memos().collectAsStateWithLifecycle(emptyList())
    val workoutDays by AppGraph.planRepo.workoutDays().collectAsStateWithLifecycle(emptyList())
    val exercises by AppGraph.planRepo.exercises().collectAsStateWithLifecycle(emptyList())
    val records by AppGraph.planRepo.records().collectAsStateWithLifecycle(emptyList())
    val workoutPlans by AppGraph.planRepo.workoutPlans().collectAsStateWithLifecycle(emptyList())
    val workoutPlanExercises by AppGraph.planRepo.workoutPlanExercises().collectAsStateWithLifecycle(emptyList())
    val stars by AppGraph.planRepo.stars().collectAsStateWithLifecycle(emptyList())

    val scope = rememberCoroutineScope()
    var quickText by remember { mutableStateOf("") }
    var editingTodo by remember { mutableStateOf<TodoEntity?>(null) }
    val context = androidx.compose.ui.platform.LocalContext.current

    LaunchedEffect(today) {
        AppGraph.planRepo.carryOverIfNeeded(today)
    }

    val remaining = todos.count { !it.done }
    Box(Modifier.fillMaxSize()) {
        Column(
            Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 14.dp)
                .padding(top = 112.dp, bottom = 120.dp)
        ) {
            // 今日计划
            PlanCard(
                title = "今日计划",
                starCount = stars.count { it.type == "todo" },
                onOpenAll = onOpenTodos,
                onStar = onOpenStars
            ) {
                if (todos.isEmpty()) {
                    Text("今天还没有待办", fontSize = 12.sp, color = TextSub)
                } else {
                    todos.take(5).forEach { todo ->
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            AppleCheck(
                                checked = todo.done,
                                onCheckedChange = {
                                    scope.launch { AppGraph.planRepo.toggleTodo(todo) }
                                }
                            )
                            Column(Modifier.weight(1f)) {
                                Text(
                                    todo.content,
                                    fontSize = 13.sp,
                                    color = if (todo.done) TextSub else TextMain,
                                    textDecoration = if (todo.done) TextDecoration.LineThrough else TextDecoration.None,
                                    maxLines = 2,
                                    overflow = TextOverflow.Ellipsis
                                )
                                if (todo.carriedOver) {
                                    Text("顺延自前一天", fontSize = 9.sp, color = Warn)
                                }
                            }
                            if (todo.timeMinutes != null) {
                                Text(
                                    "%02d:%02d".format(todo.timeMinutes!! / 60, todo.timeMinutes!! % 60),
                                    fontSize = 11.sp,
                                    color = TextSub
                                )
                            }
                            IconButton(
                                onClick = { editingTodo = todo },
                                modifier = Modifier.size(30.dp)
                            ) {
                                Icon(
                                    Icons.Filled.Edit,
                                    contentDescription = "修改计划",
                                    tint = TextSub,
                                    modifier = Modifier.size(16.dp)
                                )
                            }
                        }
                    }
                }
                Row(
                    Modifier.fillMaxWidth().padding(top = 8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    AppleTextField(
                        value = quickText,
                        onValueChange = { quickText = it },
                        placeholder = { Text("添加一条…", fontSize = 12.sp) },
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                    Spacer(Modifier.width(10.dp))
                    CircleAction(onClick = {
                        if (quickText.isNotBlank()) {
                            scope.launch {
                                AppGraph.planRepo.addTodo(quickText.trim(), today, null)
                                quickText = ""
                            }
                        }
                    }) {
                        Icon(Icons.AutoMirrored.Filled.Send, contentDescription = "发送", tint = androidx.compose.ui.graphics.Color.White, modifier = Modifier.size(18.dp))
                    }
                }
            }

            // 健身计划
            val todayWorkout = WorkoutPlanResolver.resolve(
                date = today,
                plans = workoutPlans,
                planExercises = workoutPlanExercises,
                weeklyDays = workoutDays,
                weeklyExercises = exercises
            )
            val todayExercises = todayWorkout.exercises
            PlanCard(
                title = "健身计划",
                starCount = stars.count { it.type == "exercise" },
                onOpenAll = onOpenWorkout,
                onStar = onOpenStars
            ) {
                if (!todayWorkout.hasWorkout) {
                    Text("今天休息，好好恢复", fontSize = 12.sp, color = TextSub)
                } else {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            "今日：${todayWorkout.bodyPartText} · ${todayExercises.size} 个动作",
                            fontSize = 13.sp,
                            color = TextMain,
                            modifier = Modifier.weight(1f)
                        )
                        if (records.any { it.dateEpochDay == today.toEpochDay() && it.completed }) {
                            Box(
                                Modifier
                                    .clip(RoundedCornerShape(10.dp))
                                    .background(Primary.copy(alpha = 0.12f))
                                    .padding(horizontal = 10.dp, vertical = 5.dp)
                            ) {
                                Text("已打卡", fontSize = 11.sp, fontWeight = FontWeight.SemiBold, color = Primary)
                            }
                        } else {
                            PillAction(
                                text = "打卡",
                                onClick = {
                                    scope.launch {
                                        AppGraph.planRepo.completeTraining(today)
                                        Toast.makeText(context, "已记录今天的训练", Toast.LENGTH_SHORT).show()
                                    }
                                }
                            )
                        }
                    }
                    if (todayExercises.isEmpty()) {
                        Text("还没有动作，点「全部」设置今天练什么", fontSize = 11.sp, color = TextSub)
                    } else {
                        todayExercises.forEach { ex ->
                            Row(
                                Modifier.fillMaxWidth().padding(top = 6.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(ex.name, fontSize = 12.sp, color = TextMain, modifier = Modifier.weight(1f))
                                Text(
                                    buildString {
                                        append("${ex.sets} 组 × ${ex.reps} 次")
                                        if (ex.weight > 0) append(" · ${ex.weight} kg")
                                    },
                                    fontSize = 11.sp,
                                    color = TextSub
                                )
                            }
                        }
                    }
                }
                PillAction(
                    text = "设置今天练什么",
                    onClick = onOpenWorkout,
                    modifier = Modifier.padding(top = 8.dp)
                )
                Spacer(Modifier.height(8.dp))
                val monday = today.with(java.time.DayOfWeek.MONDAY)
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    (0..6).forEach { offset ->
                        val date = monday.plusDays(offset.toLong())
                        val done = records.any { it.dateEpochDay == date.toEpochDay() && it.completed }
                        Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.weight(1f)) {
                            Box(
                                Modifier
                                    .size(22.dp)
                                    .clip(CircleShape)
                                    .background(if (done) Primary else Divider)
                            )
                            Text("${date.dayOfMonth}", fontSize = 9.sp, color = TextSub)
                        }
                    }
                }
            }

            // 快速备忘录
            PlanCard(
                title = "快速备忘录",
                starCount = stars.count { it.type == "memo" },
                onOpenAll = onOpenMemos,
                onStar = onOpenStars
            ) {
                if (memos.isEmpty()) {
                    Text("还没有备忘，随手记一句试试", fontSize = 12.sp, color = TextSub)
                } else {
                    memos.take(3).forEach { memo ->
                        Column(
                            Modifier
                                .fillMaxWidth()
                                .clickable { onOpenMemo(memo.id) }
                                .padding(vertical = 6.dp)
                        ) {
                            Text(
                                memo.content,
                                fontSize = 12.sp,
                                color = TextMain,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            if (memo.tags.isNotEmpty()) {
                                Text(memo.tags.joinToString(" ") { "#$it" }, fontSize = 10.sp, color = Primary)
                            }
                        }
                    }
                }
                PillAction(
                    text = "新建备忘",
                    onClick = { onOpenMemo("") },
                    modifier = Modifier.padding(top = 8.dp)
                )
            }

            Row(
                Modifier
                    .fillMaxWidth()
                    .appleCard(shape = RoundedCornerShape(20.dp), onClick = onOpenStars)
                    .padding(16.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(Icons.Outlined.StarBorder, contentDescription = null, tint = Primary)
                Spacer(Modifier.width(12.dp))
                Column(Modifier.weight(1f)) {
                    Text("星标摘录", fontSize = 15.sp, fontWeight = FontWeight.SemiBold, color = TextMain)
                    Text("三个模块里标了星的重要内容都汇总在这", fontSize = 11.sp, color = TextSub)
                }
                Text("${stars.size}", fontSize = 13.sp, fontWeight = FontWeight.SemiBold, color = Primary)
            }
            Spacer(Modifier.height(14.dp))
            EmptyClassroomCard(
                onClick = onOpenEmptyClassroom,
                title = "教务系统空闲教室",
                subtitle = "汇总各校空闲教室查询"
            )
            Spacer(Modifier.height(24.dp))
        }
        PlanHeader(remaining = remaining, today = today)
    }

    editingTodo?.let { todo ->
        TodoEditDialog(
            todo = todo,
            onDismiss = { editingTodo = null },
            onSave = { updated ->
                scope.launch { AppGraph.planRepo.updateTodo(updated) }
                editingTodo = null
            }
        )
    }
}

@Composable
private fun PlanHeader(remaining: Int, today: LocalDate) {
    Box(
        Modifier
            .fillMaxWidth()
            .padding(horizontal = 12.dp, vertical = 8.dp)
            .height(96.dp)
            .glassSurface(
                shape = RoundedCornerShape(26.dp),
                tint = GlassOverlay,
                blur = false
            )
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null
            ) {}
            .padding(horizontal = 16.dp)
    ) {
        Column(Modifier.align(Alignment.CenterStart)) {
            Text("今天", fontSize = 30.sp, fontWeight = FontWeight.Bold, color = TextMain)
            Spacer(Modifier.height(3.dp))
            Text(
                "${WeekCalculator.fullDateLabel(today)} · ${WeekCalculator.dayLabelWithWeek(today.dayOfWeek.value)} · 还剩 $remaining 项待办",
                fontSize = 12.sp,
                color = TextSub,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
private fun PlanCard(
    title: String,
    starCount: Int,
    onOpenAll: () -> Unit,
    onStar: () -> Unit,
    content: @Composable () -> Unit
) {
    Column(
        Modifier
            .fillMaxWidth()
            .appleCard(shape = RoundedCornerShape(24.dp))
            .padding(18.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(title, fontSize = 17.sp, fontWeight = FontWeight.Bold, color = TextMain)
            Spacer(Modifier.weight(1f))
            Row(
                Modifier
                    .clip(RoundedCornerShape(12.dp))
                    .clickable(onClick = onStar)
                    .padding(horizontal = 6.dp, vertical = 3.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(Icons.Outlined.StarBorder, contentDescription = "星标", tint = TextSub, modifier = Modifier.size(16.dp))
                if (starCount > 0) Text(" $starCount", fontSize = 11.sp, color = TextSub)
            }
            Spacer(Modifier.width(4.dp))
            PillAction(text = "全部", onClick = onOpenAll)
        }
        Spacer(Modifier.height(6.dp))
        content()
    }
    Spacer(Modifier.height(14.dp))
}

@Composable
fun TodoScreen(onBack: () -> Unit) {
    val scope = rememberCoroutineScope()
    val context = androidx.compose.ui.platform.LocalContext.current
    val all by AppGraph.planRepo.allTodos().collectAsStateWithLifecycle(emptyList())
    val stars by AppGraph.planRepo.stars().collectAsStateWithLifecycle(emptyList())
    var input by remember { mutableStateOf("") }
    var addDate by remember { mutableStateOf(LocalDate.now()) }
    var editingTodo by remember { mutableStateOf<TodoEntity?>(null) }
    val today = LocalDate.now()

    fun pickAddDate() {
        DatePickerDialog(
            context,
            { _, year, month, day -> addDate = LocalDate.of(year, month + 1, day) },
            addDate.year,
            addDate.monthValue - 1,
            addDate.dayOfMonth
        ).show()
    }

    Column(Modifier.fillMaxSize()) {
        SimpleTopBar(title = "每日计划", onBack = onBack)
        Row(
            Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text("添加日期", fontSize = 11.sp, color = TextSub)
            Spacer(Modifier.width(8.dp))
            Box(
                Modifier
                    .glassSurface(shape = RoundedCornerShape(12.dp), tint = GlassFill, blur = false)
                    .clickable(onClick = ::pickAddDate)
                    .padding(horizontal = 12.dp, vertical = 6.dp)
            ) {
                Text(todoDateLabel(addDate, today), fontSize = 12.sp, fontWeight = FontWeight.SemiBold, color = Primary)
            }
        }
        Row(
            Modifier.padding(horizontal = 16.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            AppleTextField(
                value = input,
                onValueChange = { input = it },
                placeholder = { Text("添加到 ${todoDateLabel(addDate, today)} 的计划…", fontSize = 12.sp) },
                singleLine = true,
                modifier = Modifier.weight(1f)
            )
            Spacer(Modifier.width(10.dp))
            CircleAction(onClick = {
                if (input.isNotBlank()) {
                    val targetDate = addDate
                    val content = input.trim()
                    scope.launch {
                        AppGraph.planRepo.addTodo(content, targetDate, null)
                        input = ""
                    }
                }
            }) {
                Icon(Icons.Filled.Add, contentDescription = "添加", tint = androidx.compose.ui.graphics.Color.White, modifier = Modifier.size(20.dp))
            }
        }
        Column(Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(horizontal = 16.dp)) {
            val grouped = all.groupBy { it.dateEpochDay }.toSortedMap(compareByDescending { it })
            if (grouped.isEmpty()) {
                Spacer(Modifier.height(60.dp))
                EmptyView("还没有待办", Modifier.fillMaxWidth())
            }
            grouped.forEach { (epochDay, todos) ->
                val date = LocalDate.ofEpochDay(epochDay)
                Text(
                    todoDateLabel(date, today),
                    fontSize = 12.sp,
                    color = TextSub,
                    modifier = Modifier.padding(vertical = 8.dp)
                )
                todos.forEach { todo ->
                    Row(
                        Modifier
                            .fillMaxWidth()
                            .appleCard(shape = RoundedCornerShape(18.dp))
                            .padding(horizontal = 6.dp, vertical = 2.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        AppleCheck(
                            checked = todo.done,
                            onCheckedChange = {
                                scope.launch { AppGraph.planRepo.toggleTodo(todo) }
                            }
                        )
                        Column(
                            Modifier
                                .weight(1f)
                                .clickable { editingTodo = todo }
                                .padding(vertical = 4.dp)
                        ) {
                            Text(
                                todo.content,
                                fontSize = 13.sp,
                                color = if (todo.done) TextSub else TextMain,
                                textDecoration = if (todo.done) TextDecoration.LineThrough else TextDecoration.None
                            )
                            Text(
                                todoDateLabel(LocalDate.ofEpochDay(todo.dateEpochDay), today),
                                fontSize = 9.sp,
                                color = TextSub
                            )
                            if (todo.carriedOver) {
                                Text("顺延", fontSize = 9.sp, color = Warn)
                            }
                        }
                        IconButton(onClick = { editingTodo = todo }) {
                            Icon(Icons.Filled.Edit, contentDescription = "修改计划", tint = TextSub, modifier = Modifier.size(17.dp))
                        }
                        IconButton(onClick = { scope.launch { AppGraph.planRepo.toggleStar("todo", todo.id) } }) {
                            val starred = stars.any { it.type == "todo" && it.targetId == todo.id }
                            Icon(
                                if (starred) Icons.Filled.Star else Icons.Outlined.StarBorder,
                                contentDescription = "星标",
                                tint = if (starred) Primary else TextSub,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                        IconButton(onClick = { scope.launch { AppGraph.planRepo.deleteTodo(todo.id) } }) {
                            Icon(Icons.Filled.Delete, contentDescription = "删除", tint = TextSub, modifier = Modifier.size(18.dp))
                        }
                    }
                    Spacer(Modifier.height(6.dp))
                }
            }
            Spacer(Modifier.height(30.dp))
        }
    }

    editingTodo?.let { todo ->
        TodoEditDialog(
            todo = todo,
            onDismiss = { editingTodo = null },
            onSave = { updated ->
                scope.launch { AppGraph.planRepo.updateTodo(updated) }
                editingTodo = null
            }
        )
    }
}

private fun todoDateLabel(date: LocalDate, today: LocalDate): String = when (date) {
    today -> "今天"
    today.plusDays(1) -> "明天"
    today.minusDays(1) -> "昨天"
    else -> WeekCalculator.dateLabel(date)
}

@Composable
private fun TodoEditDialog(
    todo: TodoEntity,
    onDismiss: () -> Unit,
    onSave: (TodoEntity) -> Unit
) {
    val context = androidx.compose.ui.platform.LocalContext.current
    var content by remember(todo.id) { mutableStateOf(todo.content) }
    var date by remember(todo.id) { mutableStateOf(LocalDate.ofEpochDay(todo.dateEpochDay)) }

    fun pickDate() {
        DatePickerDialog(
            context,
            { _, year, month, day -> date = LocalDate.of(year, month + 1, day) },
            date.year,
            date.monthValue - 1,
            date.dayOfMonth
        ).show()
    }

    AppleDialog(onDismiss = onDismiss) {
        Text("修改计划", style = androidx.compose.material3.MaterialTheme.typography.titleLarge, color = TextMain)
        Spacer(Modifier.height(14.dp))
        AppleTextField(
            value = content,
            onValueChange = { content = it },
            label = { Text("计划内容") },
            singleLine = false,
            minLines = 3,
            modifier = Modifier.fillMaxWidth()
        )
        Spacer(Modifier.height(10.dp))
        Row(
            Modifier
                .fillMaxWidth()
                .glassSurface(shape = RoundedCornerShape(14.dp), tint = GlassFill, blur = false)
                .clickable(onClick = ::pickDate)
                .padding(horizontal = 14.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text("日期", fontSize = 12.sp, color = TextSub, modifier = Modifier.weight(1f))
            Text(WeekCalculator.dateLabel(date), fontSize = 13.sp, fontWeight = FontWeight.SemiBold, color = Primary)
        }
        Spacer(Modifier.height(20.dp))
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            AppleSecondaryButton(
                text = "取消",
                onClick = onDismiss,
                modifier = Modifier.weight(1f)
            )
            ApplePrimaryButton(
                text = "保存",
                onClick = {
                    if (content.isNotBlank()) {
                        onSave(
                            todo.copy(
                                content = content.trim(),
                                dateEpochDay = date.toEpochDay()
                            )
                        )
                    }
                },
                enabled = content.isNotBlank(),
                modifier = Modifier.weight(1f)
            )
        }
    }
}

@Composable
fun WorkoutDetailScreen(onBack: () -> Unit) {
    val scope = rememberCoroutineScope()
    val context = androidx.compose.ui.platform.LocalContext.current
    val days by AppGraph.planRepo.workoutDays().collectAsStateWithLifecycle(emptyList())
    val exercises by AppGraph.planRepo.exercises().collectAsStateWithLifecycle(emptyList())
    val records by AppGraph.planRepo.records().collectAsStateWithLifecycle(emptyList())
    val stars by AppGraph.planRepo.stars().collectAsStateWithLifecycle(emptyList())
    var selectedDay by remember { mutableStateOf(LocalDate.now().dayOfWeek.value) }
    var bodyPartDialog by remember { mutableStateOf(false) }
    var exerciseDialog by remember { mutableStateOf(false) }
    var editingExerciseId by remember { mutableStateOf<String?>(null) }

    val dayConfig = days.firstOrNull { it.dayOfWeek == selectedDay }
    val dayExercises = exercises.filter { it.dayOfWeek == selectedDay }

    Column(Modifier.fillMaxSize()) {
        SimpleTopBar(title = "健身计划", onBack = onBack)
        Column(Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(horizontal = 16.dp)) {
            Row(
                Modifier
                    .fillMaxWidth()
                    .glassSurface(shape = RoundedCornerShape(20.dp), tint = GlassFill, blur = false)
                    .padding(4.dp),
                horizontalArrangement = Arrangement.spacedBy(3.dp)
            ) {
                (1..7).forEach { day ->
                    val selected = day == selectedDay
                    Box(
                        Modifier
                            .weight(1f)
                            .height(48.dp)
                            .clip(RoundedCornerShape(16.dp))
                            .background(if (selected) Primary else androidx.compose.ui.graphics.Color.Transparent)
                            .clickable { selectedDay = day },
                        contentAlignment = Alignment.Center
                    ) {
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            Text(
                                WeekCalculator.dayLabel(day),
                                fontSize = 12.sp,
                                color = if (selected) androidx.compose.ui.graphics.Color.White else TextMain
                            )
                            val enabled = days.firstOrNull { it.dayOfWeek == day }?.enabled == true
                            if (enabled) {
                                Box(
                                    Modifier
                                        .padding(top = 2.dp)
                                        .size(4.dp)
                                        .clip(CircleShape)
                                        .background(if (selected) androidx.compose.ui.graphics.Color.White else Primary)
                                )
                            }
                        }
                    }
                }
            }
            Spacer(Modifier.height(14.dp))
            Row(
                Modifier
                    .fillMaxWidth()
                    .appleCard(shape = RoundedCornerShape(20.dp), onClick = { bodyPartDialog = true })
                    .padding(16.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(Modifier.weight(1f)) {
                    Text("训练部位", fontSize = 11.sp, color = TextSub)
                    Spacer(Modifier.height(3.dp))
                    Text(
                        if (dayConfig?.enabled == true && !dayConfig.bodyPart.isBlank()) dayConfig.bodyPart else "今天休息",
                        fontSize = 16.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = TextMain
                    )
                }
                PillAction(text = "修改", onClick = { bodyPartDialog = true })
            }
            Spacer(Modifier.height(12.dp))
            Text("动作", fontSize = 13.sp, color = TextSub)
            Spacer(Modifier.height(6.dp))
            dayExercises.forEach { exercise ->
                Row(
                    Modifier
                        .fillMaxWidth()
                        .appleCard(shape = RoundedCornerShape(18.dp))
                        .padding(horizontal = 14.dp, vertical = 12.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(Modifier.weight(1f)) {
                        Text(exercise.name, fontSize = 14.sp, fontWeight = FontWeight.SemiBold, color = TextMain)
                        Text(
                            "${exercise.sets} 组 × ${exercise.reps} 次 × ${exercise.weight} kg",
                            fontSize = 11.sp,
                            color = TextSub
                        )
                    }
                    IconButton(onClick = { scope.launch { AppGraph.planRepo.toggleStar("exercise", exercise.id) } }) {
                        val starred = stars.any { it.type == "exercise" && it.targetId == exercise.id }
                        Icon(
                            if (starred) Icons.Filled.Star else Icons.Outlined.StarBorder,
                            contentDescription = "星标",
                            tint = if (starred) Primary else TextSub,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                    Box(
                        Modifier
                            .glassSurface(shape = RoundedCornerShape(10.dp), tint = GlassFill, blur = false)
                            .clickable {
                                editingExerciseId = exercise.id
                                exerciseDialog = true
                            }
                            .padding(horizontal = 9.dp, vertical = 6.dp)
                    ) {
                        Text("修改", fontSize = 11.sp, color = Primary, fontWeight = FontWeight.SemiBold)
                    }
                    IconButton(onClick = {
                        scope.launch { AppGraph.planRepo.deleteExercise(exercise.id) }
                    }) {
                        Icon(Icons.Filled.Delete, contentDescription = "删除", tint = TextSub, modifier = Modifier.size(18.dp))
                    }
                }
                Spacer(Modifier.height(8.dp))
            }
            PillAction(
                text = "添加动作",
                onClick = {
                    editingExerciseId = null
                    exerciseDialog = true
                },
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 4.dp)
            )
            Spacer(Modifier.height(14.dp))
            ApplePrimaryButton(
                text = "完成今天的训练",
                onClick = {
                    scope.launch {
                        AppGraph.planRepo.completeTraining(LocalDate.now())
                        Toast.makeText(context, "已记录训练", Toast.LENGTH_SHORT).show()
                    }
                },
                modifier = Modifier.fillMaxWidth()
            )
            Spacer(Modifier.height(16.dp))
            val monthStart = LocalDate.now().withDayOfMonth(1)
            val monthRecords = records.filter {
                LocalDate.ofEpochDay(it.dateEpochDay) >= monthStart && it.completed
            }
            Row(
                Modifier
                    .fillMaxWidth()
                    .appleCard(shape = RoundedCornerShape(20.dp))
                    .padding(16.dp)
            ) {
                Column(Modifier.weight(1f)) {
                    Text("本月训练", fontSize = 11.sp, color = TextSub)
                    Text("${monthRecords.size} 次", fontSize = 20.sp, fontWeight = FontWeight.Bold, color = TextMain)
                }
                Column(Modifier.weight(1f)) {
                    Text("累计容量", fontSize = 11.sp, color = TextSub)
                    Text("${monthRecords.sumOf { it.totalVolume }.toInt()} kg", fontSize = 20.sp, fontWeight = FontWeight.Bold, color = TextMain)
                }
            }
            Spacer(Modifier.height(30.dp))
        }
    }

    if (bodyPartDialog) {
        BodyPartDialog(
            initial = dayConfig?.bodyPart ?: "",
            onDismiss = { bodyPartDialog = false },
            onConfirm = { part ->
                scope.launch {
                    AppGraph.planRepo.setWorkoutDay(selectedDay, part, part.isNotBlank())
                }
                bodyPartDialog = false
            }
        )
    }

    if (exerciseDialog) {
        val editing = exercises.firstOrNull { it.id == editingExerciseId }
        ExerciseDialog(
            initial = editing,
            onDismiss = { exerciseDialog = false },
            onConfirm = { name, sets, reps, weight ->
                scope.launch {
                    AppGraph.planRepo.saveExercise(
                        com.diing.helper.data.db.ExerciseEntity(
                            id = editing?.id ?: java.util.UUID.randomUUID().toString(),
                            dayOfWeek = selectedDay,
                            name = name,
                            sets = sets,
                            reps = reps,
                            weight = weight,
                            orderIndex = editing?.orderIndex ?: (dayExercises.maxOfOrNull { it.orderIndex } ?: -1) + 1
                        )
                    )
                }
                exerciseDialog = false
            }
        )
    }
}

@Composable
fun WorkoutOverviewScreen(onBack: () -> Unit, onEditPlan: () -> Unit) {
    val records by AppGraph.planRepo.records().collectAsStateWithLifecycle(emptyList())
    val today = LocalDate.now()
    val sessions = remember(records) { WorkoutHistory.sessions(records) }
    val month = remember(sessions, today) { WorkoutHistory.currentMonth(sessions, today) }
    val history = remember(sessions, today) { WorkoutHistory.history(sessions, today) }
    var expanded by remember { mutableStateOf<Set<Long>>(emptySet()) }

    fun toggle(date: LocalDate) {
        val key = date.toEpochDay()
        expanded = if (key in expanded) expanded - key else expanded + key
    }

    Column(Modifier.fillMaxSize()) {
        SimpleTopBar(
            title = "健身计划",
            onBack = onBack,
            actions = {
                PillAction(text = "编辑周计划", onClick = onEditPlan)
            }
        )
        Column(
            Modifier
                .weight(1f)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp)
        ) {
            Spacer(Modifier.height(4.dp))
            Text("历史健身计划", fontSize = 14.sp, fontWeight = FontWeight.SemiBold, color = TextMain)
            Text("本月之前的训练记录", fontSize = 10.sp, color = TextSub)
            Spacer(Modifier.height(8.dp))
            if (history.isEmpty()) {
                WorkoutEmptyCard("本月之前还没有训练记录")
            } else {
                history.groupBy { YearMonth.from(it.date) }
                    .toSortedMap(compareByDescending { it })
                    .forEach { (monthKey, monthSessions) ->
                        WorkoutHistoryMonthCard(
                            month = monthKey,
                            sessions = monthSessions,
                            expanded = expanded,
                            onToggle = ::toggle
                        )
                        Spacer(Modifier.height(10.dp))
                    }
            }

            Spacer(Modifier.height(16.dp))
            Text("当月健身动作汇总", fontSize = 14.sp, fontWeight = FontWeight.SemiBold, color = TextMain)
            Spacer(Modifier.height(8.dp))
            WorkoutMonthSummaryCard(month)
            Spacer(Modifier.height(10.dp))
            if (month.sessions.isEmpty()) {
                WorkoutEmptyCard("本月还没有训练记录")
            } else {
                month.sessions.forEach { session ->
                    WorkoutSessionCard(session)
                    Spacer(Modifier.height(8.dp))
                }
            }
            Spacer(Modifier.height(18.dp))
            PillAction(
                text = "编辑每周训练计划",
                onClick = onEditPlan,
                modifier = Modifier.fillMaxWidth()
            )
            Spacer(Modifier.height(30.dp))
        }
    }
}

@Composable
private fun WorkoutEmptyCard(text: String) {
    Box(
        Modifier
            .fillMaxWidth()
            .appleCard(shape = RoundedCornerShape(19.dp))
            .padding(vertical = 24.dp),
        contentAlignment = Alignment.Center
    ) {
        Text(text, fontSize = 12.sp, color = TextSub)
    }
}

@Composable
private fun WorkoutHistoryMonthCard(
    month: YearMonth,
    sessions: List<WorkoutSession>,
    expanded: Set<Long>,
    onToggle: (LocalDate) -> Unit
) {
    Column(
        Modifier
            .fillMaxWidth()
            .appleCard(shape = RoundedCornerShape(20.dp))
            .padding(14.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text("${month.year}年${month.monthValue}月", fontSize = 14.sp, fontWeight = FontWeight.SemiBold, color = TextMain)
            Spacer(Modifier.weight(1f))
            Text(
                "${sessions.size} 次 · ${formatVolume(sessions.sumOf { it.totalVolume })} kg",
                fontSize = 11.sp,
                color = TextSub
            )
        }
        Spacer(Modifier.height(6.dp))
        sessions.forEachIndexed { index, session ->
            Row(
                Modifier
                    .fillMaxWidth()
                    .clickable { onToggle(session.date) }
                    .padding(vertical = 7.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(Modifier.weight(1f)) {
                    Text(
                        "${session.date.monthValue}/${session.date.dayOfMonth} ${WeekCalculator.dayLabel(session.date.dayOfWeek.value)} · ${session.bodyPart}",
                        fontSize = 12.sp,
                        color = TextMain
                    )
                    Text(
                        "${session.actionCount} 个动作 · ${formatVolume(session.totalVolume)} kg",
                        fontSize = 10.sp,
                        color = TextSub
                    )
                }
                Text(
                    if (session.date.toEpochDay() in expanded) "收起" else "展开",
                    fontSize = 11.sp,
                    color = Primary
                )
            }
            if (session.date.toEpochDay() in expanded) {
                WorkoutActionList(session.actions)
            }
            if (index != sessions.lastIndex) {
                HorizontalDivider(color = Divider, modifier = Modifier.padding(vertical = 2.dp))
            }
        }
    }
}

@Composable
private fun WorkoutMonthSummaryCard(month: WorkoutMonthSummary) {
    Column(
        Modifier
            .fillMaxWidth()
            .appleCard(shape = RoundedCornerShape(22.dp))
            .padding(16.dp)
    ) {
        Row(Modifier.fillMaxWidth()) {
            WorkoutStat("训练次数", "${month.sessions.size} 次", Modifier.weight(1f))
            WorkoutStat("总容量", "${formatVolume(month.totalVolume)} kg", Modifier.weight(1f))
        }
        Spacer(Modifier.height(12.dp))
        Row(Modifier.fillMaxWidth()) {
            WorkoutStat("动作数", "${month.totalActions} 个", Modifier.weight(1f))
            WorkoutStat("总组数", "${month.totalSets} 组", Modifier.weight(1f))
            WorkoutStat("总次数", "${month.totalReps} 次", Modifier.weight(1f))
        }
    }
}

@Composable
private fun WorkoutStat(label: String, value: String, modifier: Modifier = Modifier) {
    Column(modifier) {
        Text(label, fontSize = 10.sp, color = TextSub)
        Text(value, fontSize = 15.sp, fontWeight = FontWeight.SemiBold, color = TextMain)
    }
}

@Composable
private fun WorkoutSessionCard(session: WorkoutSession) {
    Column(
        Modifier
            .fillMaxWidth()
            .appleCard(shape = RoundedCornerShape(19.dp))
            .padding(14.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text(
                    "${session.date.monthValue}/${session.date.dayOfMonth} ${WeekCalculator.dayLabel(session.date.dayOfWeek.value)} · ${session.bodyPart}",
                    fontSize = 13.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = TextMain
                )
                Text(
                    "${session.actionCount} 个动作 · ${formatVolume(session.totalVolume)} kg",
                    fontSize = 10.sp,
                    color = TextSub
                )
            }
            Text("${session.totalSets} 组 · ${session.totalReps} 次", fontSize = 11.sp, color = TextSub)
        }
        Spacer(Modifier.height(6.dp))
        WorkoutActionList(session.actions)
    }
}

@Composable
private fun WorkoutActionList(actions: List<WorkoutActionSnapshot>) {
    if (actions.isEmpty()) {
        Text("这次训练没有动作快照", fontSize = 10.sp, color = TextSub, modifier = Modifier.padding(vertical = 4.dp))
        return
    }
    actions.forEach { action ->
        Row(
            Modifier.fillMaxWidth().padding(vertical = 3.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text("• ${action.name}", fontSize = 11.sp, color = TextMain, modifier = Modifier.weight(1f))
            Text(
                buildString {
                    append("${action.sets} 组 × ${action.reps} 次")
                    if (action.weight > 0) append(" · ${formatWeight(action.weight)} kg")
                },
                fontSize = 10.sp,
                color = TextSub
            )
        }
    }
}

private fun formatVolume(value: Double): String =
    if (value % 1.0 == 0.0) value.toLong().toString() else "%.1f".format(value)

private fun formatWeight(value: Double): String =
    if (value % 1.0 == 0.0) value.toLong().toString() else "%.1f".format(value)

@Composable
private fun BodyPartDialog(initial: String, onDismiss: () -> Unit, onConfirm: (String) -> Unit) {
    var value by remember { mutableStateOf(initial) }
    AppleDialog(onDismiss = onDismiss) {
        Text("训练部位", style = androidx.compose.material3.MaterialTheme.typography.titleLarge, color = TextMain)
        Spacer(Modifier.height(14.dp))
        AppleTextField(
            value = value,
            onValueChange = { value = it },
            label = { Text("例如：胸部 / 背部 / 腿部") },
            singleLine = true,
            modifier = Modifier.fillMaxWidth()
        )
        Spacer(Modifier.height(20.dp))
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            AppleSecondaryButton(text = "取消", onClick = onDismiss, modifier = Modifier.weight(1f))
            ApplePrimaryButton(
                text = "确定",
                onClick = { onConfirm(value.trim()) },
                modifier = Modifier.weight(1f)
            )
        }
    }
}

@Composable
private fun ExerciseDialog(
    initial: com.diing.helper.data.db.ExerciseEntity?,
    onDismiss: () -> Unit,
    onConfirm: (String, Int, Int, Double) -> Unit
) {
    var name by remember { mutableStateOf(initial?.name ?: "") }
    var sets by remember { mutableStateOf((initial?.sets ?: 3).toString()) }
    var reps by remember { mutableStateOf((initial?.reps ?: 10).toString()) }
    var weight by remember { mutableStateOf((initial?.weight ?: 0.0).toString()) }
    AppleDialog(onDismiss = onDismiss) {
        Text(
            if (initial == null) "添加动作" else "修改动作",
            style = androidx.compose.material3.MaterialTheme.typography.titleLarge,
            color = TextMain
        )
        Spacer(Modifier.height(14.dp))
        AppleTextField(
            value = name,
            onValueChange = { name = it },
            label = { Text("动作名称") },
            singleLine = true,
            modifier = Modifier.fillMaxWidth()
        )
        Spacer(Modifier.height(9.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(9.dp)) {
            AppleTextField(
                value = sets,
                onValueChange = { sets = it.filter { c -> c.isDigit() } },
                label = { Text("组数") },
                singleLine = true,
                modifier = Modifier.weight(1f)
            )
            AppleTextField(
                value = reps,
                onValueChange = { reps = it.filter { c -> c.isDigit() } },
                label = { Text("次数") },
                singleLine = true,
                modifier = Modifier.weight(1f)
            )
        }
        Spacer(Modifier.height(9.dp))
        AppleTextField(
            value = weight,
            onValueChange = { weight = it.filter { c -> c.isDigit() || c == '.' } },
            label = { Text("重量 kg") },
            singleLine = true,
            keyboardOptions = KeyboardOptions.Default,
            modifier = Modifier.fillMaxWidth()
        )
        Spacer(Modifier.height(20.dp))
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            AppleSecondaryButton(text = "取消", onClick = onDismiss, modifier = Modifier.weight(1f))
            ApplePrimaryButton(
                text = "保存",
                onClick = {
                    if (name.isNotBlank()) {
                        onConfirm(
                            name.trim(),
                            sets.toIntOrNull() ?: 3,
                            reps.toIntOrNull() ?: 10,
                            weight.toDoubleOrNull() ?: 0.0
                        )
                    }
                },
                enabled = name.isNotBlank(),
                modifier = Modifier.weight(1f)
            )
        }
    }
}

@Composable
fun MemoEditScreen(memoId: String?, onBack: () -> Unit) {
    val scope = rememberCoroutineScope()
    val context = androidx.compose.ui.platform.LocalContext.current
    val stars by AppGraph.planRepo.stars().collectAsStateWithLifecycle(emptyList())
    var content by remember { mutableStateOf("") }
    var tagsText by remember { mutableStateOf("") }
    var loaded by remember { mutableStateOf(memoId.isNullOrEmpty()) }
    var currentId by remember { mutableStateOf(memoId?.takeIf { it.isNotEmpty() }) }

    LaunchedEffect(memoId) {
        if (!memoId.isNullOrEmpty()) {
            val memo = AppGraph.planRepo.getMemo(memoId)
            if (memo != null) {
                content = memo.content
                tagsText = memo.tags.joinToString(" ")
                currentId = memo.id
            }
            loaded = true
        }
    }

    suspend fun save() {
        if (content.isBlank()) return
        currentId = AppGraph.planRepo.saveMemo(
            currentId,
            content.trim(),
            tagsText.split(" ", ",", "，").map { it.trim().removePrefix("#") }.filter { it.isNotBlank() }
        )
    }

    Column(Modifier.fillMaxSize()) {
        SimpleTopBar(
            title = if (currentId == null) "新建备忘" else "编辑备忘",
            onBack = {
                scope.launch { save() }
                onBack()
            },
            actions = {
                currentId?.let { id ->
                    val starred = stars.any { it.type == "memo" && it.targetId == id }
                    GlassIconButton(
                        icon = if (starred) Icons.Filled.Star else Icons.Outlined.StarBorder,
                        contentDescription = "星标",
                        onClick = { scope.launch { AppGraph.planRepo.toggleStar("memo", id) } },
                        tint = if (starred) Primary else TextSub
                    )
                }
                PillAction(text = "保存", onClick = {
                    scope.launch {
                        save()
                        onBack()
                    }
                })
            }
        )
        if (!loaded) return@Column
        Column(Modifier.weight(1f).padding(horizontal = 16.dp)) {
            AppleTextField(
                value = content,
                onValueChange = { content = it },
                placeholder = { Text("随手记一句…") },
                singleLine = false,
                fillHeight = true,
                modifier = Modifier.fillMaxWidth().weight(1f)
            )
            Spacer(Modifier.height(10.dp))
            AppleTextField(
                value = tagsText,
                onValueChange = { tagsText = it },
                label = { Text("标签（空格分隔）") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )
            Spacer(Modifier.height(12.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.CenterVertically) {
                ApplePrimaryButton(
                    text = "转为今日计划",
                    onClick = {
                        scope.launch {
                            save()
                            AppGraph.planRepo.addTodo(content.trim(), LocalDate.now(), null)
                            Toast.makeText(context, "已转为今日待办", Toast.LENGTH_SHORT).show()
                            onBack()
                        }
                    },
                    enabled = content.isNotBlank(),
                    modifier = Modifier.weight(1f)
                )
                if (currentId != null) {
                    Box(
                        Modifier
                            .glassSurface(shape = RoundedCornerShape(14.dp), tint = Warn.copy(alpha = 0.10f), blur = false)
                            .clickable {
                                scope.launch {
                                    currentId?.let { AppGraph.planRepo.deleteMemo(it) }
                                    onBack()
                                }
                            }
                            .padding(horizontal = 16.dp, vertical = 13.dp)
                    ) {
                        Text("删除", color = Warn, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
                    }
                }
            }
            Spacer(Modifier.height(24.dp))
        }
    }
}

@Composable
fun MemoListScreen(onBack: () -> Unit, onOpenMemo: (String) -> Unit) {
    val memos by AppGraph.planRepo.memos().collectAsStateWithLifecycle(emptyList())
    var query by remember { mutableStateOf("") }
    val filtered = memos.filter { memo ->
        query.isBlank() ||
            memo.content.contains(query, ignoreCase = true) ||
            memo.tags.any { it.contains(query, ignoreCase = true) }
    }

    Column(Modifier.fillMaxSize()) {
        SimpleTopBar(
            title = "备忘录",
            onBack = onBack,
            actions = {
                PillAction(text = "新建", onClick = { onOpenMemo("") })
            }
        )
        AppleTextField(
            value = query,
            onValueChange = { query = it },
            placeholder = { Text("搜索内容或标签", fontSize = 12.sp) },
            singleLine = true,
            modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp)
        )
        Spacer(Modifier.height(8.dp))
        if (filtered.isEmpty()) {
            Spacer(Modifier.height(50.dp))
            EmptyView(if (memos.isEmpty()) "还没有备忘" else "没有匹配的备忘", Modifier.fillMaxWidth())
        } else {
            Column(
                Modifier
                    .weight(1f)
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 16.dp)
            ) {
                filtered.forEach { memo ->
                    Column(
                        Modifier
                            .fillMaxWidth()
                            .appleCard(shape = RoundedCornerShape(18.dp), onClick = { onOpenMemo(memo.id) })
                            .padding(14.dp)
                    ) {
                        Text(
                            memo.content,
                            fontSize = 13.sp,
                            color = TextMain,
                            maxLines = 3,
                            overflow = TextOverflow.Ellipsis
                        )
                        Spacer(Modifier.height(4.dp))
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            if (memo.tags.isNotEmpty()) {
                                Text(
                                    memo.tags.joinToString(" ") { "#$it" },
                                    fontSize = 10.sp,
                                    color = Primary,
                                    modifier = Modifier.weight(1f),
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            } else {
                                Spacer(Modifier.weight(1f))
                            }
                            Text(memoDateText(memo.updatedAt), fontSize = 10.sp, color = TextSub)
                        }
                    }
                    Spacer(Modifier.height(8.dp))
                }
            }
        }
    }
}

private fun memoDateText(epochMillis: Long): String {
    val d = java.time.Instant.ofEpochMilli(epochMillis)
        .atZone(java.time.ZoneId.systemDefault())
        .toLocalDate()
    return "${d.monthValue}/${d.dayOfMonth}"
}

@Composable
fun StarScreen(
    onBack: () -> Unit,
    onOpenTodos: () -> Unit,
    onOpenWorkout: () -> Unit,
    onOpenMemo: (String) -> Unit
) {
    val stars by AppGraph.planRepo.stars().collectAsStateWithLifecycle(emptyList())
    val todos by AppGraph.planRepo.allTodos().collectAsStateWithLifecycle(emptyList())
    val memos by AppGraph.planRepo.memos().collectAsStateWithLifecycle(emptyList())
    val exercises by AppGraph.planRepo.exercises().collectAsStateWithLifecycle(emptyList())

    Column(Modifier.fillMaxSize()) {
        SimpleTopBar(title = "星标摘录", onBack = onBack)
        Column(Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(horizontal = 16.dp)) {
            StarGroup("今日计划", stars.filter { it.type == "todo" }.mapNotNull { star ->
                todos.firstOrNull { it.id == star.targetId }?.let { it.content to onOpenTodos }
            })
            StarGroup("健身计划", stars.filter { it.type == "exercise" }.mapNotNull { star ->
                exercises.firstOrNull { it.id == star.targetId }?.let {
                    "${it.name} · ${it.sets}组×${it.reps}次" to onOpenWorkout
                }
            })
            StarGroup("快速备忘录", stars.filter { it.type == "memo" }.mapNotNull { star ->
                memos.firstOrNull { it.id == star.targetId }?.let { memo ->
                    memo.content to { onOpenMemo(memo.id) }
                }
            })
            if (stars.isEmpty()) {
                Spacer(Modifier.height(60.dp))
                EmptyView("还没有星标内容", Modifier.fillMaxWidth())
            }
            Spacer(Modifier.height(30.dp))
        }
    }
}

@Composable
private fun StarGroup(title: String, items: List<Pair<String, () -> Unit>>) {
    if (items.isEmpty()) return
    Text(title, fontSize = 12.sp, color = TextSub, modifier = Modifier.padding(top = 14.dp, bottom = 6.dp))
    items.forEach { (text, onClick) ->
        Row(
            Modifier
                .fillMaxWidth()
                .appleCard(shape = RoundedCornerShape(18.dp), onClick = onClick)
                .padding(14.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(
                Icons.Filled.Star,
                contentDescription = null,
                tint = Primary,
                modifier = Modifier.size(16.dp)
            )
            Spacer(Modifier.width(8.dp))
            Text(text, fontSize = 12.sp, color = TextMain, maxLines = 3, overflow = TextOverflow.Ellipsis)
        }
        Spacer(Modifier.height(6.dp))
    }
}
