package com.opaquer_app.opaquer

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import java.io.ByteArrayOutputStream

fun createThumbnail(
    bytes: ByteArray,
    maxSize: Int = 128,
    quality: Int = 80
): ByteArray {
    require(maxSize > 0)

    val options = BitmapFactory.Options().apply {
        inJustDecodeBounds = true
    }

    // Получаем размеры без загрузки пикселей
    BitmapFactory.decodeByteArray(bytes, 0, bytes.size, options)

    require(options.outWidth > 0 && options.outHeight > 0) {
        "Invalid image"
    }

    // Вычисляем коэффициент уменьшения
    var sampleSize = 1

    val largestDimension = maxOf(
        options.outWidth,
        options.outHeight
    )

    while (largestDimension / (sampleSize * 2) >= maxSize) {
        sampleSize *= 2
    }

    options.inSampleSize = sampleSize
    options.inJustDecodeBounds = false

    val bitmap = BitmapFactory.decodeByteArray(
        bytes, 0, bytes.size, options
    ) ?: throw IllegalArgumentException("Invalid image")

    val scale = minOf(
        maxSize.toFloat() / bitmap.width,
        maxSize.toFloat() / bitmap.height,
        1f
    )

    val thumbnail = Bitmap.createScaledBitmap(
        bitmap,
        (bitmap.width * scale).toInt().coerceAtLeast(1),
        (bitmap.height * scale).toInt().coerceAtLeast(1),
        true
    )

    return ByteArrayOutputStream().use { output ->
        thumbnail.compress(Bitmap.CompressFormat.JPEG, quality, output)
        output.toByteArray()
    }
}