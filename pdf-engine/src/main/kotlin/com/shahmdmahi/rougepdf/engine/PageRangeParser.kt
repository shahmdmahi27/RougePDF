package com.shahmdmahi.rougepdf.engine

/** Parses 1-based user page expressions like "1-3, 5, 7-9" into validated 0-based indices. */
object PageRangeParser {

    fun parseToGroups(expression: String, pageCount: Int): PdfEngineResult<List<List<Int>>> {
        if (pageCount <= 0) return PdfEngineResult.Failure(PdfEngineError.ZeroPages)
        val trimmed = expression.trim()
        if (trimmed.isEmpty()) {
            return PdfEngineResult.Failure(PdfEngineError.InvalidPageRange("Page range is empty."))
        }
        val groups = mutableListOf<List<Int>>()
        val tokens = trimmed.split(",")
        for (rawToken in tokens) {
            val token = rawToken.trim()
            if (token.isEmpty()) {
                return PdfEngineResult.Failure(PdfEngineError.InvalidPageRange("Empty segment in '$expression'."))
            }
            val groupResult = parseSingleToken(token, pageCount)
            when (groupResult) {
                is PdfEngineResult.Failure -> return groupResult
                is PdfEngineResult.Success -> groups.add(groupResult.value)
            }
        }
        return PdfEngineResult.Success(groups)
    }

    fun parseToFlatIndices(expression: String, pageCount: Int): PdfEngineResult<List<Int>> {
        if (pageCount <= 0) return PdfEngineResult.Failure(PdfEngineError.ZeroPages)
        val trimmed = expression.trim()
        if (trimmed.isEmpty()) {
            return PdfEngineResult.Success((0 until pageCount).toList())
        }
        return when (val grouped = parseToGroups(trimmed, pageCount)) {
            is PdfEngineResult.Failure -> grouped
            is PdfEngineResult.Success -> PdfEngineResult.Success(grouped.value.flatten().distinct())
        }
    }

    private fun parseSingleToken(token: String, pageCount: Int): PdfEngineResult<List<Int>> {
        if (!token.contains("-")) {
            val number = token.toIntOrNull()
                ?: return PdfEngineResult.Failure(PdfEngineError.InvalidPageRange("Invalid page number '$token'."))
            if (number !in 1..pageCount) {
                return PdfEngineResult.Failure(
                    PdfEngineError.InvalidPageRange("Page $number is out of bounds (1-$pageCount)."),
                )
            }
            return PdfEngineResult.Success(listOf(number - 1))
        }

        val parts = token.split("-")
        if (parts.size != 2) {
            return PdfEngineResult.Failure(PdfEngineError.InvalidPageRange("Invalid range '$token'."))
        }
        val start = parts[0].trim().toIntOrNull()
        val end = parts[1].trim().toIntOrNull()
        if (start == null || end == null) {
            return PdfEngineResult.Failure(PdfEngineError.InvalidPageRange("Invalid range '$token'."))
        }
        val startOutOfBounds = start !in 1..pageCount
        val endOutOfBounds = end !in 1..pageCount
        if (startOutOfBounds || endOutOfBounds) {
            return PdfEngineResult.Failure(
                PdfEngineError.InvalidPageRange("Range '$token' is out of bounds (1-$pageCount)."),
            )
        }
        if (start > end) {
            return PdfEngineResult.Failure(
                PdfEngineError.InvalidPageRange("Range start exceeds end in '$token'."),
            )
        }
        return PdfEngineResult.Success(((start - 1)..(end - 1)).toList())
    }
}
