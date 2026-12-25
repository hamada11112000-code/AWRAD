package com.waqf.awrad.ui

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.MenuBook
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import com.waqf.awrad.data.ThemeMode
import com.waqf.awrad.data.WindowTint
import com.waqf.awrad.R
import com.waqf.awrad.ui.awrad.AwradScreen
import com.waqf.awrad.ui.awrad.WirdCounterScreen
import com.waqf.awrad.ui.home.HomeScreen
import com.waqf.awrad.ui.reader.ReaderScreen
import com.waqf.awrad.ui.search.SearchScreen
import com.waqf.awrad.ui.settings.SettingsScreen
import com.waqf.awrad.ui.theme.colors
import com.waqf.awrad.ui.theme.AwradTheme

private data class Tab(
    val route: String,
    val label: String,
    val icon: ImageVector? = null,
    /** يُستعمل حين لا يفي رمزُ Material، فيُرسم الرمزُ في `res/drawable`. */
    val iconRes: Int? = null,
)

private val tabs = listOf(
    Tab("home", "الأذكار", Icons.Outlined.MenuBook),
    // أورادي: مسبحةٌ مرسومة، لا نجمةُ «AutoAwesome» — فذاتُ أربعة أطرافٍ متقاطعة
    // قد تُقرأ صليبًا، ولا يكون ذلك في تطبيقٍ وقفٍ إسلاميّ.
    Tab("awrad", "أورادي", icon = null, iconRes = R.drawable.ic_awrad),
    Tab("search", "بحث", Icons.Outlined.Search),
    Tab("settings", "الإعدادات", Icons.Outlined.Settings),
)

