@file:OptIn(androidx.compose.material3.ExperimentalMaterial3Api::class)
package com.b2studio.videoeditor.editor

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.widget.Toast
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

/** Neeche se khulne wala menu */
@Composable
fun ToolMenu(title: String, items: List<Pair<String, () -> Unit>>, onClose: () -> Unit) {
    ModalBottomSheet(onDismissRequest = onClose) {
        Column(Modifier.verticalScroll(rememberScrollState()).padding(bottom = 24.dp)) {
            Text(title, fontSize = 18.sp, modifier = Modifier.padding(horizontal = 24.dp, vertical = 8.dp))
            items.forEach { (label, action) ->
                Text(label, modifier = Modifier.fillMaxWidth().clickable { onClose(); action() }
                    .padding(horizontal = 24.dp, vertical = 14.dp))
            }
        }
    }
}

fun rememberExport(context: Context, uri: Uri, name: String) {
    val prefs = context.getSharedPreferences("exports", Context.MODE_PRIVATE)
    prefs.edit().putString(name, uri.toString()).apply()
}

/** Exported videos ki list; khaali ho to purana card */
@Composable
fun ExportedList(empty: @Composable () -> Unit) {
    val context = LocalContext.current
    val exports = remember {
        context.getSharedPreferences("exports", Context.MODE_PRIVATE).all.entries
            .sortedByDescending { it.key }.take(5)
    }
    if (exports.isEmpty()) {
        empty()
        return
    }
    Column {
        exports.forEach { (name, value) ->
            Text("▶  $name", color = androidx.compose.ui.graphics.Color.White, fontSize = 14.sp,
                modifier = Modifier.fillMaxWidth().clickable {
                    try {
                        context.startActivity(
                            Intent(Intent.ACTION_VIEW).setDataAndType(Uri.parse(value as String), "video/mp4")
                                .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                        )
                    } catch (e: Exception) {
                        Toast.makeText(context, "Video open nahi hua", Toast.LENGTH_SHORT).show()
                    }
                }.padding(vertical = 14.dp))
        }
    }
}
