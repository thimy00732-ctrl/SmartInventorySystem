package com.sis.android.ui.assistant

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.sis.android.ui.theme.color.CrudColors

private sealed interface AnswerBlock {
    data class Heading(val level: Int, val text: String) : AnswerBlock
    data class Paragraph(val text: String) : AnswerBlock
    data class ListItem(val marker: String, val text: String) : AnswerBlock
    data class Quote(val text: String) : AnswerBlock
    data class Code(val text: String) : AnswerBlock
    data object Divider : AnswerBlock
}

@Composable
internal fun AssistantMarkdown(markdown: String) {
    val blocks = remember(markdown) { parseAnswerMarkdown(markdown) }
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        blocks.forEach { block ->
            when (block) {
                is AnswerBlock.Heading -> {
                    val style = when (block.level) {
                        1 -> MaterialTheme.typography.headlineSmall
                        2 -> MaterialTheme.typography.titleLarge
                        3 -> MaterialTheme.typography.titleMedium
                        else -> MaterialTheme.typography.titleSmall
                    }
                    Text(
                        text = inlineMarkdown(block.text),
                        style = style.copy(
                            fontWeight = FontWeight.Bold,
                            color = CrudColors.HeaderStart
                        )
                    )
                }
                is AnswerBlock.Paragraph -> Text(
                    text = inlineMarkdown(block.text),
                    style = MaterialTheme.typography.bodyLarge.copy(lineHeight = 25.sp),
                    color = CrudColors.TextPrimary
                )
                is AnswerBlock.ListItem -> Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text(
                        text = block.marker,
                        style = MaterialTheme.typography.bodyLarge,
                        color = CrudColors.HeaderStart
                    )
                    Text(
                        text = inlineMarkdown(block.text),
                        modifier = Modifier.weight(1f),
                        style = MaterialTheme.typography.bodyLarge.copy(lineHeight = 25.sp),
                        color = CrudColors.TextPrimary
                    )
                }
                is AnswerBlock.Quote -> Text(
                    text = inlineMarkdown(block.text),
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(CrudColors.LightGreenBg, RoundedCornerShape(8.dp))
                        .padding(10.dp),
                    style = MaterialTheme.typography.bodyMedium,
                    color = CrudColors.TextPrimary
                )
                is AnswerBlock.Code -> Text(
                    text = block.text,
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(Color(0xFFF1F3F4), RoundedCornerShape(8.dp))
                        .padding(10.dp),
                    style = MaterialTheme.typography.bodyMedium.copy(
                        fontFamily = FontFamily.Monospace
                    ),
                    color = CrudColors.TextPrimary
                )
                AnswerBlock.Divider -> HorizontalDivider(color = CrudColors.BorderColor)
            }
        }
    }
}

private fun parseAnswerMarkdown(markdown: String): List<AnswerBlock> {
    val blocks = mutableListOf<AnswerBlock>()
    val paragraphLines = mutableListOf<String>()
    val codeLines = mutableListOf<String>()
    var inCodeBlock = false

    fun flushParagraph() {
        if (paragraphLines.isNotEmpty()) {
            blocks += AnswerBlock.Paragraph(paragraphLines.joinToString("\n"))
            paragraphLines.clear()
        }
    }

    val headingPattern = Regex("""^(#{1,6})\s+(.+)$""")
    val bulletPattern = Regex("""^\s*[-*+]\s+(.+)$""")
    val numberedPattern = Regex("""^\s*(\d+[.)])\s+(.+)$""")

    for (rawLine in markdown.replace("\r\n", "\n").replace('\r', '\n').lines()) {
        val line = normalizeMathNotation(rawLine).trimEnd()
        if (line.trimStart().startsWith("```")) {
            flushParagraph()
            if (inCodeBlock) {
                blocks += AnswerBlock.Code(codeLines.joinToString("\n"))
                codeLines.clear()
            }
            inCodeBlock = !inCodeBlock
            continue
        }
        if (inCodeBlock) {
            codeLines += rawLine
            continue
        }
        if (line.isBlank()) {
            flushParagraph()
            continue
        }

        val heading = headingPattern.matchEntire(line.trim())
        val bullet = bulletPattern.matchEntire(line)
        val numbered = numberedPattern.matchEntire(line)
        when {
            heading != null -> {
                flushParagraph()
                blocks += AnswerBlock.Heading(heading.groupValues[1].length, heading.groupValues[2])
            }
            line.trim() in setOf("---", "***", "___") -> {
                flushParagraph()
                blocks += AnswerBlock.Divider
            }
            bullet != null -> {
                flushParagraph()
                blocks += AnswerBlock.ListItem("•", bullet.groupValues[1])
            }
            numbered != null -> {
                flushParagraph()
                blocks += AnswerBlock.ListItem(
                    numbered.groupValues[1],
                    numbered.groupValues[2]
                )
            }
            line.trimStart().startsWith(">") -> {
                flushParagraph()
                blocks += AnswerBlock.Quote(line.trimStart().removePrefix(">").trim())
            }
            else -> paragraphLines += line
        }
    }

    if (inCodeBlock && codeLines.isNotEmpty()) {
        blocks += AnswerBlock.Code(codeLines.joinToString("\n"))
    }
    flushParagraph()
    return blocks
}

