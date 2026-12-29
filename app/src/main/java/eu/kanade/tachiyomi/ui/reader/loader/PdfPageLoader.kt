package eu.kanade.tachiyomi.ui.reader.loader

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.pdf.PdfRenderer
import android.os.ParcelFileDescriptor
import com.hippo.unifile.UniFile
import eu.kanade.tachiyomi.source.model.Page
import eu.kanade.tachiyomi.ui.reader.model.ReaderPage
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream

/**
 * Loader used to read downloaded chapters saved as .pdf files using Android's built-in PdfRenderer.
 */
internal class PdfPageLoader(
    context: Context,
    file: UniFile,
) : PageLoader() {

    private val pfd: ParcelFileDescriptor =
        context.contentResolver.openFileDescriptor(file.uri, "r")
            ?: throw IllegalStateException("Unable to open PDF file: ${file.uri}")

    private val renderer: PdfRenderer = PdfRenderer(pfd)
    private val renderLock = Any()

    override var isLocal: Boolean = true

    override suspend fun getPages(): List<ReaderPage> {
        val count = synchronized(renderLock) { renderer.pageCount }
        return (0 until count).map { index ->
            ReaderPage(index).apply {
                stream = { renderPageToStream(index) }
                status = Page.State.Ready
            }
        }
    }

    private fun renderPageToStream(pageIndex: Int): ByteArrayInputStream {
        val bytes = synchronized(renderLock) {
            check(!isRecycled) { "PdfPageLoader has been recycled" }
            renderer.openPage(pageIndex).use { page ->
                val width = page.width.coerceAtLeast(1)
                val height = page.height.coerceAtLeast(1)
                val bitmap = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
                try {
                    Canvas(bitmap).drawColor(Color.WHITE)
                    page.render(bitmap, null, null, PdfRenderer.Page.RENDER_MODE_FOR_DISPLAY)
                    ByteArrayOutputStream().use { out ->
                        bitmap.compress(Bitmap.CompressFormat.JPEG, 92, out)
                        out.toByteArray()
                    }
                } finally {
                    bitmap.recycle()
                }
            }
        }
        return ByteArrayInputStream(bytes)
    }

    override suspend fun loadPage(page: ReaderPage) {
        check(!isRecycled)
    }

    override fun recycle() {
        super.recycle()
        synchronized(renderLock) {
            runCatching { renderer.close() }
            runCatching { pfd.close() }
        }
    }
}
