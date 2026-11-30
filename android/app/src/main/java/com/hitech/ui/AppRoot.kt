package com.hitech.ui

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.hitech.domain.model.Role
import com.hitech.ui.auth.LoginScreen
import com.hitech.ui.common.LoadingBox
import com.hitech.ui.student.StudentHome
import com.hitech.ui.teacher.TeacherHome

/** Switches the whole app by session state. The role decides which UI the user can even see. */
@Composable
fun AppRoot(vm: SessionViewModel = hiltViewModel()) {
    val state by vm.state.collectAsStateWithLifecycle()
    when (val s = state) {
        SessionState.Loading -> LoadingBox()
        SessionState.LoggedOut -> LoginScreen()
        is SessionState.LoggedIn -> when (s.session.role) {
            Role.TEACHER -> TeacherHome(session = s.session, onLogout = vm::logout)
            Role.STUDENT -> StudentHome(session = s.session, onLogout = vm::logout)
        }
    }
}
