package com.example.chatbot.domain

enum class Role {
    User,
    Assistant,
    System,
}

data class Message(
    val id: String,
    val role: Role,
    val content: String,
    val createdAt: Long,
)
