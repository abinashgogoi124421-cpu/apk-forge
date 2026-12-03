package com.abinashgogoi.quizforge.ui

import android.content.Intent
import android.net.Uri
import android.os.Bundle
import android.view.View
import android.widget.PopupMenu
import android.widget.Toast
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AppCompatActivity
import androidx.lifecycle.lifecycleScope
import androidx.recyclerview.widget.DiffUtil
import androidx.recyclerview.widget.LinearLayoutManager
import androidx.recyclerview.widget.ListAdapter
import androidx.recyclerview.widget.RecyclerView
import com.abinashgogoi.quizforge.R
import com.abinashgogoi.quizforge.data.AppDatabase
import com.abinashgogoi.quizforge.data.Deck
import com.abinashgogoi.quizforge.data.DeckSummary
import com.abinashgogoi.quizforge.data.Seed
import com.abinashgogoi.quizforge.databinding.ActivityMainBinding
import com.abinashgogoi.quizforge.databinding.DialogTextInputBinding
import com.abinashgogoi.quizforge.databinding.ItemDeckBinding
import com.abinashgogoi.quizforge.util.Backup
import com.abinashgogoi.quizforge.util.Sharing
import com.google.android.material.dialog.MaterialAlertDialogBuilder
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

class MainActivity : AppCompatActivity() {

    private lateinit var binding: ActivityMainBinding
    private lateinit var adapter: DeckAdapter
    private val db by lazy { AppDatabase.get(this) }

    private val openDocument =
        registerForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
            uri?.let { restore(it) }
        }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        binding = ActivityMainBinding.inflate(layoutInflater)
        setContentView(binding.root)

        adapter = DeckAdapter(
            onOpen = { openDeck(it) },
            onRename = { promptRename(it) },
            onDelete = { confirmDelete(it) }
        )
        binding.recycler.layoutManager = LinearLayoutManager(this)
        binding.recycler.adapter = adapter

        binding.toolbar.inflateMenu(R.menu.menu_main)
        binding.toolbar.setOnMenuItemClickListener { item ->
            when (item.itemId) {
                R.id.action_backup -> backup()
                R.id.action_restore -> openDocument.launch(arrayOf("application/json", "text/plain", "*/*"))
                R.id.action_about -> showAbout()
                else -> return@setOnMenuItemClickListener false
            }
            true
        }

        binding.fab.setOnClickListener { promptNewDeck() }
    }

    override fun onResume() {
        super.onResume()
        load()
    }

    private fun load() {
        lifecycleScope.launch {
            val snapshot = withContext(Dispatchers.IO) {
                Seed.ensureSeeded(db)
                Triple(db.decks().summaries(), db.attempts().count(), db.questions().all().size)
            }
            val (decks, quizzes, questions) = snapshot
            adapter.submitList(decks)
            binding.toolbar.subtitle =
                getString(R.string.stats_line, decks.size, questions, quizzes)

            val empty = decks.isEmpty()
            binding.empty.visibility = if (empty) View.VISIBLE else View.GONE
            binding.recycler.visibility = if (empty) View.GONE else View.VISIBLE
        }
    }

    private fun openDeck(summary: DeckSummary) {
        startActivity(
            Intent(this, DeckActivity::class.java)
                .putExtra(DeckActivity.EXTRA_DECK_ID, summary.id)
        )
    }

    private fun promptNewDeck() {
        val dialog = DialogTextInputBinding.inflate(layoutInflater)
        MaterialAlertDialogBuilder(this)
            .setTitle(R.string.new_deck)
            .setView(dialog.root)
            .setNegativeButton(R.string.cancel, null)
            .setPositiveButton(R.string.create) { _, _ ->
                val name = dialog.input.text?.toString()?.trim().orEmpty()
                if (name.isEmpty()) {
                    toast(R.string.error_name_empty)
                } else {
                    lifecycleScope.launch {
                        withContext(Dispatchers.IO) { db.decks().insert(Deck(name = name)) }
                        load()
                    }
                }
            }
            .show()
    }

    private fun promptRename(summary: DeckSummary) {
        val dialog = DialogTextInputBinding.inflate(layoutInflater)
        dialog.input.setText(summary.name)
        MaterialAlertDialogBuilder(this)
            .setTitle(R.string.rename_deck)
            .setView(dialog.root)
            .setNegativeButton(R.string.cancel, null)
            .setPositiveButton(R.string.save) { _, _ ->
                val name = dialog.input.text?.toString()?.trim().orEmpty()
                if (name.isEmpty()) {
                    toast(R.string.error_name_empty)
                } else {
                    lifecycleScope.launch {
                        withContext(Dispatchers.IO) { db.decks().rename(summary.id, name) }
                        load()
                    }
                }
            }
            .show()
    }

    private fun confirmDelete(summary: DeckSummary) {
        MaterialAlertDialogBuilder(this)
            .setTitle(R.string.delete_deck)
            .setMessage(getString(R.string.delete_deck_confirm, summary.name))
            .setNegativeButton(R.string.cancel, null)
            .setPositiveButton(R.string.delete) { _, _ ->
                lifecycleScope.launch {
                    withContext(Dispatchers.IO) { db.decks().delete(summary.id) }
                    load()
                }
            }
            .show()
    }

    private fun backup() {
        lifecycleScope.launch {
            val file = withContext(Dispatchers.IO) { Backup.writeToFile(this@MainActivity, db) }
            Sharing.share(
                this@MainActivity,
                file,
                "application/json",
                getString(R.string.backup_share_title)
            )
        }
    }

    private fun restore(uri: Uri) {
        lifecycleScope.launch {
            val outcome = runCatching {
                withContext(Dispatchers.IO) {
                    val text = contentResolver.openInputStream(uri)
                        ?.bufferedReader(Charsets.UTF_8)
                        ?.use { it.readText() }
                        ?: throw IllegalArgumentException("empty file")
                    Backup.importJson(db, text)
                }
            }
            outcome
                .onSuccess {
                    toast(getString(R.string.restore_done, it.decks, it.questions))
                    load()
                }
                .onFailure { toast(R.string.restore_error) }
        }
    }

    private fun showAbout() {
        val version = packageManager.getPackageInfo(packageName, 0).versionName ?: "?"
        MaterialAlertDialogBuilder(this)
            .setTitle(R.string.about_title)
            .setMessage(getString(R.string.about_body, version))
            .setPositiveButton(R.string.close, null)
            .show()
    }

    private fun toast(resId: Int) = Toast.makeText(this, resId, Toast.LENGTH_SHORT).show()
    private fun toast(text: String) = Toast.makeText(this, text, Toast.LENGTH_SHORT).show()
}

