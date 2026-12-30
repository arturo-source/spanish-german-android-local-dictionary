package io.github.arturosource.esde

import android.app.LocaleManager
import android.graphics.Bitmap
import android.os.LocaleList
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.toPixelMap
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.test.hasScrollAction
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onFirst
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performImeAction
import androidx.compose.ui.test.performScrollToNode
import androidx.compose.ui.test.performTextReplacement
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.filters.SdkSuppress
import androidx.test.platform.app.InstrumentationRegistry
import java.io.File
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertTrue
import org.junit.Assert.assertEquals
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

private const val TIMEOUT = 30_000L // emulators without hardware acceleration are very slow

/** Drives the real app with the real dictionary. The screenshots of the README come from here. */
@OptIn(ExperimentalTestApi::class)
@RunWith(AndroidJUnit4::class)
class AppTest {
    @get:Rule
    val rule = createAndroidComposeRule<MainActivity>()

    private val repository get() = (rule.activity.application as App).repository

    @Before
    fun waitForDictionary() {
        rule.waitUntil(180_000) { repository.state.value == DictionaryState.Ready }
    }

    private fun search(text: String) {
        rule.onNodeWithTag("search").performTextReplacement(text)
        rule.waitUntilExactlyOneExists(hasTestTag("results"), TIMEOUT)
    }

    private fun open(text: String) {
        search(text)
        rule.onNodeWithTag("search").performImeAction()
        rule.waitUntilExactlyOneExists(hasTestTag("title"), TIMEOUT)
    }

    private fun back() {
        rule.onNodeWithContentDescription("Volver").performClick()
        rule.waitUntilExactlyOneExists(hasTestTag("search"), TIMEOUT)
    }

    private fun screenshot(name: String) {
        rule.waitForIdle()
        Thread.sleep(600) // let the keyboard and the ripples settle
        val directory = InstrumentationRegistry.getArguments().getString("additionalTestOutputDir") ?: return
        val bitmap = InstrumentationRegistry.getInstrumentation().uiAutomation.takeScreenshot()
        File(directory, "$name.png").outputStream().use { bitmap.compress(Bitmap.CompressFormat.PNG, 100, it) }
    }

    @Test
    fun nounWithGenderPronunciationAndDeclension() {
        search("haus")
        screenshot("1-search")
        open("Haus")
        rule.onNodeWithTag("title").assertIsDisplayed()
        rule.onNodeWithText("das Haus").assertIsDisplayed()
        rule.onNodeWithText("[haʊ̯s]  ·  sustantivo neutro").assertIsDisplayed()
        rule.onNodeWithText("la casa").assertIsDisplayed()
        screenshot("2-noun")
        rule.onNodeWithText("Declinación").performClick()
        rule.waitUntilAtLeastOneExists(hasText("des Hauses"), TIMEOUT)
        rule.waitForIdle()
        screenshot("3-declension")
        rule.onNodeWithText("Ejemplos").performClick()
        rule.waitUntilExactlyOneExists(hasTestTag("examples"), TIMEOUT)
        rule.waitForIdle()
        screenshot("4-examples")
    }

    @Test
    fun backGestureShowsThePreviousScreenBelow() {
        open("Haus")
        val back = rule.activity.onBackPressedDispatcher
        fun gesture(progress: Float) =
            androidx.activity.BackEventCompat(300f * progress, 800f, progress, androidx.activity.BackEventCompat.EDGE_LEFT)
        rule.runOnUiThread { back.dispatchOnBackStarted(gesture(0f)) }
        rule.waitForIdle()
        rule.runOnUiThread { back.dispatchOnBackProgressed(gesture(0.5f)) }
        screenshot("9-back-gesture")
        rule.onNodeWithTag("title").assertExists()
        rule.onNodeWithTag("search").assertExists()
        rule.runOnUiThread { back.onBackPressed() }
        rule.waitUntilDoesNotExist(hasTestTag("title"), TIMEOUT)
        rule.onNodeWithTag("search").assertIsDisplayed()
    }

    @Test
    fun conjugatedFormOpensTheVerbTables() {
        search("fuimos")
        rule.onNodeWithText("fuimos → ir", substring = true).performClick()
        rule.waitUntilExactlyOneExists(hasTestTag("title"), TIMEOUT)
        rule.onNodeWithText("Conjugación").performClick()
        rule.waitUntilExactlyOneExists(hasTestTag("conjugation"), TIMEOUT)
        rule.waitForIdle()
        screenshot("5-verb")
        rule.onNodeWithTag("conjugation").performScrollToNode(hasText("no vayáis"))
        rule.onNodeWithText("no vayáis").assertIsDisplayed()
    }

    @Test
    fun translationsNavigateAndWordsCanBeSaved() {
        repository.clearHistory()
        open("mariposa")
        rule.onNodeWithText("der Schmetterling").performClick()
        rule.waitUntilExactlyOneExists(hasText("[ˈʃmɛtɐlɪŋ]", substring = true), TIMEOUT)
        rule.onNodeWithContentDescription("Guardar palabra").performClick()
        rule.waitUntil(TIMEOUT) { repository.saved.value.orEmpty().any { it.word == "Schmetterling" } }
        rule.onNodeWithContentDescription("Quitar de guardadas").assertIsDisplayed()
        rule.onNodeWithContentDescription("Volver").performClick()
        rule.waitUntilExactlyOneExists(hasText("la mariposa") or hasText("mariposa"), TIMEOUT)
        back()
        for (word in listOf("Fernweh", "madrugar", "gemütlich")) {
            open(word)
            back()
        }
        rule.onNodeWithContentDescription("Borrar").performClick()
        rule.waitUntilAtLeastOneExists(hasText("Historial"), TIMEOUT)
        rule.onAllNodesWithText("mariposa", substring = true).onFirst().assertIsDisplayed()
        screenshot("6-history")
        rule.onNodeWithText("Guardadas").performClick()
        rule.waitUntilAtLeastOneExists(hasText("der Schmetterling", substring = true), TIMEOUT)
    }

