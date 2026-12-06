package com.cassiofernando.happi.ui

import android.content.res.Resources
import android.net.Uri
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Snackbar
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.repeatOnLifecycle
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import com.cassiofernando.happi.R
import com.cassiofernando.happi.ui.components.HappiBottomBar
import com.cassiofernando.happi.ui.components.MainTab
import com.cassiofernando.happi.ui.screens.BackupScreen
import com.cassiofernando.happi.ui.screens.CalendarScreen
import com.cassiofernando.happi.ui.screens.EditBirthdayScreen
import com.cassiofernando.happi.ui.screens.LicenseScreen
import com.cassiofernando.happi.ui.screens.PrivacyScreen
import com.cassiofernando.happi.ui.screens.TagsScreen
import com.cassiofernando.happi.ui.screens.UpcomingScreen
import com.cassiofernando.happi.ui.theme.ExpressiveEasing
import com.cassiofernando.happi.ui.theme.HappiTheme
import com.cassiofernando.happi.ui.theme.StandardEasing
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import java.time.Duration
import java.time.ZonedDateTime

private object Routes {
    const val UPCOMING = "upcoming"
    const val CALENDAR = "calendar"
    const val TAGS = "tags"
    const val EDIT = "edit?birthdayId={birthdayId}"
    const val BACKUP = "backup"
    const val PRIVACY = "privacy"
    const val LICENSES = "licenses"
}

private const val BIRTHDAY_ID_ARGUMENT = "birthdayId"

private fun editRoute(birthdayId: String?): String =
    if (birthdayId.isNullOrBlank()) "edit" else "edit?birthdayId=${Uri.encode(birthdayId)}"

