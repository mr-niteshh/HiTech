package com.hitech.data.remote

import com.google.gson.annotations.SerializedName

data class LoginRequest(val username: String, val password: String)

data class RefreshRequest(@SerializedName("refresh_token") val refreshToken: String)

data class ChangePasswordRequest(
    @SerializedName("old_password") val oldPassword: String,
    @SerializedName("new_password") val newPassword: String,
)

data class UserDto(
    val id: String,
    val username: String,
    @SerializedName("full_name") val fullName: String,
    val role: String,
    @SerializedName("is_active") val isActive: Boolean = true,
    @SerializedName("roll_no") val rollNo: String? = null,
    @SerializedName("class_name") val className: String? = null,
    val section: String? = null,
    @SerializedName("parent_phone") val parentPhone: String? = null,
    @SerializedName("is_admin") val isAdmin: Boolean? = null,
    val classes: List<String>? = null,
)

data class TokenResponse(
    @SerializedName("access_token") val accessToken: String,
    @SerializedName("refresh_token") val refreshToken: String,
    val user: UserDto,
)

data class PageDto<T>(
    val items: List<T>,
    val total: Int,
    val page: Int,
    @SerializedName("page_size") val pageSize: Int,
)

// Gson skips null fields, so optional fields are simply left out of the JSON body.
data class StudentCreateRequest(
    @SerializedName("full_name") val fullName: String,
    @SerializedName("roll_no") val rollNo: String,
    @SerializedName("class_name") val className: String,
    val section: String,
    @SerializedName("parent_phone") val parentPhone: String,
    val username: String,
    val password: String? = null,
)

data class StudentUpdateRequest(
    @SerializedName("full_name") val fullName: String? = null,
    @SerializedName("roll_no") val rollNo: String? = null,
    @SerializedName("class_name") val className: String? = null,
    val section: String? = null,
    @SerializedName("parent_phone") val parentPhone: String? = null,
    @SerializedName("is_active") val isActive: Boolean? = null,
)

data class StudentCreatedDto(
    val student: UserDto,
    @SerializedName("generated_password") val generatedPassword: String? = null,
)

data class PasswordResetRequest(@SerializedName("new_password") val newPassword: String? = null)

data class PasswordResetResponse(
    @SerializedName("generated_password") val generatedPassword: String? = null,
)

data class TeacherCreateRequest(
    @SerializedName("full_name") val fullName: String,
    val username: String,
    val password: String,
)

data class TeacherUpdateRequest(
    @SerializedName("is_active") val isActive: Boolean? = null,
    @SerializedName("is_admin") val isAdmin: Boolean? = null,
    val classes: List<String>? = null,
)

// ===================================================================== school modules

data class RosterItemDto(
    @SerializedName("student_id") val studentId: String,
    @SerializedName("full_name") val fullName: String,
    @SerializedName("roll_no") val rollNo: String,
    val status: String? = null,
)

data class RosterDto(val date: String, val items: List<RosterItemDto>)

data class AttendanceMarkDto(@SerializedName("student_id") val studentId: String, val status: String)

data class SaveAttendanceRequest(
    @SerializedName("class_name") val className: String,
    val section: String,
    val date: String,
    val records: List<AttendanceMarkDto>,
)

data class AttendanceReportRowDto(
    @SerializedName("student_id") val studentId: String,
    @SerializedName("full_name") val fullName: String,
    @SerializedName("roll_no") val rollNo: String,
    val present: Int,
    val absent: Int,
    val late: Int,
    val total: Int,
    val percent: Double,
)

data class DayStatusDto(val date: String, val status: String)

data class AttendanceSummaryDto(
    val percent: Double,
    val present: Int,
    val absent: Int,
    val late: Int,
    val total: Int,
    val warning: Boolean,
    val month: String,
    @SerializedName("month_percent") val monthPercent: Double,
    val days: List<DayStatusDto>,
)

data class TodayStatsDto(val marked: Int, val present: Int, val percent: Double)

data class HomeworkDto(
    val id: String,
    @SerializedName("class_name") val className: String,
    val section: String,
    val subject: String,
    val title: String,
    val description: String = "",
    @SerializedName("due_date") val dueDate: String,
    @SerializedName("attachment_url") val attachmentUrl: String? = null,
    @SerializedName("attachment_id") val attachmentId: String? = null,
    @SerializedName("attachment_name") val attachmentName: String? = null,
    val done: Boolean? = null,
    val overdue: Boolean = false,
    @SerializedName("done_count") val doneCount: Int? = null,
)

