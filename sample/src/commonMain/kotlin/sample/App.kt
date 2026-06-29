/*
 * Copyright 2026 yuroyami — Apache-2.0.
 */
package sample

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Card
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.foundation.layout.Row
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import io.github.yuroyami.kiteqr.Qr
import io.github.yuroyami.kiteqr.compose.QrCode
import io.github.yuroyami.kiteqr.qrcode.decoder.ErrorCorrectionLevel

@Composable
fun App() {
    MaterialTheme {
        Surface(Modifier.fillMaxSize()) {
            var text by remember { mutableStateOf("https://github.com/yuroyami/KiteQR") }
            var ec by remember { mutableStateOf(ErrorCorrectionLevel.M) }

            Column(
                Modifier.fillMaxSize().padding(24.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Text("KiteQR", style = MaterialTheme.typography.headlineMedium)

                OutlinedTextField(
                    value = text,
                    onValueChange = { text = it },
                    label = { Text("Contents") },
                    modifier = Modifier.fillMaxWidth(),
                )

                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    for (level in ErrorCorrectionLevel.entries) {
                        FilterChip(
                            selected = ec == level,
                            onClick = { ec = level },
                            label = { Text(level.name) },
                        )
                    }
                }

                // Re-encodes whenever text or ec changes; encoding is cheap.
                val matrix = remember(text, ec) {
                    runCatching { Qr.encode(text.ifEmpty { " " }, ec) }.getOrNull()
                }

                Card(shape = RoundedCornerShape(16.dp), modifier = Modifier.fillMaxWidth(0.8f).aspectRatio(1f)) {
                    if (matrix != null) {
                        QrCode(matrix, Modifier.fillMaxSize().padding(12.dp))
                    } else {
                        Text("Cannot encode this input", Modifier.padding(24.dp))
                    }
                }
            }
        }
    }
}
