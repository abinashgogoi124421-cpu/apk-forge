package com.abinashgogoi.quizforge.ui

import android.content.Intent
import android.os.Bundle
import android.view.View
import android.widget.PopupMenu
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity
import androidx.lifecycle.lifecycleScope
import androidx.recyclerview.widget.DiffUtil
import androidx.recyclerview.widget.LinearLayoutManager
import androidx.recyclerview.widget.ListAdapter
import androidx.recyclerview.widget.RecyclerView
import com.abinashgogoi.quizforge.R
import com.abinashgogoi.quizforge.data.AppDatabase
import com.abinashgogoi.quizforge.data.QType
import com.abinashgogoi.quizforge.data.Question
import com.abinashgogoi.quizforge.databinding.ActivityDeckBinding
import com.abinashgogoi.quizforge.databinding.DialogTextInputBinding
import com.abinashgogoi.quizforge.databinding.ItemQuestionBinding
import com.google.android.material.dialog.MaterialAlertDialogBuilder
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

class DeckActivity : AppCompatActivity() {

    companion object {
        const val EXTRA_DECK_ID = "deck_id"
    }

    private lateinit var binding: ActivityDeckBinding
    private lateinit var adapter: QuestionAdapter
    private val db by lazy { AppDatabase.get(this) }
    private val deckId by lazy { intent.getLongExtra(EXTRA_DECK_ID, -1L) }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        binding = ActivityDeckBinding.inflate(layoutInflater)
        setContentView(binding.root)

        binding.toolbar.setNavigationIcon(R.drawable.ic_back)
        binding.toolbar.setNavigationOnClickListener { finish() }
        binding.toolbar.inflateMenu(R.menu.menu_deck)
        binding.toolbar.setOnMenuItemClickListener { item ->
            when (item.itemId) {
                R.id.action_pdf -> startExport()
                R.id.action_rename -> promptRename()
                R.id.action_delete -> confirmDeleteDeck()
                else -> return@setOnMenuItemClickListener false
            }
            true
        }

        adapter = QuestionAdapter(
            onClick = { editQuestion(it) },
            onEdit = { editQuestion(it) },
            onDelete = { confirmDeleteQuestion(it) }
        )
        binding.recycler.layoutManager = LinearLayoutManager(this)
        binding.recycler.adapter = adapter

