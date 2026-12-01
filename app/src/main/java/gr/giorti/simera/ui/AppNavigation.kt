package gr.giorti.simera.ui

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CalendarMonth
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.People
import androidx.compose.material.icons.filled.PersonAdd
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.CenterAlignedTopAppBar
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.NavHostController
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import gr.giorti.simera.AppContainer
import gr.giorti.simera.R
import gr.giorti.simera.ui.calendar.CalendarScreen
import gr.giorti.simera.ui.home.HomeScreen
import gr.giorti.simera.ui.people.PeopleScreen
import gr.giorti.simera.ui.person.PersonDetailScreen
import gr.giorti.simera.ui.person.PersonEditScreen
import gr.giorti.simera.ui.review.ReviewScreen
import gr.giorti.simera.ui.settings.SettingsScreen
import androidx.compose.ui.res.stringResource

private enum class Tab(val route: String, val label: String, val icon: ImageVector) {
    HOME("home", "Σήμερα", Icons.Filled.Home),
    CALENDAR("calendar", "Ημερολόγιο", Icons.Filled.CalendarMonth),
    PEOPLE("people", "Λίστα", Icons.Filled.People),
}

private fun NavHostController.openPerson(id: Long) = navigate("person/$id")
private fun NavHostController.editPerson(id: Long) = navigate("edit/$id")

@Composable
fun AppNavigation(container: AppContainer, openPersonId: Long?, onPersonOpened: () -> Unit) {
    val nav = rememberNavController()

    LaunchedEffect(openPersonId) {
        if (openPersonId != null) {
            nav.openPerson(openPersonId)
            onPersonOpened()
        }
    }

    NavHost(nav, startDestination = "tabs") {
        composable("tabs") { TabsScaffold(container, nav) }
        composable(
            "person/{id}",
            arguments = listOf(navArgument("id") { type = NavType.LongType }),
        ) { entry ->
            val id = entry.arguments?.getLong("id") ?: 0L
            PersonDetailScreen(
                container, id,
                onEdit = { nav.editPerson(id) },
                onBack = { nav.popBackStack() },
            )
        }
        composable(
            "edit/{id}",
            arguments = listOf(navArgument("id") { type = NavType.LongType }),
        ) { entry ->
            val id = entry.arguments?.getLong("id") ?: 0L
            PersonEditScreen(
                container, id,
                onDone = { savedId ->
                    nav.popBackStack()
                    if (id == 0L) nav.openPerson(savedId)
                },
                onBack = { nav.popBackStack() },
            )
        }
        composable("settings") { SettingsScreen(container, onBack = { nav.popBackStack() }) }
        composable("review") {
            ReviewScreen(
                container,
                onEdit = { nav.editPerson(it) },
                onBack = { nav.popBackStack() },
            )
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun TabsScaffold(container: AppContainer, rootNav: NavHostController) {
    val tabNav = rememberNavController()
    val backStack by tabNav.currentBackStackEntryAsState()
    val current = backStack?.destination?.route ?: Tab.HOME.route
    var showAddOptions by rememberSaveable { mutableStateOf(false) }

    Scaffold(
        topBar = {
            CenterAlignedTopAppBar(
                title = { Text(stringResource(R.string.app_name)) },
                actions = {
                    IconButton(onClick = { rootNav.navigate("settings") }) {
                        Icon(Icons.Filled.Settings, contentDescription = "Ρυθμίσεις")
                    }
                },
            )
        },
        bottomBar = {
            NavigationBar {
                Tab.entries.forEach { tab ->
                    NavigationBarItem(
                        selected = current == tab.route,
                        onClick = {
                            tabNav.navigate(tab.route) {
                                popUpTo(tabNav.graph.findStartDestination().id) { saveState = true }
                                launchSingleTop = true
                                restoreState = true
                            }
                        },
                        icon = { Icon(tab.icon, contentDescription = null) },
                        label = { Text(tab.label) },
                    )
                }
            }
        },
        floatingActionButton = {
            if (current == Tab.PEOPLE.route) {
                ExtendedFloatingActionButton(
                    onClick = { showAddOptions = true },
                    icon = { Icon(Icons.Filled.PersonAdd, null) },
                    text = { Text("Προσθήκη") },
                )
            }
        },
    ) { padding ->
        val open: (Long) -> Unit = { rootNav.openPerson(it) }
        NavHost(tabNav, startDestination = Tab.HOME.route) {
            composable(Tab.HOME.route) { HomeScreen(container, padding, open) }
            composable(Tab.CALENDAR.route) { CalendarScreen(container, padding, open) }
            composable(Tab.PEOPLE.route) {
                PeopleScreen(
                    container, padding,
                    showAddOptions = showAddOptions,
                    onAddOptionsDismissed = { showAddOptions = false },
                    onAddManually = { rootNav.editPerson(0) },
                    onOpenPerson = open,
                    onReview = { rootNav.navigate("review") },
                )
            }
        }
    }
}
