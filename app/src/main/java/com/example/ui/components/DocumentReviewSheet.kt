package com.example.ui.components

import android.graphics.Bitmap
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoFixHigh
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.DocumentScanner
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.camera.DocumentEnhanceMode
import com.example.camera.DocumentPreset
import com.example.ui.theme.PixelAmber
import com.example.ui.theme.PixelGlassBorder
import com.example.ui.theme.PixelIceBlue
import com.example.ui.theme.PixelMint
import com.example.ui.theme.PixelObsidianBg
import com.example.ui.theme.PixelSurfaceContainer
import com.example.ui.theme.PixelTextPrimary
import com.example.ui.theme.PixelTextSecondary
import com.example.ui.theme.PixelVoidBlack

/**
 * Post-capture review & fine-tune sheet for automatically cropped KTP / Berkas A4 scans.
 */
@Composable
fun DocumentReviewSheet(
    bitmap: Bitmap,
    statusLabel: String,
    preset: DocumentPreset,
    enhanceMode: DocumentEnhanceMode,
    marginAdjustment: Float,
    onSelectPreset: (DocumentPreset) -> Unit,
    onSelectEnhance: (DocumentEnhanceMode) -> Unit,
    onMarginChange: (Float) -> Unit,
    onRetake: () -> Unit,
    onSave: () -> Unit,
) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(PixelObsidianBg)
            .statusBarsPadding()
            .navigationBarsPadding()
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        // Header
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                Icon(Icons.Rounded.DocumentScanner, null, tint = PixelAmber, modifier = Modifier.size(24.dp))
                Column {
                    Text(
                        text = "Pratinjau Crop Dokumen",
                        style = MaterialTheme.typography.titleLarge,
                        color = PixelTextPrimary,
                    )
                    Text(
                        text = statusLabel.ifBlank { "Siap disimpan ke Galeri PixelCam" },
                        style = MaterialTheme.typography.bodyMedium.copy(fontSize = 12.sp),
                        color = PixelMint,
                    )
                }
            }
            IconButton(onClick = onRetake, modifier = Modifier.testTag("doc_retake_close")) {
                Icon(Icons.Rounded.Close, contentDescription = "Tutup", tint = PixelTextPrimary)
            }
        }

        // Cropped image stage
        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .clip(RoundedCornerShape(24.dp))
                .background(PixelVoidBlack)
                .border(1.dp, PixelGlassBorder, RoundedCornerShape(24.dp))
                .padding(16.dp),
        ) {
            Image(
                bitmap = bitmap.asImageBitmap(),
                contentDescription = "Hasil crop otomatis dokumen",
                contentScale = ContentScale.Fit,
                modifier = Modifier
                    .fillMaxSize()
                    .clip(RoundedCornerShape(10.dp)),
            )
        }

        // Controls card
        Column(
            verticalArrangement = Arrangement.spacedBy(10.dp),
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(22.dp))
                .background(PixelSurfaceContainer)
                .padding(14.dp),
        ) {
            Row(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.horizontalScroll(rememberScrollState()),
            ) {
                DocumentPreset.entries.forEach { p ->
                    SelectablePillChip(
                        text = p.label,
                        selected = preset == p,
                        onClick = { onSelectPreset(p) },
                        accent = PixelAmber,
                    )
                }
                Spacer(Modifier.width(4.dp))
                DocumentEnhanceMode.entries.forEach { e ->
                    SelectablePillChip(
                        text = e.label,
                        selected = enhanceMode == e,
                        onClick = { onSelectEnhance(e) },
                        accent = PixelIceBlue,
                    )
                }
            }

            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Text(
                    text = "Margin",
                    style = MaterialTheme.typography.bodyMedium,
                    color = PixelTextSecondary,
                    modifier = Modifier.width(54.dp),
                )
                Slider(
                    value = marginAdjustment,
                    onValueChange = onMarginChange,
                    valueRange = -0.08f..0.12f,
                    colors = SliderDefaults.colors(
                        thumbColor = PixelAmber,
                        activeTrackColor = PixelAmber,
                    ),
                    modifier = Modifier
                        .weight(1f)
                        .testTag("doc_margin_slider"),
                )
                Text(
                    text = if (marginAdjustment < 0) "Rapat" else if (marginAdjustment > 0.02f) "Lebar" else "Pas",
                    style = MaterialTheme.typography.labelSmall,
                    color = PixelAmber,
                    modifier = Modifier.width(40.dp),
                )
            }
        }

        // Action Buttons
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            OutlinedButton(
                onClick = onRetake,
                shape = RoundedCornerShape(18.dp),
                modifier = Modifier
                    .weight(1f)
                    .testTag("doc_retake_button"),
            ) {
                Text("Foto Ulang", color = PixelTextPrimary, modifier = Modifier.padding(vertical = 6.dp))
            }
            Button(
                onClick = onSave,
                shape = RoundedCornerShape(18.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = PixelIceBlue,
                    contentColor = PixelVoidBlack,
                ),
                modifier = Modifier
                    .weight(1.3f)
                    .testTag("doc_save_button"),
            ) {
                Icon(Icons.Rounded.Check, null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(6.dp))
                Text("Simpan", modifier = Modifier.padding(vertical = 6.dp))
            }
        }
    }
}
