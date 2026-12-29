package dev.felov.aiyou.ui.chat

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.ExpandLess
import androidx.compose.material.icons.rounded.ExpandMore
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Stop
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.dp
import dev.felov.aiyou.R
import dev.felov.aiyou.domain.model.ChatMessage
import dev.felov.aiyou.domain.model.MessageRole
import dev.felov.aiyou.ui.components.markdown.MarkdownText

@Composable
fun ChatMessageItem(
    message: ChatMessage,
    isLastAssistant: Boolean,
    isAnyStreaming: Boolean,
    onCopy: () -> Unit,
    onRegenerate: () -> Unit,
    onStop: () -> Unit,
    modifier: Modifier = Modifier,
) {
    when (message.role) {
        MessageRole.USER -> UserMessage(
            message = message,
            modifier = modifier,
        )

        MessageRole.ASSISTANT -> AssistantMessage(
            message = message,
            isLastAssistant = isLastAssistant,
            isAnyStreaming = isAnyStreaming,
            onCopy = onCopy,
            onRegenerate = onRegenerate,
            onStop = onStop,
            modifier = modifier,
        )
    }
}

@Composable
private fun UserMessage(
    message: ChatMessage,
    modifier: Modifier = Modifier,
) {
    Row(
        modifier = modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.End,
    ) {
        Surface(
            shape = RoundedCornerShape(
                topStart = 22.dp,
                topEnd = 6.dp,
                bottomEnd = 22.dp,
                bottomStart = 22.dp,
            ),
            color = MaterialTheme.colorScheme.primaryContainer,
            modifier = Modifier.widthIn(max = 300.dp),
        ) {
            SelectionContainer {
                Text(
                    text = message.content,
                    style = MaterialTheme.typography.bodyLarge,
                    color = MaterialTheme.colorScheme.onPrimaryContainer,
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 11.dp),
                )
            }
        }
    }
}

