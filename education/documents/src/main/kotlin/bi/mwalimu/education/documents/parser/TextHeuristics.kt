package bi.mwalimu.education.documents.parser

import bi.mwalimu.education.documents.model.ExtractedBlock
import bi.mwalimu.education.documents.model.ExtractedBlockKind

internal object TextHeuristics {
    private val chapter = Regex("(?i)^(chapitre|partie|unit[ée]|module)\\b.*")
    private val section = Regex("(?i)^(section|sous-section|sous section)\\b.*")
    private val lesson = Regex("(?i)^(le[cç]on|s[ée]ance|s[ée]quence)\\b.*")
    private val heading = Regex("(?i)^(objectifs?|comp[ée]tences?|pr[ée]requis|activit[ée]s?|exercices?|[ée]valuation)\\.?$")
    private val markdown = Regex("^(#{1,6})\\s+(.+)$")

    fun heading(line: String): Pair<ExtractedBlockKind, Int>? {
        val trimmed = line.trim()
        if (trimmed.isEmpty()) return null
        markdown.matchEntire(trimmed)?.let { match ->
            val level = match.groupValues[1].length
            val kind = when (level) {
                1 -> ExtractedBlockKind.CHAPTER
                2 -> ExtractedBlockKind.SECTION
                else -> ExtractedBlockKind.HEADING
            }
            return kind to level
        }
        if (chapter.matches(trimmed)) return ExtractedBlockKind.CHAPTER to 1
        if (lesson.matches(trimmed)) return ExtractedBlockKind.SECTION to 2
        if (section.matches(trimmed)) return ExtractedBlockKind.SECTION to 2
        if (heading.matches(trimmed.removeSuffix(":").trim())) return ExtractedBlockKind.HEADING to 3
        if (trimmed.length in 3..80 && trimmed.any { it.isLetter() } && trimmed.uppercase() == trimmed &&
            trimmed.count { it.isLetter() } >= 3
        ) {
            return ExtractedBlockKind.HEADING to 3
        }
        return null
    }

    fun blocksFromLines(
        lines: List<String>,
        page: Int? = null,
        startOrder: Int = 0,
        confidence: Double? = null,
    ): List<ExtractedBlock> {
        val blocks = mutableListOf<ExtractedBlock>()
        var order = startOrder
        for (raw in lines) {
            val line = raw.replace('\u00A0', ' ').trim()
            if (line.isEmpty()) continue
            val heading = heading(line)
            val kind = heading?.first ?: ExtractedBlockKind.PARAGRAPH
            val level = heading?.second
            blocks += ExtractedBlock(
                blockId = blockId(order),
                kind = kind,
                level = level,
                text = line,
                page = page,
                sourceOrder = order,
                confidence = confidence,
            )
            order += 1
        }
        return blocks
    }

    fun blockId(order: Int): String = "EXT-" + order.toString().padStart(5, '0')
}
