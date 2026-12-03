package com.hitech.data.remote

import okhttp3.MultipartBody
import okhttp3.ResponseBody
import retrofit2.http.Body
import retrofit2.http.Multipart
import retrofit2.http.Part
import retrofit2.http.Streaming
import retrofit2.http.DELETE
import retrofit2.http.GET
import retrofit2.http.PATCH
import retrofit2.http.POST
import retrofit2.http.PUT
import retrofit2.http.Path
import retrofit2.http.Query

/** Calls that need NO access token (and must never trigger a token refresh). */
interface AuthApi {
    @POST("auth/login")
    suspend fun login(@Body body: LoginRequest): TokenResponse

    @POST("auth/refresh")
    suspend fun refresh(@Body body: RefreshRequest): TokenResponse

    @POST("auth/logout")
    suspend fun logout(@Body body: RefreshRequest)
}

/** Calls made with the Bearer token; 401 triggers an automatic refresh + retry. */
interface ApiService {
    @GET("auth/me")
    suspend fun me(): UserDto

    @POST("auth/change-password")
    suspend fun changePassword(@Body body: ChangePasswordRequest): TokenResponse

    // ---- students (teacher only) ----
    @GET("students")
    suspend fun listStudents(
        @Query("search") search: String?,
        @Query("class_name") className: String?,
        @Query("page") page: Int,
        @Query("page_size") pageSize: Int,
    ): PageDto<UserDto>

    @GET("students/classes")
    suspend fun studentClasses(): List<String>

    @GET("students/{id}")
    suspend fun getStudent(@Path("id") id: String): UserDto

    @POST("students")
    suspend fun createStudent(@Body body: StudentCreateRequest): StudentCreatedDto

    @PATCH("students/{id}")
    suspend fun updateStudent(@Path("id") id: String, @Body body: StudentUpdateRequest): UserDto

    @POST("students/{id}/reset-password")
    suspend fun resetStudentPassword(
        @Path("id") id: String,
        @Body body: PasswordResetRequest,
    ): PasswordResetResponse

    @DELETE("students/{id}")
    suspend fun deleteStudent(@Path("id") id: String)

    // ---- teachers (teacher only) ----
    @GET("teachers")
    suspend fun listTeachers(): List<UserDto>

    @POST("teachers")
    suspend fun createTeacher(@Body body: TeacherCreateRequest): UserDto

    @PATCH("teachers/{id}")
    suspend fun updateTeacher(@Path("id") id: String, @Body body: TeacherUpdateRequest): UserDto

    @DELETE("teachers/{id}")
    suspend fun deleteTeacher(@Path("id") id: String)

    @GET("students/class-sections")
    suspend fun classSections(): List<String>

    @GET("students/sections")
    suspend fun studentSections(@Query("class_name") className: String): List<String>

    // ---- attendance ----
    @GET("attendance/class")
    suspend fun attendanceRoster(
        @Query("class_name") className: String,
        @Query("section") section: String,
        @Query("date") date: String,
    ): RosterDto

    @PUT("attendance/class")
    suspend fun saveAttendance(@Body body: SaveAttendanceRequest)

    @GET("attendance/report")
    suspend fun attendanceReport(
        @Query("class_name") className: String,
        @Query("section") section: String,
        @Query("month") month: String,
    ): List<AttendanceReportRowDto>

    @GET("notifications")
    suspend fun notifications(
        @Query("kind") kind: String?,
        @Query("unread_only") unreadOnly: Boolean,
        @Query("limit") limit: Int,
    ): NotificationListDto

    @POST("notifications/read")
    suspend fun markNotificationsRead(): Map<String, Boolean>

    @POST("notifications/devices")
    suspend fun registerDevice(@Body body: DeviceTokenRequest): Map<String, Boolean>

    @GET("notifications/prefs")
    suspend fun notifyPrefs(): NotifyPrefsDto

    @PUT("notifications/prefs")
    suspend fun saveNotifyPrefs(@Body body: NotifyPrefsDto): NotifyPrefsDto

    @GET("attendance/me")
    suspend fun myAttendance(@Query("month") month: String): AttendanceSummaryDto

    @GET("attendance/student/{id}")
    suspend fun studentAttendance(@Path("id") id: String, @Query("month") month: String): AttendanceSummaryDto

    // ---- homework ----
    @GET("homework")
    suspend fun listHomework(
        @Query("class_name") className: String?,
        @Query("section") section: String?,
    ): List<HomeworkDto>

    @POST("homework")
    suspend fun createHomework(@Body body: HomeworkRequest): HomeworkDto

    @PUT("homework/{id}")
    suspend fun updateHomework(@Path("id") id: String, @Body body: HomeworkRequest): HomeworkDto

    @DELETE("homework/{id}")
    suspend fun deleteHomework(@Path("id") id: String)

    @GET("homework/me")
    suspend fun myHomework(): List<HomeworkDto>

    @POST("homework/{id}/done")
    suspend fun setHomeworkDone(@Path("id") id: String, @Body body: DoneRequest)

    // ---- files ----
    @Multipart
    @POST("files")
    suspend fun uploadFile(@Part file: MultipartBody.Part): FileDto

    @Streaming
    @GET("files/{id}")
    suspend fun downloadFile(@Path("id") id: String): ResponseBody

    // ---- notices ----
    @GET("notices")
    suspend fun notices(): List<NoticeDto>

    @POST("notices")
    suspend fun createNotice(@Body body: NoticeRequest): NoticeDto

    @DELETE("notices/{id}")
    suspend fun deleteNotice(@Path("id") id: String)

    // ---- marks ----
    @GET("marks/exams")
    suspend fun exams(): List<String>

    @GET("marks/class")
    suspend fun markSheet(
        @Query("class_name") className: String,
        @Query("section") section: String,
        @Query("exam") exam: String,
        @Query("subject") subject: String,
    ): MarkSheetDto

    @PUT("marks/class")
    suspend fun saveMarks(@Body body: SaveMarksRequest)

    @GET("marks/me")
    suspend fun myMarks(): ReportCardsDto

    @GET("marks/student/{id}")
    suspend fun studentMarks(@Path("id") id: String): ReportCardsDto

    // ---- timetable ----
    @GET("timetable")
    suspend fun timetable(
        @Query("class_name") className: String?,
        @Query("section") section: String?,
    ): TimetableDto

    @PUT("timetable")
    suspend fun saveTimetableDay(@Body body: SaveDayRequest): TimetableDto

    // ---- fees ----
    @GET("fees/me")
    suspend fun myFees(): FeeStatusDto

    @GET("fees/overview")
    suspend fun feeOverview(
        @Query("class_name") className: String?,
        @Query("only_due") onlyDue: Boolean,
    ): List<FeeRowDto>

    @GET("fees/student/{id}")
    suspend fun studentFees(@Path("id") id: String): FeeStatusDto

    @PUT("fees/student/{id}")
    suspend fun setFeeTotal(@Path("id") id: String, @Body body: FeeTotalRequest): FeeStatusDto

    @POST("fees/student/{id}/payments")
    suspend fun addPayment(@Path("id") id: String, @Body body: PaymentRequest): FeeStatusDto

    @DELETE("fees/student/{id}/payments/{pid}")
    suspend fun deletePayment(@Path("id") id: String, @Path("pid") paymentId: String): FeeStatusDto

    // ---- dashboards ----
    @GET("dashboard/teacher")
    suspend fun teacherDashboard(): TeacherDashDto

    @GET("dashboard/student")
    suspend fun studentDashboard(): StudentDashDto
}
