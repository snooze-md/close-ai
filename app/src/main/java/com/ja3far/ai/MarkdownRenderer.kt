package com.ja3far.ai

import android.content.Intent
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.ClickableText
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.text.style.TextAlign

private val MdCodeBg = Color(0xFF17191F)
private val MdCodeText = Color(0xFFE6E8EF)
private val MdMuted = Color(0xFF9AA3B2)
private val MdAccent = Color(0xFF8AB4F8)
private val MdGreen = Color(0xFF9CDC9A)
private val MdOrange = Color(0xFFDDB47A)
private val MdPurple = Color(0xFFC6A0F6)

@Composable
fun MarkdownRenderer(markdown: String, modifier: Modifier = Modifier) {
    val lines = markdown.replace("\r\n", "\n").replace('\r', '\n').split('\n')
    val blocks = parseMarkdownBlocks(lines)
    Column(modifier = modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(9.dp)) {
        blocks.forEach { block ->
            when (block) {
                is MdBlock.Paragraph -> ClickableMarkdownText(block.text, 14)
                is MdBlock.Heading -> ClickableMarkdownText(block.text, when (block.level) { 1 -> 23; 2 -> 20; else -> 17 }, bold = true)
                is MdBlock.Code -> CodeBlockView(block.language, block.code)
                is MdBlock.Quote -> Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.Top) {
                    Box(Modifier.width(3.dp).heightIn(min = 22.dp).background(MdAccent, RoundedCornerShape(2.dp)))
                    Spacer(Modifier.width(10.dp))
                    ClickableMarkdownText(block.text, 13, color = SubText)
                }
                is MdBlock.ListBlock -> Column(verticalArrangement = Arrangement.spacedBy(5.dp)) {
                    block.items.forEach { item ->
                        Row(Modifier.fillMaxWidth().padding(start = (item.indent * 15).dp), verticalAlignment = Alignment.Top) {
                            Text(if (item.ordered) "${item.number}." else "•", color = MainText, fontSize = 14.sp, modifier = Modifier.width(22.dp))
                            Box(Modifier.weight(1f)) { ClickableMarkdownText(item.text, 14) }
                        }
                    }
                }
                is MdBlock.Table -> MarkdownTable(block.rows, block.alignments)
                MdBlock.Rule -> HorizontalDivider(color = Line, thickness = 1.dp)
            }
        }
    }
}

private sealed class MdBlock {
    data class Paragraph(val text: String) : MdBlock()
    data class Heading(val level: Int, val text: String) : MdBlock()
    data class Code(val language: String, val code: String) : MdBlock()
    data class Quote(val text: String) : MdBlock()
    data class ListBlock(val items: List<MdListItem>) : MdBlock()
    data class Table(val rows: List<List<String>>, val alignments: List<String>) : MdBlock()
    data object Rule : MdBlock()
}
private data class MdListItem(val indent: Int, val ordered: Boolean, val number: String, val text: String)

