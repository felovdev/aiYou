@file:OptIn(ExperimentalLayoutApi::class)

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
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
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
import androidx.compose.material.icons.rounded.ChevronLeft
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.ExpandLess
import androidx.compose.material.icons.rounded.ExpandMore
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Stop
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import dev.felov.aiyou.R
import dev.felov.aiyou.domain.model.ApiProfile
import dev.felov.aiyou.domain.model.AssistantMessageStyle
import dev.felov.aiyou.domain.model.ChatAttachment
import dev.felov.aiyou.domain.model.ChatMessage
import dev.felov.aiyou.domain.model.MessageRole
import dev.felov.aiyou.ui.components.markdown.MarkdownText
import dev.felov.aiyou.ui.i18n.formatFileSize

@Composable
fun ChatMessageItem(
    message: ChatMessage,
    isLastAssistant: Boolean,
    isLastMessage: Boolean,
    isAnyStreaming: Boolean,
    assistantStyle: AssistantMessageStyle,
    showAssistantAvatar: Boolean,
    activeProfile: ApiProfile?,
    onCopy: () -> Unit,
    onRegenerate: () -> Unit,
    onStop: () -> Unit,
    onEdit: () -> Unit,
    onRetry: () -> Unit,
    onSwitchVersion: (Int) -> Unit,
    modifier: Modifier = Modifier,
) {
    when (message.role) {
        MessageRole.USER -> UserMessage(
            message = message,
            isAnyStreaming = isAnyStreaming,
            isLastMessage = isLastMessage,
            onEdit = onEdit,
            onRetry = onRetry,
            onSwitchVersion = onSwitchVersion,
            modifier = modifier,
        )

        MessageRole.ASSISTANT -> AssistantMessage(
            message = message,
            isLastAssistant = isLastAssistant,
            isAnyStreaming = isAnyStreaming,
            assistantStyle = assistantStyle,
            showAssistantAvatar = showAssistantAvatar,
            activeProfile = activeProfile,
            onCopy = onCopy,
            onRegenerate = onRegenerate,
            onStop = onStop,
            onSwitchVersion = onSwitchVersion,
            modifier = modifier,
        )
    }
}

