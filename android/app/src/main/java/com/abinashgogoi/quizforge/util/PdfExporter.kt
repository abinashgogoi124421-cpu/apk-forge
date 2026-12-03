package com.abinashgogoi.quizforge.util

import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Typeface
import android.graphics.pdf.PdfDocument
import android.text.Layout
import android.text.StaticLayout
import android.text.TextPaint
import com.abinashgogoi.quizforge.R
import com.abinashgogoi.quizforge.data.QType
import com.abinashgogoi.quizforge.data.Question
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.math.max

/**
 * Renders a question paper to PDF using only the platform (no third-party PDF
 * library). Text goes through [StaticLayout], so complex scripts, RTL text and
 * emoji are shaped and wrapped by the same engine the UI uses.
 */
class PdfExporter(private val context: Context) {

    data class Options(
        val title: String,
        val trueLabel: String,
        val falseLabel: String,
        val includeAnswerKey: Boolean = true,
        val shuffle: Boolean = false,
        val blankLines: Int = 2,
        val fileName: String = "question-paper"
    )

    // A4 at 72 points per inch.
    private val pageWidth = 595
    private val pageHeight = 842
    private val margin = 48f
    private val footerBand = 30f
    private val contentTop = margin
    private val contentBottom = pageHeight - margin - footerBand
    private val contentWidth = (pageWidth - margin * 2).toInt()

    private val titlePaint = TextPaint().apply {
        isAntiAlias = true
        textSize = 20f
        typeface = Typeface.create(Typeface.SERIF, Typeface.BOLD)
        color = Color.BLACK
    }
    private val metaPaint = TextPaint().apply {
        isAntiAlias = true
        textSize = 10f
        color = Color.rgb(90, 90, 90)
    }
    private val numberPaint = TextPaint().apply {
        isAntiAlias = true
        textSize = 12f
        typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        color = Color.BLACK
    }
    private val questionPaint = TextPaint().apply {
        isAntiAlias = true
        textSize = 12f
        color = Color.BLACK
    }
    private val optionPaint = TextPaint().apply {
        isAntiAlias = true
        textSize = 11f
        color = Color.rgb(40, 40, 40)
    }
    private val smallPaint = TextPaint().apply {
        isAntiAlias = true
        textSize = 9.5f
        color = Color.rgb(110, 110, 110)
    }
    private val rulePaint = Paint().apply {
        isAntiAlias = true
        color = Color.rgb(210, 210, 210)
        strokeWidth = 0.8f
    }
    private val paperPaint = Paint().apply { color = Color.WHITE }

    /** One drawable row; [height] is reserved on the page. */
    private class Item(val height: Float, val draw: (Canvas, Float) -> Unit)

