package com.diing.helper

import android.content.Intent
import android.content.ContentResolver
import android.net.Uri
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CalendarMonth
import androidx.compose.material.icons.filled.Folder
import androidx.compose.material.icons.filled.TaskAlt
import androidx.compose.material.icons.outlined.CalendarMonth
import androidx.compose.material.icons.outlined.Folder
import androidx.compose.material.icons.outlined.TaskAlt
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavType
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import com.diing.helper.data.prefs.AppSettings
import com.diing.helper.widget.WidgetUpdater
import com.diing.helper.feature.importweb.ImportScreen
import com.diing.helper.feature.materials.AlbumSectionScreen
import com.diing.helper.feature.materials.FileSectionScreen
import com.diing.helper.feature.materials.MaterialsScreen
import com.diing.helper.feature.materials.PhotoViewerScreen
import com.diing.helper.feature.password.PasswordBookScreen
import com.diing.helper.feature.password.PasswordEditorScreen
import com.diing.helper.feature.plan.EmptyClassroomHubScreen
import com.diing.helper.feature.plan.EmptyClassroomScreen
import com.diing.helper.feature.plan.MemoEditScreen
import com.diing.helper.feature.plan.MemoListScreen
import com.diing.helper.feature.plan.PlanScreen
import com.diing.helper.feature.plan.StarScreen
import com.diing.helper.feature.plan.TodoScreen
import com.diing.helper.feature.plan.WorkoutSummaryScreen
import com.diing.helper.feature.plan.WorkoutTodayScreen
import com.diing.helper.feature.schedule.BackupScreen
import com.diing.helper.feature.schedule.CourseEditScreen
import com.diing.helper.feature.schedule.PeriodTableScreen
import com.diing.helper.feature.schedule.ScheduleScreen
import com.diing.helper.feature.schedule.SemesterScreen
import com.diing.helper.feature.schedule.SettingsScreen
import com.diing.helper.feature.settings.AboutScreen
import com.diing.helper.feature.settings.AppearanceScreen
import com.diing.helper.feature.settings.PermissionGuideScreen
import com.diing.helper.feature.settings.ReminderSettingsScreen
import com.diing.helper.feature.update.UpdateHost
import com.diing.helper.ui.AppleBottomBar
import com.diing.helper.ui.AppleEffectsProvider
import com.diing.helper.ui.AppleMeshBackground
import com.diing.helper.ui.AppleTabSpec
import com.diing.helper.ui.CourseHelperTheme
import com.diing.helper.ui.LocalHazeState
import com.diing.helper.ui.rememberFileBitmap
import dev.chrisbanes.haze.haze
import kotlinx.coroutines.flow.first
import java.io.File

object NotificationNav {
    var courseId by mutableStateOf<String?>(null)
    var dateEpochDay by mutableStateOf<Long?>(null)
    var openSchedule by mutableStateOf(false)

    fun handleIntent(intent: Intent?) {
        if (intent?.getBooleanExtra("openSchedule", false) == true) {
            courseId = null
            dateEpochDay = null
            openSchedule = true
            return
        }
        val id = intent?.getStringExtra("courseId") ?: return
        courseId = id
        dateEpochDay = intent.getLongExtra("dateEpochDay", 0L)
    }

    fun consume() {
        courseId = null
        dateEpochDay = null
    }

    fun consumeSchedule() {
        openSchedule = false
    }
}

object ShareBus {
    val pendingUris = mutableStateListOf<Uri>()
    var openMaterials by mutableStateOf(false)
    var shareImages by mutableStateOf(false)
    var shareToken by mutableStateOf(0)

