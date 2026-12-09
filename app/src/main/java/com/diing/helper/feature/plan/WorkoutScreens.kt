package com.diing.helper.feature.plan

import android.app.DatePickerDialog
import android.widget.Toast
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
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.diing.helper.AppGraph
import com.diing.helper.data.db.WorkoutPlanExerciseEntity
import com.diing.helper.domain.WeekCalculator
import com.diing.helper.domain.WorkoutHistory
import com.diing.helper.domain.WorkoutPlanExercise
import com.diing.helper.domain.WorkoutPlanResolver
import com.diing.helper.ui.AppleDialog
import com.diing.helper.ui.ApplePrimaryButton
import com.diing.helper.ui.AppleSecondaryButton
import com.diing.helper.ui.AppleTextField
import com.diing.helper.ui.CardWhite
import com.diing.helper.ui.Divider
import com.diing.helper.ui.GlassFill
import com.diing.helper.ui.Primary
import com.diing.helper.ui.SimpleTopBar
import com.diing.helper.ui.TextMain
import com.diing.helper.ui.TextSub
import com.diing.helper.ui.appleCard
import com.diing.helper.ui.glassSurface
import kotlinx.coroutines.launch
import java.time.LocalDate
import java.time.YearMonth

private val BODY_PART_OPTIONS = listOf("胸", "背", "肩", "腿", "臀", "手臂", "核心", "有氧", "全身")

@Composable
private fun WorkoutStepButton(text: String, onClick: () -> Unit) {
    Box(
        Modifier
            .size(36.dp)
            .glassSurface(shape = RoundedCornerShape(12.dp), tint = GlassFill, blur = false)
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center
    ) {
        Text(text, fontSize = 20.sp, fontWeight = FontWeight.Medium, color = TextMain)
    }
}