@Composable
private fun AssistantMessage(
    message: ChatMessage,
    isLastAssistant: Boolean,
    isAnyStreaming: Boolean,
    onCopy: () -> Unit,
    onRegenerate: () -> Unit,
    onStop: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = MaterialTheme.colorScheme
    val isActivelyStreaming = isAnyStreaming && message.isStreaming
    val showStop = isLastAssistant && isActivelyStreaming
    val canRegenerate = isLastAssistant && !isAnyStreaming
    val showActions = message.content.isNotBlank() || showStop || canRegenerate

    Row(
        modifier = modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.Start,
        verticalAlignment = Alignment.Top,
    ) {
        Surface(
            shape = CircleShape,
            color = colors.primaryContainer,
            modifier = Modifier.size(30.dp),
        ) {
            Box(contentAlignment = Alignment.Center) {
                Icon(
                    painter = painterResource(R.drawable.ic_sparkle),
                    contentDescription = null,
                    tint = colors.primary,
                    modifier = Modifier.size(16.dp),
                )
            }
        }
        Spacer(Modifier.width(10.dp))
        Column(modifier = Modifier.weight(1f)) {
            Surface(
                shape = RoundedCornerShape(
                    topStart = 6.dp,
                    topEnd = 22.dp,
                    bottomEnd = 22.dp,
                    bottomStart = 22.dp,
                ),
                color = colors.surfaceContainerLow,
                border = BorderStroke(1.dp, colors.outlineVariant.copy(alpha = 0.35f)),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 14.dp, vertical = 12.dp),
                ) {
                    if (message.reasoning.isNotBlank()) {
                        ReasoningSection(
                            message = message,
                            isStreaming = isActivelyStreaming,
                        )
                    }
                    if (message.reasoning.isNotBlank() && message.content.isNotBlank()) {
                        Spacer(Modifier.height(8.dp))
                    }
                    if (message.content.isNotBlank()) {
                        SelectionContainer {
                            MarkdownText(markdown = message.content)
                        }
                    } else if (isActivelyStreaming) {
                        TypingIndicator()
                    } else if (!message.isComplete) {
                        Text(
                            text = "Ответ не был завершён. Нажмите «Заново», чтобы повторить.",
                            style = MaterialTheme.typography.bodySmall,
                            color = colors.onSurfaceVariant,
                        )
                    }
                }
            }

            if (showActions) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(2.dp),
                ) {
                    if (message.content.isNotBlank()) {
                        MessageAction(
                            icon = Icons.Rounded.ContentCopy,
                            label = "Копировать",
                            onClick = onCopy,
                        )
                    }
                    if (showStop) {
                        MessageAction(
                            icon = Icons.Rounded.Stop,
                            label = "Остановить",
                            onClick = onStop,
                            contentColor = colors.error,
                        )
                    } else if (canRegenerate) {
                        MessageAction(
                            icon = Icons.Rounded.Refresh,
                            label = "Заново",
                            onClick = onRegenerate,
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun ReasoningSection(
    message: ChatMessage,
    isStreaming: Boolean,
) {
    val colors = MaterialTheme.colorScheme
    var expanded by rememberSaveable(message.id) { mutableStateOf(isStreaming) }

    LaunchedEffect(isStreaming, message.isComplete) {
        if (message.isComplete || !isStreaming) expanded = false
    }

    Column(modifier = Modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(12.dp))
                .clickable { expanded = !expanded }
                .padding(vertical = 3.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Icon(
                imageVector = Icons.Rounded.AutoAwesome,
                contentDescription = null,
                tint = colors.onSurfaceVariant,
                modifier = Modifier.size(17.dp),
            )
            Spacer(Modifier.width(6.dp))
            Text(
                text = if (isStreaming) "Размышляет…" else "Размышления",
                style = MaterialTheme.typography.labelLarge,
                color = colors.onSurfaceVariant,
                modifier = Modifier.weight(1f),
            )
            Icon(
                imageVector = if (expanded) Icons.Rounded.ExpandLess else Icons.Rounded.ExpandMore,
                contentDescription = if (expanded) {
                    "Свернуть размышления"
                } else {
                    "Показать размышления"
                },
                tint = colors.onSurfaceVariant,
                modifier = Modifier.size(20.dp),
            )
        }
        if (expanded) {
            MarkdownText(
                markdown = message.reasoning,
                style = MaterialTheme.typography.bodySmall,
                color = colors.onSurfaceVariant,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 6.dp),
            )
        }
    }
}

@Composable
private fun TypingIndicator() {
    val transition = rememberInfiniteTransition(label = "typing")
    val dots = List(3) { index ->
        transition.animateFloat(
            initialValue = 0.35f,
            targetValue = 1f,
            animationSpec = infiniteRepeatable(
                animation = tween(
                    durationMillis = 650,
                    delayMillis = index * 160,
                    easing = LinearEasing,
                ),
                repeatMode = RepeatMode.Reverse,
            ),
            label = "typing_dot_$index",
        )
    }
    val dotColor = MaterialTheme.colorScheme.onSurfaceVariant

    Row(
        modifier = Modifier.height(24.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(5.dp),
    ) {
        dots.forEach { alpha ->
            Box(
                modifier = Modifier
                    .size(7.dp)
                    .graphicsLayer {
                        this.alpha = alpha.value
                        val scale = 0.8f + 0.2f * alpha.value
                        scaleX = scale
                        scaleY = scale
                    }
                    .clip(CircleShape)
                    .background(dotColor),
            )
        }
    }
}

@Composable
private fun MessageAction(
    icon: ImageVector,
    label: String,
    onClick: () -> Unit,
    contentColor: androidx.compose.ui.graphics.Color = MaterialTheme.colorScheme.onSurfaceVariant,
) {
    TextButton(
        onClick = onClick,
        contentPadding = PaddingValues(horizontal = 8.dp, vertical = 4.dp),
        colors = ButtonDefaults.textButtonColors(contentColor = contentColor),
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            modifier = Modifier.size(16.dp),
        )
        Spacer(Modifier.width(5.dp))
        Text(
            text = label,
            style = MaterialTheme.typography.labelMedium,
        )
    }
}
