package com.abinashgogoi.quizforge.data

import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey

enum class QType { MCQ, TRUE_FALSE, SHORT }

@Entity(tableName = "decks")
data class Deck(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val name: String,
    val description: String = "",
    val createdAt: Long = System.currentTimeMillis()
)

@Entity(
    tableName = "questions",
    foreignKeys = [
        ForeignKey(
            entity = Deck::class,
            parentColumns = ["id"],
            childColumns = ["deckId"],
            onDelete = ForeignKey.CASCADE
        )
    ],
    indices = [Index("deckId")]
)
data class Question(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val deckId: Long,
    val text: String,
    val type: QType = QType.MCQ,
    val options: List<String> = emptyList(),
    /** Index into [options] for MCQ, 0 = true / 1 = false for TRUE_FALSE. */
    val correctIndex: Int = 0,
    val answerText: String = "",
    val explanation: String = "",
    val seen: Int = 0,
    val known: Int = 0,
    val lastSeen: Long = 0L
)

@Entity(tableName = "attempts")
data class Attempt(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val deckId: Long,
    val deckName: String,
    val startedAt: Long,
    val finishedAt: Long,
    val score: Int,
    val total: Int
)

@Entity(
    tableName = "answers",
    foreignKeys = [
        ForeignKey(
            entity = Attempt::class,
            parentColumns = ["id"],
            childColumns = ["attemptId"],
            onDelete = ForeignKey.CASCADE
        )
    ],
    indices = [Index("attemptId")]
)
data class AttemptAnswer(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val attemptId: Long,
    val questionText: String,
    val given: String,
    val correct: String,
    val isCorrect: Boolean
)

/** Flat row used by the home screen: deck + how many questions it holds. */
data class DeckSummary(
    val id: Long,
    val name: String,
    val description: String,
    val createdAt: Long,
    val questionCount: Int
)
