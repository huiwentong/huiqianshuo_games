package dev.local.games.gsmartdraw

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import java.io.File
import java.io.FileOutputStream
import java.io.IOException
import java.nio.file.Files
import java.nio.file.StandardCopyOption
import java.util.concurrent.Executors
import java.util.concurrent.Future

/** Paper replaces the page on each edit. Completed bitmaps are never mutated by later strokes. */
internal class Draft(directory: File) {
    private val file = File(directory, "smartdraw_draft_v1.png")
    private val next = File(directory, "smartdraw_draft_v1.tmp")
    private val writer = Executors.newSingleThreadExecutor()
    private var pending: Future<Boolean>? = null
    private var submitted: Bitmap? = null

    fun load(): Bitmap? = try {
        file.inputStream().use { BitmapFactory.decodeStream(it) }?.also { submitted = it }
    } catch (_: IOException) { null }

    fun submit(page: Bitmap) {
        if (page === submitted && pending?.let { !it.isDone || it.get() } != false) return
        submitted = page
        pending = writer.submit<Boolean> {
            try {
                FileOutputStream(next).use { stream ->
                    if (!page.compress(Bitmap.CompressFormat.PNG, 100, stream)) throw IOException()
                    stream.fd.sync()
                }
                // Same private directory: interrupted writes leave the previous draft intact.
                Files.move(next.toPath(), file.toPath(),
                    StandardCopyOption.ATOMIC_MOVE, StandardCopyOption.REPLACE_EXISTING)
                true
            } catch (_: Exception) { false }
        }
    }

    fun flush(page: Bitmap): Boolean {
        submit(page)
        return pending?.get() != false
    }

    fun close() = writer.shutdown()
}
