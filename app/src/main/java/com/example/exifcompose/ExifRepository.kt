package com.example.exifcompose

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Matrix
import android.net.Uri
import android.os.Build
import android.provider.MediaStore
import androidx.exifinterface.media.ExifInterface
import java.io.IOException
import java.io.InputStream

data class ExifValues(
    val date: String?,
    val latitude: Double?,
    val longitude: Double?,
    val make: String?,
    val model: String?
)

object ExifRepository {

    private const val MAX_IMAGE_SIZE = 2048

    fun isWritable(context: Context, uri: Uri): Boolean =
        context.contentResolver.getType(uri) in setOf(
            "image/jpeg", "image/png", "image/webp"
        )

    fun readValues(context: Context, uri: Uri): ExifValues {
        val exif = ExifInterface(openForRead(context, uri))
        val coordinates = exif.latLong

        return ExifValues(
            date = exif.getAttribute(ExifInterface.TAG_DATETIME_ORIGINAL)
                ?: exif.getAttribute(ExifInterface.TAG_DATETIME),
            latitude = coordinates?.get(0),
            longitude = coordinates?.get(1),
            make = exif.getAttribute(ExifInterface.TAG_MAKE)?.takeIf { it.isNotBlank() },
            model = exif.getAttribute(ExifInterface.TAG_MODEL)?.takeIf { it.isNotBlank() }
        )
    }

    fun writeValues(context: Context, uri: Uri, old: ExifValues, new: ExifValues) {
        val file = context.contentResolver.openFileDescriptor(uri, "rw")
            ?: throw IOException("Не удалось открыть файл для записи")

        file.use {
            val exif = ExifInterface(it.fileDescriptor)

            if (new.date != old.date) {
                exif.setAttribute(ExifInterface.TAG_DATETIME_ORIGINAL, new.date)
                exif.setAttribute(ExifInterface.TAG_DATETIME, new.date)
                exif.setAttribute(ExifInterface.TAG_DATETIME_DIGITIZED, new.date)
            }

            if (new.latitude != old.latitude || new.longitude != old.longitude) {
                if (new.latitude != null && new.longitude != null) {
                    exif.setLatLong(new.latitude, new.longitude)
                } else {
                    listOf(
                        ExifInterface.TAG_GPS_LATITUDE,
                        ExifInterface.TAG_GPS_LATITUDE_REF,
                        ExifInterface.TAG_GPS_LONGITUDE,
                        ExifInterface.TAG_GPS_LONGITUDE_REF
                    ).forEach { exif.setAttribute(it, null) }
                }
            }

            if (new.make != old.make) exif.setAttribute(ExifInterface.TAG_MAKE, new.make)
            if (new.model != old.model) exif.setAttribute(ExifInterface.TAG_MODEL, new.model)

            exif.saveAttributes()
        }
    }

    fun loadBitmap(context: Context, uri: Uri): Bitmap? {
        val resolver = context.contentResolver
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }

        resolver.openInputStream(uri)?.use {
            BitmapFactory.decodeStream(it, null, bounds)
        }

        var sampleSize = 1
        while (
            bounds.outWidth / sampleSize > MAX_IMAGE_SIZE ||
            bounds.outHeight / sampleSize > MAX_IMAGE_SIZE
        ) {
            sampleSize *= 2
        }

        val bitmap = resolver.openInputStream(uri)?.use {
            BitmapFactory.decodeStream(
                it, null,
                BitmapFactory.Options().apply { inSampleSize = sampleSize }
            )
        } ?: return null

        val orientation = ExifInterface(openForRead(context, uri))
            .getAttributeInt(ExifInterface.TAG_ORIENTATION, ExifInterface.ORIENTATION_NORMAL)

        val matrix = Matrix()
        when (orientation) {
            ExifInterface.ORIENTATION_ROTATE_90 -> matrix.postRotate(90f)
            ExifInterface.ORIENTATION_ROTATE_180 -> matrix.postRotate(180f)
            ExifInterface.ORIENTATION_ROTATE_270 -> matrix.postRotate(270f)
            ExifInterface.ORIENTATION_FLIP_HORIZONTAL -> matrix.postScale(-1f, 1f)
            ExifInterface.ORIENTATION_FLIP_VERTICAL -> matrix.postScale(1f, -1f)
            else -> return bitmap
        }

        return Bitmap.createBitmap(bitmap, 0, 0, bitmap.width, bitmap.height, matrix, true)
    }


    private fun openForRead(context: Context, uri: Uri): InputStream {
        val resolver = context.contentResolver

        if (Build.VERSION.SDK_INT >= 29 && uri.authority == MediaStore.AUTHORITY) {
            try {
                resolver.openInputStream(MediaStore.setRequireOriginal(uri))?.let {
                    return it
                }
            } catch (_: Exception) {

            }
        }

        return resolver.openInputStream(uri)
            ?: throw IOException("Не удалось открыть файл")
    }
}