@Composable
fun HappiApp(viewModel: HappiViewModel) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val navController = rememberNavController()
    val snackbarHostState = remember { SnackbarHostState() }
    val resources = LocalResources.current
    val scope = rememberCoroutineScope()
    val lifecycleOwner = LocalLifecycleOwner.current
    val backStackEntry by navController.currentBackStackEntryAsState()
    val currentRoute = backStackEntry?.destination?.route
    val showBottomBar = currentRoute == Routes.UPCOMING || currentRoute == Routes.CALENDAR
    val selectedTab = if (currentRoute == Routes.CALENDAR) MainTab.Calendar else MainTab.Upcoming

    fun showMessage(message: String) {
        scope.launch {
            snackbarHostState.currentSnackbarData?.dismiss()
            snackbarHostState.showSnackbar(
                message = message,
                duration = SnackbarDuration.Short,
            )
        }
    }

    LaunchedEffect(viewModel, resources) {
        viewModel.events.collect { event ->
            snackbarHostState.currentSnackbarData?.dismiss()
            snackbarHostState.showSnackbar(
                message = event.message(resources),
                duration = SnackbarDuration.Short,
            )
        }
    }

    LaunchedEffect(viewModel, lifecycleOwner) {
        lifecycleOwner.repeatOnLifecycle(Lifecycle.State.STARTED) {
            while (true) {
                viewModel.refreshToday()
                val now = ZonedDateTime.now()
                val nextMidnight = now.toLocalDate().plusDays(1).atStartOfDay(now.zone)
                delay(Duration.between(now, nextMidnight).toMillis().coerceAtLeast(1_000L))
            }
        }
    }

    fun navigateToTab(route: String) {
        navController.navigate(route) {
            popUpTo(navController.graph.findStartDestination().id) { saveState = true }
            launchSingleTop = true
            restoreState = true
        }
    }

    HappiTheme {
        Scaffold(
            modifier = Modifier.fillMaxSize(),
            containerColor = MaterialTheme.colorScheme.background,
            contentWindowInsets = WindowInsets(0, 0, 0, 0),
            snackbarHost = {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .imePadding()
                        .then(if (showBottomBar) Modifier else Modifier.navigationBarsPadding())
                        .padding(horizontal = 16.dp, vertical = 8.dp),
                    contentAlignment = Alignment.BottomCenter,
                ) {
                    SnackbarHost(hostState = snackbarHostState) { data ->
                        Snackbar(
                            snackbarData = data,
                            shape = RoundedCornerShape(14.dp),
                            containerColor = MaterialTheme.colorScheme.inverseSurface,
                            contentColor = MaterialTheme.colorScheme.inverseOnSurface,
                            actionColor = MaterialTheme.colorScheme.inversePrimary,
                        )
                    }
                }
            },
            bottomBar = {
                if (showBottomBar) {
                    HappiBottomBar(
                        selected = selectedTab,
                        onSelect = { tab ->
                            navigateToTab(
                                if (tab == MainTab.Upcoming) Routes.UPCOMING else Routes.CALENDAR,
                            )
                        },
                        onAddBirthday = { navController.navigate(editRoute(null)) },
                    )
                }
            },
        ) { innerPadding ->
            NavHost(
                navController = navController,
                startDestination = Routes.UPCOMING,
                modifier = Modifier
                    .fillMaxSize()
                    .padding(bottom = innerPadding.calculateBottomPadding()),
                enterTransition = {
                    slideInHorizontally(
                        animationSpec = tween(320, easing = ExpressiveEasing),
                    ) { width -> width / 6 } + fadeIn(tween(200))
                },
                exitTransition = { fadeOut(tween(140)) },
                popEnterTransition = { fadeIn(tween(200)) },
                popExitTransition = {
                    slideOutHorizontally(
                        animationSpec = tween(260, easing = StandardEasing),
                    ) { width -> width / 6 } + fadeOut(tween(160))
                },
            ) {
                composable(Routes.UPCOMING) {
                    UpcomingScreen(
                        uiState = uiState,
                        onManageTags = { navController.navigate(Routes.TAGS) { launchSingleTop = true } },
                        onOpenBackup = { navController.navigate(Routes.BACKUP) { launchSingleTop = true } },
                        onAddBirthday = { navController.navigate(editRoute(null)) },
                        onEditBirthday = { id -> navController.navigate(editRoute(id)) },
                        onSelectTag = viewModel::setActiveTag,
                        onSearchQueryChange = viewModel::setSearchQuery,
                        onToggleGrouping = viewModel::toggleGrouping,
                        onClearFilters = viewModel::clearFilters,
                    )
                }
                composable(Routes.CALENDAR) {
                    CalendarScreen(
                        uiState = uiState,
                        onManageTags = { navController.navigate(Routes.TAGS) { launchSingleTop = true } },
                        onOpenBackup = { navController.navigate(Routes.BACKUP) { launchSingleTop = true } },
                        onSelectTag = viewModel::setActiveTag,
                        onPreviousMonth = { viewModel.changeMonth(-1) },
                        onNextMonth = { viewModel.changeMonth(1) },
                        onSelectDay = viewModel::selectDay,
                        onClearSelectedDay = viewModel::clearSelectedDay,
                        onEditBirthday = { id -> navController.navigate(editRoute(id)) },
                    )
                }
                composable(
                    route = Routes.EDIT,
                    arguments = listOf(
                        navArgument(BIRTHDAY_ID_ARGUMENT) {
                            type = NavType.StringType
                            nullable = true
                            defaultValue = null
                        },
                    ),
                ) { entry ->
                    EditBirthdayScreen(
                        uiState = uiState,
                        birthdayId = entry.arguments
                            ?.getString(BIRTHDAY_ID_ARGUMENT)
                            ?.takeIf(String::isNotBlank),
                        onBack = { navController.popBackStack() },
                        onSave = viewModel::saveBirthday,
                        onDelete = viewModel::deleteBirthday,
                        onCreateTag = viewModel::createTag,
                    )
                }
                composable(Routes.TAGS) {
                    TagsScreen(
                        uiState = uiState,
                        onBack = { navController.popBackStack() },
                        onCreateTag = viewModel::createTag,
                        onRenameTag = viewModel::renameTag,
                        onDeleteTag = viewModel::deleteTag,
                    )
                }
                composable(Routes.BACKUP) {
                    BackupScreen(
                        uiState = uiState,
                        onBack = { navController.popBackStack() },
                        onOpenPrivacy = { navController.navigate(Routes.PRIVACY) },
                        onOpenLicenses = { navController.navigate(Routes.LICENSES) },
                        onImportBirthdays = viewModel::importBirthdays,
                        onShowMessage = ::showMessage,
                    )
                }
                composable(Routes.PRIVACY) {
                    PrivacyScreen(onBack = { navController.popBackStack() })
                }
                composable(Routes.LICENSES) {
                    LicenseScreen(onBack = { navController.popBackStack() })
                }
            }
        }
    }
}

private fun HappiEvent.message(resources: Resources): String = when (this) {
    is HappiEvent.BirthdaysImported -> resources.getQuantityString(
        R.plurals.backup_imported,
        count,
        count,
    )

    HappiEvent.BirthdaySaved -> resources.getString(R.string.birthday_saved)

    HappiEvent.BirthdayDeleted -> resources.getString(R.string.birthday_deleted)

    HappiEvent.TagCreated -> resources.getString(R.string.tag_created)

    HappiEvent.TagRenamed -> resources.getString(R.string.tag_renamed)

    HappiEvent.TagDeleted -> resources.getString(R.string.tag_deleted)

    HappiEvent.TagDuplicate -> resources.getString(R.string.tag_duplicate)

    HappiEvent.Failure -> resources.getString(R.string.error_generic)
}
