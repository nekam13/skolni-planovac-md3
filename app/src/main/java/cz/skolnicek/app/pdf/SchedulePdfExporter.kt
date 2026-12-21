package cz.skolnicek.app.pdf

import android.content.Context
import android.net.Uri
import androidx.core.content.FileProvider
import cz.skolnicek.app.data.model.AppState
import java.io.File
import java.time.LocalDate
import java.util.UUID

object SchedulePdfExporter {

    const val MIME_TYPE = "application/pdf"
    private const val CACHE_DIR = "exports"

    /** Název pro uložení přes SAF; uživatel ho vidí v souborech. */
    fun fileName(weekStart: LocalDate): String = "skolnicek-rozvrh-$weekStart.pdf"

    /**
     * Název v cache musí být pro každý export jiný. Se stejným jménem by se přepsalo
     * `FileProvider` URI, které už mohl dostat dřívější příjemce sdílení.
     */
    fun cacheFileName(weekStart: LocalDate, token: String = UUID.randomUUID().toString().take(8)): String =
        "skolnicek-rozvrh-$weekStart-$token.pdf"

    fun render(state: AppState, weekStart: LocalDate): ByteArray =
        SchedulePdfRenderer.render(SchedulePdfModel.build(state, weekStart))

    fun writeToCache(context: Context, state: AppState, weekStart: LocalDate): File {
        val directory = File(context.cacheDir, CACHE_DIR).apply { mkdirs() }
        directory.listFiles()
            ?.filter { it.isFile && it.name.endsWith(".pdf") }
            ?.sortedByDescending { it.lastModified() }
            ?.drop(4)
            ?.forEach { it.delete() }
        return File(directory, cacheFileName(weekStart)).apply {
            writeBytes(render(state, weekStart))
        }
    }

    fun uriFor(context: Context, file: File): Uri =
        FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
}