    fun export(questions: List<Question>, options: Options): File {
        val ordered = if (options.shuffle) questions.shuffled() else questions

        val pages = ArrayList<MutableList<Item>>()
        var page = ArrayList<Item>()
        var used = 0f

        fun newPage() {
            if (page.isNotEmpty()) pages.add(page)
            page = ArrayList()
            used = 0f
        }

        fun add(item: Item) {
            if (used + item.height > contentBottom) newPage()
            page.add(item)
            used += item.height
        }

        // ---- header ---------------------------------------------------------
        add(textItem(layout(options.title, titlePaint, contentWidth), 0f))
        add(spaceItem(3f))
        val date = SimpleDateFormat("d MMM yyyy", Locale.getDefault()).format(Date())
        val meta = context.getString(R.string.pdf_meta, ordered.size, date)
        add(textItem(layout(meta, metaPaint, contentWidth), 0f))
        add(spaceItem(10f))
        add(Item(10f) { canvas, y -> canvas.drawLine(margin, y + 4f, pageWidth - margin, y + 4f, rulePaint) })

        // ---- questions ------------------------------------------------------
        ordered.forEachIndexed { index, q ->
            add(spaceItem(8f))
            add(numberedQuestion(index + 1, q.text))
            add(spaceItem(4f))

            when (q.type) {
                QType.MCQ -> q.options.forEachIndexed { i, option ->
                    add(indentedText("(${optionLetter(i)}) $option", optionPaint, 26f))
                }

                QType.TRUE_FALSE -> {
                    add(indentedText("(a) ${options.trueLabel}     (b) ${options.falseLabel}", optionPaint, 26f))
                }

                QType.SHORT -> {
                    repeat(options.blankLines.coerceIn(0, 6)) {
                        add(Item(22f) { canvas, y ->
                            canvas.drawLine(
                                margin + 26f, y + 18f,
                                pageWidth - margin, y + 18f, rulePaint
                            )
                        })
                    }
                }
            }
        }

        // ---- answer key -----------------------------------------------------
        if (options.includeAnswerKey && ordered.isNotEmpty()) {
            newPage()
            add(spaceItem(4f))
            add(textItem(layout(context.getString(R.string.pdf_answer_key), titlePaint, contentWidth), 0f))
            add(spaceItem(8f))
            ordered.forEachIndexed { index, q ->
                add(spaceItem(4f))
                add(numberedQuestion(index + 1, answerLine(q, options)))
                if (q.explanation.isNotBlank()) {
                    add(indentedText(q.explanation, smallPaint, 26f))
                }
            }
        }
        if (page.isNotEmpty()) pages.add(page)

        val doc = PdfDocument()
        pages.forEachIndexed { index, items ->
            val pageInfo = PdfDocument.PageInfo.Builder(pageWidth, pageHeight, index + 1).create()
            val pdfPage = doc.startPage(pageInfo)
            val canvas = pdfPage.canvas
            canvas.drawRect(0f, 0f, pageWidth.toFloat(), pageHeight.toFloat(), paperPaint)

            var cursor = contentTop
            items.forEach { item ->
                item.draw(canvas, cursor)
                cursor += item.height
            }

            val footer = context.getString(R.string.pdf_page_of, index + 1, pages.size)
            val footerLayout = layout(footer, smallPaint, contentWidth)
            canvas.save()
            canvas.translate(margin, pageHeight - margin - footerLayout.height + 4f)
            footerLayout.draw(canvas)
            canvas.restore()

            doc.finishPage(pdfPage)
        }

        val dir = File(context.cacheDir, "exports").apply { mkdirs() }
        val stamp = SimpleDateFormat("yyyyMMdd-HHmm", Locale.US).format(Date())
        val safe = options.fileName.replace(Regex("[^\\p{L}\\p{N}_-]+"), "-").trim('-').ifBlank { "quiz" }
        val file = File(dir, "$safe-$stamp.pdf")
        file.outputStream().use { doc.writeTo(it) }
        doc.close()
        return file
    }

    // ---- item builders ------------------------------------------------------

    private fun spaceItem(height: Float) = Item(height) { _, _ -> }

    private fun layout(text: String, paint: TextPaint, width: Int): StaticLayout =
        StaticLayout.Builder.obtain(text, 0, text.length, paint, max(width, 40))
            .setAlignment(Layout.Alignment.ALIGN_NORMAL)
            .setLineSpacing(0f, 1.18f)
            .setIncludePad(false)
            .setBreakStrategy(Layout.BREAK_STRATEGY_SIMPLE)
            .setHyphenationFrequency(Layout.HYPHENATION_FREQUENCY_NONE)
            .build()

    private fun textItem(layout: StaticLayout, x: Float) =
        Item(layout.height.toFloat()) { canvas, y ->
            canvas.save()
            canvas.translate(x, y)
            layout.draw(canvas)
            canvas.restore()
        }

    private fun indentedText(text: String, paint: TextPaint, indent: Float): Item =
        textItem(layout(text, paint, (contentWidth - indent).toInt()), indent)

    private fun numberedQuestion(number: Int, text: String): Item {
        val indent = 26f
        val body = layout(text, questionPaint, (contentWidth - indent).toInt())
        val height = max(body.height.toFloat(), -numberPaint.ascent() + numberPaint.descent())
        return Item(height) { canvas, y ->
            canvas.drawText("$number.", 0f, y - numberPaint.ascent(), numberPaint)
            canvas.save()
            canvas.translate(indent, y)
            body.draw(canvas)
            canvas.restore()
        }
    }

    private fun answerLine(q: Question, options: Options): String = when (q.type) {
        QType.MCQ -> {
            val letter = optionLetter(q.correctIndex)
            val text = q.options.getOrNull(q.correctIndex).orEmpty()
            "($letter) $text"
        }

        QType.TRUE_FALSE -> if (q.correctIndex == 0) options.trueLabel else options.falseLabel
        QType.SHORT -> q.answerText
    }

    private fun optionLetter(index: Int): Char = ('a' + index.coerceIn(0, 25))
}
