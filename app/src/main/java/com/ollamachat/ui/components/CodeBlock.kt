package com.ollamachat.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicText
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

@Composable
fun CodeBlock(
    code: String,
    language: String = "",
    modifier: Modifier = Modifier
) {
    var copied by remember { mutableStateOf(false) }
    val clipboardManager = LocalClipboardManager.current

    Column(modifier = modifier.fillMaxWidth()) {
        // Header with language and copy button
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(topStart = 8.dp, topEnd = 8.dp))
                .background(MaterialTheme.colorScheme.surfaceVariant)
                .padding(horizontal = 12.dp, vertical = 6.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = language.ifEmpty { "code" },
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )

            Row(verticalAlignment = Alignment.CenterVertically) {
                IconButton(
                    onClick = {
                        clipboardManager.setText(AnnotatedString(code))
                        copied = true
                    },
                    modifier = Modifier.size(32.dp)
                ) {
                    Icon(
                        imageVector = if (copied) Icons.Default.Check else Icons.Default.ContentCopy,
                        contentDescription = "Copy",
                        tint = if (copied) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(16.dp)
                    )
                }
            }
        }

        // Code content
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(bottomStart = 8.dp, bottomEnd = 8.dp))
                .background(Color(0xFF1E1E1E))
                .horizontalScroll(rememberScrollState())
                .padding(12.dp)
        ) {
            Text(
                text = highlightSyntax(code, language),
                fontFamily = FontFamily.Monospace,
                fontSize = 13.sp,
                color = Color(0xFFD4D4D4),
                lineHeight = 20.sp
            )
        }
    }
}

@Composable
private fun highlightSyntax(code: String, language: String): AnnotatedString {
    return buildAnnotatedString {
        val keywords = listOf(
            "fun", "val", "var", "class", "object", "interface", "data", "sealed", "enum",
            "if", "else", "when", "for", "while", "do", "return", "break", "continue",
            "import", "package", "private", "public", "protected", "internal", "override",
            "abstract", "companion", "suspend", "inline", "crossinline", "noinline",
            "true", "false", "null", "this", "super", "is", "as", "in", "out", "by",
            "def", "class", "object", "trait", "val", "var", "if", "else", "match", "case",
            "function", "const", "let", "struct", "enum", "impl", "match", "where",
            "function", "const", "let", "var", "if", "else", "switch", "case", "default",
            "import", "export", "from", "return", "yield", "async", "await",
            "int", "string", "bool", "float", "double", "long", "void", "char", "byte"
        )

        val operators = listOf("+", "-", "*", "/", "%", "=", "==", "!=", "<", ">", "<=", ">=", "&&", "||", "!", "&", "|", "^", "~", "<<", ">>", ">>>", "+=", "-=", "*=", "/=", "?:", "?.", "::", "->", "=>", ":", ";", ",", ".", "{", "}", "[", "]", "(", ")")

        var i = 0
        val codeChars = code.toCharArray()

        while (i < codeChars.size) {
            // Skip whitespace
            if (codeChars[i].isWhitespace()) {
                pushStyle(
                    style = androidx.compose.ui.text.SpanStyle(
                        color = Color(0xFFD4D4D4)
                    )
                )
                append(codeChars[i])
                pop()
                i++
                continue
            }

            // String literals
            if (codeChars[i] == '"' || codeChars[i] == '\'' || codeChars[i] == '`') {
                val quoteChar = codeChars[i]
                val startQuote = i
                i++
                var escaped = false
                while (i < codeChars.size) {
                    if (escaped) {
                        escaped = false
                        i++
                        continue
                    }
                    if (codeChars[i] == '\\') {
                        escaped = true
                        i++
                        continue
                    }
                    if (codeChars[i] == quoteChar) {
                        i++
                        break
                    }
                    i++
                }
                pushStyle(
                    style = androidx.compose.ui.text.SpanStyle(
                        color = Color(0xFFCE9178)
                    )
                )
                append(code.substring(startQuote, i))
                pop()
                continue
            }

            // Comments
            if (code.substring(i).startsWith("//") || code.substring(i).startsWith("#")) {
                val endIndex = code.indexOf('\n', i).let { if (it == -1) code.length else it }
                pushStyle(
                    style = androidx.compose.ui.text.SpanStyle(
                        color = Color(0xFF6A9955)
                    )
                )
                append(code.substring(i, endIndex))
                pop()
                i = endIndex
                continue
            }

            if (code.substring(i).startsWith("/*")) {
                val endIndex = code.indexOf("*/", i).let { if (it == -1) code.length else it + 2 }
                pushStyle(
                    style = androidx.compose.ui.text.SpanStyle(
                        color = Color(0xFF6A9955)
                    )
                )
                append(code.substring(i, endIndex))
                pop()
                i = endIndex
                continue
            }

            // Numbers
            if (codeChars[i].isDigit()) {
                val start = i
                while (i < codeChars.size && (codeChars[i].isDigit() || codeChars[i] == '.' || codeChars[i] == 'x' || codeChars[i] == 'X' || codeChars[i] == 'b' || codeChars[i] == 'B' || codeChars[i] == 'L' || codeChars[i] == 'f' || codeChars[i] == 'F')) {
                    i++
                }
                pushStyle(
                    style = androidx.compose.ui.text.SpanStyle(
                        color = Color(0xFFB5CEA8)
                    )
                )
                append(code.substring(start, i))
                pop()
                continue
            }

            // Identifiers and keywords
            if (codeChars[i].isLetter() || codeChars[i] == '_' || codeChars[i] == '$') {
                val start = i
                while (i < codeChars.size && (codeChars[i].isLetterOrDigit() || codeChars[i] == '_' || codeChars[i] == '$')) {
                    i++
                }
                val word = code.substring(start, i)
                if (word in keywords) {
                    pushStyle(
                        style = androidx.compose.ui.text.SpanStyle(
                            color = Color(0xFF569CD6)
                        )
                    )
                    append(word)
                    pop()
                } else {
                    pushStyle(
                        style = androidx.compose.ui.text.SpanStyle(
                            color = Color(0xFFD4D4D4)
                        )
                    )
                    append(word)
                    pop()
                }
                continue
            }

            // Operators and punctuation
            pushStyle(
                style = androidx.compose.ui.text.SpanStyle(
                    color = Color(0xFFD4D4D4)
                )
            )
            append(codeChars[i])
            pop()
            i++
        }
    }
}
