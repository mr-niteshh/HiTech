package com.hitech.ui.teacher

import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AccountBox
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.Icon
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import com.hitech.domain.model.Session
import com.hitech.ui.profile.ProfileScreen

private data class Tab(val route: String, val label: String, val icon: ImageVector)

private val tabs = listOf(
    Tab("dashboard", "Home", Icons.Filled.Home),
    Tab("students", "Students", Icons.Filled.Person),
    Tab("teachers", "Teachers", Icons.Filled.AccountBox),
    Tab("profile", "Profile", Icons.Filled.Settings),
)

@Composable
fun TeacherHome(session: Session, onLogout: () -> Unit) {
    val nav = rememberNavController()
    val route = nav.currentBackStackEntryAsState().value?.destination?.route

    Scaffold(
        bottomBar = {
            // Bottom bar only on the 4 top-level tabs, hidden on detail/form screens
            if (tabs.any { it.route == route }) {
                NavigationBar {
                    tabs.forEach { tab ->
                        NavigationBarItem(
                            selected = route == tab.route,
                            onClick = {
                                nav.navigate(tab.route) {
                                    popUpTo(nav.graph.findStartDestination().id) { saveState = true }
                                    launchSingleTop = true
                                    restoreState = true
                                }
                            },
                            icon = { Icon(tab.icon, contentDescription = tab.label) },
                            label = { Text(tab.label) },
                        )
                    }
                }
            }
        },
    ) { padding ->
        val idArg = listOf(navArgument("id") { type = NavType.StringType })
        NavHost(nav, startDestination = "dashboard", modifier = Modifier.padding(padding)) {
            composable("dashboard") {
                TeacherDashboardScreen(name = session.fullName, onAddStudent = { nav.navigate("add_student") })
            }
            composable("students") {
                StudentsScreen(onAdd = { nav.navigate("add_student") }, onOpen = { nav.navigate("student/$it") })
            }
            composable("add_student") { StudentFormScreen(onBack = { nav.popBackStack() }) }
            composable("student/{id}", arguments = idArg) {
                StudentDetailScreen(
                    onBack = { nav.popBackStack() },
                    onEdit = { nav.navigate("student/$it/edit") },
                )
            }
            composable("student/{id}/edit", arguments = idArg) { StudentFormScreen(onBack = { nav.popBackStack() }) }
            composable("teachers") { TeachersScreen(currentUserId = session.userId) }
            composable("profile") { ProfileScreen(onLogout = onLogout) }
        }
    }
}
