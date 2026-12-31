package com.example.ui.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.WorkspacePremium
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.model.Track
import com.example.ui.theme.HiResGold
import com.example.ui.theme.LocalAppColors
import com.example.ui.theme.ObsidianBg

@Composable
fun TrackDetailDialog(
    track: Track,
    onDismiss: () -> Unit
) {
    val colors = LocalAppColors.current

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = colors.card,
        shape = RoundedCornerShape(20.dp),
        title = {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(
                    imageVector = Icons.Default.WorkspacePremium,
                    contentDescription = null,
                    tint = if (track.isHiRes) HiResGold else colors.primary,
                    modifier = Modifier.size(26.dp)
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = "Spesifikasi Audio Fidelitas Tinggi",
                    fontWeight = FontWeight.Bold,
                    color = colors.textPrimary,
                    fontSize = 17.sp
                )
            }
        },
        text = {
            Column(modifier = Modifier.fillMaxWidth()) {
                Text(
                    text = track.title,
                    fontWeight = FontWeight.Bold,
                    fontSize = 15.sp,
                    color = colors.textPrimary
                )
                Text(
                    text = "${track.artist} • ${track.album}",
                    color = colors.textSecondary,
                    fontSize = 12.sp,
                    modifier = Modifier.padding(bottom = 12.dp)
                )

                // Quality Grade Card
                Card(
                    shape = RoundedCornerShape(12.dp),
                    colors = CardDefaults.cardColors(
                        containerColor = if (track.isHiRes) Color(0x22F59E0B) else colors.primary.copy(alpha = 0.12f)
                    ),
                    border = androidx.compose.foundation.BorderStroke(
                        1.dp,
                        if (track.isHiRes) HiResGold.copy(alpha = 0.5f) else colors.primary.copy(alpha = 0.4f)
                    ),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.padding(12.dp)) {
                        Text(
                            text = when {
                                track.isYouTube -> "SUMBER: PEMUTAR RESMI YOUTUBE"
                                track.isStream -> "SUMBER: STREAM AUDIO ONLINE"
                                track.isHiRes -> "TINGKAT KUALITAS: HI-RES AUDIO MASTER"
                                else -> "TINGKAT KUALITAS: STANDAR AUDIO"
                            },
                            fontWeight = FontWeight.Black,
                            fontSize = 11.sp,
                            color = when {
                                track.isYouTube -> Color(0xFFFF0033)
                                track.isHiRes -> HiResGold
                                else -> colors.primary
                            },
                            letterSpacing = 0.5.sp
                        )
                        Text(
                            text = when {
                                track.isYouTube ->
                                    "Diputar langsung melalui pemutar resmi YouTube. Kualitas audio dan ketersediaan mengikuti video asli di YouTube."
                                track.isStream ->
                                    "Audio diputar langsung dari tautan internet. Kualitas akhir bergantung pada sumber stream dan koneksi jaringan."
                                track.isHiRes ->
                                    "Rekaman resolusi tinggi tanpa kehilangan data (lossless), menghasilkan dinamika suara mendekati master rekaman studio."
                                else ->
                                    "Format terkompresi standar yang hemat memori untuk pemutaran umum."
                            },
                            color = colors.textSecondary,
                            fontSize = 11.sp,
                            modifier = Modifier.padding(top = 4.dp)
                        )
                    }
                }

                Spacer(modifier = Modifier.height(14.dp))

                // Technical Parameters
                DetailRow(label = "Format Wadah / Codec", value = track.formatTag)
                if (track.isYouTube) {
                    DetailRow(label = "Sumber", value = "YouTube (Official Embed)")
                    DetailRow(label = "ID Video", value = track.youTubeVideoId ?: "-")
                    DetailRow(label = "Tautan", value = track.uriString.take(42) + if (track.uriString.length > 42) "…" else "")
                } else if (track.isStream) {
                    DetailRow(label = "Sumber Audio", value = "URL Stream Online")
                    DetailRow(
                        label = "Protokol",
                        value = if (track.uriString.startsWith("https://", ignoreCase = true)) "HTTPS (Terenkripsi)" else "HTTP"
                    )
                    DetailRow(label = "URL Sumber", value = track.uriString.take(42) + if (track.uriString.length > 42) "…" else "")
                } else {
                    DetailRow(label = "Kedalaman Bit (Bit Depth)", value = "${track.bitDepth}-Bit PCM")
                    DetailRow(label = "Frekuensi Sampel (Sample Rate)", value = "${track.sampleRate / 1000.0} kHz (${track.sampleRate} Hz)")
                    DetailRow(label = "Kecepatan Bit (Bitrate)", value = "${track.bitrateKbps} kbps")
                }
                DetailRow(label = "Saluran Audio", value = "2 Saluran (Stereo Hi-Fi)")
                DetailRow(label = "Durasi", value = track.formattedDuration)
            }
        },
        confirmButton = {
            Button(
                onClick = onDismiss,
                colors = ButtonDefaults.buttonColors(
                    containerColor = colors.primary,
                    contentColor = if (colors.isDark) ObsidianBg else Color.White
                ),
                shape = RoundedCornerShape(10.dp)
            ) {
                Text("Tutup", fontWeight = FontWeight.Bold)
            }
        }
    )
}

@Composable
private fun DetailRow(label: String, value: String) {
    val colors = LocalAppColors.current
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 4.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = label,
            color = colors.textMuted,
            fontSize = 12.sp
        )
        Text(
            text = value,
            color = colors.textPrimary,
            fontWeight = FontWeight.SemiBold,
            fontSize = 12.sp
        )
    }
}
