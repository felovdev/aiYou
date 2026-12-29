package dev.felov.aiyou.ui.chat

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.ChatBubbleOutline
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalDrawerSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import dev.felov.aiyou.R
import dev.felov.aiyou.domain.model.Chat
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.time.temporal.ChronoUnit
import java.util.Locale

@Composable
fun ChatDrawer(
    chats: List<Chat>,
    activeChatId: String?,
    searchQuery: String,
    onSearchQueryChange: (String) -> Unit,
    onNewChat: () -> Unit,
    onSelectChat: (String) -> Unit,
    onDeleteRequest: (Chat) -> Unit,
    onOpenSettings: () -> Unit,
    onCloseDrawer: () -> Unit,
) {
    ModalDrawerSheet(
        modifier = Modifier
            .fillMaxHeight()
            .fillMaxWidth(0.88f)
            .widthIn(max = 340.dp),
        drawerShape = RoundedCornerShape(topEnd = 28.dp, bottomEnd = 28.dp),
    ) {
        ChatDrawerContent(
            chats = chats,
            activeChatId = activeChatId,
            searchQuery = searchQuery,
            onSearchQueryChange = onSearchQueryChange,
            onNewChat = onNewChat,
            onSelectChat = onSelectChat,
            onDeleteRequest = onDeleteRequest,
            onOpenSettings = onOpenSettings,
            onCloseDrawer = onCloseDrawer,
        )
    }
}

/**
 * Содержимое списка чатов без обёртки Drawer: используется и в модальном
 * Drawer на телефонах, и в постоянной боковой панели на планшетах.
 */
