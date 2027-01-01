package dev.felov.aiyou.ui.chat

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import dev.felov.aiyou.R
import dev.felov.aiyou.domain.model.ApiProfile
import dev.felov.aiyou.domain.util.EndpointUrl

private data class AvatarPalette(
    val container: Color,
    val content: Color,
)

private val AvatarPalettes = listOf(
    AvatarPalette(Color(0xFFDDE3FF), Color(0xFF1B2A7A)),
    AvatarPalette(Color(0xFFFFDDE6), Color(0xFF7A2340)),
    AvatarPalette(Color(0xFFD8F3EA), Color(0xFF0E5547)),
    AvatarPalette(Color(0xFFFFE7C7), Color(0xFF7A4300)),
    AvatarPalette(Color(0xFFEADDFF), Color(0xFF4A2574)),
    AvatarPalette(Color(0xFFD9F0CE), Color(0xFF275713)),
    AvatarPalette(Color(0xFFFFDAD6), Color(0xFF7A1E16)),
    AvatarPalette(Color(0xFFDDE9F7), Color(0xFF234A6B)),
)

/**
 * Иконка активного ИИ-провайдера: цветной кружок с инициалами названия
 * профиля (или хоста). Если API не выбран — фирменный знак aiYou.
 * Провайдеры задаются пользователем вручную, поэтому это локальная
 * детерминированная монограмма, а не загружаемый из сети логотип.
 */
@Composable
fun ProviderAvatar(
    profile: ApiProfile?,
    modifier: Modifier = Modifier,
    size: Dp = 30.dp,
    fontSize: TextUnit = 11.sp,
) {
    val displayName = remember(profile?.name, profile?.baseUrl) {
        profile?.name?.trim()?.takeIf { it.isNotEmpty() }
            ?: profile?.baseUrl?.let { EndpointUrl.hostOf(it) }.orEmpty()
    }
    val initials = remember(displayName) { providerInitials(displayName) }
    val palette = remember(displayName) { providerAvatarPalette(displayName) }

    Surface(
        shape = CircleShape,
        color = if (initials.isEmpty()) {
            MaterialTheme.colorScheme.primaryContainer
        } else {
            palette.container
        },
        modifier = modifier.size(size),
    ) {
        Box(
            modifier = Modifier.fillMaxSize(),
            contentAlignment = Alignment.Center,
        ) {
            if (initials.isEmpty()) {
                Icon(
                    painter = painterResource(R.drawable.ic_sparkle),
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(size * 0.54f),
                )
            } else {
                Text(
                    text = initials,
                    color = palette.content,
                    style = MaterialTheme.typography.labelMedium.copy(
                        fontSize = fontSize,
                        fontWeight = FontWeight.Bold,
                    ),
                    maxLines = 1,
                )
            }
        }
    }
}

internal fun providerInitials(displayName: String): String {
    val trimmed = displayName.trim()
    if (trimmed.isEmpty()) return ""
    val words = trimmed.split(Regex("[\\s._/\\-]+")).filter { it.isNotBlank() }
    return if (words.size >= 2) {
        (words[0].take(1) + words[1].take(1)).uppercase()
    } else {
        trimmed.take(2).uppercase()
    }
}

private fun providerAvatarPalette(displayName: String): AvatarPalette {
    if (displayName.isBlank()) return AvatarPalettes.first()
    val hash = displayName.lowercase().fold(0) { acc, char ->
        (acc * 31 + char.code) and 0x7FFFFFFF
    }
    return AvatarPalettes[hash % AvatarPalettes.size]
}

