package cz.skolnicek.app.data.db

import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey

@Entity(tableName = "subjects")
data class SubjectEntity(
    @PrimaryKey val id: String,
    val name: String,
    val abbr: String,
    val position: Int,
)

@Entity(tableName = "lessons")
data class LessonEntity(
    @PrimaryKey val id: String,
    val weekday: Int,
    val slot: Int,
    val subjectId: String,
    val teacher: String,
    val room: String,
    val start: String,
    val end: String,
)

@Entity(tableName = "day_exceptions")
data class DayExceptionEntity(
    @PrimaryKey val date: String,
)

@Entity(
    tableName = "lesson_changes",
    indices = [Index("date")],
)
data class LessonChangeEntity(
    @PrimaryKey(autoGenerate = true) val rowId: Long = 0,
    val date: String,
    val position: Int,
    val id: String?,
    val sourceId: String?,
    val extra: Boolean,
    val subjectId: String?,
    val slot: Int?,
    val teacher: String?,
    val room: String?,
    val start: String?,
    val end: String?,
    val note: String?,
    val dropped: Boolean,
)

@Entity(tableName = "holidays")
data class HolidayEntity(
    @PrimaryKey(autoGenerate = true) val rowId: Long = 0,
    val name: String,
    val from: String,
    val to: String,
    val position: Int,
    val source: String = "",
)

@Entity(tableName = "grades")
data class GradeEntity(
    @PrimaryKey val id: String,
    val subjectId: String,
    val value: String,
    val weight: Int,
    val star: Boolean,
    val date: String,
    val periodId: String,
    val note: String,
)

@Entity(tableName = "exams")
data class ExamEntity(
    @PrimaryKey val id: String,
    val title: String,
    val description: String,
    val subjectId: String,
    val date: String,
    val lessonId: String?,
    val gradeId: String?,
    val periodId: String,
)

@Entity(tableName = "homework")
data class HomeworkEntity(
    @PrimaryKey val id: String,
    val title: String,
    val description: String,
    val subjectId: String,
    val date: String,
    val lessonId: String?,
    val done: Boolean,
    val periodId: String,
)

@Entity(tableName = "attendance", indices = [Index("date"), Index("subjectId")])
data class AttendanceEntity(
    @PrimaryKey val id: String,
    val date: String,
    val subjectId: String,
    val lessonId: String?,
    val slot: Int?,
    val status: String,
    val planned: Boolean,
    val note: String,
    val schoolYear: String,
)

@Entity(tableName = "report_grades", indices = [Index("subjectId")])
data class ReportGradeEntity(
    @PrimaryKey val id: String,
    val subjectId: String,
    val semester: Int,
    val value: String,
    val note: String,
    val schoolYear: String,
)

@Entity(tableName = "activities", indices = [Index("weekday")])
data class ActivityEntity(
    @PrimaryKey val id: String,
    val name: String,
    val weekday: Int,
    val start: String,
    val end: String,
    val place: String,
    val note: String,
    val color: Int,
    val icon: String,
    val date: String,
    val position: Int,
)

@Entity(tableName = "school_actions", indices = [Index("fromDate"), Index("toDate")])
data class SchoolActionEntity(
    @PrimaryKey val id: String,
    val name: String,
    val fromDate: String,
    val toDate: String,
    val fromSlot: Int?,
    val toSlot: Int?,
    val note: String,
    val schoolYear: String,
    val position: Int,
)

@Entity(tableName = "bells")
data class BellEntity(
    @PrimaryKey val slot: Int,
    val start: String,
    val end: String,
)

@Entity(tableName = "app_meta")
data class MetaEntity(
    @PrimaryKey val id: Int = 1,
    val version: Int,
    val schoolYearEnd: String,
    val schoolYear: String,
    val semester: Int,
    val semesterBreak: String,
    val notifEnabled: Boolean,
    val lessonLead: Int,
    val reminderHour: Int,
    val attendanceEnabled: Boolean,
    val attendanceScope: String,
    val attendanceThreshold: Int,
    val country: String,
    val region: String,
    val springTurnus: Int,
    val updatedAt: String?,
    val revision: Long,
)

@Entity(tableName = "demo_markers")
data class DemoMarkerEntity(
    @PrimaryKey val key: String,
)
