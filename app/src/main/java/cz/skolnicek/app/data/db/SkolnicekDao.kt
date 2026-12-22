package cz.skolnicek.app.data.db

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query

@Dao
interface SkolnicekDao {

    @Query("SELECT * FROM subjects ORDER BY position")
    suspend fun subjects(): List<SubjectEntity>

    @Query("SELECT * FROM lessons ORDER BY weekday, slot")
    suspend fun lessons(): List<LessonEntity>

    @Query("SELECT * FROM day_exceptions ORDER BY date")
    suspend fun dayExceptions(): List<DayExceptionEntity>

    @Query("SELECT * FROM lesson_changes ORDER BY date, position, rowId")
    suspend fun lessonChanges(): List<LessonChangeEntity>

    @Query("SELECT * FROM holidays ORDER BY position, rowId")
    suspend fun holidays(): List<HolidayEntity>

    @Query("SELECT * FROM grades")
    suspend fun grades(): List<GradeEntity>

    @Query("SELECT * FROM exams")
    suspend fun exams(): List<ExamEntity>

    @Query("SELECT * FROM homework")
    suspend fun homework(): List<HomeworkEntity>

    @Query("SELECT * FROM attendance ORDER BY date, subjectId")
    suspend fun attendance(): List<AttendanceEntity>

    @Query("SELECT * FROM report_grades ORDER BY subjectId, semester")
    suspend fun reportGrades(): List<ReportGradeEntity>

    @Query("SELECT * FROM activities ORDER BY weekday, start, position")
    suspend fun activities(): List<ActivityEntity>

    @Query("SELECT * FROM school_actions ORDER BY fromDate, position, rowid")
    suspend fun schoolActions(): List<SchoolActionEntity>

    @Query("SELECT * FROM bells ORDER BY slot")
    suspend fun bells(): List<BellEntity>

    @Query("SELECT * FROM app_meta WHERE id = 1")
    suspend fun meta(): MetaEntity?

    @Query("SELECT * FROM demo_markers")
    suspend fun demoMarkers(): List<DemoMarkerEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertSubjects(items: List<SubjectEntity>)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertLessons(items: List<LessonEntity>)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertDayExceptions(items: List<DayExceptionEntity>)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertLessonChanges(items: List<LessonChangeEntity>)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertHolidays(items: List<HolidayEntity>)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertGrades(items: List<GradeEntity>)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertExams(items: List<ExamEntity>)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertHomework(items: List<HomeworkEntity>)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAttendance(items: List<AttendanceEntity>)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertReportGrades(items: List<ReportGradeEntity>)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertActivities(items: List<ActivityEntity>)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertSchoolActions(items: List<SchoolActionEntity>)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertBells(items: List<BellEntity>)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertMeta(meta: MetaEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertDemoMarkers(items: List<DemoMarkerEntity>)

    @Query("DELETE FROM subjects")
    suspend fun clearSubjects()

    @Query("DELETE FROM lessons")
    suspend fun clearLessons()

    @Query("DELETE FROM day_exceptions")
    suspend fun clearDayExceptions()

    @Query("DELETE FROM lesson_changes")
    suspend fun clearLessonChanges()

    @Query("DELETE FROM holidays")
    suspend fun clearHolidays()

    @Query("DELETE FROM grades")
    suspend fun clearGrades()

    @Query("DELETE FROM exams")
    suspend fun clearExams()

    @Query("DELETE FROM homework")
    suspend fun clearHomework()

    @Query("DELETE FROM attendance")
    suspend fun clearAttendance()

    @Query("DELETE FROM report_grades")
    suspend fun clearReportGrades()

    @Query("DELETE FROM activities")
    suspend fun clearActivities()

    @Query("DELETE FROM school_actions")
    suspend fun clearSchoolActions()

    @Query("DELETE FROM bells")
    suspend fun clearBells()

    @Query("DELETE FROM demo_markers")
    suspend fun clearDemoMarkers()
}
