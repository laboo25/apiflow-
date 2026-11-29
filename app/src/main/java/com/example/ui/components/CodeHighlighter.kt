package com.example.ui.components

import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.OffsetMapping
import androidx.compose.ui.text.input.TransformedText
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.example.core.network.JsonSyntaxUtils
import com.example.ui.theme.CodeTextStyle
import com.example.ui.theme.SyntaxColors
import com.example.ui.theme.apiColors
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

class EnvVariableVisualTransformation(
    private val variableColor: Color,
) : VisualTransformation {
    override fun filter(text: AnnotatedString): TransformedText {
        val raw = text.text
        if ('{' !in raw) return TransformedText(text, OffsetMapping.Identity)
        val annotated = buildAnnotatedString {
            append(raw)
            braceRegex.findAll(raw).forEach { match ->
                addStyle(
                    style = SpanStyle(
                        color = variableColor,
                        fontWeight = FontWeight.Medium,
                    ),
                    start = match.range.first,
                    end = match.range.last + 1,
                )
            }
        }
        return TransformedText(annotated, OffsetMapping.Identity)
    }

    companion object {
        private val braceRegex = Regex("""\{\{?\s*[A-Za-z0-9_.\-]+\s*\}?\}""")
    }
}

class JsonSyntaxVisualTransformation(
    private val syntaxColors: SyntaxColors,
    private val defaultColor: Color,
) : VisualTransformation {
    override fun filter(text: AnnotatedString): TransformedText {
        val annotated = if (text.text.length <= MAX_EDITOR_HIGHLIGHT_CHARS) {
            highlightJsonText(text.text, syntaxColors, defaultColor)
        } else {
            AnnotatedString(text.text)
        }
        return TransformedText(annotated, OffsetMapping.Identity)
    }
}

private const val MAX_EDITOR_HIGHLIGHT_CHARS = 15_000
private const val MAX_VIEWER_HIGHLIGHT_CHARS = 24_000

fun highlightJsonText(
    source: String,
    syntax: SyntaxColors,
    defaultColor: Color,
    searchQuery: String = "",
    searchHighlightBg: Color = Color.Transparent,
): AnnotatedString {
    return buildAnnotatedString {
        append(source)
        val n = source.length
        if (n <= MAX_VIEWER_HIGHLIGHT_CHARS) {
            var i = 0
        while (i < n) {
            val ch = source[i]
            when {
                ch == '"' -> {
                    val start = i
                    i++
                    var escaped = false
                    while (i < n) {
                        val c = source[i]
                        if (escaped) {
                            escaped = false
                        } else if (c == '\\') {
                            escaped = true
                        } else if (c == '"') {
                            i++
                            break
                        }
                        i++
                    }
                    // Look ahead past whitespace to see if ':' follows -> JSON key
                    var j = i
                    while (j < n && source[j].isWhitespace()) j++
                    val isKey = j < n && source[j] == ':'
                    addStyle(
                        SpanStyle(color = if (isKey) syntax.key else syntax.string),
                        start = start,
                        end = i,
                    )
                }
                ch == '{' || ch == '}' || ch == '[' || ch == ']' || ch == ':' || ch == ',' -> {
                    addStyle(SpanStyle(color = syntax.punctuation), i, i + 1)
                    i++
                }
                ch.isDigit() || (ch == '-' && i + 1 < n && source[i + 1].isDigit()) -> {
                    val start = i
                    i++
                    while (i < n && (source[i].isDigit() || source[i] == '.' || source[i] == 'e' || source[i] == 'E' || source[i] == '+' || source[i] == '-')) {
                        i++
                    }
                    addStyle(SpanStyle(color = syntax.number), start, i)
                }
                source.startsWith("true", i) && isBoundary(source, i, 4) -> {
                    addStyle(SpanStyle(color = syntax.keyword), i, i + 4)
                    i += 4
                }
                source.startsWith("false", i) && isBoundary(source, i, 5) -> {
                    addStyle(SpanStyle(color = syntax.keyword), i, i + 5)
                    i += 5
                }
                source.startsWith("null", i) && isBoundary(source, i, 4) -> {
                    addStyle(SpanStyle(color = syntax.keyword), i, i + 4)
                    i += 4
                }
                else -> {
                    addStyle(SpanStyle(color = defaultColor), i, i + 1)
                    i++
                }
            }
        }
        }
        if (searchQuery.isNotBlank()) {
            var idx = source.indexOf(searchQuery, ignoreCase = true)
            while (idx >= 0) {
                addStyle(
                    SpanStyle(background = searchHighlightBg, fontWeight = FontWeight.Bold),
                    start = idx,
                    end = idx + searchQuery.length,
                )
                idx = source.indexOf(searchQuery, idx + searchQuery.length, ignoreCase = true)
            }
        }
    }
}

private fun isBoundary(source: String, start: Int, len: Int): Boolean {
    val beforeOk = start == 0 || !source[start - 1].isLetterOrDigit()
    val afterIdx = start + len
    val afterOk = afterIdx >= source.length || !source[afterIdx].isLetterOrDigit()
    return beforeOk && afterOk
}

