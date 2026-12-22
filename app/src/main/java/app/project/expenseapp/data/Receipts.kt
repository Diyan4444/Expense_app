/*
 * Copyright 2026 Diyan Shah
 *
 * Licensed under the Apache License, Version 2.0 (the "License");
 * you may not use this file except in compliance with the License.
 * You may obtain a copy of the License at
 *
 *     http://www.apache.org/licenses/LICENSE-2.0
 *
 * Unless required by applicable law or agreed to in writing, software
 * distributed under the License is distributed on an "AS IS" BASIS,
 * WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied.
 * See the License for the specific language governing permissions and
 * limitations under the License.
 */

package app.project.expenseapp.data

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import androidx.core.content.FileProvider
import java.io.File
import java.util.UUID
import androidx.core.graphics.scale

/**
 * Receipt photos, stored in the app's private folder on this phone (no cloud, no cost).
 * Photos are shrunk to at most [MAX_SIDE] px and saved as JPEG, so each is a few hundred KB.
 */
object Receipts {
    private const val MAX_SIDE = 1600
    private const val DIR = "receipts"
    private const val CAMERA_DIR = "camera"

    private fun dir(context: Context) = File(context.filesDir, DIR).apply { mkdirs() }

    /** The saved photo for [name], or null if it is missing. */
    fun file(context: Context, name: String?): File? =
        name?.takeIf { it.isNotBlank() }?.let { File(dir(context), it) }?.takeIf { it.isFile }

    /** A fresh content:// address the camera app can write a photo to. */
    fun cameraTarget(context: Context): Uri {
        val folder = File(context.cacheDir, CAMERA_DIR).apply { mkdirs() }
        val file = File(folder, "shot.jpg")
        return FileProvider.getUriForFile(context, context.packageName + ".files", file)
    }

    /**
     * Copies the photo at [source] into private storage, shrunk and compressed.
     * Returns the new file name, or null if it couldn't be read. Call off the main thread.
     */
    fun save(context: Context, source: Uri): String? = runCatching {
        val resolver = context.contentResolver
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        resolver.openInputStream(source)?.use { BitmapFactory.decodeStream(it, null, bounds) }
        if (bounds.outWidth <= 0 || bounds.outHeight <= 0) return null
        var sample = 1
        while (maxOf(bounds.outWidth, bounds.outHeight) / (sample * 2) >= MAX_SIDE) sample *= 2
        val decoded = resolver.openInputStream(source)?.use {
            BitmapFactory.decodeStream(it, null, BitmapFactory.Options().apply { inSampleSize = sample })
        } ?: return null
        val scale = MAX_SIDE.toFloat() / maxOf(decoded.width, decoded.height)
        val bitmap = if (scale < 1f) {
            decoded.scale((decoded.width * scale).toInt(), (decoded.height * scale).toInt())
        } else decoded
        val name = UUID.randomUUID().toString().replace("-", "") + ".jpg"
        File(dir(context), name).outputStream().use { bitmap.compress(Bitmap.CompressFormat.JPEG, 85, it) }
        name
    }.getOrNull()

    /** Small version for thumbnails. Call off the main thread. */
    fun thumbnail(context: Context, name: String?, side: Int = 480): Bitmap? = runCatching {
        val f = file(context, name) ?: return null
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeFile(f.path, bounds)
        var sample = 1
        while (maxOf(bounds.outWidth, bounds.outHeight) / (sample * 2) >= side) sample *= 2
        BitmapFactory.decodeFile(f.path, BitmapFactory.Options().apply { inSampleSize = sample })
    }.getOrNull()

    fun delete(context: Context, name: String?) {
        file(context, name)?.delete()
    }
}