        binding.fab.setOnClickListener { openEditor(null) }
        binding.btnQuiz.setOnClickListener {
            startActivity(
                Intent(this, QuizActivity::class.java).putExtra(EXTRA_DECK_ID, deckId)
            )
        }
        binding.btnFlashcards.setOnClickListener {
            startActivity(
                Intent(this, FlashcardActivity::class.java).putExtra(EXTRA_DECK_ID, deckId)
            )
        }
    }

    override fun onResume() {
        super.onResume()
        load()
    }

    private fun load() {
        lifecycleScope.launch {
            val snapshot = withContext(Dispatchers.IO) {
                val deck = db.decks().byId(deckId)
                val questions = db.questions().forDeck(deckId)
                deck to questions
            }
            val (deck, questions) = snapshot
            if (deck == null) {
                finish()
                return@launch
            }
            binding.toolbar.title = deck.name
            binding.toolbar.subtitle = resources.getQuantityString(
                R.plurals.question_count, questions.size, questions.size
            )
            adapter.submitList(questions)

            val empty = questions.isEmpty()
            binding.empty.visibility = if (empty) View.VISIBLE else View.GONE
            binding.recycler.visibility = if (empty) View.GONE else View.VISIBLE
            binding.actions.visibility = if (empty) View.GONE else View.VISIBLE
            binding.actions.alpha = if (questions.isEmpty()) 0f else 1f
        }
    }

    private fun promptRename() {
        lifecycleScope.launch {
            val deck = withContext(Dispatchers.IO) { db.decks().byId(deckId) } ?: return@launch
            val dialog = DialogTextInputBinding.inflate(layoutInflater)
            dialog.input.setText(deck.name)
            MaterialAlertDialogBuilder(this@DeckActivity)
                .setTitle(R.string.rename_deck)
                .setView(dialog.root)
                .setNegativeButton(R.string.cancel, null)
                .setPositiveButton(R.string.save) { _, _ ->
                    val name = dialog.input.text?.toString()?.trim().orEmpty()
                    if (name.isEmpty()) {
                        toast(R.string.error_name_empty)
                    } else {
                        lifecycleScope.launch {
                            withContext(Dispatchers.IO) { db.decks().rename(deckId, name) }
                            load()
                        }
                    }
                }
                .show()
        }
    }

    private fun confirmDeleteDeck() {
        MaterialAlertDialogBuilder(this)
            .setTitle(R.string.delete_deck)
            .setMessage(R.string.delete_deck_confirm_body)
            .setNegativeButton(R.string.cancel, null)
            .setPositiveButton(R.string.delete) { _, _ ->
                lifecycleScope.launch {
                    withContext(Dispatchers.IO) { db.decks().delete(deckId) }
                    finish()
                }
            }
            .show()
    }

    private fun confirmDeleteQuestion(question: Question) {
        MaterialAlertDialogBuilder(this)
            .setTitle(R.string.delete_question)
            .setMessage(question.text)
            .setNegativeButton(R.string.cancel, null)
            .setPositiveButton(R.string.delete) { _, _ ->
                lifecycleScope.launch {
                    withContext(Dispatchers.IO) { db.questions().delete(question.id) }
                    load()
                }
            }
            .show()
    }

    private fun openEditor(question: Question?) {
        startActivity(
            Intent(this, QuestionEditorActivity::class.java)
                .putExtra(QuestionEditorActivity.EXTRA_DECK_ID, deckId)
                .putExtra(QuestionEditorActivity.EXTRA_QUESTION_ID, question?.id ?: -1L)
        )
    }

    private fun editQuestion(question: Question) = openEditor(question)

    private fun startExport() {
        startActivity(
            Intent(this, ExportActivity::class.java).putExtra(EXTRA_DECK_ID, deckId)
        )
    }

    private fun toast(resId: Int) = Toast.makeText(this, resId, Toast.LENGTH_SHORT).show()
}

class QuestionAdapter(
    private val onClick: (Question) -> Unit,
    private val onEdit: (Question) -> Unit,
    private val onDelete: (Question) -> Unit
) : ListAdapter<Question, QuestionAdapter.Holder>(QuestionDiff) {

    inner class Holder(val binding: ItemQuestionBinding) : RecyclerView.ViewHolder(binding.root)

    override fun onCreateViewHolder(parent: android.view.ViewGroup, viewType: Int): Holder {
        val binding = ItemQuestionBinding.inflate(
            android.view.LayoutInflater.from(parent.context), parent, false
        )
        return Holder(binding)
    }

    override fun onBindViewHolder(holder: Holder, position: Int) {
        val question = getItem(position)
        val b = holder.binding
        val res = b.root.resources

        b.text.text = question.text
        b.type.text = when (question.type) {
            QType.MCQ -> res.getString(R.string.type_mcq)
            QType.TRUE_FALSE -> res.getString(R.string.type_true_false)
            QType.SHORT -> res.getString(R.string.type_short)
        }
        b.preview.text = when (question.type) {
            QType.MCQ -> question.options.joinToString("  ·  ")
            QType.TRUE_FALSE -> res.getString(R.string.type_true_false)
            QType.SHORT -> question.answerText
        }
        b.preview.visibility = if (b.preview.text.isNullOrBlank()) View.GONE else View.VISIBLE

        b.root.setOnClickListener { onClick(question) }
        b.more.setOnClickListener { anchor ->
            PopupMenu(anchor.context, anchor).apply {
                inflate(R.menu.menu_item_question)
                setOnMenuItemClickListener { item ->
                    when (item.itemId) {
                        R.id.action_edit -> onEdit(question)
                        R.id.action_delete -> onDelete(question)
                        else -> return@setOnMenuItemClickListener false
                    }
                    true
                }
            }.show()
        }
    }
}

private object QuestionDiff : DiffUtil.ItemCallback<Question>() {
    override fun areItemsTheSame(a: Question, b: Question) = a.id == b.id
    override fun areContentsTheSame(a: Question, b: Question) = a == b
}