@Composable
fun ChatDrawerContent(
    chats: List<Chat>,
    activeChatId: String?,
    searchQuery: String,
    onSearchQueryChange: (String) -> Unit,
    onNewChat: () -> Unit,
    onSelectChat: (String) -> Unit,
    onDeleteRequest: (Chat) -> Unit,
    onOpenSettings: () -> Unit,
    onCloseDrawer: () -> Unit,
    modifier: Modifier = Modifier,
    showCloseButton: Boolean = true,
) {
    Column(
        modifier = modifier
            .fillMaxSize()
            .padding(horizontal = 14.dp),
    ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 10.dp, bottom = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Surface(
                    shape = CircleShape,
                    color = MaterialTheme.colorScheme.primaryContainer,
                    modifier = Modifier.size(40.dp),
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            painter = painterResource(R.drawable.ic_sparkle),
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(22.dp),
                        )
                    }
                }
                Spacer(Modifier.width(10.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "aiYou",
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.Bold,
                    )
                    Text(
                        text = "Ваш ИИ-собеседник",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                if (showCloseButton) {
                    IconButton(onClick = onCloseDrawer) {
                        Icon(
                            imageVector = Icons.Rounded.Close,
                            contentDescription = "Закрыть меню",
                        )
                    }
                }
            }

            Spacer(Modifier.height(8.dp))

            FilledTonalButton(
                onClick = onNewChat,
                shape = RoundedCornerShape(18.dp),
                contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(52.dp),
            ) {
                Icon(
                    imageVector = Icons.Rounded.Add,
                    contentDescription = null,
                    modifier = Modifier.size(20.dp),
                )
                Spacer(Modifier.width(8.dp))
                Text(
                    text = "Новый чат",
                    style = MaterialTheme.typography.titleSmall,
                )
            }

            Spacer(Modifier.height(12.dp))

            OutlinedTextField(
                value = searchQuery,
                onValueChange = onSearchQueryChange,
                modifier = Modifier.fillMaxWidth(),
                singleLine = true,
                shape = RoundedCornerShape(16.dp),
                textStyle = MaterialTheme.typography.bodyMedium,
                placeholder = {
                    Text(
                        text = "Поиск по чатам",
                        style = MaterialTheme.typography.bodyMedium,
                    )
                },
                leadingIcon = {
                    Icon(
                        imageVector = Icons.Rounded.Search,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                },
                trailingIcon = if (searchQuery.isNotEmpty()) {
                    {
                        IconButton(onClick = { onSearchQueryChange("") }) {
                            Icon(
                                imageVector = Icons.Rounded.Close,
                                contentDescription = "Очистить поиск",
                            )
                        }
                    }
                } else {
                    null
                },
            )

            Spacer(Modifier.height(8.dp))

            if (chats.isEmpty()) {
                DrawerEmptyState(
                    isSearch = searchQuery.isNotBlank(),
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f),
                )
            } else {
                val groups = remember(chats) { groupChatsByDate(chats) }
                LazyColumn(
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f),
                    contentPadding = PaddingValues(bottom = 8.dp),
                    verticalArrangement = Arrangement.spacedBy(2.dp),
                ) {
                    groups.forEach { group ->
                        item(key = "header_${group.title}") {
                            Text(
                                text = group.title,
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.padding(
                                    start = 8.dp,
                                    top = 12.dp,
                                    bottom = 4.dp,
                                ),
                            )
                        }
                        items(
                            items = group.chats,
                            key = { chat -> chat.id },
                        ) { chat ->
                            ChatDrawerItem(
                                chat = chat,
                                selected = chat.id == activeChatId,
                                onClick = { onSelectChat(chat.id) },
                                onDelete = { onDeleteRequest(chat) },
                            )
                        }
                    }
                }
            }

            HorizontalDivider(
                color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f),
                modifier = Modifier.padding(top = 4.dp),
            )

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(18.dp))
                    .clickable(onClick = onOpenSettings)
                    .padding(horizontal = 12.dp, vertical = 12.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Icon(
                    imageVector = Icons.Rounded.Settings,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(22.dp),
                )
                Spacer(Modifier.width(12.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Настройки",
                        style = MaterialTheme.typography.titleSmall,
                    )
                    Text(
                        text = "Провайдер, модель и тема",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        }
}

@Composable
private fun ChatDrawerItem(
    chat: Chat,
    selected: Boolean,
    onClick: () -> Unit,
    onDelete: () -> Unit,
) {
    val colors = MaterialTheme.colorScheme
    val shape = RoundedCornerShape(18.dp)
    val background = if (selected) colors.secondaryContainer else Color.Transparent
    val contentColor = if (selected) colors.onSecondaryContainer else colors.onSurface
    val secondaryColor = if (selected) {
        colors.onSecondaryContainer.copy(alpha = 0.75f)
    } else {
        colors.onSurfaceVariant
    }

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(shape)
            .background(background)
            .clickable(onClick = onClick)
            .padding(start = 12.dp, end = 0.dp, top = 4.dp, bottom = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(
            imageVector = Icons.Rounded.ChatBubbleOutline,
            contentDescription = null,
            tint = secondaryColor,
            modifier = Modifier.size(20.dp),
        )
        Spacer(Modifier.width(10.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = chat.title,
                style = MaterialTheme.typography.titleSmall,
                color = contentColor,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                text = chatTimestamp(chat.updatedAt),
                style = MaterialTheme.typography.labelSmall,
                color = secondaryColor,
            )
        }
        IconButton(onClick = onDelete) {
            Icon(
                imageVector = Icons.Rounded.DeleteOutline,
                contentDescription = "Удалить чат «${chat.title}»",
                tint = secondaryColor,
                modifier = Modifier.size(20.dp),
            )
        }
    }
}

@Composable
private fun DrawerEmptyState(
    isSearch: Boolean,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier = modifier.padding(horizontal = 16.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
    ) {
        Surface(
            shape = CircleShape,
            color = MaterialTheme.colorScheme.surfaceContainerHigh,
            modifier = Modifier.size(56.dp),
        ) {
            Box(contentAlignment = Alignment.Center) {
                Icon(
                    imageVector = if (isSearch) Icons.Rounded.Search else Icons.Rounded.ChatBubbleOutline,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(26.dp),
                )
            }
        }
        Spacer(Modifier.height(12.dp))
        Text(
            text = if (isSearch) "Ничего не найдено" else "Пока нет чатов",
            style = MaterialTheme.typography.titleMedium,
            color = MaterialTheme.colorScheme.onSurface,
        )
        Spacer(Modifier.height(4.dp))
        Text(
            text = if (isSearch) {
                "Попробуйте изменить запрос."
            } else {
                "Начните новый диалог — он появится здесь."
            },
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

@Composable
private fun chatTimestamp(updatedAt: Long): String {
    val locale = remember { Locale.forLanguageTag("ru") }
    return remember(updatedAt, locale) {
        val zone = ZoneId.systemDefault()
        val dateTime = Instant.ofEpochMilli(updatedAt).atZone(zone)
        val today = LocalDate.now(zone)
        val date = dateTime.toLocalDate()
        val days = ChronoUnit.DAYS.between(date, today)
        when {
            days == 0L -> dateTime.format(DateTimeFormatter.ofPattern("HH:mm", locale))
            days == 1L -> "Вчера"
            date.year == today.year -> dateTime.format(DateTimeFormatter.ofPattern("d MMM", locale))
            else -> dateTime.format(DateTimeFormatter.ofPattern("d MMM yyyy", locale))
        }
    }
}

private data class ChatGroup(
    val title: String,
    val chats: List<Chat>,
)

private fun groupChatsByDate(
    chats: List<Chat>,
    now: Long = System.currentTimeMillis(),
    zone: ZoneId = ZoneId.systemDefault(),
): List<ChatGroup> {
    val today = Instant.ofEpochMilli(now).atZone(zone).toLocalDate()
    val grouped = LinkedHashMap<String, MutableList<Chat>>()
    chats.forEach { chat ->
        val date = Instant.ofEpochMilli(chat.updatedAt).atZone(zone).toLocalDate()
        val days = ChronoUnit.DAYS.between(date, today).coerceAtLeast(0L)
        val title = when {
            days == 0L -> "Сегодня"
            days == 1L -> "Вчера"
            days < 7 -> "Последние 7 дней"
            days < 30 -> "Последние 30 дней"
            else -> "Ранее"
        }
        grouped.getOrPut(title) { mutableListOf() }.add(chat)
    }
    return grouped.map { (title, items) -> ChatGroup(title = title, chats = items) }
}
