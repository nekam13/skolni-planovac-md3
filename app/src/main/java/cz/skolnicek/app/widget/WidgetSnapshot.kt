package cz.skolnicek.app.widget

import android.content.Context
import cz.skolnicek.app.data.model.CompactKind
import cz.skolnicek.app.data.model.CompactWidgetContent
import cz.skolnicek.app.data.model.DayWidgetContent
import cz.skolnicek.app.data.model.WidgetActivityRow
import cz.skolnicek.app.data.model.WidgetLessonRow
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import java.time.LocalDate

/**
 * Poslední úspěšně spočítaný obsah widgetu. Glance ho vykreslí okamžitě, takže launcher
 * nikdy nečeká na databázi a nezůstane viset na načítacím layoutu.
 */
internal object WidgetSnapshot {

    private const val PREFS = "skolnicek_widget_snapshot"
    private const val KEY_DAY = "day"
    private const val KEY_COMPACT = "compact"

    private val json = Json {
        ignoreUnknownKeys = true
        encodeDefaults = true
    }

    fun day(context: Context): DayWidgetContent? =
        decodeDay(prefs(context).getString(KEY_DAY, null))

    fun compact(context: Context): CompactWidgetContent? =
        decodeCompact(prefs(context).getString(KEY_COMPACT, null))

    fun write(context: Context, day: DayWidgetContent, compact: CompactWidgetContent) {
        val editor = prefs(context).edit()
        editor.putString(KEY_DAY, encodeDay(day))
        editor.putString(KEY_COMPACT, encodeCompact(compact))
        editor.apply()
    }

    fun encodeDay(content: DayWidgetContent): String = json.encodeToString(
        DayDto.serializer(),
        DayDto(
            date = content.date.toString(),
            label = content.label,
            holidayName = content.holidayName,
            lessons = content.lessons.map {
                LessonDto(
                    start = it.start,
                    end = it.end,
                    subject = it.subject,
                    teacher = it.teacher,
                    room = it.room,
                    changed = it.changed,
                    dropped = it.dropped,
                    exams = it.exams,
                    homework = it.homework,
                )
            },
            activities = content.activities.map {
                ActivityDto(start = it.start, end = it.end, name = it.name, place = it.place)
            },
            extra = content.extra,
            lessonCount = content.lessonCount,
            emptyTitle = content.emptyTitle,
            nextSchoolDetail = content.nextSchoolDetail,
        ),
    )

    fun decodeDay(raw: String?): DayWidgetContent? {
        if (raw.isNullOrBlank()) return null
        return try {
            val dto = json.decodeFromString(DayDto.serializer(), raw)
            val date = LocalDate.parse(dto.date)
            DayWidgetContent(
                date = date,
                label = dto.label,
                holidayName = dto.holidayName,
                lessons = dto.lessons.map {
                    WidgetLessonRow(
                        start = it.start,
                        end = it.end,
                        subject = it.subject,
                        teacher = it.teacher,
                        room = it.room,
                        changed = it.changed,
                        dropped = it.dropped,
                        exams = it.exams,
                        homework = it.homework,
                    )
                },
                activities = dto.activities.map {
                    WidgetActivityRow(start = it.start, end = it.end, name = it.name, place = it.place)
                },
                extra = dto.extra,
                lessonCount = dto.lessonCount,
                emptyTitle = dto.emptyTitle,
                nextSchoolDetail = dto.nextSchoolDetail,
            )
        } catch (_: Throwable) {
            null
        }
    }

    fun encodeCompact(content: CompactWidgetContent): String = json.encodeToString(
        CompactDto.serializer(),
        CompactDto(
            kind = content.kind.name,
            eyebrow = content.eyebrow,
            title = content.title,
            time = content.time,
            detail = content.detail,
            notices = content.notices,
        ),
    )

    fun decodeCompact(raw: String?): CompactWidgetContent? {
        if (raw.isNullOrBlank()) return null
        return try {
            val dto = json.decodeFromString(CompactDto.serializer(), raw)
            CompactWidgetContent(
                kind = CompactKind.entries.firstOrNull { it.name == dto.kind } ?: CompactKind.EMPTY,
                eyebrow = dto.eyebrow,
                title = dto.title,
                time = dto.time,
                detail = dto.detail,
                notices = dto.notices,
            )
        } catch (_: Throwable) {
            null
        }
    }

    private fun prefs(context: Context) =
        context.applicationContext.getSharedPreferences(PREFS, Context.MODE_PRIVATE)

    @Serializable
    private data class DayDto(
        val date: String,
        val label: String,
        val holidayName: String? = null,
        val lessons: List<LessonDto> = emptyList(),
        val activities: List<ActivityDto> = emptyList(),
        val extra: List<String> = emptyList(),
        val lessonCount: Int = 0,
        val emptyTitle: String? = null,
        val nextSchoolDetail: String? = null,
    )

    @Serializable
    private data class LessonDto(
        val start: String,
        val end: String,
        val subject: String,
        val teacher: String,
        val room: String,
        val changed: Boolean,
        val dropped: Boolean,
        val exams: List<String> = emptyList(),
        val homework: List<String> = emptyList(),
    )

    @Serializable
    private data class ActivityDto(
        val start: String,
        val end: String,
        val name: String,
        val place: String,
    )

    @Serializable
    private data class CompactDto(
        val kind: String,
        val eyebrow: String,
        val title: String,
        val time: String,
        val detail: String,
        val notices: List<String> = emptyList(),
    )
}