    fun handleIntent(intent: Intent?, ownFileProviderAuthority: String? = null) {
        if (intent == null) return
        val action = intent.action
        val isView = action == Intent.ACTION_VIEW
        if (action != Intent.ACTION_SEND && action != Intent.ACTION_SEND_MULTIPLE && !isView) return
        // 自己打开资料页里的文件时，不要让 D课表 再把自己导入一遍
        if (isView && ownFileProviderAuthority != null &&
            intent.data?.authority == ownFileProviderAuthority
        ) return
        val uris = mutableListOf<Uri>()
        if (action == Intent.ACTION_SEND || isView) {
            if (isView) intent.data?.let { uris.add(it) }
            @Suppress("DEPRECATION")
            intent.getParcelableExtra<Uri>(Intent.EXTRA_STREAM)?.let { uris.add(it) }
            intent.clipData?.let { clip ->
                for (i in 0 until clip.itemCount) clip.getItemAt(i).uri?.let { uris.add(it) }
            }
        } else {
            @Suppress("DEPRECATION")
            intent.getParcelableArrayListExtra<Uri>(Intent.EXTRA_STREAM)?.let { uris.addAll(it) }
            intent.clipData?.let { clip ->
                for (i in 0 until clip.itemCount) clip.getItemAt(i).uri?.let { uris.add(it) }
            }
        }
        val uniqueUris = uris.distinct()
        if (uniqueUris.isNotEmpty()) {
            pendingUris.clear()
            pendingUris.addAll(uniqueUris)
            shareImages = intent.type?.startsWith("image/") == true
            shareToken++
            openMaterials = true
        }
    }

    fun refineImageType(resolver: ContentResolver) {
        if (!openMaterials || shareImages || pendingUris.isEmpty()) return
        if (pendingUris.all { uri ->
                runCatching { resolver.getType(uri) }.getOrNull()?.startsWith("image/") == true ||
                    uri.lastPathSegment?.substringAfterLast('.', "")?.lowercase() in
                    setOf("jpg", "jpeg", "png", "webp", "gif", "bmp", "heic", "heif")
            }
        ) {
            shareImages = true
        }
    }

    fun clear() {
        pendingUris.clear()
        openMaterials = false
        shareImages = false
    }
}

class MainActivity : ComponentActivity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        NotificationNav.handleIntent(intent)
        ShareBus.handleIntent(intent, "$packageName.fileprovider")
        ShareBus.refineImageType(contentResolver)
        setContent {
            val settings by AppGraph.settings.flow.collectAsStateWithLifecycle(AppSettings())
            val systemDark = androidx.compose.foundation.isSystemInDarkTheme()
            val dark = com.diing.helper.domain.ThemeModeResolver.isDark(settings.themeMode, systemDark)
            androidx.compose.runtime.SideEffect {
                com.diing.helper.ui.applyAppPalette(dark)
                androidx.core.view.WindowCompat.getInsetsController(window, window.decorView).apply {
                    isAppearanceLightStatusBars = !dark
                    isAppearanceLightNavigationBars = !dark
                }
            }
            CourseHelperTheme {
                Surface(
                    modifier = Modifier.fillMaxSize(),
                    color = MaterialTheme.colorScheme.background
                ) {
                    AppleEffectsProvider {
                        AppRoot(settings)
                    }
                }
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        NotificationNav.handleIntent(intent)
        ShareBus.handleIntent(intent, "$packageName.fileprovider")
        ShareBus.refineImageType(contentResolver)
    }

    override fun onResume() {
        super.onResume()
        // 用户回到 App 时强制刷新一次小组件，并借此重排下一次边界闹钟。
        // 不启动任何后台/前台服务。
        WidgetUpdater.refresh(this)
    }
}

private val tabs = listOf(
    AppleTabSpec("schedule", "课程", Icons.Outlined.CalendarMonth, Icons.Filled.CalendarMonth),
    AppleTabSpec("plan", "计划", Icons.Outlined.TaskAlt, Icons.Filled.TaskAlt),
    AppleTabSpec("materials", "资料", Icons.Outlined.Folder, Icons.Filled.Folder)
)