private fun inlineMarkdown(text: String) = buildAnnotatedString {
    val pattern = Regex("""(\*\*.+?\*\*|__.+?__|`[^`]+`|\*[^*]+\*)""")
    var cursor = 0
    pattern.findAll(text).forEach { match ->
        append(text.substring(cursor, match.range.first))
        val token = match.value
        when {
            token.startsWith("**") || token.startsWith("__") ->
                withStyle(SpanStyle(fontWeight = FontWeight.Bold)) {
                    append(token.substring(2, token.length - 2))
                }
            token.startsWith("`") ->
                withStyle(
                    SpanStyle(
                        fontFamily = FontFamily.Monospace,
                        background = Color(0xFFF1F3F4)
                    )
                ) {
                    append(token.substring(1, token.length - 1))
                }
            else ->
                withStyle(SpanStyle(fontStyle = androidx.compose.ui.text.font.FontStyle.Italic)) {
                    append(token.substring(1, token.length - 1))
                }
        }
        cursor = match.range.last + 1
    }
    append(text.substring(cursor))
}

internal fun normalizeMathNotation(input: String): String {
    var text = input
    text = Regex("""\\\((.*?)\\\)|\\\[(.*?)\\\]""")
        .replace(text) { match -> match.groupValues.drop(1).firstOrNull(String::isNotEmpty).orEmpty() }
    text = Regex("""\$\$(.*?)\$\$""").replace(text) { it.groupValues[1] }
    text = Regex("""(?<!\$)\$([^$\n]+)\$(?!\$)""").replace(text) { it.groupValues[1] }
    text = Regex("""\\frac\{([^{}]+)\}\{([^{}]+)\}""").replace(text) {
        "${it.groupValues[1]}⁄${it.groupValues[2]}"
    }
    text = Regex("""\\sqrt\{([^{}]+)\}""").replace(text) { "√(${it.groupValues[1]})" }
    val superscripts = mapOf(
        '0' to '⁰', '1' to '¹', '2' to '²', '3' to '³', '4' to '⁴',
        '5' to '⁵', '6' to '⁶', '7' to '⁷', '8' to '⁸', '9' to '⁹',
        '+' to '⁺', '-' to '⁻', '=' to '⁼', '(' to '⁽', ')' to '⁾',
        'n' to 'ⁿ', 'i' to 'ⁱ'
    )
    val subscripts = mapOf(
        '0' to '₀', '1' to '₁', '2' to '₂', '3' to '₃', '4' to '₄',
        '5' to '₅', '6' to '₆', '7' to '₇', '8' to '₈', '9' to '₉',
        '+' to '₊', '-' to '₋', '=' to '₌', '(' to '₍', ')' to '₎'
    )
    fun mapIndexCharacters(value: String, characters: Map<Char, Char>) =
        value.map { characters[it] ?: it }.joinToString("")

    text = Regex("""\^\{([^{}]+)\}|\^([0-9+\-=()ni]+)""").replace(text) { match ->
        mapIndexCharacters(match.groupValues.drop(1).firstOrNull(String::isNotEmpty).orEmpty(), superscripts)
    }
    text = Regex("""_\{([^{}]+)\}|_([0-9+\-=()]+)""").replace(text) { match ->
        mapIndexCharacters(match.groupValues.drop(1).firstOrNull(String::isNotEmpty).orEmpty(), subscripts)
    }

    val symbols = mapOf(
        "times" to "×",
        "cdot" to "·",
        "leq" to "≤",
        "le" to "≤",
        "geq" to "≥",
        "ge" to "≥",
        "neq" to "≠",
        "approx" to "≈",
        "pm" to "±",
        "infty" to "∞",
        "pi" to "π",
        "alpha" to "α",
        "beta" to "β",
        "gamma" to "γ",
        "theta" to "θ",
        "lambda" to "λ",
        "mu" to "μ",
        "sigma" to "σ",
        "Delta" to "Δ",
        "delta" to "δ",
        "degree" to "°",
        "circ" to "°"
    )
    text = Regex("""\\([A-Za-z]+)\b""").replace(text) { match ->
        symbols[match.groupValues[1]] ?: match.value
    }
    return text
        .replace("\\left", "")
        .replace("\\right", "")
        .replace("\\,", " ")
        .replace("\\%", "%")
}
