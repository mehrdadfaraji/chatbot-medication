package com.example.chatbot.domain

data class Conversation(
    val id: String,
    val title: String = "",
    val messages: List<Message> = emptyList(),
    val createdAt: Long,
    val updatedAt: Long,
)
