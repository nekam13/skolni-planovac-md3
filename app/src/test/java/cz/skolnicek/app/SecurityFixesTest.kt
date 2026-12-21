package cz.skolnicek.app

import cz.skolnicek.app.data.model.AppState
import cz.skolnicek.app.data.model.BackupCodec
import cz.skolnicek.app.data.model.DemoData
import cz.skolnicek.app.data.model.Grade
import cz.skolnicek.app.data.model.SubjectSort
import cz.skolnicek.app.data.model.SubjectSorting
import cz.skolnicek.app.data.model.WidgetContentBuilder
import cz.skolnicek.app.data.sync.PairingFile
import cz.skolnicek.app.pdf.SchedulePdfExporter
import cz.skolnicek.app.ui.screens.ExamListKeys
import cz.skolnicek.app.util.BoundedText
import cz.skolnicek.app.util.FileTooLargeException
import cz.skolnicek.app.widget.WidgetSnapshot
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.jsonObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.ByteArrayInputStream
import java.time.LocalDate

class SecurityFixesTest {

    private val monday = LocalDate.of(2026, 3, 2)
    private val base: AppState = DemoData.create(monday)

    // ------------------------------------------------------------------ CWE-400

    @Test
    fun `bounded reader returns text within the limit`() {
        val text = """{"version":1}"""
        val read = BoundedText.read(ByteArrayInputStream(text.toByteArray()), limitBytes = 1024)
        assertEquals(text, read)
    }

    @Test
    fun `bounded reader refuses a file over the limit`() {
        val bytes = ByteArray(4096) { 'a'.code.toByte() }
        assertThrows(FileTooLargeException::class.java) {
            BoundedText.read(ByteArrayInputStream(bytes), limitBytes = 1024)
        }
    }

    @Test
    fun `bounded reader reports the limit in the message`() {
        val error = assertThrows(FileTooLargeException::class.java) {
            BoundedText.read(ByteArrayInputStream(ByteArray(2048)), limitBytes = 1024)
        }
        assertTrue(error.message.orEmpty().contains("kB"))
    }

    // ------------------------------------------------------------------ CWE-200

    @Test
    fun `cache file name is unique for every export of the same week`() {
        val first = SchedulePdfExporter.cacheFileName(monday)
        val second = SchedulePdfExporter.cacheFileName(monday)
        assertNotEquals(first, second)
        assertTrue(first.startsWith("skolnicek-rozvrh-$monday-"))
        assertTrue(first.endsWith(".pdf"))
    }

    @Test
    fun `saf file name stays stable and readable`() {
        assertEquals("skolnicek-rozvrh-2026-03-02.pdf", SchedulePdfExporter.fileName(monday))
    }

    // ------------------------------------------------------------------ CWE-345

    @Test
    fun `pairing file round trip is valid`() {
        val text = PairingFile.encode(base, "123456")
        val result = PairingFile.verify(text, "123456")
        assertTrue(result is PairingFile.Result.Valid)
    }

    @Test
    fun `pairing file with a different code is rejected`() {
        val text = PairingFile.encode(base, "123456")
        assertEquals(PairingFile.Result.CodeMismatch, PairingFile.verify(text, "654321"))
    }

    @Test
    fun `pairing file without a code is rejected`() {
        assertEquals(PairingFile.Result.MissingCode, PairingFile.verify(BackupCodec.encode(base), "123456"))
    }

    @Test
    fun `edited pairing file with the same code is detected`() {
        val text = PairingFile.encode(base, "123456")
        val tampered = text.replaceFirst("Matematika", "Matematik")
        assertNotEquals(text, tampered)
        assertEquals(PairingFile.Result.Tampered, PairingFile.verify(tampered, "123456"))
    }

    @Test
    fun `legacy pairing file without a digest stays importable`() {
        val legacy = JsonObject(
            Json.parseToJsonElement(BackupCodec.encode(base)).jsonObject +
                ("pairingCode" to JsonPrimitive("123456")),
        ).toString()
        val result = PairingFile.verify(legacy, "123456")
        assertTrue(result is PairingFile.Result.Valid)
    }

