package com.shreejewellers.app.ui.components

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Rect
import android.graphics.pdf.PdfRenderer
import android.net.Uri
import android.os.ParcelFileDescriptor
import android.provider.OpenableColumns
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import com.shreejewellers.app.data.repository.AppRepository
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.InputStream
import java.util.UUID

@Composable
fun RecordAttachmentsDialog(
    title: String,
    customerId: Long? = null,
    jewelleryItemId: Long? = null,
    repository: AppRepository,
    customerWorkflow: Boolean = false,
    onDismiss: () -> Unit,
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val attachmentsFlow = remember(repository, customerId, jewelleryItemId) {
        if (customerId != null) repository.observeCustomerAttachments(customerId)
        else repository.observeJewelleryAttachments(checkNotNull(jewelleryItemId))
    }
    val attachments by attachmentsFlow.collectAsState(initial = emptyList())
    var pendingCameraFile by remember { mutableStateOf<File?>(null) }
    var preview by remember { mutableStateOf<Bitmap?>(null) }
    var removeTarget by remember { mutableStateOf<Long?>(null) }
    var error by remember { mutableStateOf<String?>(null) }
    var busy by remember { mutableStateOf(false) }
    var pendingDocumentCategory by remember { mutableStateOf<String?>(null) }

    val documentPicker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) {
            val category = pendingDocumentCategory
            pendingDocumentCategory = null
            scope.launch {
                busy = true
                error = null
                try {
                    importAttachment(context, repository, customerId, jewelleryItemId, uri, category)
                } catch (failure: Exception) {
                    error = failure.message ?: "The selected file could not be saved."
                } finally {
                    busy = false
                }
            }
        } else {
            pendingDocumentCategory = null
        }
    }

    val galleryPicker = rememberLauncherForActivityResult(ActivityResultContracts.GetContent()) { uri ->
        if (uri != null) {
            scope.launch {
                busy = true
                error = null
                try {
                    importAttachment(context, repository, customerId, jewelleryItemId, uri, "Customer photo")
                } catch (failure: Exception) {
                    error = failure.message ?: "The selected photo could not be saved."
                } finally {
                    busy = false
                }
            }
        }
    }

    val camera = rememberLauncherForActivityResult(ActivityResultContracts.TakePicture()) { success ->
        val file = pendingCameraFile
        pendingCameraFile = null
        if (success && file != null) {
            scope.launch {
                busy = true
                error = null
                try {
                    val bytes = withContext(Dispatchers.IO) {
                        require(file.length() in 1L..AppRepository.MAX_ATTACHMENT_BYTES.toLong()) {
                            "Photo must be between 1 byte and 10 MB."
                        }
                        file.readBytes()
                    }
                    repository.addAttachment(
                        customerId,
                        jewelleryItemId,
                        if (customerWorkflow) {
                            "Customer photo - Photo-${System.currentTimeMillis()}.jpg"
                        } else {
                            "Photo-${System.currentTimeMillis()}.jpg"
                        },
                        "image/jpeg",
                        bytes,
                    )
                } catch (failure: Exception) {
                    error = failure.message ?: "Photo could not be saved."
                } finally {
                    error = deleteTemporaryFile(file) ?: error
                    busy = false
                }
            }
        } else {
            error = file?.let(::deleteTemporaryFile)
        }
    }

    fun launchDocumentPicker(category: String?) {
        error = null
        pendingDocumentCategory = category
        documentPicker.launch(arrayOf("image/*", "application/pdf"))
    }

    fun openCamera() {
        error = null
        try {
            val (file, uri) = createCameraFile(context)
            pendingCameraFile = file
            camera.launch(uri)
        } catch (failure: Exception) {
            val cleanupError = pendingCameraFile?.let(::deleteTemporaryFile)
            pendingCameraFile = null
            error = cleanupError ?: failure.message ?: "Camera could not be opened."
        }
    }

    AlertDialog(
        onDismissRequest = { if (!busy) onDismiss() },
        title = { Text(title) },
        text = {
            Column(
                modifier = Modifier.fillMaxWidth().heightIn(max = 540.dp)
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                if (customerWorkflow) {
                    Text("Customer photo", style = MaterialTheme.typography.titleSmall)
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        TextButton(enabled = !busy, onClick = {
                            error = null
                            galleryPicker.launch("image/*")
                        }) {
                            Text("Choose from gallery")
                        }
                        TextButton(enabled = !busy, onClick = { openCamera() }) {
                            Text("Take photo")
                        }
                    }
                    Text("Aadhaar", style = MaterialTheme.typography.titleSmall)
                    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        TextButton(enabled = !busy, onClick = { launchDocumentPicker("Aadhaar front") }) {
                            Text("Add front image / PDF")
                        }
                        TextButton(enabled = !busy, onClick = { launchDocumentPicker("Aadhaar back") }) {
                            Text("Add back image / PDF")
                        }
                    }
                    TextButton(enabled = !busy, onClick = { launchDocumentPicker("Other document") }) {
                        Text("Add another document (image / PDF)")
                    }
                } else {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        TextButton(enabled = !busy, onClick = { launchDocumentPicker(null) }) {
                            Text("Choose photo / PDF")
                        }
                        TextButton(
                            enabled = !busy,
                            onClick = { openCamera() },
                        ) { Text("Take photo") }
                    }
                }
                if (busy) Text("Saving attachment…", style = MaterialTheme.typography.bodySmall)
                error?.let { Text(it, color = MaterialTheme.colorScheme.error) }
                if (attachments.isEmpty()) {
                    Text(
                        if (customerWorkflow) {
                            "No customer photos or documents have been added."
                        } else {
                            "No photos or documents have been added."
                        },
                    )
                } else {
                    Text(
                        if (customerWorkflow) {
                            "Photos and PDFs are stored in the encrypted app database. Additions do not replace existing files."
                        } else {
                            "Photos and PDFs are stored in the encrypted app database."
                        },
                    )
                    attachments.forEach { attachment ->
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                        ) {
                            TextButton(
                                enabled = !busy,
                                onClick = {
                                    scope.launch {
                                        busy = true
                                        error = null
                                        try {
                                            val record = checkNotNull(repository.getAttachment(attachment.attachmentId)) {
                                                "Attachment no longer exists."
                                            }
                                            preview = withContext(Dispatchers.IO) {
                                                if (record.mimeType == "application/pdf") {
                                                    renderFirstPdfPage(context, record.content)
                                                } else {
                                                    decodePreviewImage(record.content)
                                                }
                                            }
                                        } catch (failure: Exception) {
                                            error = failure.message ?: "Attachment could not be opened."
                                        } finally {
                                            busy = false
                                        }
                                    }
                                },
                            ) {
                                Text("${attachment.displayName} · ${attachment.byteSize / 1024} KB")
                            }
                            TextButton(enabled = !busy, onClick = { removeTarget = attachment.attachmentId }) {
                                Text("Remove")
                            }
                        }
                    }
                }
                preview?.let { image ->
                    Image(
                        bitmap = image.asImageBitmap(),
                        contentDescription = "Selected attachment preview",
                        modifier = Modifier.fillMaxWidth().heightIn(max = 260.dp),
                    )
                    TextButton(onClick = { preview = null }) { Text("Close preview") }
                }
            }
        },
        confirmButton = { TextButton(enabled = !busy, onClick = onDismiss) { Text("Done") } },
    )

    removeTarget?.let { attachmentId ->
        AlertDialog(
            onDismissRequest = { removeTarget = null },
            title = { Text("Remove attachment?") },
            text = { Text("This permanently removes the selected photo or document from this record.") },
            confirmButton = {
                TextButton(onClick = {
                    scope.launch {
                        busy = true
                        error = null
                        try {
                            repository.deleteAttachment(attachmentId)
                            removeTarget = null
                            preview = null
                        } catch (failure: Exception) {
                            error = failure.message ?: "Attachment could not be removed."
                        } finally {
                            busy = false
                        }
                    }
                }) { Text("Remove") }
            },
            dismissButton = { TextButton(onClick = { removeTarget = null }) { Text("Cancel") } },
        )
    }
}

