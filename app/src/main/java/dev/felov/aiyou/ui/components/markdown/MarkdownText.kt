@file:OptIn(ExperimentalTextApi::class)

package dev.felov.aiyou.ui.components.markdown

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.ExperimentalTextApi
import androidx.compose.ui.text.LinkAnnotation
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextLinkStyles
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.withLink
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

@Composable
fun MarkdownText(
    markdown: String,
    modifier: Modifier = Modifier,
    style: TextStyle = MaterialTheme.typography.bodyLarge,
    color: Color = MaterialTheme.colorScheme.onSurface,
) {
    val blocks = remember(markdown) { MarkdownParser.parse(markdown) }

    Column(
        modifier = modifier,
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        blocks.forEach { block ->
            when (block) {
                is MarkdownBlock.Paragraph -> InlineMarkdown(
                    text = block.text,
                    style = style,
                    color = color,
                )

                is MarkdownBlock.Heading -> InlineMarkdown(
                    text = block.text,
                    style = headingStyle(block.level),
                    color = color,
                    modifier = Modifier.padding(top = 2.dp),
                )

                is MarkdownBlock.BulletList -> BulletListBlock(
                    items = block.items,
                    style = style,
                    color = color,
                )

                is MarkdownBlock.OrderedList -> OrderedListBlock(
                    items = block.items,
                    style = style,
                    color = color,
                )

                is MarkdownBlock.Quote -> QuoteBlock(
                    text = block.text,
                    style = style,
                    color = color,
                )

                is MarkdownBlock.Code -> CodeBlock(
                    language = block.language,
                    code = block.code,
                )

                is MarkdownBlock.Table -> TableBlock(
                    table = block,
                    style = style,
                    color = color,
                )

                MarkdownBlock.Divider -> HorizontalDivider(
                    color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.7f),
                    modifier = Modifier.padding(vertical = 2.dp),
                )
            }
        }
    }
}

@Composable
private fun headingStyle(level: Int): TextStyle = when (level) {
    1 -> MaterialTheme.typography.headlineSmall
    2 -> MaterialTheme.typography.titleLarge
    3 -> MaterialTheme.typography.titleMedium
    else -> MaterialTheme.typography.titleSmall
}

@Composable
private fun InlineMarkdown(
    text: String,
    style: TextStyle,
    color: Color,
    modifier: Modifier = Modifier,
) {
    val colors = MaterialTheme.colorScheme
    val annotated = remember(text, colors.primary, colors.surfaceContainerHighest, colors.onSurface) {
        buildInlineMarkdown(
            text = text,
            linkColor = colors.primary,
            codeBackground = colors.surfaceContainerHighest,
            codeColor = colors.onSurface,
            boldWeight = FontWeight.SemiBold,
        )
    }
    Text(
        text = annotated,
        style = style,
        color = color,
        modifier = modifier,
    )
}

@Composable
private fun BulletListBlock(
    items: List<ListEntry>,
    style: TextStyle,
    color: Color,
) {
    Column(verticalArrangement = Arrangement.spacedBy(5.dp)) {
        items.forEach { item ->
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(start = (item.level * 16).dp),
                verticalAlignment = Alignment.Top,
            ) {
                Text(
                    text = if (item.level % 2 == 0) "•" else "◦",
                    style = style,
                    color = MaterialTheme.colorScheme.primary,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.width(20.dp),
                )
                Spacer(Modifier.width(4.dp))
                InlineMarkdown(
                    text = item.text,
                    style = style,
                    color = color,
                    modifier = Modifier.weight(1f),
                )
            }
        }
    }
}

@Composable
private fun OrderedListBlock(
    items: List<ListEntry>,
    style: TextStyle,
    color: Color,
) {
    Column(verticalArrangement = Arrangement.spacedBy(5.dp)) {
        items.forEach { item ->
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(start = (item.level * 16).dp),
                verticalAlignment = Alignment.Top,
            ) {
                Text(
                    text = "${item.number ?: 1}.",
                    style = style,
                    color = MaterialTheme.colorScheme.primary,
                    modifier = Modifier
                        .widthIn(min = 26.dp)
                        .padding(end = 6.dp),
                )
                InlineMarkdown(
                    text = item.text,
                    style = style,
                    color = color,
                    modifier = Modifier.weight(1f),
                )
            }
        }
    }
}

