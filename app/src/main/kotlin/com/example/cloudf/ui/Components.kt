package com.example.cloudf.ui

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.graphics.Bitmap
import android.widget.Toast
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.InsertDriveFile
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.cloudf.*

@Composable
fun FolderItem(name: String, isDark: Boolean, onClick: () -> Unit, onDelete: () -> Unit) {
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 2.dp)
            .clickable { onClick() },
        colors = CardDefaults.cardColors(containerColor = if (isDark) StealthSurface else Color(0xFFEEEEEE))
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp), // СРЕДНИЙ РАЗМЕР
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(
                Icons.Filled.Folder, 
                null, 
                tint = if (isDark) StealthWhite else StealthBlack, 
                modifier = Modifier.size(28.dp) // Чуть крупнее
            )
            Spacer(Modifier.width(14.dp))
            Text(
                name, 
                modifier = Modifier.weight(1f), 
                color = if (isDark) StealthWhite else StealthBlack, 
                fontWeight = FontWeight.Medium, 
                fontSize = 15.sp,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            IconButton(onClick = onDelete, modifier = Modifier.size(36.dp)) {
                Icon(Icons.Filled.Delete, null, tint = StealthRed, modifier = Modifier.size(20.dp))
            }
        }
    }
}

@Composable
fun BackFolderItem(isDark: Boolean, onClick: () -> Unit) {
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 2.dp)
            .clickable { onClick() },
        colors = CardDefaults.cardColors(containerColor = if (isDark) Color(0xFF222222) else Color(0xFFE0E0E0))
    ) {
        Row(modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp), verticalAlignment = Alignment.CenterVertically) {
            Icon(Icons.AutoMirrored.Filled.ArrowBack, null, tint = StealthMuted, modifier = Modifier.size(24.dp))
            Spacer(Modifier.width(14.dp))
            Text(".. Назад", color = StealthMuted, fontWeight = FontWeight.Bold, fontSize = 14.sp)
        }
    }
}

@Composable
fun FileListItem(
    file: FileRecord,
    viewModel: FileViewModel,
    onDelete: () -> Unit
) {
    val context = LocalContext.current
    val isDark = viewModel.isDarkTheme.value
    val hasThumb = !file.thumbnail.isNullOrBlank()
    val thumbBitmap = viewModel.thumbnailCache[file.filename ?: ""]
    
    val isTextFile = remember(file.filename) {
        val ext = file.filename?.lowercase()?.substringAfterLast(".", "") ?: ""
        ext in TEXT_EXTENSIONS
    }

    LaunchedEffect(file.filename) {
        if (hasThumb && thumbBitmap == null) {
            viewModel.loadThumbnail(file.filename!!, context)
        }
    }

    Card(modifier = Modifier.fillMaxWidth().padding(vertical = 2.dp), colors = CardDefaults.cardColors(containerColor = if (isDark) StealthSurface else Color(0xFFF5F5F5))) {
        Row(modifier = Modifier.padding(10.dp), verticalAlignment = Alignment.CenterVertically) {
            if (hasThumb && thumbBitmap != null) {
                Image(
                    bitmap = thumbBitmap.asImageBitmap(),
                    contentDescription = null,
                    modifier = Modifier
                        .size(44.dp)
                        .background(Color.Gray, RoundedCornerShape(6.dp)),
                    contentScale = ContentScale.Crop
                )
            } else {
                Icon(getFileIcon(file.filename ?: "", file.is_dir), null, modifier = Modifier.size(44.dp), tint = StealthMuted)
            }
            
            Spacer(Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                val name = file.name ?: file.filename?.split("/")?.last() ?: "Unknown"
                Text(name, maxLines = 1, color = if (isDark) StealthWhite else StealthBlack, fontSize = 14.sp, fontWeight = FontWeight.Medium, overflow = TextOverflow.Ellipsis)
                Text(viewModel.formatFileSize(file.size), style = MaterialTheme.typography.bodySmall, color = StealthMuted)
            }
            
            Row {
                if (isTextFile) IconButton(onClick = { viewModel.openFileInEditor(file, context) }, modifier = Modifier.size(36.dp)) { Icon(Icons.Default.Edit, null, tint = if (isDark) StealthWhite else StealthBlack, modifier = Modifier.size(20.dp)) }
                IconButton(onClick = { viewModel.downloadFile(file, context) }, modifier = Modifier.size(36.dp)) { Icon(Icons.Filled.Download, null, tint = if (isDark) StealthWhite else StealthBlack, modifier = Modifier.size(20.dp)) }
                IconButton(onClick = onDelete, modifier = Modifier.size(36.dp)) { Icon(Icons.Filled.Delete, null, tint = StealthRed, modifier = Modifier.size(20.dp)) }
            }
        }
    }
}

fun copyToClipboard(context: Context, label: String, text: String) {
    val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
    val clip = ClipData.newPlainText(label, text)
    clipboard.setPrimaryClip(clip)
    Toast.makeText(context, "Инвайт скопирован", Toast.LENGTH_SHORT).show()
}

fun getFileIcon(filename: String, isDir: Boolean): ImageVector {
    if (isDir) return Icons.Filled.Folder
    return when (filename.lowercase().substringAfterLast(".", "")) {
        "mp4", "mkv", "avi" -> Icons.Filled.VideoFile
        "mp3", "wav" -> Icons.Filled.MusicNote
        "jpg", "jpeg", "png" -> Icons.Filled.Image
        "pdf" -> Icons.Filled.PictureAsPdf
        else -> Icons.AutoMirrored.Filled.InsertDriveFile
    }
}