private const val MAX_INITIAL_PREVIEW_CHARS = 24_000

@Composable
fun LineNumberedCodeViewer(
    code: String,
    isJson: Boolean,
    modifier: Modifier = Modifier,
    wrapLines: Boolean = false,
    searchQuery: String = "",
) {
    val syntax = MaterialTheme.apiColors.syntax
    val defaultColor = MaterialTheme.colorScheme.onSurface
    val searchBg = MaterialTheme.colorScheme.primary.copy(alpha = 0.28f)
    var showFullPayload by remember(code) { mutableStateOf(false) }

    val needsWindow = code.length > MAX_INITIAL_PREVIEW_CHARS && searchQuery.isBlank()
    val displayedCode = remember(code, showFullPayload, needsWindow) {
        if (needsWindow && !showFullPayload) code.take(MAX_INITIAL_PREVIEW_CHARS) else code
    }

    val highlighted by produceState(
        initialValue = AnnotatedString(displayedCode),
        displayedCode,
        isJson,
        syntax,
        defaultColor,
        searchQuery,
        searchBg,
    ) {
        value = withContext(Dispatchers.Default) {
            if (isJson) {
                highlightJsonText(displayedCode, syntax, defaultColor, searchQuery, searchBg)
            } else if (searchQuery.isNotBlank()) {
                buildAnnotatedString {
                    append(displayedCode)
                    var idx = displayedCode.indexOf(searchQuery, ignoreCase = true)
                    var hits = 0
                    while (idx >= 0 && hits < 500) {
                        addStyle(
                            SpanStyle(background = searchBg, fontWeight = FontWeight.Bold),
                            start = idx,
                            end = idx + searchQuery.length,
                        )
                        hits++
                        idx = displayedCode.indexOf(searchQuery, idx + searchQuery.length, ignoreCase = true)
                    }
                }
            } else {
                AnnotatedString(displayedCode)
            }
        }
    }

    val lineCount = remember(displayedCode) {
        if (displayedCode.isEmpty()) 1 else displayedCode.count { it == '\n' } + 1
    }
    val lineNumbersText = remember(lineCount) {
        (1..lineCount).joinToString("\n")
    }

    BorderedSurfaceCard(
        modifier = modifier.fillMaxWidth(),
        shape = MaterialTheme.shapes.medium,
        containerColor = syntax.background,
    ) {
        Column(modifier = Modifier.fillMaxWidth()) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(14.dp),
            ) {
                Text(
                    text = lineNumbersText,
                    style = CodeTextStyle,
                    color = syntax.lineNumber,
                    textAlign = TextAlign.End,
                    modifier = Modifier.padding(end = 12.dp),
                )
                val codeModifier = if (wrapLines) {
                    Modifier.weight(1f)
                } else {
                    Modifier
                        .weight(1f)
                        .horizontalScroll(rememberScrollState())
                }
                SelectionContainer(modifier = codeModifier) {
                    Text(
                        text = highlighted,
                        style = CodeTextStyle,
                        color = defaultColor,
                    )
                }
            }
            if (needsWindow && !showFullPayload) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 12.dp, vertical = 4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = "Showing first ${JsonSyntaxUtils.formatSize(MAX_INITIAL_PREVIEW_CHARS.toLong())} of ${JsonSyntaxUtils.formatSize(code.length.toLong())}",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.weight(1f),
                    )
                    TextButton(onClick = { showFullPayload = true }) {
                        Text("Load full")
                    }
                }
            }
        }
    }
}

@Composable
fun LineNumberedCodeEditor(
    value: String,
    onValueChange: (String) -> Unit,
    isJson: Boolean,
    placeholder: String,
    modifier: Modifier = Modifier,
    testTag: String = "body_code_editor",
) {
    val syntax = MaterialTheme.apiColors.syntax
    val defaultColor = MaterialTheme.colorScheme.onSurface
    val lineCount = remember(value) { (value.count { it == '\n' } + 1).coerceAtLeast(1) }
    val lineNumbersText = remember(lineCount) { (1..lineCount).joinToString("\n") }
    val transformation = remember(isJson, syntax, defaultColor) {
        if (isJson) JsonSyntaxVisualTransformation(syntax, defaultColor) else VisualTransformation.None
    }

    BorderedSurfaceCard(
        modifier = modifier.fillMaxWidth(),
        shape = MaterialTheme.shapes.medium,
        containerColor = syntax.background,
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp),
        ) {
            Text(
                text = lineNumbersText,
                style = CodeTextStyle,
                color = syntax.lineNumber,
                textAlign = TextAlign.End,
            )
            Spacer(Modifier.width(12.dp))
            Box(modifier = Modifier.weight(1f)) {
                if (value.isEmpty()) {
                    Text(
                        text = placeholder,
                        style = CodeTextStyle,
                        color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.6f),
                    )
                }
                BasicTextField(
                    value = value,
                    onValueChange = onValueChange,
                    textStyle = CodeTextStyle.copy(color = defaultColor),
                    cursorBrush = SolidColor(MaterialTheme.colorScheme.primary),
                    visualTransformation = transformation,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag(testTag),
                )
            }
        }
    }
}
