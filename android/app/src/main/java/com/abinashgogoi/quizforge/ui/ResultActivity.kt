package com.abinashgogoi.quizforge.ui

import android.content.Context
import android.content.Intent
import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import androidx.appcompat.app.AppCompatActivity
import androidx.core.content.ContextCompat
import androidx.lifecycle.lifecycleScope
import androidx.recyclerview.widget.DiffUtil
import androidx.recyclerview.widget.LinearLayoutManager
import androidx.recyclerview.widget.ListAdapter
import androidx.recyclerview.widget.RecyclerView
import com.abinashgogoi.quizforge.R
import com.abinashgogoi.quizforge.data.AppDatabase
import com.abinashgogoi.quizforge.data.AttemptAnswer
import com.abinashgogoi.quizforge.databinding.ActivityQuizResultBinding
import com.abinashgogoi.quizforge.databinding.ItemReviewBinding
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

class ResultActivity : AppCompatActivity() {

    companion object {
        const val EXTRA_ATTEMPT_ID = "attempt_id"
        const val EXTRA_DECK_ID = "deck_id"

        fun intent(context: Context, attemptId: Long, deckId: Long): Intent =
            Intent(context, ResultActivity::class.java)
                .putExtra(EXTRA_ATTEMPT_ID, attemptId)
                .putExtra(EXTRA_DECK_ID, deckId)
    }

    private lateinit var binding: ActivityQuizResultBinding
    private val db by lazy { AppDatabase.get(this) }
    private val attemptId by lazy { intent.getLongExtra(EXTRA_ATTEMPT_ID, -1L) }
    private val deckId by lazy { intent.getLongExtra(EXTRA_DECK_ID, -1L) }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        binding = ActivityQuizResultBinding.inflate(layoutInflater)
        setContentView(binding.root)

        binding.toolbar.setNavigationIcon(R.drawable.ic_back)
        binding.toolbar.setNavigationOnClickListener { finish() }

        binding.review.layoutManager = LinearLayoutManager(this)

        binding.btnRetry.setOnClickListener {
            startActivity(
                Intent(this, QuizActivity::class.java)
                    .putExtra(DeckActivity.EXTRA_DECK_ID, deckId)
            )
            finish()
        }
        binding.btnDone.setOnClickListener { finish() }

        load()
    }

    private fun load() {
        lifecycleScope.launch {
            val data = withContext(Dispatchers.IO) {
                db.attempts().byId(attemptId) to db.attempts().answers(attemptId)
            }
            val attempt = data.first
            if (attempt == null) {
                finish()
                return@launch
            }
            binding.toolbar.title = attempt.deckName

            val percent = if (attempt.total > 0) attempt.score * 100 / attempt.total else 0
            binding.score.text = getString(R.string.result_score, attempt.score, attempt.total)
            binding.percent.text = getString(R.string.result_percent, percent)
            binding.percent.setTextColor(
                ContextCompat.getColor(
                    this@ResultActivity,
                    when {
                        percent >= 80 -> R.color.grade_good
                        percent >= 50 -> R.color.grade_mid
                        else -> R.color.grade_bad
                    }
                )
            )
            binding.review.adapter = ReviewAdapter(data.second)
            binding.review.visibility = if (data.second.isEmpty()) View.GONE else View.VISIBLE
        }
    }
}

class ReviewAdapter(private val items: List<AttemptAnswer>) :
    ListAdapter<AttemptAnswer, ReviewAdapter.Holder>(ReviewDiff) {

    class Holder(val binding: ItemReviewBinding) : RecyclerView.ViewHolder(binding.root)

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): Holder =
        Holder(ItemReviewBinding.inflate(LayoutInflater.from(parent.context), parent, false))

    override fun onBindViewHolder(holder: Holder, position: Int) {
        val item = getItem(position)
        val b = holder.binding

        b.marker.text = if (item.isCorrect) "✓" else "✗"
        b.marker.setTextColor(
            ContextCompat.getColor(
                b.root.context,
                if (item.isCorrect) R.color.grade_good else R.color.grade_bad
            )
        )
        b.question.text = item.questionText
        b.given.text = b.root.context.getString(R.string.result_your_answer, item.given)
        b.correct.text = b.root.context.getString(R.string.result_correct_answer, item.correct)
        b.correct.visibility = if (item.isCorrect) View.GONE else View.VISIBLE
    }

    init {
        submitList(items)
    }
}

private object ReviewDiff : DiffUtil.ItemCallback<AttemptAnswer>() {
    override fun areItemsTheSame(a: AttemptAnswer, b: AttemptAnswer) = a.id == b.id
    override fun areContentsTheSame(a: AttemptAnswer, b: AttemptAnswer) = a == b
}
