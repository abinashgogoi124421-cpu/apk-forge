package com.abinashgogoi.quizforge.ui

import android.os.Bundle
import android.view.View
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity
import androidx.lifecycle.lifecycleScope
import com.abinashgogoi.quizforge.R
import com.abinashgogoi.quizforge.data.AppDatabase
import com.abinashgogoi.quizforge.data.QType
import com.abinashgogoi.quizforge.data.Question
import com.abinashgogoi.quizforge.databinding.ActivityEditorBinding
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

class QuestionEditorActivity : AppCompatActivity() {

    companion object {
        const val EXTRA_DECK_ID = "deck_id"
        const val EXTRA_QUESTION_ID = "question_id"
    }

    private lateinit var binding: ActivityEditorBinding
    private val db by lazy { AppDatabase.get(this) }
    private val deckId by lazy { intent.getLongExtra(EXTRA_DECK_ID, -1L) }
    private val questionId by lazy { intent.getLongExtra(EXTRA_QUESTION_ID, -1L) }

    private var type = QType.MCQ
    private var correctIndex = 0
    private var existing: Question? = null
    private val radios by lazy {
        arrayOf(binding.radioA, binding.radioB, binding.radioC, binding.radioD)
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        binding = ActivityEditorBinding.inflate(layoutInflater)
        setContentView(binding.root)

        binding.toolbar.setNavigationIcon(R.drawable.ic_back)
        binding.toolbar.setNavigationOnClickListener { finish() }
        binding.toolbar.title = getString(
            if (questionId > 0) R.string.question_edit else R.string.question_new
        )

        radios.forEachIndexed { i, radio ->
            radio.setOnCheckedChangeListener { _, checked ->
                if (checked) {
                    correctIndex = i
                    radios.forEachIndexed { j, other ->
                        if (j != i) other.isChecked = false
                    }
                }
            }
        }

        binding.typeToggle.addOnButtonCheckedListener { _, checkedId, isChecked ->
            if (!isChecked) return@addOnButtonCheckedListener
            applyType(
                when (checkedId) {
                    R.id.btnTrueFalse -> QType.TRUE_FALSE
                    R.id.btnShort -> QType.SHORT
                    else -> QType.MCQ
                }
            )
        }
        binding.typeToggle.check(R.id.btnMcq)
        applyType(QType.MCQ)

        binding.save.setOnClickListener { save() }

        if (questionId > 0) load()
    }

    private fun load() {
        lifecycleScope.launch {
            val q = withContext(Dispatchers.IO) { db.questions().byId(questionId) } ?: return@launch
            existing = q
            binding.questionInput.setText(q.text)
            binding.explanationInput.setText(q.explanation)

            when (q.type) {
                QType.MCQ -> binding.typeToggle.check(R.id.btnMcq)
                QType.TRUE_FALSE -> binding.typeToggle.check(R.id.btnTrueFalse)
                QType.SHORT -> binding.typeToggle.check(R.id.btnShort)
            }

            val fields = arrayOf(binding.optA, binding.optB, binding.optC, binding.optD)
            fields.forEachIndexed { i, field ->
                field.setText(q.options.getOrNull(i).orEmpty())
            }
            if (q.type == QType.MCQ) {
                radios.getOrNull(q.correctIndex)?.isChecked = true
            }
            if (q.type == QType.TRUE_FALSE) {
                if (q.correctIndex == 0) binding.rbTrue.isChecked = true else binding.rbFalse.isChecked = true
            }
            binding.answerInput.setText(q.answerText)
        }
    }

    private fun applyType(newType: QType) {
        type = newType
        binding.mcqGroup.visibility = if (newType == QType.MCQ) View.VISIBLE else View.GONE
        binding.tfGroup.visibility = if (newType == QType.TRUE_FALSE) View.VISIBLE else View.GONE
        binding.shortGroup.visibility = if (newType == QType.SHORT) View.VISIBLE else View.GONE
    }

    private fun save() {
        val text = binding.questionInput.text?.toString()?.trim().orEmpty()
        if (text.isEmpty()) {
            binding.questionLayout.error = getString(R.string.error_question_empty)
            return
        }
        binding.questionLayout.error = null

        var options: List<String> = emptyList()
        var answerIndex = 0
        var answerText = ""

        when (type) {
            QType.MCQ -> {
                val fields = arrayOf(binding.optA, binding.optB, binding.optC, binding.optD)
                val texts = fields.map { it.text?.toString()?.trim().orEmpty() }
                val filled = texts.withIndex().filter { it.value.isNotEmpty() }
                if (filled.size < 2) {
                    binding.optALayout.error = getString(R.string.error_options)
                    return
                }
                if (texts.getOrNull(correctIndex).isNullOrEmpty()) {
                    binding.optALayout.error = getString(R.string.error_correct_option)
                    return
                }
                binding.optALayout.error = null
                options = filled.map { it.value }
                answerIndex = filled.indexOfFirst { it.index == correctIndex }.coerceAtLeast(0)
            }

            QType.TRUE_FALSE -> {
                answerIndex = if (binding.rbTrue.isChecked) 0 else 1
            }

            QType.SHORT -> {
                answerText = binding.answerInput.text?.toString()?.trim().orEmpty()
                if (answerText.isEmpty()) {
                    binding.answerLayout.error = getString(R.string.error_answer)
                    return
                }
                binding.answerLayout.error = null
            }
        }

        val question = (existing ?: Question(deckId = deckId, text = text)).copy(
            deckId = deckId,
            text = text,
            type = type,
            options = options,
            correctIndex = answerIndex,
            answerText = answerText,
            explanation = binding.explanationInput.text?.toString()?.trim().orEmpty()
        )

        lifecycleScope.launch {
            withContext(Dispatchers.IO) {
                if (existing == null) db.questions().insert(question)
                else db.questions().update(question)
            }
            Toast.makeText(this@QuestionEditorActivity, R.string.saved, Toast.LENGTH_SHORT).show()
            finish()
        }
    }
}
