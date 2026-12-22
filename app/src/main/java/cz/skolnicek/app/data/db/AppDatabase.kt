package cz.skolnicek.app.data.db

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase

@Database(
    entities = [
        SubjectEntity::class,
        LessonEntity::class,
        DayExceptionEntity::class,
        LessonChangeEntity::class,
        HolidayEntity::class,
        GradeEntity::class,
        ExamEntity::class,
        HomeworkEntity::class,
        AttendanceEntity::class,
        ReportGradeEntity::class,
        ActivityEntity::class,
        SchoolActionEntity::class,
        BellEntity::class,
        MetaEntity::class,
        DemoMarkerEntity::class,
    ],
    version = 8,
    exportSchema = false,
)
abstract class AppDatabase : RoomDatabase() {

    abstract fun dao(): SkolnicekDao

    companion object {
        private val MIGRATION_1_2 = object : Migration(1, 2) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE grades ADD COLUMN periodId TEXT NOT NULL DEFAULT ''")
                db.execSQL("ALTER TABLE exams ADD COLUMN periodId TEXT NOT NULL DEFAULT ''")
                db.execSQL("ALTER TABLE app_meta ADD COLUMN schoolYear TEXT NOT NULL DEFAULT ''")
                db.execSQL("ALTER TABLE app_meta ADD COLUMN semester INTEGER NOT NULL DEFAULT 1")
                db.execSQL("ALTER TABLE app_meta ADD COLUMN semesterBreak TEXT NOT NULL DEFAULT ''")
            }
        }

        private val MIGRATION_2_3 = object : Migration(2, 3) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    "CREATE TABLE IF NOT EXISTS `homework` (" +
                        "`id` TEXT NOT NULL, `title` TEXT NOT NULL, `description` TEXT NOT NULL, " +
                        "`subjectId` TEXT NOT NULL, `date` TEXT NOT NULL, `lessonId` TEXT, " +
                        "`done` INTEGER NOT NULL, `periodId` TEXT NOT NULL, PRIMARY KEY(`id`))",
                )
            }
        }

        private val MIGRATION_3_4 = object : Migration(3, 4) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE grades ADD COLUMN note TEXT NOT NULL DEFAULT ''")
                db.execSQL(
                    "CREATE TABLE IF NOT EXISTS `attendance` (" +
                        "`id` TEXT NOT NULL, `date` TEXT NOT NULL, `subjectId` TEXT NOT NULL, " +
                        "`lessonId` TEXT, `slot` INTEGER, `status` TEXT NOT NULL, `planned` INTEGER NOT NULL, " +
                        "`note` TEXT NOT NULL, `schoolYear` TEXT NOT NULL, PRIMARY KEY(`id`))",
                )
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_attendance_date` ON `attendance` (`date`)")
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_attendance_subjectId` ON `attendance` (`subjectId`)")
                db.execSQL(
                    "CREATE TABLE IF NOT EXISTS `report_grades` (" +
                        "`id` TEXT NOT NULL, `subjectId` TEXT NOT NULL, `semester` INTEGER NOT NULL, " +
                        "`value` TEXT NOT NULL, `note` TEXT NOT NULL, `schoolYear` TEXT NOT NULL, " +
                        "PRIMARY KEY(`id`))",
                )
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_report_grades_subjectId` ON `report_grades` (`subjectId`)")
                db.execSQL("ALTER TABLE app_meta ADD COLUMN attendanceEnabled INTEGER NOT NULL DEFAULT 0")
                db.execSQL("ALTER TABLE app_meta ADD COLUMN attendanceScope TEXT NOT NULL DEFAULT 'SEMESTER'")
                db.execSQL("ALTER TABLE app_meta ADD COLUMN attendanceThreshold INTEGER NOT NULL DEFAULT 25")
            }
        }

        private val MIGRATION_4_5 = object : Migration(4, 5) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE app_meta ADD COLUMN region TEXT NOT NULL DEFAULT ''")
                db.execSQL("ALTER TABLE holidays ADD COLUMN source TEXT NOT NULL DEFAULT ''")
                db.execSQL(
                    "CREATE TABLE IF NOT EXISTS `activities` (" +
                        "`id` TEXT NOT NULL, `name` TEXT NOT NULL, `weekday` INTEGER NOT NULL, " +
                        "`start` TEXT NOT NULL, `end` TEXT NOT NULL, `place` TEXT NOT NULL, " +
                        "`note` TEXT NOT NULL, `color` INTEGER NOT NULL, `icon` TEXT NOT NULL, " +
                        "`date` TEXT NOT NULL, `position` INTEGER NOT NULL, PRIMARY KEY(`id`))",
                )
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_activities_weekday` ON `activities` (`weekday`)")
            }
        }

        private val MIGRATION_5_6 = object : Migration(5, 6) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE app_meta ADD COLUMN springTurnus INTEGER NOT NULL DEFAULT 0")
            }
        }

        private val MIGRATION_6_7 = object : Migration(6, 7) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE app_meta ADD COLUMN country TEXT NOT NULL DEFAULT ''")
            }
        }

        private val MIGRATION_7_8 = object : Migration(7, 8) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    "CREATE TABLE IF NOT EXISTS `school_actions` (" +
                        "`id` TEXT NOT NULL, `name` TEXT NOT NULL, `fromDate` TEXT NOT NULL, " +
                        "`toDate` TEXT NOT NULL, `fromSlot` INTEGER, `toSlot` INTEGER, " +
                        "`note` TEXT NOT NULL, `schoolYear` TEXT NOT NULL, `position` INTEGER NOT NULL, " +
                        "PRIMARY KEY(`id`))",
                )
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_school_actions_fromDate` ON `school_actions` (`fromDate`)")
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_school_actions_toDate` ON `school_actions` (`toDate`)")
            }
        }

        fun build(context: Context): AppDatabase =
            Room.databaseBuilder(context, AppDatabase::class.java, "skolnicek.db")
                .addMigrations(
                    MIGRATION_1_2,
                    MIGRATION_2_3,
                    MIGRATION_3_4,
                    MIGRATION_4_5,
                    MIGRATION_5_6,
                    MIGRATION_6_7,
                    MIGRATION_7_8,
                )
                .build()
    }
}
