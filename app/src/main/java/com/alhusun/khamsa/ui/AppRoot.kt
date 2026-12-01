package com.alhusun.khamsa.ui

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.MenuBook
import androidx.compose.material.icons.filled.CalendarMonth
import androidx.compose.material.icons.filled.Insights
import androidx.compose.material.icons.filled.MoreHoriz
import androidx.compose.material.icons.filled.Today
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.MutableLongState
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.navigation.NavHostController
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import com.alhusun.khamsa.AppContainer
import com.alhusun.khamsa.data.ProfileEntity
import com.alhusun.khamsa.domain.BadgeDef
import com.alhusun.khamsa.quran.QuranData
import com.alhusun.khamsa.share.Chime
import com.alhusun.khamsa.share.Sharing
import com.alhusun.khamsa.ui.screens.AccountScreen
import com.alhusun.khamsa.ui.screens.BadgesScreen
import com.alhusun.khamsa.ui.screens.DownloadsScreen
import com.alhusun.khamsa.ui.screens.HalaqaScreen
import com.alhusun.khamsa.ui.screens.HomeScreen
import com.alhusun.khamsa.ui.screens.MoreScreen
import com.alhusun.khamsa.ui.screens.MushafScreen
import com.alhusun.khamsa.ui.screens.AddStudentScreen
import com.alhusun.khamsa.ui.screens.PlanScreen
import com.alhusun.khamsa.ui.screens.ProfilesScreen
import com.alhusun.khamsa.ui.screens.ProgressScreen
import com.alhusun.khamsa.ui.screens.RandomTestScreen
import com.alhusun.khamsa.ui.screens.RecordingsScreen
import com.alhusun.khamsa.ui.screens.ReminderTimesScreen
import com.alhusun.khamsa.ui.screens.SettingsScreen
import com.alhusun.khamsa.ui.screens.TaskSessionScreen
import com.alhusun.khamsa.ui.screens.WeakPagesScreen
import kotlinx.coroutines.launch
import java.time.LocalDate

val LocalContainer = staticCompositionLocalOf<AppContainer> { error("no container") }
val LocalQuran = staticCompositionLocalOf<QuranData> { error("no quran") }
val LocalProfile = staticCompositionLocalOf<ProfileEntity> { error("no profile") }
/** Show the congratulation screen for newly awarded badges. */
val LocalCelebrate = staticCompositionLocalOf<(List<BadgeDef>) -> Unit> { {} }
val LocalSnackbar = staticCompositionLocalOf<SnackbarHostState> { SnackbarHostState() }

@Composable
fun AppRoot(container: AppContainer, openTask: MutableLongState) {
    val tick by container.prefs.changes.collectAsState()
    val profiles by container.repo.observeProfiles().collectAsState(initial = null)
    val quran by container.quranFlow.collectAsState()
    LaunchedEffect(tick) { container.preloadQuran() }
    HusunTheme(container.prefs.theme) {
        Box(Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background)) {
            val q = quran
            val list = profiles
            when {
                q == null || list == null -> Splash()
                list.isEmpty() -> {
                    // No intro: the first student is created silently with the default plan.
                    LaunchedEffect(Unit) { container.repo.ensureDefaultProfile(); container.scheduler.rescheduleAll() }
                    Splash()
                }
                else -> {
                    val active = list.firstOrNull { it.id == container.prefs.activeProfile } ?: list.first()
                    var celebrate by remember { mutableStateOf<List<BadgeDef>>(emptyList()) }
                    val snackbar = remember { SnackbarHostState() }
                    CompositionLocalProvider(
                        LocalContainer provides container, LocalQuran provides q, LocalProfile provides active,
                        LocalCelebrate provides { b -> if (b.isNotEmpty()) { celebrate = b; Chime.play() } },
                        LocalSnackbar provides snackbar,
                    ) {
                        MainNav(openTask, snackbar)
                        if (celebrate.isNotEmpty()) BadgeAwardDialog(celebrate.first(), active) { celebrate = celebrate.drop(1) }
                    }
                }
            }
        }
    }
}

@Composable
private fun Splash() {
    Box(Modifier.fillMaxSize().background(MaterialTheme.colorScheme.primary), contentAlignment = Alignment.Center) {
        LatticePattern(Modifier.fillMaxSize(), color = Color.White.copy(alpha = 0.08f))
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Text("الحصون الخمسة", style = MaterialTheme.typography.displaySmall, color = Color.White)
            Text("لحفظ القرآن الكريم", style = MaterialTheme.typography.titleLarge, color = Color(0xFFE8C872))
            VSpace(24.dp)
            CircularProgressIndicator(color = Color(0xFFE8C872))
        }
    }
}

private data class Tab(val route: String, val label: String, val icon: androidx.compose.ui.graphics.vector.ImageVector)

private val tabs = listOf(
    Tab("home", "اليوم", Icons.Filled.Today),
    Tab("mushaf", "المصحف", Icons.AutoMirrored.Filled.MenuBook),
    Tab("plan", "الجدول", Icons.Filled.CalendarMonth),
    Tab("progress", "التقدّم", Icons.Filled.Insights),
    Tab("more", "المزيد", Icons.Filled.MoreHoriz),
)