    @Test
    fun `pairing file keeps the backup readable`() {
        val text = PairingFile.encode(base, "123456")
        val validation = BackupCodec.validate(text)
        assertTrue(validation is cz.skolnicek.app.data.model.BackupValidation.Valid)
    }

    @Test
    fun `canonical form ignores key order`() {
        val first = Json.parseToJsonElement("""{"b":1,"a":{"d":2,"c":3}}""")
        val second = Json.parseToJsonElement("""{"a":{"c":3,"d":2},"b":1}""")
        assertEquals(PairingFile.canonical(first), PairingFile.canonical(second))
    }

    // ------------------------------------------------------------------ CWE-20

    @Test
    fun `list keys never collide between exams and homework`() {
        val keys = setOf(
            ExamListKeys.exam("homework-x"),
            ExamListKeys.homework("x"),
            ExamListKeys.exam("x"),
            ExamListKeys.doneExam("homework-x"),
            ExamListKeys.doneHomework("x"),
            ExamListKeys.homework("homework-x"),
        )
        assertEquals(6, keys.size)
    }

    // ------------------------------------------------------------------ widget

    @Test
    fun `widget snapshot round trip keeps the whole day`() {
        val day = WidgetContentBuilder.day(base, monday)
        val restored = WidgetSnapshot.decodeDay(WidgetSnapshot.encodeDay(day))
        assertEquals(day, restored)
    }

    @Test
    fun `widget snapshot round trip keeps the compact card`() {
        val compact = WidgetContentBuilder.compact(base, monday.atTime(8, 10))
        val restored = WidgetSnapshot.decodeCompact(WidgetSnapshot.encodeCompact(compact))
        assertEquals(compact, restored)
    }

    @Test
    fun `broken widget snapshot is ignored instead of crashing`() {
        assertNull(WidgetSnapshot.decodeDay("{not json"))
        assertNull(WidgetSnapshot.decodeCompact(""))
    }

    @Test
    fun `widget fallbacks always show a concrete state`() {
        val day = WidgetContentBuilder.dayFallback(monday)
        assertEquals("Bez výuky", day.emptyTitle)
        assertTrue(day.nextSchoolDetail.orEmpty().isNotBlank())

        val weekend = WidgetContentBuilder.dayFallback(LocalDate.of(2026, 3, 7))
        assertEquals("Víkend", weekend.emptyTitle)

        val compact = WidgetContentBuilder.compactFallback(monday.atTime(8, 10))
        assertTrue(compact.title.isNotBlank())
        assertFalse(compact.title.contains("Načít", ignoreCase = true))
    }

    // ------------------------------------------------------------------ řazení předmětů

    @Test
    fun `subjects sort by name with czech collation`() {
        val state = base.copy(
            subjects = listOf(
                cz.skolnicek.app.data.model.Subject("z", "Zeměpis", "Z"),
                cz.skolnicek.app.data.model.Subject("c", "Český jazyk", "Č"),
                cz.skolnicek.app.data.model.Subject("a", "Angličtina", "A"),
            ),
            grades = emptyList(),
            attendance = emptyList(),
            schedule = emptyList(),
        )
        val sorted = SubjectSorting.sort(state, SubjectSort.NAME)
        assertEquals(listOf("Angličtina", "Český jazyk", "Zeměpis"), sorted.map { it.name })
    }

    @Test
    fun `subjects sort by average and put ungraded subjects last`() {
        val subjects = base.subjects.take(2)
        val first = subjects[0]
        val second = subjects[1]
        val state = base.copy(
            subjects = subjects,
            grades = listOf(
                Grade("g1", first.id, "1", 1, false, monday.toString()),
                Grade("g2", second.id, "4", 1, false, monday.toString()),
            ),
            exams = emptyList(),
        )
        val sorted = SubjectSorting.sort(state, SubjectSort.AVERAGE)
        assertEquals(first.id, sorted.first().id)
        assertEquals(second.id, sorted.last().id)
    }

    @Test
    fun `subjects sort by absence keeps the most absent first`() {
        val sorted = SubjectSorting.sort(base, SubjectSort.ABSENCE)
        assertEquals(base.subjects.size, sorted.size)
        val percentages = sorted.map { SubjectSorting.absencePercent(base, it.id, monday) }
        assertEquals(percentages.sortedDescending(), percentages)
    }
}