private fun parseMarkdownBlocks(lines: List<String>): List<MdBlock> {
    val result = mutableListOf<MdBlock>()
    var i = 0
    while (i < lines.size) {
        val line = lines[i]
        if (line.isBlank()) { i++; continue }
        if (line.trimStart().startsWith("```") || line.trimStart().startsWith("~~~")) {
            val marker = if (line.trimStart().startsWith("```")) "```" else "~~~"
            val language = line.trim().removePrefix(marker).trim().substringBefore(' ')
            val body = mutableListOf<String>(); i++
            while (i < lines.size && !lines[i].trimStart().startsWith(marker)) { body += lines[i]; i++ }
            if (i < lines.size) i++
            result += MdBlock.Code(language, body.joinToString("\n")); continue
        }
        val heading = Regex("^\\s{0,3}(#{1,6})\\s+(.+?)\\s*#*\\s*$").matchEntire(line)
        if (heading != null) { result += MdBlock.Heading(heading.groupValues[1].length.coerceAtMost(3), heading.groupValues[2]); i++; continue }
        if (line.trim().matches(Regex("((\\*\\s*){3,}|(-\\s*){3,}|(_\\s*){3,})"))) {
            result += MdBlock.Rule; i++; continue
        }
        if (line.trimStart().startsWith(">")) {
            val quote = mutableListOf<String>()
            while (i < lines.size && lines[i].trimStart().startsWith(">")) { quote += lines[i].trimStart().removePrefix(">").trimStart(); i++ }
            result += MdBlock.Quote(quote.joinToString("\n")); continue
        }
        if (i + 1 < lines.size && line.contains("|") && isTableSeparator(lines[i + 1])) {
            val header = splitTableRow(line)
            val aligns = splitTableRow(lines[i + 1]).map { cell ->
                when { cell.startsWith(":") && cell.endsWith(":") -> "center"; cell.endsWith(":") -> "end"; else -> "start" }
            }
            val rows = mutableListOf(header); i += 2
            while (i < lines.size && lines[i].contains("|") && lines[i].isNotBlank()) { rows += splitTableRow(lines[i]); i++ }
            result += MdBlock.Table(rows, aligns); continue
        }
        if (isListLine(line)) {
            val items = mutableListOf<MdListItem>()
            while (i < lines.size && isListLine(lines[i])) {
                val match = Regex("^(\\s*)([-+*]|(\\d+)[.)])\\s+(.*)$").find(lines[i]) ?: break
                val marker = match.groupValues[2]
                items += MdListItem(match.groupValues[1].length / 2, marker.first().isDigit(), match.groupValues[3], match.groupValues[4])
                i++
            }
            result += MdBlock.ListBlock(items); continue
        }
        val paragraph = mutableListOf<String>()
        while (i < lines.size && lines[i].isNotBlank() && !startsBlock(lines, i)) { paragraph += lines[i]; i++ }
        if (paragraph.isEmpty()) { paragraph += lines[i]; i++ }
        result += MdBlock.Paragraph(paragraph.joinToString("\n"))
    }
    return result
}

private fun startsBlock(lines: List<String>, i: Int): Boolean {
    val s = lines[i].trimStart()
    return s.startsWith("```") || s.startsWith("~~~") || s.startsWith(">") ||
        Regex("^#{1,6}\\s").containsMatchIn(s) || isListLine(lines[i]) ||
        s.matches(Regex("((\\*\\s*){3,}|(-\\s*){3,}|(_\\s*){3,})")) ||
        (i + 1 < lines.size && lines[i].contains("|") && isTableSeparator(lines[i + 1]))
}
private fun isListLine(line: String) = Regex("^\\s*([-+*]|\\d+[.)])\\s+").containsMatchIn(line)
private fun isTableSeparator(line: String) = line.contains("|") && splitTableRow(line).isNotEmpty() &&
    splitTableRow(line).all { it.matches(Regex(":?-{3,}:?")) }
private fun splitTableRow(line: String): List<String> =
    line.trim().removePrefix("|").removeSuffix("|").split("|").map { it.trim() }

@Composable
private fun ClickableMarkdownText(
    source: String,
    size: Int,
    bold: Boolean = false,
    color: Color = MainText
) {
    val context = LocalContext.current
    val annotated = buildInlineMarkdown(source, color, bold)
    ClickableText(
        text = annotated,
        modifier = Modifier.fillMaxWidth(),
        style = androidx.compose.ui.text.TextStyle(color = color, fontSize = size.sp, lineHeight = (size * 1.55f).sp),
        onClick = { offset ->
            annotated.getStringAnnotations("URL", offset, offset).firstOrNull()?.let {
                try { context.startActivity(Intent(Intent.ACTION_VIEW, android.net.Uri.parse(it.item))) } catch (_: Exception) { }
            }
        }
    )
}

private fun buildInlineMarkdown(source: String, base: Color, bold: Boolean): AnnotatedString = buildAnnotatedString {
    val token = Regex("""(\*\*(.+?)\*\*|~~(.+?)~~|\*(.+?)\*|`([^`]+)`|\[([^]]+)]\((https?://[^ )]+)\))""")
    var cursor = 0
    token.findAll(source).forEach { m ->
        append(source.substring(cursor, m.range.first))
        when {
            m.groupValues[2].isNotEmpty() -> withStyle(SpanStyle(fontWeight = FontWeight.Bold, color = base)) { append(m.groupValues[2]) }
            m.groupValues[3].isNotEmpty() -> withStyle(SpanStyle(textDecoration = TextDecoration.LineThrough, color = base)) { append(m.groupValues[3]) }
            m.groupValues[4].isNotEmpty() -> withStyle(SpanStyle(fontStyle = FontStyle.Italic, color = base)) { append(m.groupValues[4]) }
            m.groupValues[5].isNotEmpty() -> withStyle(SpanStyle(background = Soft, fontFamily = FontFamily.Monospace, color = base)) { append(m.groupValues[5]) }
            else -> {
                pushStringAnnotation("URL", m.groupValues[7])
                withStyle(SpanStyle(color = MdAccent, textDecoration = TextDecoration.Underline)) { append(m.groupValues[6]) }
                pop()
            }
        }
        cursor = m.range.last + 1
    }
    append(source.substring(cursor))
    if (bold) addStyle(SpanStyle(fontWeight = FontWeight.Bold), 0, length)
}