    @Test
    fun savedWordsCanBeReviewed() {
        repository.saved.value.orEmpty().forEach { repository.setSaved(it, false) }
        open("Schmetterling")
        rule.onNodeWithContentDescription("Guardar palabra").performClick()
        rule.waitUntil(TIMEOUT) { repository.saved.value.orEmpty().singleOrNull()?.word == "Schmetterling" }
        back()
        rule.onNodeWithContentDescription("Borrar").performClick()
        rule.onNodeWithText("Guardadas").performClick()
        rule.waitUntilAtLeastOneExists(hasText("Repasar (1)"), TIMEOUT)
        rule.onNodeWithText("Repasar (1)").performClick()
        rule.waitUntilAtLeastOneExists(hasText("Ver respuesta"), TIMEOUT)
        rule.onNodeWithText("der Schmetterling").assertDoesNotExist()
        rule.onNodeWithText("Ver respuesta").performClick()
        rule.onNodeWithText("der Schmetterling").assertIsDisplayed()
        rule.onNodeWithText("No la sabía").performClick()
        rule.onNodeWithText("Ver respuesta").performClick()
        rule.onNodeWithText("La sabía").performClick()
        rule.onNodeWithText("¡Listo!", substring = true).assertIsDisplayed()
        back()
        rule.waitUntilAtLeastOneExists(hasText("Todo repasado por hoy"), TIMEOUT)
    }

    @Test
    fun sourcesAreCredited() {
        rule.onNodeWithTag("search").performTextReplacement("")
        rule.onNodeWithContentDescription("Ajustes").performClick()
        rule.waitUntilAtLeastOneExists(hasText("Acerca de"), TIMEOUT)
        rule.onNode(hasScrollAction()).performScrollToNode(hasText("WikDict"))
        rule.onNodeWithText("WikDict").assertIsDisplayed()
    }

    @Test
    fun phrasesAreFoundInTheExamples() {
        search("tengo hambre")
        rule.onNode(hasTestTag("results")).performScrollToNode(hasText("En frases"))
        rule.onNodeWithText("En frases").assertIsDisplayed()
        screenshot("7-sentences")
    }

    @Test
    fun queriesAreFast() = runBlocking {
        val queries = listOf("a", "ha", "haus", "schne", "comer", "fuimos", "gegangen", "guten mor")
        val report = StringBuilder("device: ${android.os.Build.MODEL}, API ${android.os.Build.VERSION.SDK_INT}\n")
        val slow = mutableListOf<String>()
        for (q in queries) {
            repeat(30) { repository.search(q) }
            val times = List(100) { System.nanoTime().let { t -> repository.search(q); System.nanoTime() - t } }.sorted()
            report.append("search %-10s median %6.2f ms  p95 %6.2f ms\n".format(q, times[50] / 1e6, times[95] / 1e6))
            if (times[50] >= 16_000_000) slow += "$q took ${times[50] / 1e6} ms"
        }
        val id = repository.search("gehen").first().headword.id
        val times = List(100) { System.nanoTime().let { t -> repository.entry(id); System.nanoTime() - t } }.sorted()
        report.append("full entry (gehen) median %6.2f ms  p95 %6.2f ms\n".format(times[50] / 1e6, times[95] / 1e6))
        println(report)
        InstrumentationRegistry.getArguments().getString("additionalTestOutputDir")
            ?.let { File(it, "performance.txt").writeText(report.toString()) }
        assertTrue(slow.joinToString(), slow.isEmpty()) // one frame at 60 Hz
    }

    /** The language of the app follows the phone; Android 13 can also set it for one app, which is what this does. */
    @Test
    @SdkSuppress(minSdkVersion = 33)
    fun germanInterface() {
        val locales = rule.activity.getSystemService(LocaleManager::class.java)
        try {
            locales.applicationLocales = LocaleList.forLanguageTags("de")
            rule.waitUntilAtLeastOneExists(hasText("Verlauf"), TIMEOUT)
            open("agua")
            rule.onNodeWithText("el agua").assertIsDisplayed()
            rule.onNodeWithText("Substantiv, Femininum", substring = true).assertIsDisplayed()
            rule.onNodeWithText("Übersetzungen").assertIsDisplayed()
            rule.onNodeWithText("das Wasser").assertIsDisplayed()
            screenshot("10-german")
        } finally {
            locales.applicationLocales = LocaleList.getEmptyLocaleList()
        }
    }

    @Test
    fun themeCanBeChanged() {
        fun background() = rule.onRoot().captureToImage().toPixelMap()[2, 400].luminance()
        rule.onNodeWithTag("search").performTextReplacement("")
        rule.onNodeWithContentDescription("Ajustes").performClick()
        rule.waitUntilAtLeastOneExists(hasText("Oscuro"), TIMEOUT)
        rule.onNodeWithText("Claro").performClick()
        rule.waitUntil(TIMEOUT) { background() > 0.7f }
        rule.onNodeWithText("Oscuro").performClick()
        rule.waitUntil(TIMEOUT) { background() < 0.1f }
        screenshot("8-settings")
        rule.onNodeWithText("Sistema").performClick()
        assertEquals(ThemeMode.SYSTEM, repository.settings.appearance.value.mode)
    }
}
