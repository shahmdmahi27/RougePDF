package com.shahmdmahi.rougepdf.engine

import com.google.common.truth.Truth.assertThat
import org.junit.Test

class PageRangeParserTest {

    @Test
    fun parseValidRangesAndSingles() {
        val result = PageRangeParser.parseToGroups("1-3, 5, 7-8", pageCount = 10)
        assertThat(result).isInstanceOf(PdfEngineResult.Success::class.java)
        val groups = (result as PdfEngineResult.Success).value
        assertThat(groups).containsExactly(listOf(0, 1, 2), listOf(4), listOf(6, 7)).inOrder()
    }

    @Test
    fun parseFlatIndicesDeduplicatesAndHandlesBlankAsAll() {
        val all = PageRangeParser.parseToFlatIndices("", pageCount = 4)
        assertThat((all as PdfEngineResult.Success).value).containsExactly(0, 1, 2, 3).inOrder()

        val dedup = PageRangeParser.parseToFlatIndices("2, 1-3", pageCount = 5)
        assertThat((dedup as PdfEngineResult.Success).value).containsExactly(1, 0, 2).inOrder()
    }

    @Test
    fun rejectInvalidExpressions() {
        val cases = listOf(
            "" to 5,
            "0" to 5,
            "6" to 5,
            "3-1" to 5,
            "1-6" to 5,
            "1,,2" to 5,
            "1-2-3" to 5,
            "abc" to 5,
        )
        for ((expr, count) in cases) {
            val result = PageRangeParser.parseToGroups(expr, count)
            assertThat(result).isInstanceOf(PdfEngineResult.Failure::class.java)
            assertThat((result as PdfEngineResult.Failure).error).isInstanceOf(PdfEngineError.InvalidPageRange::class.java)
        }
    }

    @Test
    fun rejectZeroPageDocument() {
        val result = PageRangeParser.parseToGroups("1", pageCount = 0)
        assertThat(result).isEqualTo(PdfEngineResult.Failure(PdfEngineError.ZeroPages))
    }
}
