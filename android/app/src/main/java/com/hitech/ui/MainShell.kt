package com.hitech.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.ui.draw.clip
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AccountCircle
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Menu
import androidx.compose.material.icons.filled.Person
import androidx.compose.material3.Icon
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.unit.dp
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.NavHostController
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import com.hitech.domain.model.Role
import com.hitech.domain.model.Session
import com.hitech.ui.attendance.MyAttendanceScreen
import com.hitech.ui.attendance.TeacherAttendanceScreen
import com.hitech.ui.common.BLabel
import com.hitech.ui.common.WelcomeBanner
import com.hitech.utils.Dates
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.compose.runtime.getValue
import com.hitech.ui.common.brutalBox
import com.hitech.ui.fees.FeeDetailScreen
import com.hitech.ui.fees.FeeOverviewScreen
import com.hitech.ui.home.MenuScreen
import com.hitech.ui.home.StudentDashboardScreen
import com.hitech.ui.home.TeacherDashboardScreen
import com.hitech.ui.homework.HomeworkFormScreen
import com.hitech.ui.homework.StudentHomeworkScreen
import com.hitech.ui.homework.TeacherHomeworkScreen
import com.hitech.ui.marks.MarksEntryScreen
import com.hitech.ui.marks.ReportCardScreen
import com.hitech.ui.notices.NoticesScreen
import com.hitech.ui.profile.ProfileScreen
import com.hitech.ui.teacher.StudentDetailScreen
import com.hitech.ui.teacher.StudentFormScreen
import com.hitech.ui.teacher.StudentsScreen
import com.hitech.ui.teacher.TeachersScreen
import com.hitech.ui.theme.B
import com.hitech.ui.theme.BDim
import com.hitech.ui.theme.BType
import com.hitech.ui.timetable.StudentTimetableScreen
import com.hitech.ui.timetable.TeacherTimetableScreen

private data class NavTab(val route: String, val label: String, val icon: ImageVector)

private val teacherTabs = listOf(
    NavTab("home", "Home", Icons.Filled.Home),
    NavTab("students", "Students", Icons.Filled.Person),
    NavTab("menu", "Menu", Icons.Filled.Menu),
    NavTab("profile", "Profile", Icons.Filled.AccountCircle),
)
private val studentTabs = listOf(
    NavTab("home", "Home", Icons.Filled.Home),
    NavTab("homework", "Homework", Icons.Filled.Edit),
    NavTab("menu", "Menu", Icons.Filled.Menu),
    NavTab("profile", "Profile", Icons.Filled.AccountCircle),
)

private fun NavHostController.goTab(route: String) = navigate(route) {
    popUpTo(graph.findStartDestination().id) { saveState = true }
    launchSingleTop = true
    restoreState = true
}