data class HomeworkRequest(
    @SerializedName("class_name") val className: String,
    val section: String,
    val subject: String,
    val title: String,
    val description: String,
    @SerializedName("due_date") val dueDate: String,
    @SerializedName("attachment_url") val attachmentUrl: String? = null,
    @SerializedName("attachment_id") val attachmentId: String? = null,
    @SerializedName("attachment_name") val attachmentName: String? = null,
)

data class FileDto(val id: String, val name: String, val size: Long = 0, @SerializedName("content_type") val contentType: String = "")

data class DoneRequest(val done: Boolean)

data class NoticeDto(
    val id: String,
    val title: String,
    val body: String,
    @SerializedName("class_name") val className: String? = null,
    val author: String = "",
    @SerializedName("created_at") val createdAt: String = "",
)

data class NoticeRequest(
    val title: String,
    val body: String,
    @SerializedName("class_name") val className: String? = null,
)

data class MarkRowDto(
    @SerializedName("student_id") val studentId: String,
    @SerializedName("full_name") val fullName: String,
    @SerializedName("roll_no") val rollNo: String,
    val marks: Double? = null,
)

data class MarkSheetDto(@SerializedName("max_marks") val maxMarks: Double? = null, val items: List<MarkRowDto>)

data class MarkEntryDto(@SerializedName("student_id") val studentId: String, val marks: Double? = null)

data class SaveMarksRequest(
    @SerializedName("class_name") val className: String,
    val section: String,
    val exam: String,
    val subject: String,
    @SerializedName("max_marks") val maxMarks: Double,
    val entries: List<MarkEntryDto>,
)

data class SubjectMarkDto(
    val subject: String,
    val marks: Double,
    @SerializedName("max_marks") val maxMarks: Double,
    val percent: Double,
    val grade: String,
)

data class ExamCardDto(
    val exam: String,
    val subjects: List<SubjectMarkDto>,
    val total: Double,
    @SerializedName("max_total") val maxTotal: Double,
    val percent: Double,
    val grade: String,
)

data class ReportCardsDto(val student: UserDto, val exams: List<ExamCardDto>)

data class PeriodDto(
    val subject: String,
    val start: String,
    val end: String,
    val teacher: String? = null,
)

data class TimetableDto(
    @SerializedName("class_name") val className: String,
    val section: String,
    val days: Map<String, List<PeriodDto>>,
)

data class SaveDayRequest(
    @SerializedName("class_name") val className: String,
    val section: String,
    val day: String,
    val periods: List<PeriodDto>,
)

data class PaymentDto(val id: String, val amount: Double, val date: String, val note: String? = null)

data class FeeStatusDto(
    val student: UserDto,
    val total: Double,
    val paid: Double,
    val due: Double,
    val payments: List<PaymentDto>,
)

data class FeeRowDto(
    @SerializedName("student_id") val studentId: String,
    @SerializedName("full_name") val fullName: String,
    @SerializedName("class_name") val className: String,
    val section: String,
    @SerializedName("roll_no") val rollNo: String,
    val total: Double,
    val paid: Double,
    val due: Double,
)

data class FeeTotalRequest(@SerializedName("total_fee") val totalFee: Double)

data class PaymentRequest(val amount: Double, val date: String, val note: String? = null)

data class TeacherDashDto(
    val students: Int,
    val teachers: Int,
    @SerializedName("attendance_today") val attendanceToday: TodayStatsDto,
    @SerializedName("pending_homework") val pendingHomework: Int,
    val notices: List<NoticeDto>,
)

data class StudentDashDto(
    @SerializedName("attendance_percent") val attendancePercent: Double,
    @SerializedName("attendance_total") val attendanceTotal: Int,
    @SerializedName("attendance_warning") val attendanceWarning: Boolean,
    val today: String,
    @SerializedName("today_periods") val todayPeriods: List<PeriodDto>,
    @SerializedName("homework_pending") val homeworkPending: Int,
    val homework: List<HomeworkDto>,
    val notices: List<NoticeDto>,
)

data class NotificationDto(
    val id: String,
    val kind: String,
    val title: String,
    val body: String,
    @SerializedName("created_at") val createdAt: String,
    val read: Boolean,
)

data class NotificationListDto(val items: List<NotificationDto>, val unread: Int)

data class NotifyPrefsDto(val homework: Boolean, val attendance: Boolean, val notice: Boolean, val fees: Boolean)

data class DeviceTokenRequest(val token: String)
