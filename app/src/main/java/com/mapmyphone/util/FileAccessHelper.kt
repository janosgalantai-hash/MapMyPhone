package com.mapmyphone.util

import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.activity.result.ActivityResultLauncher
import androidx.documentfile.provider.DocumentFile
import java.io.InputStream

object FileAccessHelper {

    fun openDirectoryPicker(launcher: ActivityResultLauncher<Uri?>) {
        launcher.launch(null)
    }

    fun getUriPermission(context: Context, uri: Uri) {
        context.contentResolver.takePersistableUriPermission(
            uri,
            Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_GRANT_WRITE_URI_PERMISSION
        )
    }

    fun listFiles(context: Context, uri: Uri): List<DocumentFile> {
        return DocumentFile.fromTreeUri(context, uri)?.listFiles()?.toList() ?: emptyList()
    }

    fun readFile(context: Context, uri: Uri): InputStream? {
        return context.contentResolver.openInputStream(uri)
    }

    fun writeFile(context: Context, parentUri: Uri, name: String, data: InputStream) {
        val parent = DocumentFile.fromTreeUri(context, parentUri) ?: return
        val target = parent.findFile(name) ?: parent.createFile("application/octet-stream", name) ?: return
        context.contentResolver.openOutputStream(target.uri)?.use { data.copyTo(it) }
    }

    fun deleteFile(context: Context, uri: Uri): Boolean {
        return DocumentFile.fromSingleUri(context, uri)?.delete() ?: false
    }

    fun createDirectory(context: Context, parentUri: Uri, name: String): Uri? {
        return DocumentFile.fromTreeUri(context, parentUri)?.createDirectory(name)?.uri
    }
}
