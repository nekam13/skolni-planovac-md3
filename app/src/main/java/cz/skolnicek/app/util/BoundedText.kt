package cz.skolnicek.app.util

import java.io.ByteArrayOutputStream
import java.io.IOException
import java.io.InputStream

/** Soubor přes povolený limit se nepřečte celý, aby aplikaci neshodil `OutOfMemoryError`. */
class FileTooLargeException(val limitBytes: Int) : IOException(
    "Soubor je příliš velký. Povoleno je nejvýš ${limitLabel(limitBytes)}.",
) {
    companion object {
        private fun limitLabel(bytes: Int): String =
            if (bytes >= 1024 * 1024) "${bytes / (1024 * 1024)} MB" else "${bytes / 1024} kB"
    }
}

object BoundedText {

    /** Záloha, synchronizace i párovací soubor jsou JSON; 20 MB je mnohonásobek reálné velikosti. */
    const val MAX_JSON_BYTES = 20 * 1024 * 1024

    fun read(input: InputStream, limitBytes: Int = MAX_JSON_BYTES): String {
        val output = ByteArrayOutputStream()
        val chunk = ByteArray(8 * 1024)
        var total = 0
        while (true) {
            val read = input.read(chunk)
            if (read < 0) break
            total += read
            if (total > limitBytes) throw FileTooLargeException(limitBytes)
            output.write(chunk, 0, read)
        }
        return output.toString(Charsets.UTF_8.name())
    }
}
