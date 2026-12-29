package dev.felov.aiyou.domain.model

data class Chat(
    val id: String,
    val title: String,
    val createdAt: Long,
    val updatedAt: Long,
    val activeLeafId: String? = null,
)