@Composable
fun AwradApp(
    vm: AppViewModel = viewModel(),
    /** "morning" or "evening" when a reminder was tapped; the reader opens straight on it. */
    openSession: String? = null,
    onSessionOpened: () -> Unit = {},
    /** يُستدعى حين تُرسم أولُ شاشةٍ باللوحة الصحيحة، فتنصرف شاشةُ الإقلاع. */
    onFirstFrame: () -> Unit = {},
) {
    val settings by vm.settings.collectAsStateWithLifecycle()
    val library by vm.library.collectAsStateWithLifecycle()
    val favorites by vm.favorites.collectAsStateWithLifecycle()
    val daily by vm.daily.collectAsStateWithLifecycle()
    val nav = rememberNavController()
    val entry by nav.currentBackStackEntryAsState()
    val route = entry?.destination?.route
    val context = LocalContext.current
    val versionName = remember(context) {
        runCatching { context.packageManager.getPackageInfo(context.packageName, 0).versionName }.getOrNull() ?: ""
    }

    // تجربةُ التنبيه تحتاج صلاحيةَ الإشعارات، فتُطلب من هنا إن لم تكن ممنوحة
    val askNotify = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { granted -> if (granted) vm.testReminder(true) }

    // A reminder was tapped: open its session once the content is loaded, then forget it.
    LaunchedEffect(openSession, library) {
        val id = openSession ?: return@LaunchedEffect
        if (library == null) return@LaunchedEffect
        if (vm.category(id) != null) nav.navigate("reader/$id/0")
        onSessionOpened()
    }

    // An alarm does not survive an app update or a settings restore, so re-arm both on start.
    LaunchedEffect(settings.morning, settings.evening) {
        com.waqf.awrad.notify.Reminders.rescheduleAll(context, settings.morning, settings.evening)
    }

    // لونُ خلفيّة اللوحة يُحفَظ ليُصبغ به إطارُ النافذة في الإقلاع التالي، فلا
    // يومض لونٌ غيرُ لون اللوحة قبل أن تُرسم. انظر data/WindowTint.kt.
    val systemDark = isSystemInDarkTheme()
    LaunchedEffect(settings.theme, settings.palette, systemDark) {
        val dark = when (settings.theme) {
            ThemeMode.SYSTEM -> systemDark
            ThemeMode.LIGHT -> false
            ThemeMode.DARK -> true
        }
        WindowTint.write(context, settings.palette.colors(dark).background.toArgb())
    }

    // الكتابُ مُحمَّلٌ واللوحةُ معروفة: تُرسم الشاشةُ الآن، فتنصرف شاشةُ الإقلاع.
    LaunchedEffect(library) { if (library != null) onFirstFrame() }

    // When the phone has animations turned off, the reader's ripples and pulses go with them,
    // whatever the app's own setting says.
    val systemWantsStillness = remember(context) {
        runCatching {
            android.provider.Settings.Global.getFloat(
                context.contentResolver,
                android.provider.Settings.Global.ANIMATOR_DURATION_SCALE,
                1f,
            ) == 0f
        }.getOrDefault(false)
    }

    // The whole app is Arabic: always lay out right-to-left, whatever the phone language.
    CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Rtl) {
        AwradTheme(
            mode = settings.theme,
            palette = settings.palette,
            zikrFont = settings.zikrFont,
            motion = settings.motion && !systemWantsStillness,
        ) {
            Scaffold(
                containerColor = AwradTheme.colors.background,
                bottomBar = {
                    if (tabs.any { it.route == route }) {
                        BottomBar(route) { r ->
                            nav.navigate(r) {
                                popUpTo(nav.graph.findStartDestination().id) { saveState = true }
                                launchSingleTop = true
                                restoreState = true
                            }
                        }
                    }
                },
            ) { pad ->
                Box(Modifier.fillMaxSize().padding(bottom = pad.calculateBottomPadding())) {
                    NavHost(
                        navController = nav,
                        startDestination = "home",
                        enterTransition = { fadeIn() },
                        exitTransition = { fadeOut() },
                    ) {
                        composable("home") {
                            HomeScreen(
                                library = library,
                                daily = daily,
                                favoritesCount = favorites.size,
                                onOpenCategory = { nav.navigate("reader/$it/0") },
                                onOpenFavorites = { nav.navigate("reader/${AppViewModel.FAVORITES_ID}/0") },
                                onOpenAwrad = { nav.navigate("awrad") { launchSingleTop = true } },
                            )
                        }
                        composable("awrad") {
                            AwradScreen(
                                daily = daily,
                                recitable = vm::recitable,
                                onOpenWird = { nav.navigate("wird/$it") },
                                onSave = { text, target, itemId, id -> vm.saveWird(text, target, itemId, id) },
                                onDelete = { vm.deleteWird(it) },
                                onMove = { id, d -> vm.moveWird(id, d) },
                            )
                        }
                        composable("search") {
                            SearchScreen(library, vm.repo) { cat, index -> nav.navigate("reader/$cat/$index") }
                        }
                        composable("settings") {
                            SettingsScreen(
                                settings = settings,
                                library = library,
                                versionName = versionName,
                                onTheme = { vm.setTheme(it) },
                                onPalette = { vm.setPalette(it) },
                                onZikrFont = { vm.setZikrFont(it) },
                                onFontScale = { vm.setFontScale(it) },
                                onCountFeedback = { vm.setCountFeedback(it) },
                                onDoubleTapNext = { vm.setDoubleTapNext(it) },
                                onAutoAdvance = { vm.setAutoAdvance(it) },
                                onMotion = { vm.setMotion(it) },
                                onTapAnywhere = { vm.setTapAnywhere(it) },
                                onReminder = { morning, r -> vm.setReminder(morning, r) },
                                onTestReminder = { morning ->
                                    if (!vm.testReminder(morning)) askNotify.launch(
                                        android.Manifest.permission.POST_NOTIFICATIONS
                                    )
                                },
                            )
                        }
                        composable(
                            "reader/{cat}/{index}",
                            arguments = listOf(
                                navArgument("cat") { type = NavType.StringType },
                                navArgument("index") { type = NavType.IntType },
                            ),
                        ) { e ->
                            val catId = e.arguments?.getString("cat").orEmpty()
                            val index = e.arguments?.getInt("index") ?: 0
                            // Re-read when favourites change so the favourites reader stays current.
                            val cat = remember(library, if (catId == AppViewModel.FAVORITES_ID) favorites else null) {
                                vm.category(catId)
                            }
                            if (cat != null) {
                                ReaderScreen(
                                    category = cat,
                                    startIndex = index,
                                    settings = settings,
                                    favorites = favorites,
                                    onToggleFavorite = { vm.toggleFavorite(it) },
                                    onBack = { nav.popBackStack() },
                                )
                            }
                        }
                        composable("wird/{id}", arguments = listOf(navArgument("id") { type = NavType.StringType })) { e ->
                            val id = e.arguments?.getString("id").orEmpty()
                            val wird = daily.awrad.firstOrNull { it.id == id }
                            if (wird != null) {
                                WirdCounterScreen(
                                    wird = wird,
                                    count = daily.countOf(wird),
                                    feedback = settings.countFeedback,
                                    doubleTapNext = settings.doubleTapNext,
                                    onIncrement = { vm.addCount(id, 1) },
                                    onUndo = { vm.addCount(id, -1) },
                                    onReset = { vm.resetCount(id) },
                                    onBack = { nav.popBackStack() },
                                    onNextUnfinished = {
                                        // أوّلُ وردٍ لم يتمّ بعد هذا، فإن لم يوجد فمن أوّل
                                        // القائمة — فيدور على ما بقي ولا يقف عند آخرها.
                                        val list = daily.awrad
                                        val here = list.indexOfFirst { it.id == id }
                                        val next = (list.drop(here + 1) + list.take(here.coerceAtLeast(0)))
                                            .firstOrNull { daily.countOf(it) < it.target }
                                        if (next == null) false else {
                                            nav.navigate("wird/${next.id}") {
                                                popUpTo("wird/{id}") { inclusive = true }
                                            }
                                            true
                                        }
                                    },
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun BottomBar(current: String?, onSelect: (String) -> Unit) {
    val c = AwradTheme.colors
    NavigationBar(containerColor = c.surface, tonalElevation = 0.dp) {
        tabs.forEach { t ->
            NavigationBarItem(
                selected = current == t.route,
                onClick = { onSelect(t.route) },
                icon = {
                    when {
                        t.icon != null -> Icon(t.icon, contentDescription = t.label)
                        t.iconRes != null ->
                            Icon(painterResource(t.iconRes), contentDescription = t.label)
                    }
                },
                label = { Text(t.label, style = MaterialTheme.typography.labelSmall) },
                colors = NavigationBarItemDefaults.colors(
                    selectedIconColor = c.accent,
                    selectedTextColor = c.accent,
                    indicatorColor = c.accentSoft,
                    unselectedIconColor = c.mute,
                    unselectedTextColor = c.mute,
                ),
            )
        }
    }
}