@Composable
private fun WorkoutPillAction(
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
fun WorkoutTodayScreen(
    onBack: () -> Unit,
    onOpenSummary: () -> Unit
) {
    val scope = rememberCoroutineScope()
    val context = androidx.compose.ui.platform.LocalContext.current
    val plans by AppGraph.planRepo.workoutPlans().collectAsStateWithLifecycle(emptyList())
    val planExercises by AppGraph.planRepo.workoutPlanExercises().collectAsStateWithLifecycle(emptyList())
    val weeklyDays by AppGraph.planRepo.workoutDays().collectAsStateWithLifecycle(emptyList())
    val weeklyExercises by AppGraph.planRepo.exercises().collectAsStateWithLifecycle(emptyList())
    val records by AppGraph.planRepo.records().collectAsStateWithLifecycle(emptyList())
    val today = LocalDate.now()
    val workoutDates = remember(plans, planExercises, records) {
        WorkoutPlanResolver.workoutDates(plans, planExercises, records)
    }
    var selectedDate by remember { mutableStateOf(today) }
    val view = WorkoutPlanResolver.resolve(selectedDate, plans, planExercises, weeklyDays, weeklyExercises)
    val completed = records.any { it.dateEpochDay == selectedDate.toEpochDay() && it.completed }

    var bodyPartsDialog by remember { mutableStateOf(false) }
    var exerciseDialog by remember { mutableStateOf(false) }
    var editingExercise by remember { mutableStateOf<WorkoutPlanExercise?>(null) }
    var datePickerVisible by remember { mutableStateOf(false) }

    fun pickDate() {
        datePickerVisible = true
    }

    fun savePlan(
        bodyParts: List<String> = view.bodyParts,
        exercises: List<WorkoutPlanExercise> = view.exercises
    ) {
        val targetDate = selectedDate
        val entities = exercises.mapIndexed { index, exercise ->
            WorkoutPlanExerciseEntity(
                id = if (view.isDateSpecific) exercise.id else java.util.UUID.randomUUID().toString(),
                dateEpochDay = targetDate.toEpochDay(),
                name = exercise.name,
                sets = exercise.sets,
                reps = exercise.reps,
                weight = exercise.weight,
                orderIndex = index
            )
        }
        scope.launch {
            AppGraph.planRepo.saveWorkoutPlan(targetDate, bodyParts, entities)
        }
    }

    Column(Modifier.fillMaxSize()) {
        SimpleTopBar(
            title = if (selectedDate == today) "今天练什么" else "健身计划",
            onBack = onBack,
            actions = {
                WorkoutPillAction(text = "汇总", onClick = onOpenSummary)
            }
        )
        Column(
            Modifier
                .weight(1f)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp)
        ) {
            Spacer(Modifier.height(4.dp))
            Row(
                Modifier
                    .fillMaxWidth()
                    .appleCard(shape = RoundedCornerShape(20.dp), onClick = { pickDate() })
                    .padding(horizontal = 16.dp, vertical = 14.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(Modifier.weight(1f)) {
                    Text(WeekCalculator.fullDateLabel(selectedDate), fontSize = 15.sp, fontWeight = FontWeight.SemiBold, color = TextMain)
                    Text(
                        WeekCalculator.dayLabelWithWeek(selectedDate.dayOfWeek.value) +
                            if (selectedDate == today) " · 今天" else "",
                        fontSize = 10.sp,
                        color = TextSub
                    )
                }
                WorkoutPillAction(text = "切换日期", onClick = { pickDate() })
            }
            Spacer(Modifier.height(12.dp))

            WorkoutBodyPartsCard(
                bodyParts = view.bodyParts,
                onClick = { bodyPartsDialog = true }
            )
            Spacer(Modifier.height(12.dp))

            Text("训练动作", fontSize = 13.sp, fontWeight = FontWeight.SemiBold, color = TextMain)
            Spacer(Modifier.height(6.dp))
            if (view.exercises.isEmpty()) {
                WorkoutEmptyCard(if (selectedDate == today) "今天还没有动作，点下面添加" else "这一天还没有动作，点下面添加")
            } else {
                view.exercises.forEach { exercise ->
                    WorkoutExerciseRow(
                        exercise = exercise,
                        onEdit = {
                            editingExercise = exercise
                            exerciseDialog = true
                        },
                        onDelete = { savePlan(exercises = view.exercises.filter { it.id != exercise.id }) }
                    )
                    Spacer(Modifier.height(8.dp))
                }
            }
            WorkoutPillAction(
                text = "添加动作",
                onClick = {
                    editingExercise = null
                    exerciseDialog = true
                },
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 4.dp)
            )

            Spacer(Modifier.height(14.dp))
            if (!selectedDate.isAfter(today)) {
                ApplePrimaryButton(
                    text = when {
                        completed -> "${WeekCalculator.dateLabel(selectedDate)} 已打卡，再点一次更新记录"
                        selectedDate == today -> "完成今天训练"
                        else -> "完成 ${WeekCalculator.dateLabel(selectedDate)} 训练"
                    },
                    onClick = {
                        scope.launch {
                            AppGraph.planRepo.completeTraining(selectedDate)
                            Toast.makeText(
                                context,
                                "已记录 ${WeekCalculator.dateLabel(selectedDate)} 的训练",
                                Toast.LENGTH_SHORT
                            ).show()
                        }
                    },
                    modifier = Modifier.fillMaxWidth(),
                    enabled = view.hasWorkout
                )
            } else {
                Text(
                    "未来日期只能安排计划，打卡请等到当天。",
                    fontSize = 10.sp,
                    color = TextSub
                )
            }
            Spacer(Modifier.height(30.dp))
        }
    }

    if (bodyPartsDialog) {
        WorkoutBodyPartsDialog(
            initial = view.bodyParts,
            onDismiss = { bodyPartsDialog = false },
            onConfirm = { parts, restDay ->
                savePlan(
                    bodyParts = parts,
                    exercises = if (restDay) emptyList() else view.exercises
                )
                bodyPartsDialog = false
            }
        )
    }
    if (exerciseDialog) {
        WorkoutExerciseDialog(
            initial = editingExercise,
            onDismiss = { exerciseDialog = false },
            onConfirm = { name, sets, reps, weight ->
                val item = WorkoutPlanExercise(
                    id = editingExercise?.id ?: java.util.UUID.randomUUID().toString(),
                    name = name,
                    sets = sets,
                    reps = reps,
                    weight = weight,
                    orderIndex = editingExercise?.orderIndex ?: view.exercises.size
                )
                val next = if (editingExercise == null) {
                    view.exercises + item
                } else {
                    view.exercises.map { if (it.id == item.id) item else it }
                }
                savePlan(exercises = next)
                exerciseDialog = false
            }
        )
    }
    if (datePickerVisible) {
        WorkoutDatePickerDialog(
            selected = selectedDate,
            markedDates = workoutDates,
            onDismiss = { datePickerVisible = false },
            onConfirm = {
                selectedDate = it
                datePickerVisible = false
            }
        )
    }
}