@Composable
private fun NavItem(tab: NavTab, selected: Boolean, onClick: () -> Unit, modifier: Modifier = Modifier) {
    Column(
        modifier
            .clickable(onClick = onClick)
            .padding(vertical = 6.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(2.dp),
    ) {
        Box(
            Modifier
                .then(
                    if (selected) Modifier.background(B.c.yellow, RoundedCornerShape(20.dp)).border(2.dp, B.c.ink, RoundedCornerShape(20.dp))
                    else Modifier,
                )
                .padding(horizontal = 16.dp, vertical = 4.dp),
        ) { Icon(tab.icon, tab.label, tint = if (selected) B.c.onAccent else B.c.ink) }
        BLabel(tab.label, color = B.c.ink)
    }
}

/** Phone bottom bar item: selected tab = yellow pill with icon + name, others = icon only. */
@Composable
private fun BottomItem(tab: NavTab, selected: Boolean, onClick: () -> Unit) {
    val shape = RoundedCornerShape(22.dp)
    Row(
        Modifier
            .height(40.dp)
            .then(if (selected) Modifier.background(B.c.yellow, shape).border(2.5.dp, B.c.ink, shape) else Modifier)
            .clip(shape)
            .clickable(onClick = onClick)
            .padding(horizontal = if (selected) 14.dp else 12.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        Icon(tab.icon, tab.label, tint = if (selected) B.c.onAccent else B.c.ink)
        if (selected) BLabel(tab.label, color = B.c.onAccent)
    }
}

/** Phones: bottom bar. Tablets / landscape / foldables (>= 600dp): side rail. */
@Composable
fun MainShell(session: Session, onLogout: () -> Unit) {
    val teacher = session.role == Role.TEACHER
    val admin = !teacher || session.isAdmin
    androidx.compose.runtime.CompositionLocalProvider(com.hitech.ui.common.LocalIsAdmin provides admin) {
    ShellBody(session, onLogout, teacher, admin)
    }
}

@Composable
private fun ShellBody(session: Session, onLogout: () -> Unit, teacher: Boolean, admin: Boolean) {
    val tabs = if (teacher) teacherTabs else studentTabs
    val nav = rememberNavController()
    val route = nav.currentBackStackEntryAsState().value?.destination?.route
    val showNav = tabs.any { it.route == route }
    val wide = LocalConfiguration.current.screenWidthDp >= 600
    val open: (String) -> Unit = { nav.navigate(it) }
    val back: () -> Unit = { nav.popBackStack() }
    val idArg = listOf(navArgument("id") { type = NavType.StringType })
    val greet: GreetingViewModel = hiltViewModel()
    val showGreet by greet.show.collectAsStateWithLifecycle()
    androidx.compose.runtime.LaunchedEffect(session.userId) { greet.check(session.userId) }

    Row(Modifier.fillMaxSize().background(B.c.bg).statusBarsPadding().imePadding()) {
        if (wide && showNav) {
            Box(Modifier.fillMaxHeight().navigationBarsPadding().padding(start = 12.dp, end = 12.dp + BDim.shadow, top = 12.dp, bottom = 12.dp + BDim.shadow)) {
                Column(
                    Modifier.width(84.dp).fillMaxHeight().brutalBox(B.c.surface, B.c.ink, radius = 30.dp).padding(vertical = 8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterVertically),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) { tabs.forEach { NavItem(it, route == it.route, { nav.goTab(it.route) }, Modifier.fillMaxWidth()) } }
            }
        }
        Column(Modifier.weight(1f).fillMaxHeight()) {
            Box(Modifier.weight(1f).fillMaxWidth()) {
                NavHost(nav, startDestination = "home", modifier = Modifier.fillMaxSize()) {
                    composable("home") {
                        if (teacher) TeacherDashboardScreen(session.fullName, open) else StudentDashboardScreen(session.fullName, open)
                    }
                    composable("menu") { MenuScreen(teacher, open) }
                    composable("profile") { ProfileScreen(onLogout) }
                    composable("notices") { NoticesScreen(teacher, back) }
                    composable("timetable") { if (teacher) TeacherTimetableScreen(back) else StudentTimetableScreen(back) }
                    composable("marks") { if (teacher) MarksEntryScreen(back) else ReportCardScreen(back) }
                    composable("attendance") { if (teacher) TeacherAttendanceScreen(back) else MyAttendanceScreen(back) }
                    composable("homework") {
                        if (teacher) TeacherHomeworkScreen(back, { nav.navigate("homework_new") }) else StudentHomeworkScreen(back)
                    }
                    composable("fees") { if (!teacher) FeeDetailScreen(back) else if (admin) FeeOverviewScreen(back, { nav.navigate("fees/$it") }) else NoAccess(back) }

                    if (teacher) {
                        composable("homework_new") { HomeworkFormScreen(back) }
                        composable("fees/{id}", arguments = idArg) { if (admin) FeeDetailScreen(back) else NoAccess(back) }
                        composable("teachers") { if (admin) TeachersScreen(session.userId, back) else NoAccess(back) }
                        composable("students") {
                            StudentsScreen(onAdd = { nav.navigate("add_student") }, onOpen = { nav.navigate("student/$it") })
                        }
                        composable("add_student") { StudentFormScreen(onBack = back) }
                        composable("student/{id}", arguments = idArg) {
                            StudentDetailScreen(onBack = back, onEdit = { nav.navigate("student/$it/edit") }, onOpen = { id, what -> nav.navigate("student/$id/$what") })
                        }
                        composable("student/{id}/edit", arguments = idArg) { StudentFormScreen(onBack = back) }
                        composable("student/{id}/marks", arguments = idArg) { ReportCardScreen(back) }
                        composable("student/{id}/attendance", arguments = idArg) { MyAttendanceScreen(back) }
                        composable("student/{id}/fees", arguments = idArg) { if (admin) FeeDetailScreen(back) else NoAccess(back) }
                    }
                }
                if (!wide && showNav) {
                    Box(
                        Modifier.align(Alignment.BottomCenter).fillMaxWidth().height(28.dp)
                            .background(androidx.compose.ui.graphics.Brush.verticalGradient(listOf(androidx.compose.ui.graphics.Color.Transparent, B.c.bg))),
                    )
                }
                WelcomeBanner(
                    title = Dates.greeting() + ", " + session.fullName.substringBefore(' ') + "!",
                    subtitle = "Welcome back to HiTech School",
                    visible = showGreet,
                    onDismiss = greet::dismiss,
                    modifier = Modifier.align(Alignment.TopCenter).padding(top = 34.dp),
                )
            }
            if (!wide && showNav) {
                Box(Modifier.fillMaxWidth().navigationBarsPadding().padding(start = 18.dp, end = 18.dp + BDim.shadow, top = 2.dp, bottom = 8.dp + BDim.shadow)) {
                    Row(
                        Modifier.fillMaxWidth().brutalBox(B.c.surface, B.c.ink, radius = 30.dp).padding(horizontal = 6.dp, vertical = 5.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        tabs.forEach { BottomItem(it, route == it.route) { nav.goTab(it.route) } }
                    }
                }
            }
        }
    }
}


@Composable
private fun NoAccess(onBack: () -> Unit) {
    com.hitech.ui.common.BScreen("No access", onBack = onBack) {
        com.hitech.ui.common.EmptyBox("Only the admin can open this section.")
    }
}