@Composable
private fun QuoteBlock(
    text: String,
    style: TextStyle,
    color: Color,
) {
    val colors = MaterialTheme.colorScheme
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .height(androidx.compose.foundation.layout.IntrinsicSize.Min)
            .padding(vertical = 2.dp),
        verticalAlignment = Alignment.Top,
    ) {
        Box(
            modifier = Modifier
                .width(3.dp)
                .fillMaxHeight()
                .clip(RoundedCornerShape(50))
                .background(colors.primary.copy(alpha = 0.65f)),
        )
        Spacer(Modifier.width(10.dp))
        InlineMarkdown(
            text = text,
            style = style.copy(fontStyle = FontStyle.Italic),
            color = colors.onSurfaceVariant.takeIf { color != Color.Unspecified } ?: color,
            modifier = Modifier.weight(1f),
        )
    }
}

@Composable
private fun TableBlock(
    table: MarkdownBlock.Table,
    style: TextStyle,
    color: Color,
) {
    val colors = MaterialTheme.colorScheme
    val columns = table.headers.size.coerceAtLeast(1)
    val cellStyle = style.copy(fontSize = 13.sp, lineHeight = 19.sp)

    BoxWithConstraints(modifier = Modifier.fillMaxWidth()) {
        val tableWidth = maxOf(maxWidth, (148 * columns).dp)
        Box(modifier = Modifier.horizontalScroll(rememberScrollState())) {
            Surface(
                shape = RoundedCornerShape(14.dp),
                color = colors.surfaceContainerLow,
                border = BorderStroke(1.dp, colors.outlineVariant.copy(alpha = 0.6f)),
                modifier = Modifier.width(tableWidth),
            ) {
                Column {
                    TableRow(
                        cells = table.headers,
                        alignments = table.alignments,
                        header = true,
                        cellStyle = cellStyle,
                        color = color,
                    )
                    table.rows.forEach { row ->
                        HorizontalDivider(
                            color = colors.outlineVariant.copy(alpha = 0.55f),
                            thickness = 1.dp,
                        )
                        TableRow(
                            cells = row,
                            alignments = table.alignments,
                            header = false,
                            cellStyle = cellStyle,
                            color = color,
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun TableRow(
    cells: List<String>,
    alignments: List<TableAlignment>,
    header: Boolean,
    cellStyle: TextStyle,
    color: Color,
) {
    val colors = MaterialTheme.colorScheme
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .height(androidx.compose.foundation.layout.IntrinsicSize.Min)
            .background(if (header) colors.surfaceContainerHigh else Color.Transparent),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        cells.forEachIndexed { column, cell ->
            val alignment = when (alignments.getOrNull(column) ?: TableAlignment.LEFT) {
                TableAlignment.LEFT -> TextAlign.Start
                TableAlignment.CENTER -> TextAlign.Center
                TableAlignment.RIGHT -> TextAlign.End
            }
            Box(
                modifier = Modifier
                    .weight(1f)
                    .padding(horizontal = 12.dp, vertical = 10.dp),
            ) {
                InlineMarkdown(
                    text = cell,
                    style = cellStyle.copy(
                        fontWeight = if (header) FontWeight.SemiBold else cellStyle.fontWeight,
                        textAlign = alignment,
                    ),
                    color = if (header) colors.onSurface else color,
                    modifier = Modifier.fillMaxWidth(),
                )
            }
            if (column < cells.lastIndex) {
                Box(
                    modifier = Modifier
                        .width(1.dp)
                        .fillMaxHeight()
                        .background(colors.outlineVariant.copy(alpha = 0.55f)),
                )
            }
        }
    }
}

private const val ESCAPABLE = "\\`*_{}[]()#+-.!~|>"

internal fun buildInlineMarkdown(
    text: String,
    linkColor: Color,
    codeBackground: Color,
    codeColor: Color,
    boldWeight: FontWeight = FontWeight.SemiBold,
): AnnotatedString = buildAnnotatedString {
    appendInlineMarkdown(
        text = text,
        linkColor = linkColor,
        codeBackground = codeBackground,
        codeColor = codeColor,
        boldWeight = boldWeight,
        allowLinks = true,
    )
}

private fun AnnotatedString.Builder.appendInlineMarkdown(
    text: String,
    linkColor: Color,
    codeBackground: Color,
    codeColor: Color,
    boldWeight: FontWeight,
    allowLinks: Boolean,
) {
    var index = 0
    val plain = StringBuilder()

    fun flushPlain() {
        if (plain.isNotEmpty()) {
            append(plain.toString())
            plain.clear()
        }
    }

    while (index < text.length) {
        val char = text[index]

        if (char == '\\' && index + 1 < text.length && text[index + 1] in ESCAPABLE) {
            plain.append(text[index + 1])
            index += 2
            continue
        }

        if (char == '`') {
            var ticks = 1
            while (index + ticks < text.length && text[index + ticks] == '`') ticks++
            val delimiter = "`".repeat(ticks)
            val close = text.indexOf(delimiter, startIndex = index + ticks)
            if (close >= 0) {
                flushPlain()
                var code = text.substring(index + ticks, close)
                if (code.length >= 2 && code.startsWith(" ") && code.endsWith(" ") && code.isNotBlank()) {
                    code = code.substring(1, code.length - 1)
                }
                withStyle(
                    SpanStyle(
                        fontFamily = FontFamily.Monospace,
                        background = codeBackground,
                        color = codeColor,
                    ),
                ) {
                    append(code)
                }
                index = close + ticks
                continue
            }
        }

        if (allowLinks && char == '!' && index + 1 < text.length && text[index + 1] == '[') {
            val closeBracket = text.indexOf(']', startIndex = index + 2)
            if (closeBracket > index + 2 && closeBracket + 1 < text.length && text[closeBracket + 1] == '(') {
                val closeParen = findClosingParen(text, closeBracket + 2)
                if (closeParen >= 0) {
                    flushPlain()
                    appendInlineMarkdown(
                        text = text.substring(index + 2, closeBracket),
                        linkColor = linkColor,
                        codeBackground = codeBackground,
                        codeColor = codeColor,
                        boldWeight = boldWeight,
                        allowLinks = false,
                    )
                    index = closeParen + 1
                    continue
                }
            }
        }

        if (allowLinks && char == '[') {
            val closeBracket = text.indexOf(']', startIndex = index + 1)
            if (closeBracket > index + 1 && closeBracket + 1 < text.length && text[closeBracket + 1] == '(') {
                val closeParen = findClosingParen(text, closeBracket + 2)
                if (closeParen >= 0) {
                    var url = text.substring(closeBracket + 2, closeParen).trim()
                    url = url.substringBefore(' ').removeSurrounding("<", ">")
                    if (url.isNotBlank()) {
                        flushPlain()
                        withLink(linkAnnotation(url, linkColor)) {
                            appendInlineMarkdown(
                                text = text.substring(index + 1, closeBracket),
                                linkColor = linkColor,
                                codeBackground = codeBackground,
                                codeColor = codeColor,
                                boldWeight = boldWeight,
                                allowLinks = false,
                            )
                        }
                        index = closeParen + 1
                        continue
                    }
                }
            }
        }

        if (allowLinks && isBareUrlStart(text, index)) {
            var end = index
            while (end < text.length && !text[end].isWhitespace() && text[end] !in "<>\"'") end++
            while (end > index && text[end - 1] in ".,;:!?") end--
            if (end > index) {
                flushPlain()
                val url = text.substring(index, end)
                withLink(linkAnnotation(url, linkColor)) {
                    append(url)
                }
                index = end
                continue
            }
        }

        if ((char == '*' || char == '_') && index + 2 < text.length &&
            text[index + 1] == char && text[index + 2] == char
        ) {
            val delimiter = "$char$char$char"
            val close = text.indexOf(delimiter, startIndex = index + 3)
            if (close > index + 2) {
                flushPlain()
                withStyle(SpanStyle(fontWeight = boldWeight, fontStyle = FontStyle.Italic)) {
                    appendInlineMarkdown(
                        text = text.substring(index + 3, close),
                        linkColor = linkColor,
                        codeBackground = codeBackground,
                        codeColor = codeColor,
                        boldWeight = boldWeight,
                        allowLinks = allowLinks,
                    )
                }
                index = close + 3
                continue
            }
        }

        if ((char == '*' || char == '_') && index + 1 < text.length && text[index + 1] == char) {
            val delimiter = "$char$char"
            val close = text.indexOf(delimiter, startIndex = index + 2)
            if (close > index + 2) {
                flushPlain()
                withStyle(SpanStyle(fontWeight = boldWeight)) {
                    appendInlineMarkdown(
                        text = text.substring(index + 2, close),
                        linkColor = linkColor,
                        codeBackground = codeBackground,
                        codeColor = codeColor,
                        boldWeight = boldWeight,
                        allowLinks = allowLinks,
                    )
                }
                index = close + 2
                continue
            }
        }

        if (char == '~' && index + 1 < text.length && text[index + 1] == '~') {
            val close = text.indexOf("~~", startIndex = index + 2)
            if (close > index + 2) {
                flushPlain()
                withStyle(SpanStyle(textDecoration = TextDecoration.LineThrough)) {
                    appendInlineMarkdown(
                        text = text.substring(index + 2, close),
                        linkColor = linkColor,
                        codeBackground = codeBackground,
                        codeColor = codeColor,
                        boldWeight = boldWeight,
                        allowLinks = allowLinks,
                    )
                }
                index = close + 2
                continue
            }
        }

        if (char == '*' || char == '_') {
            val intrawordUnderscore = char == '_' &&
                index > 0 && index + 1 < text.length &&
                text[index - 1].isLetterOrDigit() && text[index + 1].isLetterOrDigit()
            if (!intrawordUnderscore) {
                val close = text.indexOf(char, startIndex = index + 1)
                if (close > index + 1) {
                    val intrawordClose = char == '_' &&
                        close + 1 < text.length && text[close + 1].isLetterOrDigit() &&
                        text[index + 1].isLetterOrDigit()
                    if (!intrawordClose) {
                        flushPlain()
                        withStyle(SpanStyle(fontStyle = FontStyle.Italic)) {
                            appendInlineMarkdown(
                                text = text.substring(index + 1, close),
                                linkColor = linkColor,
                                codeBackground = codeBackground,
                                codeColor = codeColor,
                                boldWeight = boldWeight,
                                allowLinks = allowLinks,
                            )
                        }
                        index = close + 1
                        continue
                    }
                }
            }
        }

        plain.append(char)
        index++
    }

    flushPlain()
}

private fun linkAnnotation(url: String, linkColor: Color): LinkAnnotation.Url =
    LinkAnnotation.Url(
        url,
        TextLinkStyles(
            SpanStyle(
                color = linkColor,
                textDecoration = TextDecoration.Underline,
            ),
        ),
    )

private fun findClosingParen(text: String, from: Int): Int {
    var depth = 1
    var index = from
    while (index < text.length) {
        when (text[index]) {
            '(' -> depth++
            ')' -> {
                depth--
                if (depth == 0) return index
            }
        }
        index++
    }
    return -1
}

private fun isBareUrlStart(text: String, index: Int): Boolean {
    if (!text.startsWith("https://", index) && !text.startsWith("http://", index)) return false
    if (index == 0) return true
    val previous = text[index - 1]
    return previous.isWhitespace() || previous in "([<{«\""
}

