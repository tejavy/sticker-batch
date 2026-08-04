package com.tejaswi.stickerbatch.data

import android.content.Context
import android.net.Uri
import android.provider.DocumentsContract
import java.util.Locale

data class FolderImage(val displayName: String, val uri: Uri)

class FolderImageSource(private val context: Context) {
    fun read(treeUri: Uri): List<FolderImage> {
        val documentId = DocumentsContract.getTreeDocumentId(treeUri)
        val childrenUri = DocumentsContract.buildChildDocumentsUriUsingTree(treeUri, documentId)
        val projection = arrayOf(
            DocumentsContract.Document.COLUMN_DOCUMENT_ID,
            DocumentsContract.Document.COLUMN_DISPLAY_NAME,
            DocumentsContract.Document.COLUMN_MIME_TYPE
        )

        val images = buildList {
            context.contentResolver.query(childrenUri, projection, null, null, null)?.use { cursor ->
                val idColumn = cursor.getColumnIndexOrThrow(DocumentsContract.Document.COLUMN_DOCUMENT_ID)
                val nameColumn = cursor.getColumnIndexOrThrow(DocumentsContract.Document.COLUMN_DISPLAY_NAME)
                val mimeColumn = cursor.getColumnIndexOrThrow(DocumentsContract.Document.COLUMN_MIME_TYPE)
                while (cursor.moveToNext()) {
                    val mimeType = cursor.getString(mimeColumn)
                    if (!isSupportedImageMimeType(mimeType)) continue
                    val childId = cursor.getString(idColumn)
                    val name = cursor.getString(nameColumn) ?: childId
                    add(
                        FolderImage(
                            displayName = name,
                            uri = DocumentsContract.buildDocumentUriUsingTree(treeUri, childId)
                        )
                    )
                }
            } ?: error("This folder could not be opened")
        }

        return images.sortedWith(
            compareBy<FolderImage> { it.displayName.lowercase(Locale.ROOT) }
                .thenBy { it.displayName }
        )
    }

    companion object {
        fun isSupportedImageMimeType(mimeType: String?): Boolean =
            mimeType?.startsWith("image/", ignoreCase = true) == true
    }
}
