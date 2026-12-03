package com.abinashgogoi.quizforge.ui

import android.content.res.ColorStateList
import android.os.Bundle
import android.view.View
import android.view.inputmethod.InputMethodManager
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity
import androidx.core.content.ContextCompat
import androidx.lifecycle.lifecycleScope
import com.abinashgogoi.quizforge.R
import com.abinashgogoi.quizforge.data.AppDatabase
import com.abinashgogoi.quizforge.data.Attempt
import com.abinashgogoi.quizforge.data.AttemptAnswer
import com.abinashgogoi.quizforge.data.Deck
import com.abinashgogoi.quizforge.data.QType
import com.abinashgogoi.quizforge.data.Question
import com.abinashgogoi.quizforge.databinding.ActivityQuizBinding
import com.google.android.material.button.MaterialButton
import com.google.android.material.dialog.MaterialAlertDialogBuilder
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

class QuizActivity : AppCompatActivity() {

    private data class Pending(
        val questionText: String,
        val given: String,
        val correct: String,
        val isCorrect: Boolean
    )

    private lateinit var binding: ActivityQuizBinding
    private val db by lazy { AppDatabase.get(this) }
    private val deckId by lazy { intent.getLongExtra(DeckActivity.EXTRA_DECK_ID, -1L) }

    private var deck: Deck? = null
    private var questions: List<Question> = emptyList()
    private var index = 0
    private var score = 0
    private var answered = false
    private val pending = mutableListOf<Pending>()
    private var startedAt = System.currentTimeMillis()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        binding = ActivityQuizBinding.inflate(layoutInflater)
        setContentView(binding.root)

        binding.toolbar.setNavigationIcon(R.drawable.ic_back)
        binding.toolbar.setNavigationOnClickListener { confirmQuit() }

        binding.btnNext.setOnClickListener { advance() }
        binding.btnCheck.setOnClickListener { checkShortAnswer() }