@Composable
private fun WorkoutDatePickerDialog(
    selected: LocalDate,
    markedDates: Set<LocalDate>,
    onDismiss: () -> Unit,
    onConfirm: (LocalDate) -> Unit
) {
    var month by remember { mutableStateOf(YearMonth.from(selected)) }
    var picked by remember { mutableStateOf(selected) }
    val weekdays = listOf("一", "二", "三", "四", "五", "六", "日")

    AppleDialog(onDismiss = onDismiss) {
            Text("选择日期", fontSize = 20.sp, fontWeight = FontWeight.Bold, color = TextMain)
            Text(
                "有圆点的日期已设置过计划或已打卡",
                fontSize = 10.sp,
                color = TextSub,
                modifier = Modifier.padding(top = 3.dp)
            )
            Spacer(Modifier.height(8.dp))
            Row(
                Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                WorkoutStepButton(text = "‹") { month = month.minusMonths(1) }
                Text(
                    "${month.year}年${month.monthValue}月",
                    modifier = Modifier.weight(1f),
                    textAlign = TextAlign.Center,
                    fontSize = 15.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = TextMain
                )
                WorkoutStepButton(text = "›") { month = month.plusMonths(1) }
            }
            Row(Modifier.fillMaxWidth()) {
                weekdays.forEach {
                    Text(
                        it,
                        modifier = Modifier.weight(1f),
                        textAlign = TextAlign.Center,
                        fontSize = 11.sp,
                        color = TextSub
                    )
                }
            }
            Spacer(Modifier.height(4.dp))
            val firstDay = month.atDay(1)
            val offset = firstDay.dayOfWeek.value - 1
            val cells = buildList<LocalDate?> {
                repeat(offset) { add(null) }
                for (day in 1..month.lengthOfMonth()) add(month.atDay(day))
            }
            cells.chunked(7).forEach { week ->
                Row(Modifier.fillMaxWidth()) {
                    repeat(7) { index ->
                        val date = week.getOrNull(index)
                        Box(
                            Modifier.weight(1f).height(42.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            if (date != null) {
                                val isPicked = date == picked
                                val isMarked = date in markedDates
                                Box(
                                    Modifier
                                        .size(34.dp)
                                        .clip(CircleShape)
                                        .background(
                                            when {
                                                isPicked -> Primary
                                                isMarked -> Primary.copy(alpha = 0.16f)
                                                else -> Color.Transparent
                                            }
                                        )
                                        .then(
                                            if (date == LocalDate.now() && !isPicked) {
                                                Modifier.border(1.dp, Primary.copy(alpha = 0.45f), CircleShape)
                                            } else {
                                                Modifier
                                            }
                                        )
                                        .clickable { picked = date },
                                    contentAlignment = Alignment.Center
                                ) {
                                    Text(
                                        "${date.dayOfMonth}",
                                        fontSize = 13.sp,
                                        fontWeight = if (isPicked || isMarked) FontWeight.SemiBold else FontWeight.Normal,
                                        color = if (isPicked) Color.White else TextMain
                                    )
                                    if (isMarked && !isPicked) {
                                        Box(
                                            Modifier
                                                .align(Alignment.BottomCenter)
                                                .padding(bottom = 3.dp)
                                                .size(4.dp)
                                                .clip(CircleShape)
                                                .background(Primary)
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
            Spacer(Modifier.height(14.dp))
            Row(
                Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                AppleSecondaryButton(text = "取消", onClick = onDismiss, modifier = Modifier.weight(1f))
                ApplePrimaryButton(
                    text = "确定",
                    onClick = { onConfirm(picked) },
                    modifier = Modifier.weight(1f)
                )
            }
    }
}

@Composable
fun WorkoutPlanEditorScreen(
    onBack: () -> Unit,
    onOpenSummary: () -> Unit
) {
    val scope = rememberCoroutineScope()
    val context = androidx.compose.ui.platform.LocalContext.current
    val plans by AppGraph.planRepo.workoutPlans().collectAsStateWithLifecycle(emptyList())
    val planExercises by AppGraph.planRepo.workoutPlanExercises().collectAsStateWithLifecycle(emptyList())
    val weeklyDays by AppGraph.planRepo.workoutDays().collectAsStateWithLifecycle(emptyList())
    val weeklyExercises by AppGraph.planRepo.exercises().collectAsStateWithLifecycle(emptyList())
    val today = LocalDate.now()
    var selectedDate by remember { mutableStateOf(today) }
    val view = WorkoutPlanResolver.resolve(selectedDate, plans, planExercises, weeklyDays, weeklyExercises)

    var bodyPartsDialog by remember { mutableStateOf(false) }
    var exerciseDialog by remember { mutableStateOf(false) }
    var editingExercise by remember { mutableStateOf<WorkoutPlanExercise?>(null) }

    fun pickDate() {
        DatePickerDialog(
            context,
            { _, year, month, day -> selectedDate = LocalDate.of(year, month + 1, day) },
            selectedDate.year,
            selectedDate.monthValue - 1,
            selectedDate.dayOfMonth
        ).show()
    }

    fun savePlan(
        bodyParts: List<String> = view.bodyParts,
        exercises: List<WorkoutPlanExercise> = view.exercises
    ) {
        val targetDate = selectedDate
        val entities = exercises.mapIndexed { index, exercise ->
            WorkoutPlanExerciseEntity(
                id = if (view.isDateSpecific) exercise.id else java.util.UUID.randomUUID().toString(),
                dateEpochDay = targetDate.toEpochDay(),
                name = exercise.name,
                sets = exercise.sets,
                reps = exercise.reps,
                weight = exercise.weight,
                orderIndex = index
            )
        }
        scope.launch {
            AppGraph.planRepo.saveWorkoutPlan(targetDate, bodyParts, entities)
        }
    }

    Column(Modifier.fillMaxSize()) {
        SimpleTopBar(
            title = "编辑健身计划",
            onBack = onBack,
            actions = {
                WorkoutPillAction(text = "汇总", onClick = onOpenSummary)
            }
        )
        Column(
            Modifier
                .weight(1f)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp)
        ) {
            Row(
                Modifier
                    .fillMaxWidth()
                    .appleCard(shape = RoundedCornerShape(20.dp))
                    .padding(horizontal = 8.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                WorkoutStepButton(text = "‹") { selectedDate = selectedDate.minusDays(1) }
                Column(
                    Modifier
                        .weight(1f)
                        .clickable { pickDate() }
                        .padding(vertical = 2.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Text(WeekCalculator.fullDateLabel(selectedDate), fontSize = 14.sp, fontWeight = FontWeight.SemiBold, color = TextMain)
                    Text(
                        WeekCalculator.dayLabelWithWeek(selectedDate.dayOfWeek.value) +
                            if (selectedDate == today) " · 今天" else "",
                        fontSize = 10.sp,
                        color = TextSub
                    )
                }
                WorkoutStepButton(text = "›") { selectedDate = selectedDate.plusDays(1) }
            }
            Row(
                Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.End,
                verticalAlignment = Alignment.CenterVertically
            ) {
                WorkoutPillAction(text = "回到今天", onClick = { selectedDate = today }, modifier = Modifier.padding(top = 8.dp))
            }

            WorkoutBodyPartsCard(
                bodyParts = view.bodyParts,
                onClick = { bodyPartsDialog = true }
            )
            Spacer(Modifier.height(12.dp))
            Text("训练动作", fontSize = 13.sp, fontWeight = FontWeight.SemiBold, color = TextMain)
            Spacer(Modifier.height(6.dp))
            if (view.exercises.isEmpty()) {
                WorkoutEmptyCard("这一天还没有动作")
            } else {
                view.exercises.forEach { exercise ->
                    WorkoutExerciseRow(
                        exercise = exercise,
                        onEdit = {
                            editingExercise = exercise
                            exerciseDialog = true
                        },
                        onDelete = { savePlan(exercises = view.exercises.filter { it.id != exercise.id }) }
                    )
                    Spacer(Modifier.height(8.dp))
                }
            }
            WorkoutPillAction(
                text = "添加动作",
                onClick = {
                    editingExercise = null
                    exerciseDialog = true
                },
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 4.dp)
            )
            Spacer(Modifier.height(8.dp))
            Text(
                "只修改 ${WeekCalculator.dateLabel(selectedDate)} 这一天；其他日期不受影响。",
                fontSize = 10.sp,
                color = TextSub
            )
            Spacer(Modifier.height(30.dp))
        }
    }

    if (bodyPartsDialog) {
        WorkoutBodyPartsDialog(
            initial = view.bodyParts,
            onDismiss = { bodyPartsDialog = false },
            onConfirm = { parts, restDay ->
                savePlan(
                    bodyParts = parts,
                    exercises = if (restDay) emptyList() else view.exercises
                )
                bodyPartsDialog = false
            }
        )
    }
    if (exerciseDialog) {
        WorkoutExerciseDialog(
            initial = editingExercise,
            onDismiss = { exerciseDialog = false },
            onConfirm = { name, sets, reps, weight ->
                val item = WorkoutPlanExercise(
                    id = editingExercise?.id ?: java.util.UUID.randomUUID().toString(),
                    name = name,
                    sets = sets,
                    reps = reps,
                    weight = weight,
                    orderIndex = editingExercise?.orderIndex ?: view.exercises.size
                )
                val next = if (editingExercise == null) {
                    view.exercises + item
                } else {
                    view.exercises.map { if (it.id == item.id) item else it }
                }
                savePlan(exercises = next)
                exerciseDialog = false
            }
        )
    }
}

private data class WorkoutHistoryEntry(
    val date: LocalDate,
    val bodyPart: String,
    val actionCount: Int,
    val totalVolume: Double?,
    val completed: Boolean
)

private fun workoutDateStatus(date: LocalDate, today: LocalDate, completed: Boolean): String = when {
    completed -> "已打卡"
    date.isBefore(today) -> "未打卡"
    date == today -> "待打卡"
    else -> "已安排"
}

@Composable
fun WorkoutSummaryScreen(
    onBack: () -> Unit
) {
    val plans by AppGraph.planRepo.workoutPlans().collectAsStateWithLifecycle(emptyList())
    val planExercises by AppGraph.planRepo.workoutPlanExercises().collectAsStateWithLifecycle(emptyList())
    val records by AppGraph.planRepo.records().collectAsStateWithLifecycle(emptyList())
    val today = LocalDate.now()
    val workoutDates = remember(plans, planExercises, records) {
        WorkoutPlanResolver.workoutDates(plans, planExercises, records)
    }
    val monthCount = WorkoutPlanResolver.countInMonth(workoutDates, today)
    val monthWeeks = remember(workoutDates, today) {
        WorkoutPlanResolver.weeksInMonth(workoutDates, today)
    }
    val completedDates = remember(records) {
        records.filter { it.completed }.map { LocalDate.ofEpochDay(it.dateEpochDay) }.toSet()
    }
    val recordedSessions = remember(records) {
        WorkoutHistory.sessions(records)
    }
    val recordedByDate = remember(recordedSessions) {
        recordedSessions.associateBy { it.date }
    }
    val historyEntries = remember(workoutDates, plans, planExercises, recordedByDate, today) {
        workoutDates
            .filter { !it.isAfter(today) }
            .sorted()
            .map { date ->
                val session = recordedByDate[date]
                if (session != null) {
                    WorkoutHistoryEntry(
                        date = date,
                        bodyPart = session.bodyPart.ifBlank { "训练" },
                        actionCount = session.actionCount,
                        totalVolume = session.totalVolume,
                        completed = true
                    )
                } else {
                    val epochDay = date.toEpochDay()
                    val plan = plans.firstOrNull { it.dateEpochDay == epochDay }
                    val exercises = planExercises.filter { it.dateEpochDay == epochDay }
                    WorkoutHistoryEntry(
                        date = date,
                        bodyPart = plan?.bodyParts?.joinToString("、").orEmpty()
                            .ifBlank { "训练" },
                        actionCount = exercises.size,
                        totalVolume = null,
                        completed = false
                    )
                }
            }
    }

    val monthStart = today.withDayOfMonth(1)
    val monthEnd = today.withDayOfMonth(today.lengthOfMonth())

    Column(Modifier.fillMaxSize()) {
        SimpleTopBar(title = "健身汇总", onBack = onBack)
        Column(
            Modifier
                .weight(1f)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp)
        ) {
            Spacer(Modifier.height(8.dp))
            WorkoutCountCard(
                title = "本月汇总",
                range = "${today.year}年${today.monthValue}月",
                count = monthCount
            )
            Spacer(Modifier.height(12.dp))
            Text(
                "按周统计本月日期，只算有训练安排或已打卡的日期，不重复计算同一天。",
                fontSize = 10.sp,
                color = TextSub
            )
            Spacer(Modifier.height(18.dp))
            Text("本月每周明细", fontSize = 14.sp, fontWeight = FontWeight.SemiBold, color = TextMain)
            Spacer(Modifier.height(8.dp))
            monthWeeks.forEachIndexed { index, week ->
                val labelStart = if (week.start.isBefore(monthStart)) monthStart else week.start
                val labelEnd = if (week.end.isAfter(monthEnd)) monthEnd else week.end
                val isCurrentWeek = !today.isBefore(week.start) && !today.isAfter(week.end)
                Column(
                    Modifier
                        .fillMaxWidth()
                        .appleCard(shape = RoundedCornerShape(19.dp))
                        .padding(horizontal = 14.dp, vertical = 12.dp)
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Column(Modifier.weight(1f)) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Text(
                                    "${WeekCalculator.dateLabel(labelStart)} - ${WeekCalculator.dateLabel(labelEnd)}",
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    color = TextMain
                                )
                                if (isCurrentWeek) {
                                    Text(
                                        "本周",
                                        fontSize = 9.sp,
                                        color = Primary,
                                        modifier = Modifier.padding(start = 6.dp)
                                    )
                                }
                            }
                            Text("本月第${index + 1}周", fontSize = 9.sp, color = TextSub)
                        }
                        Text(
                            "${week.dates.size} 天",
                            fontSize = 12.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = if (week.dates.isEmpty()) TextSub else Primary
                        )
                    }
                    Spacer(Modifier.height(6.dp))
                    if (week.dates.isEmpty()) {
                        Text("无安排", fontSize = 10.sp, color = TextSub)
                    } else {
                        week.dates.forEach { date ->
                            val done = date in completedDates
                            val status = workoutDateStatus(date, today, done)
                            Row(
                                Modifier
                                    .fillMaxWidth()
                                    .padding(vertical = 2.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    "${date.monthValue}/${date.dayOfMonth} " +
                                        WeekCalculator.dayLabelWithWeek(date.dayOfWeek.value),
                                    fontSize = 11.sp,
                                    color = TextMain
                                )
                                Spacer(Modifier.weight(1f))
                                Text(
                                    status,
                                    fontSize = 10.sp,
                                    color = if (done) Primary else TextSub
                                )
                            }
                        }
                    }
                }
                Spacer(Modifier.height(8.dp))
            }
            Spacer(Modifier.height(10.dp))
            Text("历史健身计划", fontSize = 14.sp, fontWeight = FontWeight.SemiBold, color = TextMain)
            Spacer(Modifier.height(8.dp))
            if (historyEntries.isEmpty()) {
                WorkoutEmptyCard("还没有健身计划或打卡记录")
            } else {
                historyEntries.forEach { entry ->
                    Row(
                        Modifier
                            .fillMaxWidth()
                            .appleCard(shape = RoundedCornerShape(18.dp))
                            .padding(horizontal = 14.dp, vertical = 12.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(Modifier.weight(1f)) {
                            Text(
                                "${entry.date.monthValue}/${entry.date.dayOfMonth} " +
                                    WeekCalculator.dayLabelWithWeek(entry.date.dayOfWeek.value) +
                                    " · ${entry.bodyPart}",
                                fontSize = 12.sp,
                                color = TextMain
                            )
                            Text(
                                if (entry.actionCount > 0) {
                                    "${entry.actionCount} 个动作"
                                } else {
                                    "无动作"
                                },
                                fontSize = 10.sp,
                                color = TextSub
                            )
                        }
                        Column(horizontalAlignment = Alignment.End) {
                            Text(
                                workoutDateStatus(entry.date, today, entry.completed),
                                fontSize = 10.sp,
                                color = if (entry.completed) Primary else TextSub
                            )
                            if (entry.completed && entry.totalVolume != null) {
                                Text(
                                    "${formatWorkoutWeight(entry.totalVolume)} kg",
                                    fontSize = 10.sp,
                                    color = TextSub
                                )
                            }
                        }
                    }
                    Spacer(Modifier.height(6.dp))
                }
            }
            Spacer(Modifier.height(30.dp))
        }
    }
}

@Composable
private fun WorkoutCountCard(title: String, range: String, count: Int) {
    Column(
        Modifier
            .fillMaxWidth()
            .appleCard(shape = RoundedCornerShape(24.dp))
            .padding(18.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text(title, fontSize = 15.sp, fontWeight = FontWeight.SemiBold, color = TextMain)
                Text(range, fontSize = 11.sp, color = TextSub)
            }
            Text("$count", fontSize = 36.sp, fontWeight = FontWeight.Bold, color = Primary)
            Text(" 天", fontSize = 12.sp, color = TextSub, modifier = Modifier.padding(top = 14.dp))
        }
    }
}

@Composable
private fun WorkoutBodyPartsCard(bodyParts: List<String>, onClick: () -> Unit) {
    Row(
        Modifier
            .fillMaxWidth()
            .appleCard(shape = RoundedCornerShape(20.dp), onClick = onClick)
            .padding(16.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(Modifier.weight(1f)) {
            Text("训练部位（可多选）", fontSize = 11.sp, color = TextSub)
            Text(
                bodyParts.joinToString("、").ifBlank { "休息日" },
                fontSize = 16.sp,
                fontWeight = FontWeight.SemiBold,
                color = TextMain
            )
        }
        WorkoutPillAction(text = "修改", onClick = onClick)
    }
}

@Composable
private fun WorkoutExerciseRow(
    exercise: WorkoutPlanExercise,
    onEdit: () -> Unit,
    onDelete: () -> Unit
) {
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
                buildString {
                    append("${exercise.sets} 组 × ${exercise.reps} 次")
                    if (exercise.weight > 0) append(" · ${formatWorkoutWeight(exercise.weight)} kg")
                },
                fontSize = 11.sp,
                color = TextSub
            )
        }
        IconButton(onClick = onEdit) {
            Icon(Icons.Filled.Edit, contentDescription = "修改动作", tint = Primary, modifier = Modifier.size(18.dp))
        }
        IconButton(onClick = onDelete) {
            Icon(Icons.Filled.Delete, contentDescription = "删除动作", tint = TextSub, modifier = Modifier.size(18.dp))
        }
    }
}

@Composable
private fun WorkoutEmptyCard(text: String) {
    Box(
        Modifier
            .fillMaxWidth()
            .appleCard(shape = RoundedCornerShape(18.dp))
            .padding(vertical = 22.dp),
        contentAlignment = Alignment.Center
    ) {
        Text(text, fontSize = 12.sp, color = TextSub)
    }
}

@Composable
private fun WorkoutBodyPartsDialog(
    initial: List<String>,
    onDismiss: () -> Unit,
    onConfirm: (List<String>, Boolean) -> Unit
) {
    var selected by remember(initial) { mutableStateOf(initial.toSet()) }
    var restDay by remember(initial) { mutableStateOf(false) }
    var custom by remember { mutableStateOf("") }
    val options = remember(selected) { (BODY_PART_OPTIONS + selected.toList()).distinct() }

    AppleDialog(onDismiss = onDismiss) {
            Column(
                Modifier
                    .heightIn(max = 420.dp)
                    .verticalScroll(rememberScrollState())
            ) {
                Text("训练部位", fontSize = 20.sp, fontWeight = FontWeight.Bold, color = TextMain)
                Spacer(Modifier.height(4.dp))
                Text("可以同时选多个部位", fontSize = 11.sp, color = TextSub)
                Spacer(Modifier.height(12.dp))
                options.chunked(3).forEach { row ->
                    Row(
                        Modifier.fillMaxWidth().padding(vertical = 3.dp),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        row.forEach { part ->
                            val on = part in selected
                            Box(
                                Modifier
                                    .weight(1f)
                                    .clip(RoundedCornerShape(14.dp))
                                    .background(if (on) Primary else GlassFill)
                                    .clickable {
                                        restDay = false
                                        selected = if (on) selected - part else selected + part
                                    }
                                    .padding(vertical = 9.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    part,
                                    fontSize = 12.sp,
                                    fontWeight = if (on) FontWeight.SemiBold else FontWeight.Normal,
                                    color = if (on) Color.White else TextMain
                                )
                            }
                        }
                        repeat(3 - row.size) { Spacer(Modifier.weight(1f)) }
                    }
                }
                Spacer(Modifier.height(12.dp))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    AppleTextField(
                        value = custom,
                        onValueChange = { custom = it },
                        label = { Text("自定义部位", fontSize = 11.sp) },
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                    Spacer(Modifier.width(8.dp))
                    WorkoutPillAction(
                        text = "添加",
                        onClick = {
                            val value = custom.trim()
                            if (value.isNotBlank()) {
                                restDay = false
                                selected = selected + value
                                custom = ""
                            }
                        }
                    )
                }
                if (selected.isNotEmpty() || restDay) {
                    Spacer(Modifier.height(8.dp))
                    Text(
                        "清空，设为休息日",
                        fontSize = 11.sp,
                        color = TextSub,
                        modifier = Modifier
                            .clickable {
                                selected = emptySet()
                                restDay = true
                            }
                            .padding(vertical = 6.dp)
                    )
                }
            }
            Spacer(Modifier.height(16.dp))
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                AppleSecondaryButton(text = "取消", onClick = onDismiss, modifier = Modifier.weight(1f))
                ApplePrimaryButton(
                    text = "保存",
                    onClick = { onConfirm(selected.toList(), restDay) },
                    modifier = Modifier.weight(1f)
                )
            }
    }
}

@Composable
private fun WorkoutExerciseDialog(
    initial: WorkoutPlanExercise?,
    onDismiss: () -> Unit,
    onConfirm: (String, Int, Int, Double) -> Unit
) {
    var name by remember(initial?.id) { mutableStateOf(initial?.name ?: "") }
    var sets by remember(initial?.id) { mutableStateOf((initial?.sets ?: 3).toString()) }
    var reps by remember(initial?.id) { mutableStateOf((initial?.reps ?: 10).toString()) }
    var weight by remember(initial?.id) { mutableStateOf((initial?.weight ?: 0.0).toString()) }

    AppleDialog(onDismiss = onDismiss) {
            Text(
                if (initial == null) "添加动作" else "修改动作",
                fontSize = 20.sp,
                fontWeight = FontWeight.Bold,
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

private fun formatWorkoutWeight(value: Double): String =
    if (value % 1.0 == 0.0) value.toLong().toString() else "%.1f".format(value)
