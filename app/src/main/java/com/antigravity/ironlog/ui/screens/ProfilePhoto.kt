package com.antigravity.ironlog.ui.screens

import android.content.ContentResolver
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.ImageDecoder
import android.net.Uri
import android.os.Build
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts.PickVisualMedia
import androidx.compose.foundation.Image
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.painter.BitmapPainter
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.*
import java.io.File

private fun decodePhoto(resolver: ContentResolver, uri: Uri): Bitmap {
    if (Build.VERSION.SDK_INT >= 28) {
        return ImageDecoder.decodeBitmap(ImageDecoder.createSource(resolver, uri)) { decoder, info, _ ->
            decoder.allocator = ImageDecoder.ALLOCATOR_SOFTWARE
            decoder.setTargetSampleSize((maxOf(info.size.width, info.size.height) / 512).coerceAtLeast(1))
        }
    }
    val options = BitmapFactory.Options().apply { inJustDecodeBounds = true }
    resolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it, null, options) }
    options.inJustDecodeBounds = false
    while (maxOf(options.outWidth, options.outHeight) / options.inSampleSize > 1024) options.inSampleSize *= 2
    return requireNotNull(resolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it, null, options) })
}

@Composable
internal fun ProfilePhoto(logo: Int, shape: Shape, border: Color) {
    val context = LocalContext.current
    val file = remember(context) { File(context.filesDir, "profile.jpg") }
    val scope = rememberCoroutineScope()
    var photo by remember { mutableStateOf<Bitmap?>(null) }
    var busy by remember { mutableStateOf(true) }
    LaunchedEffect(file) {
        photo = withContext(Dispatchers.IO) { if (file.exists()) BitmapFactory.decodeFile(file.path) else null }
        busy = false
    }
    fun update(uri: Uri?) {
        busy = true
        scope.launch {
            try {
                photo = withContext(Dispatchers.IO) {
                    if (uri == null) {
                        check(!file.exists() || file.delete())
                        return@withContext null
                    }
                    val image = decodePhoto(context.contentResolver, uri)
                    val temp = File.createTempFile("avatar", ".jpg", context.filesDir)
                    try {
                        temp.outputStream().use { check(image.compress(Bitmap.CompressFormat.JPEG, 92, it)) }
                        check(temp.renameTo(file))
                    } finally {
                        temp.delete()
                    }
                    image
                }
            } catch (e: CancellationException) {
                throw e
            } catch (_: Exception) {
                Toast.makeText(context, "Couldn’t update your photo", Toast.LENGTH_SHORT).show()
            } finally {
                busy = false
            }
        }
    }
    val picker = rememberLauncherForActivityResult(PickVisualMedia()) { uri -> uri?.let { update(it) } }
    var menu by remember { mutableStateOf(false) }
    Column(horizontalAlignment = Alignment.CenterHorizontally,
        modifier = Modifier.clickable(enabled = !busy) { menu = true }) {
        Image(photo?.let { BitmapPainter(it.asImageBitmap()) } ?: painterResource(logo),
            contentDescription = "Profile picture", contentScale = ContentScale.Crop,
            modifier = Modifier.size(72.dp).clip(shape).border(2.dp, border, shape))
        Text(if (photo == null) "Add photo" else "Edit photo",
            style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.primary)
        DropdownMenu(expanded = menu, onDismissRequest = { menu = false }) {
            DropdownMenuItem(text = { Text("Choose photo") }, onClick = {
                menu = false
                picker.launch(PickVisualMediaRequest(PickVisualMedia.ImageOnly))
            })
            if (photo != null) DropdownMenuItem(text = { Text("Use theme logo") }, onClick = {
                menu = false
                update(null)
            })
        }
    }
}