private fun createCameraFile(context: Context): Pair<File, Uri> {
    val cameraDirectory = File(context.cacheDir, "camera")
    check(cameraDirectory.isDirectory || cameraDirectory.mkdirs()) {
        "Temporary photo storage could not be created."
    }
    val file = File(cameraDirectory, "camera_${UUID.randomUUID()}.jpg")
    check(file.createNewFile()) { "Temporary photo could not be created." }
    return try {
        val uri = androidx.core.content.FileProvider.getUriForFile(
            context,
            "${context.packageName}.fileprovider",
            file,
        )
        file to uri
    } catch (failure: Exception) {
        deleteTemporaryFile(file)
        throw failure
    }
}

private suspend fun importAttachment(
    context: Context,
    repository: AppRepository,
    customerId: Long?,
    jewelleryItemId: Long?,
    uri: Uri,
    category: String?,
) {
    val sourceName = context.displayName(uri)
    val mimeType = context.contentResolver.getType(uri)
        ?.takeIf { it.startsWith("image/") || it == "application/pdf" }
        ?: mimeTypeFromName(sourceName)
        ?: throw IllegalArgumentException("Only image and PDF files are supported.")
    val bytes = withContext(Dispatchers.IO) {
        context.contentResolver.openInputStream(uri)?.use { it.readBounded() }
            ?: throw IllegalStateException("The selected file could not be opened.")
    }
    val displayName = if (category == null) sourceName else {
        val prefix = "$category - "
        prefix + sourceName.take((255 - prefix.length).coerceAtLeast(1))
    }
    repository.addAttachment(customerId, jewelleryItemId, displayName, mimeType, bytes)
}

