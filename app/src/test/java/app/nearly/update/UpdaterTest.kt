package app.nearly.update

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class UpdaterTest {
    @Test
    fun comparesVersionsNumerically() {
        assertTrue(Updater.isNewer("0.3.0", "0.2.0"))
        assertTrue(Updater.isNewer("0.10.0", "0.9.9"))
        assertTrue(Updater.isNewer("1.0", "0.9.9"))
        assertTrue(Updater.isNewer("0.3.1", "0.3"))
        assertFalse(Updater.isNewer("0.3.0", "0.3.0"))
        assertFalse(Updater.isNewer("0.2.9", "0.3.0"))
        assertFalse(Updater.isNewer("0.3.0", "0.3.0-debug"))
    }

    @Test
    fun readsTheLatestRelease() {
        val json = """
            {"tag_name":"v0.3.0","html_url":"https://github.com/x/y/releases/tag/v0.3.0","draft":false,"prerelease":false,
             "body":"## New\n- Widget","assets":[
               {"name":"notes.txt","browser_download_url":"https://e/notes.txt","size":10},
               {"name":"Nearly-0.3.0.apk","browser_download_url":"https://e/Nearly-0.3.0.apk","size":14800000}]}
        """.trimIndent()
        val r = Updater.parse(json)!!
        assertEquals("0.3.0", r.version)
        assertEquals("https://e/Nearly-0.3.0.apk", r.apkUrl)
        assertEquals(14_800_000L, r.sizeBytes)
        assertEquals("## New\n- Widget", r.notes)
    }

    @Test
    fun ignoresReleasesWithoutAnApk() {
        assertNull(Updater.parse("""{"tag_name":"v1.0.0","assets":[]}"""))
        assertNull(Updater.parse("""{"tag_name":"v1.0.0","prerelease":true,"assets":[{"name":"a.apk","browser_download_url":"u"}]}"""))
        assertNull(Updater.parse("nope"))
    }
}