@Composable
private fun MainNav(openTask: MutableLongState, snackbar: SnackbarHostState) {
    val nav = rememberNavController()
    val entry by nav.currentBackStackEntryAsState()
    val route = entry?.destination?.route?.substringBefore('?')?.substringBefore('/')
    LaunchedEffect(openTask.longValue) {
        val id = openTask.longValue
        if (id != 0L) { nav.navigate("task/$id"); openTask.longValue = 0L }
    }
    Scaffold(
        snackbarHost = { SnackbarHost(snackbar) },
        bottomBar = {
            if (route in tabs.map { it.route }) NavigationBar(containerColor = MaterialTheme.colorScheme.surface) {
                tabs.forEach { t ->
                    NavigationBarItem(
                        selected = route == t.route,
                        onClick = { nav.navigate(t.route) { popUpTo("home") { saveState = true }; launchSingleTop = true; restoreState = true } },
                        icon = { Icon(t.icon, null) },
                        label = { Text(t.label) },
                    )
                }
            }
        },
    ) { pad ->
        NavHost(nav, startDestination = "home", modifier = Modifier.padding(pad)) {
            composable("home") { HomeScreen(nav) }
            composable("mushaf?page={page}&task={task}", arguments = listOf(
                navArgument("page") { type = NavType.IntType; defaultValue = 0 },
                navArgument("task") { type = NavType.LongType; defaultValue = 0L },
            )) { MushafScreen(nav, it.arguments?.getInt("page") ?: 0, it.arguments?.getLong("task") ?: 0L) }
            composable("plan") { PlanScreen(nav) }
            composable("progress") { ProgressScreen(nav) }
            composable("more") { MoreScreen(nav) }
            composable("task/{id}", arguments = listOf(navArgument("id") { type = NavType.LongType })) {
                TaskSessionScreen(nav, it.arguments!!.getLong("id"))
            }
            composable("badges") { BadgesScreen(nav) }
            composable("weak") { WeakPagesScreen(nav) }
            composable("test") { RandomTestScreen(nav) }
            composable("recordings?page={page}", arguments = listOf(navArgument("page") { type = NavType.IntType; defaultValue = 0 })) {
                RecordingsScreen(nav, it.arguments?.getInt("page") ?: 0)
            }
            composable("halaqa") { HalaqaScreen(nav) }
            composable("settings") { SettingsScreen(nav) }
            composable("times") { ReminderTimesScreen(nav) }
            composable("downloads") { DownloadsScreen(nav) }
            composable("profiles") { ProfilesScreen(nav) }
            composable("account") { AccountScreen(nav) }
            composable("add_student") { AddStudentScreen(nav) }
            composable("library?tab={tab}", arguments = listOf(navArgument("tab") { type = NavType.IntType; defaultValue = 0 })) {
                com.alhusun.khamsa.ui.screens.LibraryScreen(nav, it.arguments?.getInt("tab") ?: 0)
            }
            composable("reciter/{kind}/{id}") {
                com.alhusun.khamsa.ui.screens.ReciterDetailScreen(nav, it.arguments?.getString("kind") ?: "ayah", it.arguments?.getString("id") ?: "")
            }
            composable("focus") { com.alhusun.khamsa.ui.screens.FocusScreen(nav) }
            composable("fortress_alarms") { com.alhusun.khamsa.ui.screens.FortressAlarmsScreen(nav) }
            composable("updates") { com.alhusun.khamsa.ui.screens.UpdatesScreen(nav) }
            composable("portions") { com.alhusun.khamsa.ui.screens.PortionsScreen(nav) }
        }
    }
}

fun NavHostController.openMushaf(page: Int, taskId: Long = 0L) = navigate("mushaf?page=$page&task=$taskId")

@Composable
fun BadgeAwardDialog(badge: BadgeDef, profile: ProfileEntity, onDismiss: () -> Unit) {
    val context = LocalContext.current
    val hc = LocalHusunColors.current
    var shown by remember { mutableStateOf(false) }
    LaunchedEffect(badge.id) { shown = true }
    val scale by animateFloatAsState(if (shown) 1f else 0.2f, spring(dampingRatio = Spring.DampingRatioMediumBouncy, stiffness = Spring.StiffnessLow), label = "s")
    Dialog(onDismissRequest = onDismiss, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        Box(Modifier.fillMaxSize().background(Color(0xCC08130F)), contentAlignment = Alignment.Center) {
            Celebration(Modifier.fillMaxSize(), listOf(hc.gold, Color(0xFF8FD3B6), Color.White, badge.design.secondary))
            Column(Modifier.padding(24.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                Text("مبارك! بارك الله فيك", style = MaterialTheme.typography.headlineMedium, color = Color(0xFFE8C872), textAlign = TextAlign.Center)
                VSpace(16.dp)
                BadgeMedallion(badge, earned = true, modifier = Modifier.size(180.dp).scale(scale))
                VSpace(16.dp)
                Text(badge.title, style = MaterialTheme.typography.headlineSmall, color = Color.White, textAlign = TextAlign.Center)
                Text(badge.subtitle, style = MaterialTheme.typography.bodyLarge, color = Color(0xFFDDE8E2), textAlign = TextAlign.Center)
                VSpace(8.dp)
                Text("«خيركم من تعلّم القرآن وعلّمه»", color = Color(0xFFE8C872), textAlign = TextAlign.Center)
                VSpace(20.dp)
                AnimatedVisibility(visible = badge.juz > 0 || badge.id == "m30") {
                    Button(onClick = { Sharing.shareCertificate(context, profile.name, badge, LocalDate.now()) }) { Text("مشاركة الشهادة") }
                }
                VSpace(8.dp)
                OutlinedButton(onClick = onDismiss) { Text("الحمد لله", color = Color.White) }
            }
        }
    }
}

@Composable
fun rememberLaunch(): (suspend () -> Unit) -> Unit {
    val scope = rememberCoroutineScope()
    // UI work (navigation, state) after suspending calls must resume on the main thread.
    return { block -> scope.launch(kotlinx.coroutines.Dispatchers.Main.immediate) { block() } }
}

@Composable
fun RowSpaced(content: @Composable () -> Unit) = Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) { content() }
