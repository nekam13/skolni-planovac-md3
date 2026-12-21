package cz.skolnicek.app

import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

class OrionMetadataTest {

    private fun rootFile(name: String): File {
        val direct = File(name)
        return if (direct.exists()) direct else File("../$name")
    }

    @Test
    fun catalogEntryMatchesTheApp() {
        val file = rootFile("orion-store.json")
        assertTrue("orion-store.json must exist", file.exists())
        val entry = Json.parseToJsonElement(file.readText()).jsonObject
        assertEquals("cz.skolnicek.app", entry.string("packageName"))
        assertEquals("skolnicek", entry.string("releaseKeyword"))
        assertEquals("nekam13/skolni-planovac-md3", entry.string("githubRepo"))
        assertEquals("Education", entry.string("category"))

        val screenshots = entry["screenshots"]!!.jsonArray
        assertTrue("at least four screenshots", screenshots.size >= 4)
        screenshots.forEach { url ->
            val name = url.jsonPrimitive.content.substringAfterLast('/')
            assertTrue("missing screenshot $name", rootFile("assets/screenshots/$name").exists())
        }
        assertTrue(rootFile("assets/icon-512.png").exists())
    }

    @Test
    fun releaseNotesMatchVersionAndAsset() {
        val notes = rootFile("RELEASE_NOTES_1.0.10.md").readText()
        assertTrue(notes.contains("skolnicek-1.0.10.apk"))
        assertTrue(notes.contains("skolnicek-1.0.10-ios.ipa"))
        assertTrue(notes.contains("cz.skolnicek.app"))
        assertTrue(notes.contains("1.0.10"))
        assertTrue(notes.contains("iPhone"))
        assertTrue(notes.contains("Oznámení"))
        assertTrue(notes.contains("plurals"))
    }

    @Test
    fun buildFileUsesVersion1010() {
        val build = rootFile("app/build.gradle.kts").readText()
        assertTrue(build.contains("versionCode = 11"))
        assertTrue(build.contains("versionName = \"1.0.10\""))
    }

    @Test
    fun appleTargetMatchesAndroidVersion() {
        val project = rootFile("ios/project.yml").readText()
        assertTrue(project.contains("MARKETING_VERSION: \"1.0.10\""))
        assertTrue(project.contains("CURRENT_PROJECT_VERSION: \"11\""))
        assertTrue(project.contains("cz.skolnicek.app"))
    }

    private fun JsonObject.string(key: String): String = this[key]!!.jsonPrimitive.content
}