        load()
    }

    private fun load() {
        lifecycleScope.launch {
            val data = withContext(Dispatchers.IO) {
                db.decks().byId(deckId) to db.questions().forDeck(deckId).shuffled()
            }
            deck = data.first
            questions = data.second
            if (questions.isEmpty()) {
                Toast.makeText(this@QuizActivity, R.string.quiz_empty, Toast.LENGTH_SHORT).show()
                finish()
                return@launch
            }
            render()
        }
    }

    private fun render() {
        val q = questions[index]
        answered = false

        binding.toolbar.title = deck?.name ?: getString(R.string.app_name)
        binding.toolbar.subtitle = getString(R.string.quiz_progress, index + 1, questions.size)
        binding.progress.max = questions.size
        binding.progress.progress = index + 1
        binding.questionText.text = q.text

        binding.optionsContainer.removeAllViews()
        binding.optionsContainer.visibility = View.GONE
        binding.shortContainer.visibility = View.GONE
        binding.feedbackCard.visibility = View.GONE
        binding.btnNext.isEnabled = false
        binding.btnNext.text = if (index == questions.lastIndex) {
            getString(R.string.quiz_see_results)
        } else {
            getString(R.string.quiz_next)
        }

        when (q.type) {
            QType.MCQ -> {
                binding.optionsContainer.visibility = View.VISIBLE
                q.options.forEachIndexed { i, option ->
                    addOptionButton("${optionLetter(i)})  $option", i, q)
                }
            }

            QType.TRUE_FALSE -> {
                binding.optionsContainer.visibility = View.VISIBLE
                addOptionButton(getString(R.string.true_label), 0, q)
                addOptionButton(getString(R.string.false_label), 1, q)
            }

            QType.SHORT -> {
                binding.shortContainer.visibility = View.VISIBLE
                binding.answerInput.setText("")
                binding.answerLayout.error = null
                binding.btnCheck.isEnabled = true
            }
        }
    }

    private fun addOptionButton(label: String, optionIndex: Int, q: Question) {
        val button = layoutInflater
            .inflate(R.layout.item_option_button, binding.optionsContainer, false) as MaterialButton
        button.text = label
        button.setOnClickListener { choose(optionIndex, q) }
        binding.optionsContainer.addView(button)
    }

    private fun choose(optionIndex: Int, q: Question) {
        if (answered) return
        answered = true

        val isCorrect = optionIndex == q.correctIndex
        if (isCorrect) score++

        // Repaint: correct answer green, a wrong pick red.
        for (i in 0 until binding.optionsContainer.childCount) {
            val button = binding.optionsContainer.getChildAt(i) as MaterialButton
            val color = when {
                i == q.correctIndex -> R.color.grade_good
                i == optionIndex -> R.color.grade_bad
                else -> R.color.grade_neutral
            }
            val tint = ContextCompat.getColor(this, color)
            button.setTextColor(tint)
            button.strokeColor = ColorStateList.valueOf(tint)
            button.isEnabled = false
        }

        val given = when (q.type) {
            QType.TRUE_FALSE -> if (optionIndex == 0) getString(R.string.true_label) else getString(R.string.false_label)
            else -> q.options.getOrNull(optionIndex).orEmpty()
        }

        record(q, given, isCorrect)
        showFeedback(q, isCorrect)
        binding.btnNext.isEnabled = true
    }

    private fun checkShortAnswer() {
        val q = questions[index]
        val given = binding.answerInput.text?.toString()?.trim().orEmpty()
        if (given.isEmpty()) {
            binding.answerLayout.error = getString(R.string.error_answer)
            return
        }
        binding.answerLayout.error = null

        // A question may accept several spellings: "Au|gold"
        val accepted = q.answerText.split('|').map { it.trim() }.filter { it.isNotEmpty() }
        val isCorrect = accepted.any { it.equals(given, ignoreCase = true) }

        answered = true
        if (isCorrect) score++
        binding.btnCheck.isEnabled = false
        hideKeyboard()
        record(q, given, isCorrect)
        showFeedback(q, isCorrect)
        binding.btnNext.isEnabled = true
    }

    private fun record(q: Question, given: String, isCorrect: Boolean) {
        pending.add(Pending(q.text, given, answerTextFor(q), isCorrect))
    }

    private fun showFeedback(q: Question, isCorrect: Boolean) {
        binding.feedbackCard.visibility = View.VISIBLE
        binding.feedbackTitle.setText(if (isCorrect) R.string.quiz_correct else R.string.quiz_wrong)
        binding.feedbackTitle.setTextColor(
            ContextCompat.getColor(this, if (isCorrect) R.color.grade_good else R.color.grade_bad)
        )

        val correct = answerTextFor(q)
        val explanation = q.explanation.trim()
        binding.feedbackBody.text = when {
            explanation.isNotEmpty() -> explanation
            !isCorrect -> getString(R.string.quiz_correct_answer_is, correct)
            else -> ""
        }
        binding.feedbackBody.visibility = if (binding.feedbackBody.text.isNullOrBlank()) View.GONE else View.VISIBLE
    }

    private fun answerTextFor(q: Question): String = when (q.type) {
        QType.MCQ -> q.options.getOrNull(q.correctIndex).orEmpty()
        QType.TRUE_FALSE -> getString(if (q.correctIndex == 0) R.string.true_label else R.string.false_label)
        QType.SHORT -> q.answerText
    }

    private fun advance() {
        if (!answered) return
        if (index < questions.lastIndex) {
            index++
            render()
        } else {
            finishQuiz()
        }
    }

    private fun finishQuiz() {
        binding.btnNext.isEnabled = false
        val deckName = deck?.name.orEmpty()
        lifecycleScope.launch {
            val attemptId = withContext(Dispatchers.IO) {
                val id = db.attempts().insert(
                    Attempt(
                        deckId = deckId,
                        deckName = deckName,
                        startedAt = startedAt,
                        finishedAt = System.currentTimeMillis(),
                        score = score,
                        total = questions.size
                    )
                )
                db.attempts().insertAnswers(
                    pending.map {
                        AttemptAnswer(
                            attemptId = id,
                            questionText = it.questionText,
                            given = it.given,
                            correct = it.correct,
                            isCorrect = it.isCorrect
                        )
                    }
                )
                id
            }
            startActivity(
                ResultActivity.intent(this@QuizActivity, attemptId, deckId)
            )
            finish()
        }
    }

    private fun confirmQuit() {
        MaterialAlertDialogBuilder(this)
            .setTitle(R.string.quiz_quit_title)
            .setMessage(R.string.quiz_quit_body)
            .setNegativeButton(R.string.stay, null)
            .setPositiveButton(R.string.quit) { _, _ -> finish() }
            .show()
    }

    @Deprecated("Deprecated in Java")
    override fun onBackPressed() {
        if (index > 0 || answered) confirmQuit() else finish()
    }

    private fun hideKeyboard() {
        val imm = getSystemService(INPUT_METHOD_SERVICE) as InputMethodManager
        imm.hideSoftInputFromWindow(binding.answerInput.windowToken, 0)
    }

    private fun optionLetter(i: Int) = ('a' + i.coerceIn(0, 25))
}
