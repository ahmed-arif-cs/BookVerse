package com.agcompanies.bookverse

import android.content.Context
import androidx.compose.ui.unit.LayoutDirection
import androidx.test.core.app.ApplicationProvider
import com.agcompanies.bookverse.core.i18n.AppLanguageManager
import com.agcompanies.bookverse.core.i18n.AppLanguageMode
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.io.File
import java.util.Locale
import javax.xml.parsers.DocumentBuilderFactory

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class LocalizationCompletenessTest {

    @Test
    fun `english and urdu strings xml have exact key parity and non-empty values`() {
        val enFile = findResourceFile("app/src/main/res/values/strings.xml", "src/main/res/values/strings.xml")
        val urFile = findResourceFile("app/src/main/res/values-ur/strings.xml", "src/main/res/values-ur/strings.xml")

        val enMap = parseStringXml(enFile)
        val urMap = parseStringXml(urFile)

        assertTrue("English strings must not be empty", enMap.isNotEmpty())
        assertEquals("Missing keys in Urdu strings.xml", emptySet<String>(), enMap.keys - urMap.keys)
        assertEquals("Extra keys in Urdu strings.xml", emptySet<String>(), urMap.keys - enMap.keys)

        enMap.forEach { (key, enValue) ->
            val urValue = urMap.getValue(key)
            assertFalse("English string '$key' is blank", enValue.isBlank())
            assertFalse("Urdu string '$key' is blank", urValue.isBlank())

            val enPlaceholders = extractPlaceholders(enValue)
            val urPlaceholders = extractPlaceholders(urValue)
            assertEquals("Format placeholder mismatch for '$key'", enPlaceholders, urPlaceholders)
        }
    }

    @Test
    fun `language manager switches locale and RTL layout direction properly`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val manager = AppLanguageManager(context)

        val urLocale = manager.resolveEffectiveLocale(AppLanguageMode.URDU, Locale.ENGLISH)
        assertEquals("ur", urLocale.language)
        assertEquals(LayoutDirection.Rtl, manager.layoutDirectionFor(urLocale))

        val enLocale = manager.resolveEffectiveLocale(AppLanguageMode.ENGLISH, Locale.forLanguageTag("ur"))
        assertEquals("en", enLocale.language)
        assertEquals(LayoutDirection.Ltr, manager.layoutDirectionFor(enLocale))

        val sysUrdu = manager.resolveEffectiveLocale(AppLanguageMode.SYSTEM, Locale.forLanguageTag("ur"))
        assertEquals("ur", sysUrdu.language)
        assertEquals(LayoutDirection.Rtl, manager.layoutDirectionFor(sysUrdu))

        val urCtx = manager.createLocalizedContext(context, urLocale)
        assertEquals("ہوم", urCtx.getString(R.string.nav_home))

        val enCtx = manager.createLocalizedContext(context, enLocale)
        assertEquals("Home", enCtx.getString(R.string.nav_home))

        manager.saveMode(AppLanguageMode.URDU)
        assertEquals(AppLanguageMode.URDU, manager.loadMode())
        manager.saveMode(AppLanguageMode.SYSTEM)
        assertEquals(AppLanguageMode.SYSTEM, manager.loadMode())
    }

    private fun findResourceFile(vararg candidates: String): File {
        return candidates.map(::File).firstOrNull { it.exists() }
            ?: error("Could not locate resource file among: ${candidates.joinToString()}")
    }

    private fun parseStringXml(file: File): LinkedHashMap<String, String> {
        val doc = DocumentBuilderFactory.newInstance().newDocumentBuilder().parse(file)
        val nodes = doc.getElementsByTagName("string")
        val map = LinkedHashMap<String, String>()
        for (i in 0 until nodes.length) {
            val el = nodes.item(i)
            val name = el.attributes.getNamedItem("name")?.nodeValue ?: continue
            map[name] = el.textContent ?: ""
        }
        return map
    }

    private fun extractPlaceholders(text: String): List<String> {
        return Regex("%\\d+\\$[sd]|%%").findAll(text).map { it.value }.toList()
    }
}
