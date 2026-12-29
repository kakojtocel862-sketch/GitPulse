package com.example.util

enum class DiffLineKind {
    CONTEXT,
    ADDED,
    REMOVED,
    HEADER,
}

data class DiffLine(
    val kind: DiffLineKind,
    val text: String,
    val oldNumber: Int? = null,
    val newNumber: Int? = null,
)

object DiffUtils {
    /**
     * Parses a GitHub unified diff patch into colored lines for display.
     */
    fun parseUnifiedPatch(patch: String): List<DiffLine> {
        val result = mutableListOf<DiffLine>()
        var oldLine = 0
        var newLine = 0
        val hunkRegex = Regex("^@@ -(\\d+)(?:,\\d+)? \\+(\\d+)(?:,\\d+)? @@")

        patch.lineSequence().forEach { line ->
            when {
                line.startsWith("@@") -> {
                    val match = hunkRegex.find(line)
                    if (match != null) {
                        oldLine = match.groupValues[1].toIntOrNull() ?: 0
                        newLine = match.groupValues[2].toIntOrNull() ?: 0
                    }
                    result.add(DiffLine(DiffLineKind.HEADER, line))
                }

                line.startsWith("+") -> {
                    result.add(DiffLine(DiffLineKind.ADDED, line, newNumber = newLine++))
                }

                line.startsWith("-") -> {
                    result.add(DiffLine(DiffLineKind.REMOVED, line, oldNumber = oldLine++))
                }

                else -> {
                    result.add(
                        DiffLine(
                            kind = DiffLineKind.CONTEXT,
                            text = line,
                            oldNumber = if (oldLine > 0) oldLine++ else null,
                            newNumber = if (newLine > 0) newLine++ else null,
                        ),
                    )
                }
            }
        }
        return result
    }

    /**
     * Builds a clean local diff preview between original and edited text before committing.
     * Uses a bounded LCS matrix for responsive performance on mobile.
     */
    fun buildLocalDiff(original: String, modified: String, isDeleted: Boolean = false): List<DiffLine> {
        if (isDeleted) {
            return original.lines().mapIndexed { idx, line ->
                DiffLine(DiffLineKind.REMOVED, "-$line", oldNumber = idx + 1)
            }
        }
        if (original.isEmpty()) {
            return modified.lines().mapIndexed { idx, line ->
                DiffLine(DiffLineKind.ADDED, "+$line", newNumber = idx + 1)
            }
        }
        val oldLines = original.lines()
        val newLines = modified.lines()

        // Guard against huge files freezing UI
        if (oldLines.size * newLines.size > 200_000) {
            val out = mutableListOf<DiffLine>()
            oldLines.take(200).forEachIndexed { idx, s ->
                out.add(DiffLine(DiffLineKind.REMOVED, "-$s", oldNumber = idx + 1))
            }
            newLines.take(200).forEachIndexed { idx, s ->
                out.add(DiffLine(DiffLineKind.ADDED, "+$s", newNumber = idx + 1))
            }
            return out
        }

        val m = oldLines.size
        val n = newLines.size
        val dp = Array(m + 1) { IntArray(n + 1) }
        for (i in m - 1 downTo 0) {
            for (j in n - 1 downTo 0) {
                dp[i][j] = if (oldLines[i] == newLines[j]) {
                    dp[i + 1][j + 1] + 1
                } else {
                    maxOf(dp[i + 1][j], dp[i][j + 1])
                }
            }
        }

        val out = mutableListOf<DiffLine>()
        var i = 0
        var j = 0
        while (i < m && j < n) {
            when {
                oldLines[i] == newLines[j] -> {
                    out.add(DiffLine(DiffLineKind.CONTEXT, " ${oldLines[i]}", i + 1, j + 1))
                    i++
                    j++
                }

                dp[i + 1][j] >= dp[i][j + 1] -> {
                    out.add(DiffLine(DiffLineKind.REMOVED, "-${oldLines[i]}", oldNumber = i + 1))
                    i++
                }

                else -> {
                    out.add(DiffLine(DiffLineKind.ADDED, "+${newLines[j]}", newNumber = j + 1))
                    j++
                }
            }
        }
        while (i < m) {
            out.add(DiffLine(DiffLineKind.REMOVED, "-${oldLines[i]}", oldNumber = i + 1))
            i++
        }
        while (j < n) {
            out.add(DiffLine(DiffLineKind.ADDED, "+${newLines[j]}", newNumber = j + 1))
            j++
        }
        return out
    }
}