class DeckAdapter(
    private val onOpen: (DeckSummary) -> Unit,
    private val onRename: (DeckSummary) -> Unit,
    private val onDelete: (DeckSummary) -> Unit
) : ListAdapter<DeckSummary, DeckAdapter.Holder>(DeckDiff) {

    inner class Holder(val binding: ItemDeckBinding) : RecyclerView.ViewHolder(binding.root)

    override fun onCreateViewHolder(parent: android.view.ViewGroup, viewType: Int): Holder {
        val binding = ItemDeckBinding.inflate(
            android.view.LayoutInflater.from(parent.context), parent, false
        )
        return Holder(binding)
    }

    override fun onBindViewHolder(holder: Holder, position: Int) {
        val deck = getItem(position)
        val b = holder.binding
        b.name.text = deck.name
        b.description.text = deck.description
        b.description.visibility = if (deck.description.isBlank()) View.GONE else View.VISIBLE
        b.count.text = b.root.context.resources.getQuantityString(
            R.plurals.question_count, deck.questionCount, deck.questionCount
        )

        b.root.setOnClickListener { onOpen(deck) }
        b.more.setOnClickListener { anchor ->
            PopupMenu(anchor.context, anchor).apply {
                inflate(R.menu.menu_item_deck)
                setOnMenuItemClickListener { item ->
                    when (item.itemId) {
                        R.id.action_rename -> onRename(deck)
                        R.id.action_delete -> onDelete(deck)
                        else -> return@setOnMenuItemClickListener false
                    }
                    true
                }
            }.show()
        }
    }
}

private object DeckDiff : DiffUtil.ItemCallback<DeckSummary>() {
    override fun areItemsTheSame(a: DeckSummary, b: DeckSummary) = a.id == b.id
    override fun areContentsTheSame(a: DeckSummary, b: DeckSummary) = a == b
}
