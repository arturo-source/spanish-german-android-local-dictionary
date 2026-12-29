package io.github.arturosource.esde.core

import io.github.arturosource.esde.core.TestDictionary.dictionary
import org.junit.Assert.assertTrue
import org.junit.Test

/** Guards against accidental full scans. Limits are ~10x what a laptop needs, to stay stable in CI. */
class PerformanceTest {
    private fun measure(name: String, limitMs: Double, block: () -> Unit) {
        repeat(200) { block() }
        val times = LongArray(300) { System.nanoTime().let { t -> block(); System.nanoTime() - t } }.sorted()
        val median = times[150] / 1e6
        println("PERF %-28s median %.3f ms   p95 %.3f ms".format(name, median, times[285] / 1e6))
        assertTrue("$name took $median ms", median < limitMs)
    }

    @Test
    fun searches() {
        dictionary.search("warm up")
        measure("1 letter  (a)", 5.0) { dictionary.search("a") }
        measure("3 letters (ver)", 5.0) { dictionary.search("ver") }
        measure("5 letters (verst)", 5.0) { dictionary.search("verst") }
        measure("form (gegangen)", 5.0) { dictionary.search("gegangen") }
        measure("typo (schmeterlinng)", 60.0) { dictionary.search("schmeterlinng") }
    }

    @Test
    fun sentences() {
        measure("sentences (tengo hambre)", 10.0) { dictionary.sentences("tengo hambre") }
        measure("sentences (que)", 60.0) { dictionary.sentences("que") }
    }

    @Test
    fun details() {
        val gehen = TestDictionary.entry(Lang.DE, "gehen", Pos.VERB)
        measure("detail (gehen)", 5.0) { dictionary.detail(gehen) }
        measure("verb table (gehen)", 5.0) { dictionary.verbTable(gehen) }
        val ids = dictionary.detail(gehen)!!.exampleIds
        measure("examples (gehen)", 5.0) { dictionary.examples(ids) }
    }
}
