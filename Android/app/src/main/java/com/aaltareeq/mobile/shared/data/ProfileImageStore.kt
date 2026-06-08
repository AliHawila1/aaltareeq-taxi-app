package com.aaltareeq.mobile.shared.data

import android.content.Context
import android.net.Uri
import java.io.File

object ProfileImageStore {
    private const val DIRECTORY_NAME = "profile_images"

    fun imageUri(context: Context, userId: String): Uri? {
        val file = imageFile(context, userId)
        return if (file.exists()) Uri.fromFile(file) else null
    }

    fun save(context: Context, userId: String, source: Uri): Uri {
        val destination = imageFile(context, userId)
        destination.parentFile?.mkdirs()

        context.contentResolver.openInputStream(source).use { input ->
            requireNotNull(input) { "Unable to open selected image." }
            destination.outputStream().use { output ->
                input.copyTo(output)
            }
        }

        return Uri.fromFile(destination)
    }

    private fun imageFile(context: Context, userId: String): File {
        return File(File(context.filesDir, DIRECTORY_NAME), "$userId.jpg")
    }
}
