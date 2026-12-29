package eu.kanade.tachiyomi.data.download

import android.graphics.Color
import android.graphics.Paint
import android.graphics.Typeface
import android.graphics.pdf.PdfDocument
import android.text.Layout
import android.text.StaticLayout
import android.text.TextPaint
import androidx.core.text.HtmlCompat
import com.hippo.unifile.UniFile
import eu.kanade.tachiyomi.util.lang.compareToCaseInsensitiveNaturalOrder

/**
 * Converts downloaded novel HTML files in a chapter directory into a paginated A4 PDF
 * using Android's native HtmlCompat + StaticLayout + PdfDocument (works safely on background threads).
 */
internal object NovelHtmlPdfConverter {

    private const val PAGE_WIDTH = 595 // A4 width in points (72 DPI)
    private const val PAGE_HEIGHT = 842 // A4 height in points (72 DPI)
    private const val MARGIN_HORIZONTAL = 48
    private const val MARGIN_TOP = 54
    private const val MARGIN_BOTTOM = 54

    fun convertDirectoryToPdf(
        tmpDir: UniFile,
        outputPdfFile: UniFile,
        chapterTitle: String?,
    ) {
        val htmlFiles = tmpDir.listFiles().orEmpty()
            .filter { file ->
                val name = file.name.orEmpty().lowercase()
                file.isFile && (name.endsWith(".html") || name.endsWith(".htm") || name.endsWith(".xhtml"))
            }
            .sortedWith { f1, f2 ->
                f1.name.orEmpty().compareToCaseInsensitiveNaturalOrder(f2.name.orEmpty())
            }

        if (htmlFiles.isEmpty()) return

        val combinedHtml = buildString {
            if (!chapterTitle.isNullOrBlank()) {
                append("<h2>")
                append(escapeHtml(chapterTitle))
                append("</h2><br/>")
            }
            htmlFiles.forEachIndexed { idx, file ->
                val raw = file.openInputStream().use { it.bufferedReader().readText() }
                if (idx > 0) append("<br/>")
                append(raw)
            }
        }

        val spanned = HtmlCompat.fromHtml(combinedHtml, HtmlCompat.FROM_HTML_MODE_LEGACY)

        val contentWidth = PAGE_WIDTH - (MARGIN_HORIZONTAL * 2)
        val contentHeight = PAGE_HEIGHT - MARGIN_TOP - MARGIN_BOTTOM

        val textPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#1A1A1A")
            textSize = 12f
            typeface = Typeface.SERIF
        }
        val footerPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.GRAY
            textSize = 9f
            textAlign = Paint.Align.CENTER
        }

        val fullLayout = StaticLayout.Builder
            .obtain(spanned, 0, spanned.length, textPaint, contentWidth)
            .setAlignment(Layout.Alignment.ALIGN_NORMAL)
            .setLineSpacing(4f, 1.25f)
            .setIncludePad(true)
            .build()

        val pdfDocument = PdfDocument()
        try {
            val totalLines = fullLayout.lineCount
            var startLine = 0
            var pageNumber = 1

            while (startLine < totalLines) {
                val pageTopY = fullLayout.getLineTop(startLine)
                var endLine = startLine
                while (endLine < totalLines) {
                    val lineBottom = fullLayout.getLineBottom(endLine) - pageTopY
                    if (lineBottom > contentHeight && endLine > startLine) {
                        break
                    }
                    endLine++
                }

                val sliceHeight = (fullLayout.getLineBottom(endLine - 1) - pageTopY)
                    .coerceAtMost(contentHeight)
                    .coerceAtLeast(1)

                val pageInfo = PdfDocument.PageInfo.Builder(PAGE_WIDTH, PAGE_HEIGHT, pageNumber).create()
                val page = pdfDocument.startPage(pageInfo)
                val canvas = page.canvas
                canvas.drawColor(Color.WHITE)

                canvas.save()
                canvas.translate(MARGIN_HORIZONTAL.toFloat(), MARGIN_TOP.toFloat())
                canvas.clipRect(0, 0, contentWidth, sliceHeight)
                canvas.translate(0f, -pageTopY.toFloat())
                fullLayout.draw(canvas)
                canvas.restore()

                canvas.drawText(
                    "- $pageNumber -",
                    PAGE_WIDTH / 2f,
                    (PAGE_HEIGHT - 24).toFloat(),
                    footerPaint,
                )

                pdfDocument.finishPage(page)
                startLine = endLine
                pageNumber++
            }

            outputPdfFile.openOutputStream().use { out ->
                pdfDocument.writeTo(out)
            }
        } finally {
            pdfDocument.close()
        }
    }

    private fun escapeHtml(text: String): String {
        return text
            .replace("&", "&amp;")
            .replace("<", "&lt;")
            .replace(">", "&gt;")
    }
}
