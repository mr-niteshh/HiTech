package com.hitech.data.repository

import com.hitech.data.remote.*
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaTypeOrNull
import okhttp3.MultipartBody
import okhttp3.RequestBody.Companion.toRequestBody
import javax.inject.Inject
import javax.inject.Singleton

/** Thin wrapper over the school-module endpoints; every call returns a [Resource]. */
@Singleton
class SchoolRepository @Inject constructor(private val api: ApiService) {

    suspend fun notifications(kind: String?, unreadOnly: Boolean, limit: Int = 50) =
        safeApiCall { api.notifications(kind, unreadOnly, limit) }
    suspend fun registerDevice(token: String) = safeApiCall { api.registerDevice(DeviceTokenRequest(token)) }
    suspend fun markNotificationsRead() = safeApiCall { api.markNotificationsRead() }
    suspend fun notifyPrefs() = safeApiCall { api.notifyPrefs() }
    suspend fun saveNotifyPrefs(p: NotifyPrefsDto) = safeApiCall { api.saveNotifyPrefs(p) }
    suspend fun classSections() = safeApiCall { api.classSections() }
    suspend fun classes() = safeApiCall { api.studentClasses() }
    suspend fun sections(cls: String) = safeApiCall { api.studentSections(cls) }

    // attendance
    suspend fun roster(cls: String, sec: String, date: String) = safeApiCall { api.attendanceRoster(cls, sec, date) }
    suspend fun saveAttendance(req: SaveAttendanceRequest) = safeApiCall { api.saveAttendance(req) }
    suspend fun attendanceReport(cls: String, sec: String, month: String) =
        safeApiCall { api.attendanceReport(cls, sec, month) }
    suspend fun myAttendance(month: String) = safeApiCall { api.myAttendance(month) }
    suspend fun studentAttendance(id: String, month: String) = safeApiCall { api.studentAttendance(id, month) }

    // homework
    suspend fun homework(cls: String?, sec: String?) = safeApiCall { api.listHomework(cls, sec) }
    suspend fun createHomework(req: HomeworkRequest) = safeApiCall { api.createHomework(req) }
    suspend fun updateHomework(id: String, req: HomeworkRequest) = safeApiCall { api.updateHomework(id, req) }
    suspend fun deleteHomework(id: String) = safeApiCall { api.deleteHomework(id) }
    suspend fun myHomework() = safeApiCall { api.myHomework() }
    suspend fun setHomeworkDone(id: String, done: Boolean) = safeApiCall { api.setHomeworkDone(id, DoneRequest(done)) }

    // files
    suspend fun uploadFile(name: String, mime: String, bytes: ByteArray) = safeApiCall {
        val part = MultipartBody.Part.createFormData("file", name, bytes.toRequestBody(mime.toMediaTypeOrNull()))
        api.uploadFile(part)
    }

    suspend fun downloadFile(id: String) = safeApiCall {
        withContext(Dispatchers.IO) { api.downloadFile(id).use { it.bytes() } }
    }

    // notices
    suspend fun notices() = safeApiCall { api.notices() }
    suspend fun createNotice(req: NoticeRequest) = safeApiCall { api.createNotice(req) }
    suspend fun deleteNotice(id: String) = safeApiCall { api.deleteNotice(id) }

    // marks
    suspend fun exams() = safeApiCall { api.exams() }
    suspend fun markSheet(cls: String, sec: String, exam: String, subject: String) =
        safeApiCall { api.markSheet(cls, sec, exam, subject) }
    suspend fun saveMarks(req: SaveMarksRequest) = safeApiCall { api.saveMarks(req) }
    suspend fun myMarks() = safeApiCall { api.myMarks() }
    suspend fun studentMarks(id: String) = safeApiCall { api.studentMarks(id) }

    // timetable
    suspend fun timetable(cls: String?, sec: String?) = safeApiCall { api.timetable(cls, sec) }
    suspend fun saveTimetableDay(req: SaveDayRequest) = safeApiCall { api.saveTimetableDay(req) }

    // fees
    suspend fun myFees() = safeApiCall { api.myFees() }
    suspend fun feeOverview(cls: String?, onlyDue: Boolean) = safeApiCall { api.feeOverview(cls, onlyDue) }
    suspend fun studentFees(id: String) = safeApiCall { api.studentFees(id) }
    suspend fun setFeeTotal(id: String, total: Double) = safeApiCall { api.setFeeTotal(id, FeeTotalRequest(total)) }
    suspend fun addPayment(id: String, req: PaymentRequest) = safeApiCall { api.addPayment(id, req) }
    suspend fun deletePayment(id: String, pid: String) = safeApiCall { api.deletePayment(id, pid) }

    // dashboards
    suspend fun teacherDashboard() = safeApiCall { api.teacherDashboard() }
    suspend fun studentDashboard() = safeApiCall { api.studentDashboard() }
}

