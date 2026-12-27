package dev.local.games.gskyfighter

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Rect
import android.graphics.RectF
import kotlin.math.abs
import kotlin.math.sin

/** Frames are sampled directly from the original transparent sprite sheets. */
private class Sheet(val bitmap: Bitmap, columns: Int, rows: Int) {
    val frames = Array(columns * rows) { i ->
        val x = i % columns
        val y = i / columns
        Rect(x * bitmap.width / columns, y * bitmap.height / rows,
            (x + 1) * bitmap.width / columns, (y + 1) * bitmap.height / rows)
    }
}

internal class Aircraft(plane: Bitmap, combo: Bitmap, banks: Array<Bitmap>,
                        boost: Bitmap, chute: Bitmap) {
    private val level = arrayOf(Sheet(plane,2,2), Sheet(combo,2,2))
    private val rolls = banks.map { Sheet(it,4,3) }
    private val flames = Sheet(boost,3,2)
    private val brake = Sheet(chute,3,2)
    private val paint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG)
    private val rect = RectF()

    fun hangar(canvas: Canvas, x: Float, y: Float) {
        rect.set(x-69f,y-69f,x+69f,y+69f)
        canvas.drawBitmap(level[0].bitmap, level[0].frames[0], rect, paint)
    }

    fun fly(canvas: Canvas, f: Flight) {
        val motion = f.maneuver
        val bank = motion.bank
        val tile = f.planeTile
        canvas.save()
        canvas.translate(f.plane.x, f.plane.y)
        if (bank < 0) canvas.scale(-1f,1f)
        val pose = abs(bank)

        // Rotate only the attachments to follow the tail of the painted 3D poses.
        canvas.save()
        canvas.rotate(2.6f * pose)
        if (motion.thrust > 0f) {
            val length = 14f + 24f * motion.thrust
            val width = length * .30f
            for (side in -1..1 step 2) {
                val x = side * (6.4f - pose * .12f)
                val index = (f.tick / 2 + side + 1) % flames.frames.size
                rect.set(x-width, 10f, x+width, 10f+length)
                canvas.drawBitmap(flames.bitmap, flames.frames[index], rect, paint)
            }
        } else if (motion.braking) {
            canvas.rotate(5f * sin(f.tick * .22f), 0f, 17f)
            rect.set(-17f,13.5f,17f,47.5f)
            canvas.drawBitmap(brake.bitmap, brake.frames[motion.canopyFrame(f.tick)], rect, paint)
        }
        canvas.restore()

        val sheet: Sheet
        val index: Int
        if (pose == 0) {
            sheet = level[tile / 4]
            index = tile % 4
            rect.set(-26f,-26f,26f,26f)
        } else {
            sheet = rolls[tile]
            index = pose - 1
            // Keep the cockpit over the collision center as the raised wing foreshortens.
            val x = -.45f * pose
            val y = (if (tile < 3 || tile == 4) 1.1f else -.3f) - pose * .09f
            rect.set(x-25f, y-25f, x+25f, y+25f)
        }
        canvas.drawBitmap(sheet.bitmap,sheet.frames[index],rect,paint)
        canvas.restore()
    }
}