@Composable
private fun AppRoot(settings: AppSettings) {
    val nav = rememberNavController()
    val backStack by nav.currentBackStackEntryAsState()
    val route = backStack?.destination?.route
    val showBar = route in setOf("schedule", "plan", "materials")

    val bgFile = remember(settings.scheduleBgImage) {
        if (settings.scheduleBgImage.isBlank()) null else File(settings.scheduleBgImage)
    }
    val bgBitmap = rememberFileBitmap(bgFile, 1600)
    val bgColor = remember(settings.scheduleBg, settings.themeMode, com.diing.helper.ui.IsDark) {
        if (com.diing.helper.ui.IsDark && settings.scheduleBg == "F5F6F8") {
            com.diing.helper.ui.Bg
        } else {
            runCatching { Color(android.graphics.Color.parseColor("#" + settings.scheduleBg)) }
                .getOrDefault(Color(0xFFF5F6F8))
        }
    }

    LaunchedEffect(ShareBus.openMaterials) {
        if (ShareBus.openMaterials) {
            ShareBus.openMaterials = false
            nav.navigate("materials") { launchSingleTop = true }
        }
    }

    LaunchedEffect(NotificationNav.openSchedule) {
        if (NotificationNav.openSchedule) {
            NotificationNav.consumeSchedule()
            // 小组件空白/标题点击固定回课表，而不是停留在用户上次打开的页面。
            nav.navigate("schedule") {
                popUpTo(nav.graph.startDestinationId) { inclusive = false }
                launchSingleTop = true
            }
        }
    }

    LaunchedEffect(NotificationNav.courseId) {
        val courseId = NotificationNav.courseId ?: return@LaunchedEffect
        NotificationNav.consume()
        // 通知栏和小组件单行都走这里：直接打开对应课程，而不是只回首页。
        nav.navigate("courseEdit?courseId=$courseId") { launchSingleTop = true }
    }

    LaunchedEffect(Unit) {
        kotlinx.coroutines.delay(500)
        val settings = AppGraph.settings.flow.first()
        if (!settings.permissionGuideDone) {
            nav.navigate("permission") { launchSingleTop = true }
        }
    }

    val hazeState = LocalHazeState.current
    Box(Modifier.fillMaxSize()) {
        Box(Modifier.fillMaxSize()) {
            // 只把背景层作为 Haze 采样源，避免模糊卡片把自身也采样进去形成循环。
            Box(
                Modifier
                    .fillMaxSize()
                    .then(if (hazeState != null) Modifier.haze(hazeState) else Modifier)
            ) {
                val useImage = com.diing.helper.domain.BackgroundRules.useScheduleImage(route, bgBitmap != null)
                if (useImage && bgBitmap != null) {
                    Image(
                        bitmap = bgBitmap,
                        contentDescription = null,
                        modifier = Modifier.fillMaxSize(),
                        contentScale = ContentScale.Crop
                    )
                    Box(
                        Modifier.fillMaxSize().background(
                            if (com.diing.helper.ui.IsDark) Color.Black.copy(alpha = 0.50f)
                            else Color.White.copy(alpha = 0.28f)
                        )
                    )
                } else {
                    val useColor = com.diing.helper.domain.BackgroundRules.useScheduleColor(
                        route,
                        com.diing.helper.ui.IsDark
                    )
                    if (useColor) {
                        Box(Modifier.fillMaxSize().background(bgColor))
                    } else {
                        AppleMeshBackground()
                    }
                }
            }

            Scaffold(
                containerColor = Color.Transparent,
                bottomBar = {
                    // 课程页和计划页让内容延伸到导航栏下方，导航栏才能透出底层内容。
                    // 资料页仍保留原来的底部空间，避免右下角新建按钮被遮挡。
                    if (showBar && route == "materials") {
                        Spacer(Modifier.height(96.dp))
                    }
                }
            ) { padding ->
                Box(Modifier.fillMaxSize().padding(padding)) {
                    NavHost(
                        navController = nav,
                        startDestination = "schedule",
                        enterTransition = {
                            fadeIn(tween(200)) + scaleIn(
                                initialScale = 0.985f,
                                animationSpec = spring(dampingRatio = 0.90f, stiffness = 380f)
                            )
                        },
                        exitTransition = { fadeOut(tween(170)) },
                        popEnterTransition = {
                            fadeIn(tween(200)) + scaleIn(
                                initialScale = 0.99f,
                                animationSpec = spring(dampingRatio = 0.90f, stiffness = 380f)
                            )
                        },
                        popExitTransition = { fadeOut(tween(170)) }
                    ) {
                        composable("schedule") {
                            ScheduleScreen(
                                onAddCourse = { nav.navigate("courseEdit") },
                                onEditCourse = { id -> nav.navigate("courseEdit?courseId=$id") },
                                onOpenSettings = { nav.navigate("settings") },
                                onImport = { nav.navigate("import") }
                            )
                        }
                        composable("plan") {
                            PlanScreen(
                                onOpenTodos = { nav.navigate("todo") },
                                onOpenWorkout = { nav.navigate("workout") },
                                onOpenMemo = { id -> nav.navigate("memo?id=$id") },
                                onOpenMemos = { nav.navigate("memos") },
                                onOpenStars = { nav.navigate("stars") },
                                onOpenEmptyClassroom = { nav.navigate("emptyClassroomHub") }
                            )
                        }
                        composable("emptyClassroomHub") {
                            EmptyClassroomHubScreen(
                                onOpenSchool = { nav.navigate("emptyClassroom") },
                                onBack = { nav.popBackStack() }
                            )
                        }
                        composable("emptyClassroom") {
                            EmptyClassroomScreen(onBack = { nav.popBackStack() })
                        }
                        composable("materials") {
                            MaterialsScreen(
                                onOpenAlbumSection = { id -> nav.navigate("album/$id") },
                                onOpenFileSection = { id -> nav.navigate("files/$id") },
                                onOpenPasswordBook = { nav.navigate("passwordBook") }
                            )
                        }
                        composable("passwordBook") {
                            PasswordBookScreen(
                                onBack = { nav.popBackStack() },
                                onAdd = { nav.navigate("passwordEdit") },
                                onEdit = { id -> nav.navigate("passwordEdit?entryId=$id") }
                            )
                        }
                        composable(
                            "passwordEdit?entryId={entryId}",
                            arguments = listOf(
                                navArgument("entryId") {
                                    type = NavType.StringType
                                    nullable = true
                                    defaultValue = null
                                }
                            )
                        ) { entry ->
                            PasswordEditorScreen(
                                entryId = entry.arguments?.getString("entryId"),
                                onBack = { nav.popBackStack() }
                            )
                        }
                        composable(
                            "courseEdit?courseId={courseId}",
                            arguments = listOf(
                                navArgument("courseId") {
                                    type = NavType.StringType
                                    nullable = true
                                    defaultValue = null
                                }
                            )
                        ) { entry ->
                            CourseEditScreen(
                                courseId = entry.arguments?.getString("courseId"),
                                onBack = { nav.popBackStack() }
                            )
                        }
                        composable("settings") {
                            SettingsScreen(
                                onBack = { nav.popBackStack() },
                                onOpenPeriodTable = { nav.navigate("periodTable") },
                                onOpenSemester = { nav.navigate("semester") },
                                onOpenAppearance = { nav.navigate("appearance") },
                                onOpenBackup = { nav.navigate("backup") },
                                onOpenPermission = { nav.navigate("permission") },
                                onOpenReminderSettings = { nav.navigate("reminderSettings") },
                                onOpenAbout = { nav.navigate("about") }
                            )
                        }
                        composable("appearance") {
                            AppearanceScreen(onBack = { nav.popBackStack() })
                        }
                        composable("about") {
                            AboutScreen(onBack = { nav.popBackStack() })
                        }
                        composable("periodTable") {
                            PeriodTableScreen(onBack = { nav.popBackStack() })
                        }
                        composable("semester") {
                            SemesterScreen(onBack = { nav.popBackStack() })
                        }
                        composable("backup") {
                            BackupScreen(onBack = { nav.popBackStack() })
                        }
                        composable("permission") {
                            PermissionGuideScreen(onBack = { nav.popBackStack() })
                        }
                        composable("reminderSettings") {
                            ReminderSettingsScreen(onBack = { nav.popBackStack() })
                        }
                        composable("todo") {
                            TodoScreen(onBack = { nav.popBackStack() })
                        }
                        composable("workout") {
                            WorkoutTodayScreen(
                                onBack = { nav.popBackStack() },
                                onOpenSummary = { nav.navigate("workoutSummary") }
                            )
                        }
                        composable("workoutSummary") {
                            WorkoutSummaryScreen(onBack = { nav.popBackStack() })
                        }
                        composable(
                            "memo?id={id}",
                            arguments = listOf(
                                navArgument("id") {
                                    type = NavType.StringType
                                    nullable = true
                                    defaultValue = null
                                }
                            )
                        ) { entry ->
                            MemoEditScreen(
                                memoId = entry.arguments?.getString("id"),
                                onBack = { nav.popBackStack() }
                            )
                        }
                        composable("stars") {
                            StarScreen(
                                onBack = { nav.popBackStack() },
                                onOpenTodos = { nav.navigate("todo") },
                                onOpenWorkout = { nav.navigate("workout") },
                                onOpenMemo = { id -> nav.navigate("memo?id=$id") }
                            )
                        }
                        composable("memos") {
                            MemoListScreen(
                                onBack = { nav.popBackStack() },
                                onOpenMemo = { id -> nav.navigate("memo?id=$id") }
                            )
                        }
                        composable(
                            "album/{sectionId}",
                            arguments = listOf(navArgument("sectionId") { type = NavType.StringType })
                        ) { entry ->
                            AlbumSectionScreen(
                                sectionId = entry.arguments?.getString("sectionId").orEmpty(),
                                onBack = { nav.popBackStack() },
                                onOpenPhoto = { sectionId, photoId ->
                                    nav.navigate("photo/$sectionId/$photoId")
                                }
                            )
                        }
                        composable(
                            "photo/{sectionId}/{photoId}",
                            arguments = listOf(
                                navArgument("sectionId") { type = NavType.StringType },
                                navArgument("photoId") { type = NavType.StringType }
                            )
                        ) { entry ->
                            PhotoViewerScreen(
                                sectionId = entry.arguments?.getString("sectionId").orEmpty(),
                                photoId = entry.arguments?.getString("photoId").orEmpty(),
                                onBack = { nav.popBackStack() }
                            )
                        }
                        composable(
                            "files/{sectionId}",
                            arguments = listOf(navArgument("sectionId") { type = NavType.StringType })
                        ) { entry ->
                            FileSectionScreen(
                                sectionId = entry.arguments?.getString("sectionId").orEmpty(),
                                onBack = { nav.popBackStack() }
                            )
                        }
                        composable("import") {
                            ImportScreen(onBack = { nav.popBackStack() })
                        }
                    }
                }
            }
        }

        if (showBar) {
            AppleBottomBar(
                items = tabs,
                currentRoute = route,
                onSelect = { item ->
                    nav.navigate(item.route) {
                        // 三个主 Tab 每次回到根页面，不恢复旧子栈，避免从资料切计划时
                        // 恢复到上一个页签的错乱状态。
                        popUpTo(nav.graph.findStartDestination().id) { saveState = false }
                        launchSingleTop = true
                        restoreState = false
                    }
                },
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .navigationBarsPadding()
            )
        }

        // 更新对话框的挂载点：只渲染状态，不在启动时检查更新。
        UpdateHost()
    }
}
