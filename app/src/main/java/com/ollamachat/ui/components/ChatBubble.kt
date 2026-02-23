package com.ollamachat.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.unit.dp
import coil.compose.rememberAsyncImagePainter
import android.net.Uri
import com.ollamachat.domain.model.Message
import com.ollamachat.domain.model.MessageRole
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
fun ChatBubble(
    message: Message,
    modifier: Modifier = Modifier
) {
    val isUser = message.role == MessageRole.USER
    val bubbleColor = if (isUser) {
        MaterialTheme.colorScheme.primary
    } else {
        MaterialTheme.colorScheme.surfaceVariant
    }
    val textColor = if (isUser) {
        MaterialTheme.colorScheme.onPrimary
    } else {
        MaterialTheme.colorScheme.onSurfaceVariant
    }

    Column(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 8.dp),
        horizontalAlignment = if (isUser) Alignment.End else Alignment.Start
    ) {
        // Parse message for code blocks
        val parts = parseMessageWithCode(message.content)

        Box(
            modifier = Modifier
                .fillMaxWidth(0.9f)
                .clip(
                    RoundedCornerShape(
                        topStart = 16.dp,
                        topEnd = 16.dp,
                        bottomStart = if (isUser) 16.dp else 4.dp,
                        bottomEnd = if (isUser) 4.dp else 16.dp
                    )
                )
                .background(bubbleColor)
                .padding(horizontal = 14.dp, vertical = 10.dp)
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                // Image thumbnails (if any)
                message.imageUris.forEach { uriString ->
                    val uri = Uri.parse(uriString)
                    Image(
                        painter = rememberAsyncImagePainter(uri),
                        contentDescription = "Attached image",
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(160.dp)
                            .clip(RoundedCornerShape(8.dp)),
                        contentScale = ContentScale.Crop
                    )
                }

                parts.forEach { part ->
                    when (part) {
                        is MessagePart.Text -> {
                            Text(
                                text = part.content,
                                style = MaterialTheme.typography.bodyMedium,
                                color = textColor
                            )
                        }
                        is MessagePart.Code -> {
                            CodeBlock(
                                code = part.code,
                                language = part.language
                            )
                        }
                    }
                }
            }
        }

        Spacer(modifier = Modifier.height(2.dp))

        Row(
            modifier = Modifier
                .fillMaxWidth(0.9f)
                .padding(horizontal = 4.dp),
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text(
                text = formatTime(message.timestamp),
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.outline
            )
            message.responseLatencyMs?.let { latencyMs ->
                Text(
                    text = formatLatency(latencyMs),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}

sealed class MessagePart {
    data class Text(val content: String) : MessagePart()
    data class Code(val code: String, val language: String = "") : MessagePart()
}

fun parseMessageWithCode(content: String): List<MessagePart> {
    val parts = mutableListOf<MessagePart>()

    // Regex to match code blocks with optional language
    // Matches: ```language\ncode\n``` or ```\ncode\n```
    val codeBlockRegex = Regex("```(\\w*)\\n([\\s\\S]*?)```")

    var lastIndex = 0
    codeBlockRegex.findAll(content).forEach { match ->
        // Add text before the code block
        val textBefore = content.substring(lastIndex, match.range.first)
        if (textBefore.isNotEmpty() && textBefore.isNotBlank()) {
            parts.add(MessagePart.Text(textBefore.trim()))
        }

        // Add the code block
        val language = match.groupValues[1]
        val code = match.groupValues[2].trim()
        if (code.isNotEmpty()) {
            parts.add(MessagePart.Code(code = code, language = language))
        }

        lastIndex = match.range.last + 1
    }

    // Add remaining text after last code block
    if (lastIndex < content.length) {
        val textAfter = content.substring(lastIndex)
        if (textAfter.isNotEmpty() && textAfter.isNotBlank()) {
            parts.add(MessagePart.Text(textAfter.trim()))
        }
    }

    // If no code blocks found, return the entire content as text
    if (parts.isEmpty()) {
        parts.add(MessagePart.Text(content))
    }

    return parts
}

private fun formatTime(timestamp: Long): String {
    val sdf = SimpleDateFormat("HH:mm", Locale.getDefault())
    return sdf.format(Date(timestamp))
}

private fun formatLatency(latencyMs: Long): String {
    val seconds = latencyMs / 1000.0
    return String.format(Locale.getDefault(), "%.1fs", seconds)
}