@Composable
private fun MarkdownTable(rows: List<List<String>>, alignments: List<String>) {
    val columns = (rows.maxOfOrNull { it.size } ?: 1).coerceAtLeast(1)
    Column(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()).clip(RoundedCornerShape(10.dp)).background(Soft)) {
        rows.forEachIndexed { rowIndex, row ->
            Row(Modifier.wrapContentWidth()) {
                repeat(columns) { column ->
                    val value = row.getOrNull(column).orEmpty()
                    val cellModifier = Modifier.widthIn(min = 92.dp, max = 210.dp).defaultMinSize(minHeight = 38.dp)
                        .border(0.5.dp, Line).padding(horizontal = 9.dp, vertical = 8.dp)
                    Box(cellModifier, contentAlignment = when (alignments.getOrNull(column)) {
                        "center" -> Alignment.Center
                        "end" -> Alignment.CenterEnd
                        else -> Alignment.CenterStart
                    }) {
                        Text(buildInlineMarkdown(value, MainText, rowIndex == 0),
                            color = MainText, fontSize = 12.sp, lineHeight = 17.sp,
                            fontWeight = if (rowIndex == 0) FontWeight.SemiBold else FontWeight.Normal)
                    }
                }
            }
        }
    }
}
@Composable
private fun CodeBlockView(language: String, code: String) {
    val clipboard = LocalClipboardManager.current
    Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(13.dp)).background(MdCodeBg)) {
        Row(Modifier.fillMaxWidth().padding(start = 13.dp, end = 7.dp, top = 7.dp, bottom = 5.dp), verticalAlignment = Alignment.CenterVertically) {
            Text(language.ifBlank { "CODE" }.uppercase(), color = MdMuted, fontSize = 10.sp, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f))
            TextButton(onClick = { clipboard.setText(AnnotatedString(code)) }, contentPadding = PaddingValues(horizontal = 8.dp, vertical = 3.dp)) {
                Icon(Icons.Default.ContentCopy, null, tint = MdMuted, modifier = Modifier.size(13.dp))
                Spacer(Modifier.width(5.dp)); Text("Copy", color = MdMuted, fontSize = 11.sp)
            }
        }
        Box(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()).padding(start = 13.dp, end = 13.dp, bottom = 13.dp)) {
            Text(highlightCode(code), fontFamily = FontFamily.Monospace, fontSize = 12.sp, lineHeight = 18.sp, color = MdCodeText)
        }
    }
}

private fun highlightCode(code: String): AnnotatedString = buildAnnotatedString {
    val pattern = Regex("""("(?:\\.|[^"\\])*"|'(?:\\.|[^'\\])*'|//[^\n]*|#[^\n]*|\b(fun|val|var|class|object|return|if|else|for|while|when|import|package|public|private|const|let|function|def|async|await|from|as|new|try|catch|throw|true|false|null|None|SELECT|FROM|WHERE|INSERT|UPDATE|DELETE|CREATE|TABLE|JOIN|AND|OR)\b|\b\d+(?:\.\d+)?\b)""", RegexOption.IGNORE_CASE)
    var cursor = 0
    pattern.findAll(code).forEach { m ->
        append(code.substring(cursor, m.range.first))
        val token = m.value
        val color = when {
            token.startsWith("//") || token.startsWith("#") -> MdMuted
            token.startsWith("\"") || token.startsWith("'") -> MdGreen
            token.firstOrNull()?.isDigit() == true -> MdOrange
            else -> MdPurple
        }
        withStyle(SpanStyle(color = color)) { append(token) }
        cursor = m.range.last + 1
    }
    append(code.substring(cursor))
}

// ✦ JA3FAR DEVELOPER ✦
