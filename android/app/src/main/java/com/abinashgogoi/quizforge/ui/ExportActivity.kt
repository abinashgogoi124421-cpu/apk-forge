package com.abinashgogoi.quizforge.ui

import android.os.Bundle
import android.view.View
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity
import androidx.lifecycle.lifecycleScope
import com.abinashgogoi.quizforge.R
import com.abinashgogoi.quizforge.data.AppDatabase
import com.abinashgogoi.quizforge.databinding.ActivityExportBinding
import com.abinashgogoi.quizforge.util.PdfExporter
import com.abinashgogoi.quizforge.util.Sharing
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

class ExportActivity : AppCompatActivity() {

    private lateinit var binding: ActivityExportBinding
    private val db by lazy { AppDatabase.get(this) }
    private val deckId by lazy { intent.getLongExtra(DeckActivity.EXTRA_DECK_ID, -1L) }
    private var deckName: String = ""

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        binding = ActivityExportBinding.inflate(layoutInflater)
        setContentView(binding.root)

        binding.toolbar.setNavigationIcon(R.drawable.ic_back)
        binding.toolbar.setNavigationOnClickListener { finish() }
        binding.toolbar.title = getString(R.string.export_title)

        binding.generate.setOnClickListener { generate() }

        lifecycleScope.launch {
            val deck = withContext(Dispatchers.IO) { db.decks().byId(deckId) }
            if (deck == null) {
                finish()
                return@launch
            }
            deckName = deck.name
            if (binding.titleInput.text.isNullOrBlank()) binding.titleInput.setText(deck.name)
        }
    }

    private fun generate() {
        val title = binding.titleInput.text?.toString()?.trim().orEmpty()
            .ifBlank { deckName.ifBlank { getString(R.string.app_name) } }

        val options = PdfExporter.Options(
            title = title,
            trueLabel = getString(R.string.true_label),
            falseLabel = getString(R.string.false_label),
            includeAnswerKey = binding.cbAnswerKey.isChecked,
            shuffle = binding.cbShuffle.isChecked,
            fileName = title
        )

        setBusy(true)
        lifecycleScope.launch {
            val outcome = runCatching {
                withContext(Dispatchers.IO) {
                    val questions = db.questions().forDeck(deckId)
                    if (questions.isEmpty()) throw IllegalStateException("empty deck")
                    PdfExporter(this@ExportActivity).export(questions, options)
                }
            }
            setBusy(false)

            outcome
                .onSuccess { file ->
                    binding.result.text = getString(R.string.export_ready, file.name)
                    binding.result.visibility = View.VISIBLE
                    Sharing.share(
                        this@ExportActivity,
                        file,
                        "application/pdf",
                        getString(R.string.export_share_title)
                    )
                }
                .onFailure {
                    Toast.makeText(
                        this@ExportActivity,
                        R.string.export_failed,
                        Toast.LENGTH_LONG
                    ).show()
                }
        }
    }

    private fun setBusy(busy: Boolean) {
        binding.progress.visibility = if (busy) View.VISIBLE else View.GONE
        binding.generate.isEnabled = !busy
    }
}
