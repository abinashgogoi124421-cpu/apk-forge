package com.abinashgogoi.quizforge.ui

import android.os.Bundle
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity
import androidx.lifecycle.lifecycleScope
import com.abinashgogoi.quizforge.R
import com.abinashgogoi.quizforge.data.AppDatabase
import com.abinashgogoi.quizforge.data.QType
import com.abinashgogoi.quizforge.data.Question
import com.abinashgogoi.quizforge.databinding.ActivityFlashcardBinding
import com.google.android.material.dialog.MaterialAlertDialogBuilder
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

class FlashcardActivity : AppCompatActivity() {

    private lateinit var binding: ActivityFlashcardBinding
    private val db by lazy { AppDatabase.get(this) }
    private val deckId by lazy { intent.getLongExtra(DeckActivity.EXTRA_DECK_ID, -1L) }

    private var questions: List<Question> = emptyList()
    private var index = 0
    private var known = 0
    private var showingFront = true
    private var animating = false

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        binding = ActivityFlashcardBinding.inflate(layoutInflater)
        setContentView(binding.root)

        binding.toolbar.setNavigationIcon(R.drawable.ic_back)
        binding.toolbar.setNavigationOnClickListener { finish() }

        binding.card.setOnClickListener { flip() }
        binding.btnAgain.setOnClickListener { mark(false) }
        binding.btnGotIt.setOnClickListener { mark(true) }

        load()
    }

    private fun load() {
        lifecycleScope.launch {
            val data = withContext(Dispatchers.IO) {
                db.decks().byId(deckId) to db.questions().forDeck(deckId).shuffled()
            }
            binding.toolbar.title = data.first?.name ?: getString(R.string.flashcards)
            questions = data.second
            if (questions.isEmpty()) {
                Toast.makeText(this@FlashcardActivity, R.string.flashcard_empty, Toast.LENGTH_SHORT).show()
                finish()
                return@launch
            }
            render()
        }
    }

    private fun render() {
        if (index >= questions.size) {
            showSummary()
            return
        }
        showingFront = true
        binding.card.rotationY = 0f
        binding.progress.max = questions.size
        binding.progress.progress = index + 1
        binding.toolbar.subtitle = getString(R.string.quiz_progress, index + 1, questions.size)
        binding.cardText.text = questions[index].text
        binding.hint.setText(R.string.flashcard_tap)
    }

    private fun flip() {
        if (animating) return
        animating = true
        binding.card.animate()
            .rotationY(90f)
            .setDuration(120)
            .withEndAction {
                showingFront = !showingFront
                val q = questions[index]
                binding.cardText.text = if (showingFront) q.text else answerFor(q)
                binding.hint.setText(if (showingFront) R.string.flashcard_tap else R.string.flashcard_back_hint)
                binding.card.rotationY = -90f
                binding.card.animate()
                    .rotationY(0f)
                    .setDuration(120)
                    .withEndAction { animating = false }
                    .start()
            }
            .start()
    }

    private fun mark(knew: Boolean) {
        if (index >= questions.size) return
        val q = questions[index]
        lifecycleScope.launch(Dispatchers.IO) {
            db.questions().recordReview(q.id, if (knew) 1 else 0, System.currentTimeMillis())
        }
        if (knew) known++
        index++
        render()
    }

    private fun showSummary() {
        MaterialAlertDialogBuilder(this)
            .setTitle(R.string.flashcard_done_title)
            .setMessage(getString(R.string.flashcard_done_body, known, questions.size))
            .setNegativeButton(R.string.close) { _, _ -> finish() }
            .setPositiveButton(R.string.flashcard_restart) { _, _ ->
                known = 0
                index = 0
                render()
            }
            .show()
    }

    private fun answerFor(q: Question): String = when (q.type) {
        QType.MCQ -> q.options.getOrNull(q.correctIndex).orEmpty()
        QType.TRUE_FALSE -> getString(if (q.correctIndex == 0) R.string.true_label else R.string.false_label)
        QType.SHORT -> q.answerText
    }
}
