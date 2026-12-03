package com.abinashgogoi.quizforge.util

import android.content.Context
import com.abinashgogoi.quizforge.data.AppDatabase
import com.abinashgogoi.quizforge.data.Deck
import com.abinashgogoi.quizforge.data.QType
import com.abinashgogoi.quizforge.data.Question
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/**
 * Plain-JSON backup, so a deck can move between devices (or into a script)
 * without any proprietary format. UTF-8 throughout, so any script survives.
 */
object Backup {

    private const val VERSION = 1

    suspend fun writeToFile(context: Context, db: AppDatabase): File {
        val json = exportJson(db)
        val dir = File(context.cacheDir, "backups").apply { mkdirs() }
        val stamp = SimpleDateFormat("yyyyMMdd-HHmm", Locale.US).format(Date())
        val file = File(dir, "quizforge-backup-$stamp.json")
        file.writeText(json, Charsets.UTF_8)
        return file
    }

    suspend fun exportJson(db: AppDatabase): String {
        val root = JSONObject()
        root.put("app", "QuizForge")
        root.put("version", VERSION)
        root.put("exportedAt", System.currentTimeMillis())

        val decksArray = JSONArray()
        for (deck in db.decks().all()) {
            val deckJson = JSONObject()
            deckJson.put("name", deck.name)
            deckJson.put("description", deck.description)

            val questionsArray = JSONArray()
            for (q in db.questions().forDeck(deck.id)) {
                val qJson = JSONObject()
                qJson.put("text", q.text)
                qJson.put("type", q.type.name)
                qJson.put("options", JSONArray(q.options))
                qJson.put("correctIndex", q.correctIndex)
                qJson.put("answerText", q.answerText)
                qJson.put("explanation", q.explanation)
                questionsArray.put(qJson)
            }
            deckJson.put("questions", questionsArray)
            decksArray.put(deckJson)
        }
        root.put("decks", decksArray)
        return root.toString(2)
    }

    data class Result(val decks: Int, val questions: Int)

    suspend fun importJson(db: AppDatabase, raw: String): Result {
        val root = JSONObject(raw)
        val decksArray = root.optJSONArray("decks")
            ?: throw IllegalArgumentException("No \"decks\" array in this file")

        var deckCount = 0
        var questionCount = 0

        for (i in 0 until decksArray.length()) {
            val deckJson = decksArray.optJSONObject(i) ?: continue
            val name = deckJson.optString("name").trim()
            if (name.isEmpty()) continue

            val deckId = db.decks().insert(
                Deck(
                    name = name,
                    description = deckJson.optString("description", "")
                )
            )
            deckCount++

            val questionsArray = deckJson.optJSONArray("questions") ?: continue
            for (j in 0 until questionsArray.length()) {
                val qJson = questionsArray.optJSONObject(j) ?: continue
                val text = qJson.optString("text").trim()
                if (text.isEmpty()) continue

                val type = runCatching {
                    QType.valueOf(qJson.optString("type", QType.MCQ.name))
                }.getOrDefault(QType.MCQ)

                val optionsArray = qJson.optJSONArray("options")
                val options = if (optionsArray == null) emptyList() else
                    List(optionsArray.length()) { optionsArray.optString(it, "") }

                db.questions().insert(
                    Question(
                        deckId = deckId,
                        text = text,
                        type = type,
                        options = options,
                        correctIndex = qJson.optInt("correctIndex", 0),
                        answerText = qJson.optString("answerText", ""),
                        explanation = qJson.optString("explanation", "")
                    )
                )
                questionCount++
            }
        }
        return Result(deckCount, questionCount)
    }
}
