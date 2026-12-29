package com.nexfm

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Warning
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.nexfm.ui.theme.Nx
import com.nexfm.ui.components.GlassSurface
import java.io.File

@Composable
fun SafeDeleteDialog(
    files: List<File>,
    inBin: Boolean,
    ops: Ops,
    onDismiss: () -> Unit,
) {
    val t = Nx.tokens
    val totalCount = files.size
    val firstLabel = files.firstOrNull()?.name ?: "item terpilih"
    val summaryText = if (totalCount == 1) "\"$firstLabel\"" else "$totalCount item"

    GlassSurface(
        modifier = Modifier.fillMaxWidth().padding(16.dp),
        shape = RoundedCornerShape(16.dp),
        strong = true,
    ) {
        Column(
            modifier = Modifier.padding(20.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Icon(Icons.Rounded.Warning, null, tint = t.error, modifier = Modifier.size(24.dp))
                Text("Konfirmasi Hapus", color = t.palette.text, fontWeight = FontWeight.ExtraBold, fontSize = 16.sp)
            }

            Text(
                text = if (inBin) "Hapus permanen $summaryText?" else "Pindahkan $summaryText ke Tempat Sampah atau hapus permanen?",
                color = t.palette.muted,
                fontSize = 13.sp,
            )

            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                TextButton(onClick = onDismiss) { Text("Batal", color = t.palette.muted) }
                TextButton(onClick = { ops.erasePermanent(files) }) { Text("Permanen", color = t.error, fontWeight = FontWeight.Bold) }
                if (!inBin) {
                    TextButton(onClick = { ops.moveToTrash(files) }) {
                        Text("Ke Sampah", color = t.accent, fontWeight = FontWeight.Bold)
                    }
                }
            }
        }
    }
}