@Composable
private fun UserMessage(
    message: ChatMessage,
    isAnyStreaming: Boolean,
    isLastMessage: Boolean,
    onEdit: () -> Unit,
    onRetry: () -> Unit,
    onSwitchVersion: (Int) -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = MaterialTheme.colorScheme
    val showActions = message.versionCount > 1 || !isAnyStreaming
    Column(
        modifier = modifier.fillMaxWidth(),
        horizontalAlignment = Alignment.End,
    ) {
        Surface(
            shape = RoundedCornerShape(
                topStart = 22.dp,
                topEnd = 6.dp,
                bottomEnd = 22.dp,
                bottomStart = 22.dp,
            ),
            color = colors.primaryContainer,
            modifier = Modifier.widthIn(max = 300.dp),
        ) {
            Column(
                modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                if (message.attachments.isNotEmpty()) {
                    MessageAttachments(attachments = message.attachments)
                }
                if (message.content.isNotBlank()) {
                    SelectionContainer {
                        Text(
                            text = message.content,
                            style = MaterialTheme.typography.bodyLarge,
                            color = colors.onPrimaryContainer,
                            modifier = Modifier.padding(horizontal = 4.dp, vertical = 1.dp),
                        )
                    }
                }
            }
        }

        if (showActions) {
            FlowRow(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 2.dp),
                horizontalArrangement = Arrangement.End,
                verticalArrangement = Arrangement.Center,
            ) {
                if (message.versionCount > 1) {
                    VersionSwitcher(
                        message = message,
                        enabled = !isAnyStreaming,
                        onSwitchVersion = onSwitchVersion,
                    )
                }
                if (isLastMessage && !isAnyStreaming) {
                    MessageAction(
                        icon = Icons.Rounded.Refresh,
                        label = stringResource(R.string.retry),
                        onClick = onRetry,
                        contentColor = colors.primary,
                    )
                }
                if (!isAnyStreaming) {
                    IconButton(onClick = onEdit) {
                        Icon(
                            imageVector = Icons.Rounded.Edit,
                            contentDescription = stringResource(R.string.edit_message),
                            tint = colors.onSurfaceVariant,
                            modifier = Modifier.size(19.dp),
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun MessageAttachments(
    attachments: List<ChatAttachment>,
) {
    FlowRow(
        horizontalArrangement = Arrangement.spacedBy(6.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        attachments.forEach { attachment ->
            Surface(
                shape = RoundedCornerShape(12.dp),
                color = MaterialTheme.colorScheme.surfaceContainerLowest.copy(alpha = 0.85f),
                border = BorderStroke(
                    1.dp,
                    MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f),
                ),
            ) {
                Row(
                    modifier = Modifier
                        .widthIn(max = 250.dp)
                        .padding(horizontal = 8.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Icon(
                        imageVector = attachmentIcon(attachment.kind),
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(17.dp),
                    )
                    Spacer(Modifier.width(6.dp))
                    Column(modifier = Modifier.widthIn(max = 200.dp)) {
                        Text(
                            text = attachment.fileName,
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurface,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                        Text(
                            text = formatFileSize(attachment.sizeBytes),
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun AssistantMessage(
    message: ChatMessage,
    isLastAssistant: Boolean,
    isAnyStreaming: Boolean,
    assistantStyle: AssistantMessageStyle,
    showAssistantAvatar: Boolean,
    activeProfile: ApiProfile?,
    onCopy: () -> Unit,
    onRegenerate: () -> Unit,
    onStop: () -> Unit,
    onSwitchVersion: (Int) -> Unit,
    modifier: Modifier = Modifier,
) {
    val isActivelyStreaming = isAnyStreaming && message.isStreaming
    val showStop = isLastAssistant && isActivelyStreaming
    val canRegenerate = isLastAssistant && !isAnyStreaming
    val showActions = message.content.isNotBlank() ||
        message.versionCount > 1 ||
        showStop ||
        canRegenerate
    val useBubble = assistantStyle == AssistantMessageStyle.BUBBLE
    val showAvatar = useBubble && showAssistantAvatar

    if (showAvatar) {
        Row(
            modifier = modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.Start,
            verticalAlignment = Alignment.Top,
        ) {
            ProviderAvatar(
                profile = activeProfile,
                modifier = Modifier.padding(top = 1.dp),
            )
            Spacer(Modifier.width(10.dp))
            Column(modifier = Modifier.weight(1f)) {
                AssistantReplySurface(
                    message = message,
                    isActivelyStreaming = isActivelyStreaming,
                    useBubble = true,
                )
                if (showActions) {
                    AssistantActions(
                        message = message,
                        showStop = showStop,
                        canRegenerate = canRegenerate,
                        isAnyStreaming = isAnyStreaming,
                        onCopy = onCopy,
                        onRegenerate = onRegenerate,
                        onStop = onStop,
                        onSwitchVersion = onSwitchVersion,
                    )
                }
            }
        }
    } else {
        Column(modifier = modifier.fillMaxWidth()) {
            AssistantReplySurface(
                message = message,
                isActivelyStreaming = isActivelyStreaming,
                useBubble = useBubble,
            )
            if (showActions) {
                AssistantActions(
                    message = message,
                    showStop = showStop,
                    canRegenerate = canRegenerate,
                    isAnyStreaming = isAnyStreaming,
                    onCopy = onCopy,
                    onRegenerate = onRegenerate,
                    onStop = onStop,
                    onSwitchVersion = onSwitchVersion,
                )
            }
        }
    }
}

@Composable
private fun AssistantReplySurface(
    message: ChatMessage,
    isActivelyStreaming: Boolean,
    useBubble: Boolean,
) {
    val colors = MaterialTheme.colorScheme
    if (useBubble) {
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
            AssistantBody(
                message = message,
                isActivelyStreaming = isActivelyStreaming,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 14.dp, vertical = 12.dp),
            )
        }
    } else {
        AssistantBody(
            message = message,
            isActivelyStreaming = isActivelyStreaming,
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 2.dp, vertical = 2.dp),
        )
    }
}

@Composable
private fun AssistantBody(
    message: ChatMessage,
    isActivelyStreaming: Boolean,
    modifier: Modifier = Modifier,
) {
    val colors = MaterialTheme.colorScheme
    Column(modifier = modifier) {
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
                text = stringResource(R.string.response_incomplete),
                style = MaterialTheme.typography.bodySmall,
                color = colors.onSurfaceVariant,
            )
        }
    }
}

@Composable
private fun AssistantActions(
    message: ChatMessage,
    showStop: Boolean,
    canRegenerate: Boolean,
    isAnyStreaming: Boolean,
    onCopy: () -> Unit,
    onRegenerate: () -> Unit,
    onStop: () -> Unit,
    onSwitchVersion: (Int) -> Unit,
) {
    val colors = MaterialTheme.colorScheme
    FlowRow(
        modifier = Modifier
            .fillMaxWidth()
            .padding(top = 2.dp),
        verticalArrangement = Arrangement.Center,
    ) {
        if (message.versionCount > 1) {
            VersionSwitcher(
                message = message,
                enabled = !isAnyStreaming,
                onSwitchVersion = onSwitchVersion,
            )
        }
        if (message.content.isNotBlank()) {
            MessageAction(
                icon = Icons.Rounded.ContentCopy,
                label = stringResource(R.string.copy),
                onClick = onCopy,
            )
        }
        if (showStop) {
            MessageAction(
                icon = Icons.Rounded.Stop,
                label = stringResource(R.string.stop),
                onClick = onStop,
                contentColor = colors.error,
            )
        } else if (canRegenerate) {
            MessageAction(
                icon = Icons.Rounded.Refresh,
                label = stringResource(R.string.regenerate),
                onClick = onRegenerate,
            )
        }
    }
}

@Composable
private fun VersionSwitcher(
    message: ChatMessage,
    enabled: Boolean,
    onSwitchVersion: (Int) -> Unit,
) {
    val colors = MaterialTheme.colorScheme
    Row(verticalAlignment = Alignment.CenterVertically) {
        IconButton(
            onClick = { onSwitchVersion(-1) },
            enabled = enabled && message.versionIndex > 1,
        ) {
            Icon(
                imageVector = Icons.Rounded.ChevronLeft,
                contentDescription = stringResource(R.string.previous_version),
                modifier = Modifier.size(20.dp),
            )
        }
        Text(
            text = stringResource(
                R.string.version_short,
                message.versionIndex,
                message.versionCount,
            ),
            style = MaterialTheme.typography.labelMedium,
            color = colors.onSurfaceVariant,
        )
        IconButton(
            onClick = { onSwitchVersion(1) },
            enabled = enabled && message.versionIndex < message.versionCount,
        ) {
            Icon(
                imageVector = Icons.Rounded.ChevronRight,
                contentDescription = stringResource(R.string.next_version),
                modifier = Modifier.size(20.dp),
            )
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
                text = stringResource(
                    if (isStreaming) R.string.reasoning_in_progress else R.string.reasoning_title,
                ),
                style = MaterialTheme.typography.labelLarge,
                color = colors.onSurfaceVariant,
                modifier = Modifier.weight(1f),
            )
            Icon(
                imageVector = if (expanded) Icons.Rounded.ExpandLess else Icons.Rounded.ExpandMore,
                contentDescription = stringResource(
                    if (expanded) R.string.collapse_reasoning else R.string.expand_reasoning,
                ),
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
    contentColor: Color = MaterialTheme.colorScheme.onSurfaceVariant,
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