private fun mimeTypeFromName(name: String): String? {
    val extension = name.substringAfterLast('.', "").lowercase()
    if (extension == "pdf") return "application/pdf"
    return if (extension in setOf("jpg", "jpeg", "png", "gif", "webp", "bmp", "heic", "heif")) {
        android.webkit.MimeTypeMap.getSingleton().getMimeTypeFromExtension(extension) ?: "image/jpeg"
    } else {
        null
    }
}

private fun Context.displayName(uri: Uri): String =
    contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)?.use { cursor ->
        if (cursor.moveToFirst()) cursor.getString(0) else null
    } ?: "attachment_${System.currentTimeMillis()}"

private fun InputStream.readBounded(): ByteArray {
    val output = ByteArrayOutputStream()
    val buffer = ByteArray(8192)
    while (true) {
        val count = read(buffer)
        if (count < 0) break
        require(output.size() + count <= AppRepository.MAX_ATTACHMENT_BYTES) {
            "Attachment must not exceed 10 MB."
        }
        output.write(buffer, 0, count)
    }
    return output.toByteArray()
}

private fun decodePreviewImage(content: ByteArray): Bitmap {
    val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
    BitmapFactory.decodeByteArray(content, 0, content.size, bounds)
    require(bounds.outWidth > 0 && bounds.outHeight > 0) { "This image could not be displayed." }
    var sampleSize = 1
    while (maxOf(bounds.outWidth / sampleSize, bounds.outHeight / sampleSize) > 1200) {
        sampleSize *= 2
    }
    return BitmapFactory.decodeByteArray(
        content,
        0,
        content.size,
        BitmapFactory.Options().apply { inSampleSize = sampleSize },
    ) ?: throw IllegalStateException("This image could not be displayed.")
}

private fun deleteTemporaryFile(file: File): String? =
    if (file.exists() && !file.delete()) "Temporary photo could not be removed from app storage." else null

private fun renderFirstPdfPage(context: Context, content: ByteArray): Bitmap {
    val file = File(context.cacheDir, "preview_${UUID.randomUUID()}.pdf")
    try {
        file.writeBytes(content)
        ParcelFileDescriptor.open(file, ParcelFileDescriptor.MODE_READ_ONLY).use { descriptor ->
            PdfRenderer(descriptor).use { renderer ->
                require(renderer.pageCount > 0) { "This PDF has no pages." }
                renderer.openPage(0).use { page ->
                    val scale = minOf(1f, 1200f / maxOf(page.width, page.height))
                    val width = (page.width * scale).toInt().coerceAtLeast(1)
                    val height = (page.height * scale).toInt().coerceAtLeast(1)
                    return Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888).also { bitmap ->
                        page.render(
                            bitmap,
                            Rect(0, 0, width, height),
                            null,
                            PdfRenderer.Page.RENDER_MODE_FOR_DISPLAY,
                        )
                    }
                }
            }
        }
    } finally {
        if (file.exists() && !file.delete()) {
            throw IllegalStateException("Temporary PDF preview could not be removed from app storage.")
        }
    }
}
