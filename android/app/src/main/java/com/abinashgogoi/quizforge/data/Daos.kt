package com.abinashgogoi.quizforge.data

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.Query
import androidx.room.Update

@Dao
interface DeckDao {

    @Query(
        """
        SELECT d.id AS id, d.name AS name, d.description AS description,
               d.createdAt AS createdAt, COUNT(q.id) AS questionCount
        FROM decks d LEFT JOIN questions q ON q.deckId = d.id
        GROUP BY d.id
        ORDER BY d.createdAt DESC
        """
    )
    suspend fun summaries(): List<DeckSummary>

    @Query("SELECT * FROM decks ORDER BY createdAt DESC")
    suspend fun all(): List<Deck>

    @Query("SELECT * FROM decks WHERE id = :id")
    suspend fun byId(id: Long): Deck?

    @Query("SELECT COUNT(*) FROM decks")
    suspend fun count(): Int

    @Insert
    suspend fun insert(deck: Deck): Long

    @Update
    suspend fun update(deck: Deck)

    @Query("UPDATE decks SET name = :name WHERE id = :id")
    suspend fun rename(id: Long, name: String)

    @Query("DELETE FROM decks WHERE id = :id")
    suspend fun delete(id: Long)
}

@Dao
interface QuestionDao {

    @Query("SELECT * FROM questions WHERE deckId = :deckId ORDER BY id ASC")
    suspend fun forDeck(deckId: Long): List<Question>

    @Query("SELECT * FROM questions ORDER BY id ASC")
    suspend fun all(): List<Question>

    @Query("SELECT * FROM questions WHERE id = :id")
    suspend fun byId(id: Long): Question?

    @Insert
    suspend fun insert(question: Question): Long

    @Update
    suspend fun update(question: Question)

    @Query("DELETE FROM questions WHERE id = :id")
    suspend fun delete(id: Long)

    @Query("UPDATE questions SET seen = seen + 1, known = known + :known, lastSeen = :now WHERE id = :id")
    suspend fun recordReview(id: Long, known: Int, now: Long)
}

@Dao
interface AttemptDao {

    @Insert
    suspend fun insert(attempt: Attempt): Long

    @Insert
    suspend fun insertAnswers(answers: List<AttemptAnswer>)

    @Query("SELECT * FROM attempts ORDER BY finishedAt DESC LIMIT 5")
    suspend fun recent(): List<Attempt>

    @Query("SELECT * FROM attempts WHERE id = :id")
    suspend fun byId(id: Long): Attempt?

    @Query("SELECT * FROM answers WHERE attemptId = :attemptId ORDER BY id ASC")
    suspend fun answers(attemptId: Long): List<AttemptAnswer>

    @Query("SELECT COUNT(*) FROM attempts")
    suspend fun count(): Int
}
