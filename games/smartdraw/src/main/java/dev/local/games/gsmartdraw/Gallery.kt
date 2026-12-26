package dev.local.games.gsmartdraw

import android.content.ContentValues
import android.content.Context
import android.graphics.Bitmap
import android.media.MediaScannerConnection
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import java.io.File

@Suppress("DEPRECATION")
fun exportDrawing(context: Context, bitmap: Bitmap) {
    val name = "SmartDraw_${System.currentTimeMillis()}.png"
    if (Build.VERSION.SDK_INT < 29) {
        val dir = File(Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_PICTURES), "SmartDraw")
        check(dir.isDirectory || dir.mkdirs())
        val file = File(dir,name)
        check(file.createNewFile())
        try {
            file.outputStream().use { check(bitmap.compress(Bitmap.CompressFormat.PNG,100,it)) }
            MediaScannerConnection.scanFile(context,arrayOf(file.path),arrayOf("image/png"),null)
        } catch (e: Exception) {
            file.delete()
            throw e
        }
        return
    }
    val resolver = context.contentResolver
    val values = ContentValues().apply {
        put(MediaStore.Images.Media.DISPLAY_NAME,name)
        put(MediaStore.Images.Media.MIME_TYPE,"image/png")
        put(MediaStore.Images.Media.RELATIVE_PATH,"Pictures/SmartDraw")
        put(MediaStore.Images.Media.IS_PENDING,1)
    }
    val uri = checkNotNull(resolver.insert(MediaStore.Images.Media.EXTERNAL_CONTENT_URI,values))
    try {
        checkNotNull(resolver.openOutputStream(uri)).use {
            check(bitmap.compress(Bitmap.CompressFormat.PNG,100,it))
        }
        values.clear()
        values.put(MediaStore.Images.Media.IS_PENDING,0)
        check(resolver.update(uri,values,null,null) == 1)
    } catch (e: Exception) {
        resolver.delete(uri,null,null)
        throw e
    }
}
