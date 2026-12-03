package com.abinashgogoi.quizforge.data

/**
 * First-run content. Only runs when the decks table is empty, so deleting the
 * samples is permanent. The Hindi deck is here on purpose: it proves the whole
 * pipeline (storage, UI, PDF) handles non-Latin scripts.
 */
object Seed {

    suspend fun ensureSeeded(db: AppDatabase) {
        if (db.decks().count() > 0) return

        val english = db.decks().insert(Deck(name = "General Knowledge", description = "Sample deck — edit or delete freely"))
        listOf(
            Question(
                deckId = english,
                text = "Which planet is known as the Red Planet?",
                type = QType.MCQ,
                options = listOf("Venus", "Mars", "Jupiter", "Mercury"),
                correctIndex = 1,
                explanation = "Iron oxide on the surface gives Mars its reddish colour."
            ),
            Question(
                deckId = english,
                text = "The Sun rises in the east.",
                type = QType.TRUE_FALSE,
                correctIndex = 0
            ),
            Question(
                deckId = english,
                text = "What is the chemical symbol for gold?",
                type = QType.SHORT,
                answerText = "Au",
                explanation = "From the Latin word aurum."
            ),
            Question(
                deckId = english,
                text = "How many continents are there on Earth?",
                type = QType.MCQ,
                options = listOf("5", "6", "7", "8"),
                correctIndex = 2
            ),
            Question(
                deckId = english,
                text = "Water boils at 100 °C at sea level.",
                type = QType.TRUE_FALSE,
                correctIndex = 0
            ),
            Question(
                deckId = english,
                text = "Who wrote \"Romeo and Juliet\"?",
                type = QType.MCQ,
                options = listOf("Charles Dickens", "William Shakespeare", "Jane Austen", "Mark Twain"),
                correctIndex = 1
            )
        ).forEach { db.questions().insert(it) }

        val hindi = db.decks().insert(Deck(name = "सामान्य ज्ञान", description = "हिन्दी नमूना डेक"))
        listOf(
            Question(
                deckId = hindi,
                text = "भारत की राजधानी कौन सी है?",
                type = QType.MCQ,
                options = listOf("मुंबई", "नई दिल्ली", "कोलकाता", "चेन्नई"),
                correctIndex = 1
            ),
            Question(
                deckId = hindi,
                text = "ताजमहल किस शहर में स्थित है?",
                type = QType.SHORT,
                answerText = "आगरा",
                explanation = "यमुना नदी के किनारे, आगरा में।"
            ),
            Question(
                deckId = hindi,
                text = "सूर्य पूर्व से उगता है।",
                type = QType.TRUE_FALSE,
                correctIndex = 0
            )
        ).forEach { db.questions().insert(it) }
    }
}
