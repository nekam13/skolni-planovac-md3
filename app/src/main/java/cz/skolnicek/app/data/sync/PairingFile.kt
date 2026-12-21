package cz.skolnicek.app.data.sync

import cz.skolnicek.app.data.model.AppState
import cz.skolnicek.app.data.model.BackupCodec
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.jsonObject
import javax.crypto.Mac
import javax.crypto.spec.SecretKeySpec

/**
 * Párovací soubor = záloha + párovací kód + otisk obsahu. Otisk je HMAC-SHA256 počítaný
 * z kanonického JSONu (seřazené klíče) s párovacím kódem jako klíčem, takže ruční úprava
 * dat při zachování kódu se pozná. Soubory z 1.0.7 a starší bez otisku zůstávají použitelné.
 */
object PairingFile {

    const val CODE_KEY = "pairingCode"
    const val DIGEST_KEY = "pairingDigest"

    sealed interface Result {
        data class Valid(val json: String) : Result
        data object MissingCode : Result
        data object CodeMismatch : Result
        data object Tampered : Result
        data object Invalid : Result
    }

    fun encode(state: AppState, code: String): String {
        val base = Json.parseToJsonElement(BackupCodec.encode(state)).jsonObject
        val signed = JsonObject(base + (CODE_KEY to JsonPrimitive(code)))
        val payload = base + mapOf(
            CODE_KEY to JsonPrimitive(code),
            DIGEST_KEY to JsonPrimitive(digest(code, canonical(signed))),
        )
        return Json.encodeToString(JsonObject.serializer(), JsonObject(payload))
    }

    fun verify(text: String, code: String): Result {
        val element = runCatching { Json.parseToJsonElement(text).jsonObject }.getOrNull()
            ?: return Result.Invalid
        val fileCode = (element[CODE_KEY] as? JsonPrimitive)?.contentOrNull
            ?: return Result.MissingCode
        if (fileCode != code) return Result.CodeMismatch
        val stored = (element[DIGEST_KEY] as? JsonPrimitive)?.contentOrNull
        if (stored != null) {
            val body = JsonObject(element - DIGEST_KEY)
            if (!constantTimeEquals(stored, digest(code, canonical(body)))) return Result.Tampered
        }
        return Result.Valid(text)
    }

    fun digest(code: String, canonicalJson: String): String {
        val mac = Mac.getInstance("HmacSHA256")
        mac.init(SecretKeySpec(code.toByteArray(Charsets.UTF_8), "HmacSHA256"))
        return mac.doFinal(canonicalJson.toByteArray(Charsets.UTF_8))
            .joinToString("") { "%02x".format(it) }
    }

    fun canonical(element: JsonElement): String = buildString { appendCanonical(element, this) }

    private fun appendCanonical(element: JsonElement, out: StringBuilder) {
        when (element) {
            is JsonObject -> {
                out.append('{')
                element.keys.sorted().forEachIndexed { index, key ->
                    if (index > 0) out.append(',')
                    out.append(JsonPrimitive(key).toString())
                    out.append(':')
                    appendCanonical(element.getValue(key), out)
                }
                out.append('}')
            }

            is JsonArray -> {
                out.append('[')
                element.forEachIndexed { index, item ->
                    if (index > 0) out.append(',')
                    appendCanonical(item, out)
                }
                out.append(']')
            }

            else -> out.append(element.toString())
        }
    }

    private fun constantTimeEquals(first: String, second: String): Boolean {
        if (first.length != second.length) return false
        var result = 0
        for (index in first.indices) {
            result = result or (first[index].code xor second[index].code)
        }
        return result == 0
    }
}
