package com.hitech.ui.teacher

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.hitech.data.remote.StudentCreateRequest
import com.hitech.data.remote.StudentUpdateRequest
import com.hitech.data.repository.StudentRepository
import com.hitech.domain.Resource
import com.hitech.domain.model.Credentials
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class StudentForm(
    val fullName: String = "",
    val rollNo: String = "",
    val className: String = "",
    val section: String = "",
    val parentPhone: String = "",
    val username: String = "",
    val password: String = "", // empty => server generates one
)

data class StudentFormUi(
    val form: StudentForm = StudentForm(),
    val isEdit: Boolean = false,
    val loading: Boolean = false,
    val saving: Boolean = false,
    val error: String? = null,
    val credentials: Credentials? = null, // shown once after creating
    val done: Boolean = false,
)

@HiltViewModel
class StudentFormViewModel @Inject constructor(
    savedState: SavedStateHandle,
    private val repo: StudentRepository,
) : ViewModel() {

    private val studentId: String? = savedState["id"] // null => "add" mode

    private val _ui = MutableStateFlow(StudentFormUi(isEdit = studentId != null, loading = studentId != null))
    val ui: StateFlow<StudentFormUi> = _ui.asStateFlow()

    init { load() }

    fun load() {
        val id = studentId ?: return // add mode: nothing to load
        _ui.update { it.copy(loading = true, error = null) }
        viewModelScope.launch {
            when (val r = repo.get(id)) {
                is Resource.Success -> _ui.update {
                    val u = r.data
                    it.copy(
                        loading = false,
                        form = StudentForm(
                            fullName = u.fullName, rollNo = u.rollNo.orEmpty(), className = u.className.orEmpty(),
                            section = u.section.orEmpty(), parentPhone = u.parentPhone.orEmpty(), username = u.username,
                        ),
                    )
                }
                is Resource.Error -> _ui.update { it.copy(loading = false, error = r.message) }
            }
        }
    }

    fun change(transform: (StudentForm) -> StudentForm) =
        _ui.update { it.copy(form = transform(it.form), error = null) }

    fun save() {
        val f = _ui.value.form
        if (_ui.value.saving) return
        val missing = when {
            f.fullName.isBlank() -> "Full name is required"
            f.rollNo.isBlank() -> "Roll no is required"
            f.className.isBlank() -> "Class is required"
            f.section.isBlank() -> "Section is required"
            f.parentPhone.isBlank() -> "Parent phone is required"
            studentId == null && f.username.isBlank() -> "Username is required"
            else -> null
        }
        if (missing != null) return _ui.update { it.copy(error = missing) }

        _ui.update { it.copy(saving = true, error = null) }
        viewModelScope.launch {
            if (studentId == null) {
                val req = StudentCreateRequest(
                    fullName = f.fullName.trim(), rollNo = f.rollNo.trim(), className = f.className.trim(),
                    section = f.section.trim(), parentPhone = f.parentPhone.trim(),
                    username = f.username.trim(), password = f.password.ifEmpty { null },
                )
                when (val r = repo.create(req)) {
                    is Resource.Success -> _ui.update {
                        it.copy(
                            saving = false,
                            credentials = Credentials(r.data.student.username, r.data.generatedPassword ?: f.password),
                        )
                    }
                    is Resource.Error -> _ui.update { it.copy(saving = false, error = r.message) }
                }
            } else {
                val req = StudentUpdateRequest(
                    fullName = f.fullName.trim(), rollNo = f.rollNo.trim(), className = f.className.trim(),
                    section = f.section.trim(), parentPhone = f.parentPhone.trim(),
                )
                when (val r = repo.update(studentId, req)) {
                    is Resource.Success -> _ui.update { it.copy(saving = false, done = true) }
                    is Resource.Error -> _ui.update { it.copy(saving = false, error = r.message) }
                }
            }
        }
    }

    fun credentialsShown() = _ui.update { it.copy(credentials = null, done = true) }
}
