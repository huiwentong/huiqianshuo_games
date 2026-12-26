package dev.local.games.gbabypuzzle

import android.content.res.AssetManager
import android.graphics.BitmapFactory
import android.graphics.BitmapRegionDecoder
import android.graphics.Rect
import androidx.compose.runtime.*
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.LocalContext
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONArray
import kotlin.math.roundToInt

internal data class Book(
    val title: String, val file: String, val x: Double,
    val name: String, val artist: String, val author: String,
    val url: String, val original: String
)

internal fun AssetManager.books(): List<Book> {
    val data = JSONArray(open("babypuzzle/books.json").bufferedReader().use { it.readText() })
    return List(data.length()) {
        val b = data.getJSONObject(it)
        Book(b.getString("title"), b.getString("file"), b.getDouble("x"),
            b.getString("name"), b.getString("art"), b.getString("author"),
            b.getString("url"), b.getString("original"))
    }
}

internal fun sampleFor(size: Int, limit: Int): Int {
    require(limit > 0)
    var sample = 1
    while (size / sample > limit) sample *= 2
    return sample
}

// Decode only the square used by the desktop edition, including the off-centre penguin spread.
@Suppress("DEPRECATION")
private fun AssetManager.decode(book: Book, limit: Int): ImageBitmap =
    open("babypuzzle/art/" + book.file).use { stream ->
        val decoder = requireNotNull(BitmapRegionDecoder.newInstance(stream, false))
        try {
            val size = minOf(decoder.width, decoder.height)
            val left = ((decoder.width - size) * book.x).roundToInt()
            val options = BitmapFactory.Options().apply {
                inSampleSize = sampleFor(size, limit)
            }
            requireNotNull(decoder.decodeRegion(Rect(left, 0, left + size, size), options)).asImageBitmap()
        } finally {
            decoder.recycle()
        }
    }

@Composable
internal fun illustration(book: Book, limit: Int): ImageBitmap? {
    val assets = LocalContext.current.assets
    return key(book.file, limit) {
        produceState<ImageBitmap?>(null) {
            value = withContext(Dispatchers.IO) { assets.decode(book, limit) }
        }.value
    }
}
