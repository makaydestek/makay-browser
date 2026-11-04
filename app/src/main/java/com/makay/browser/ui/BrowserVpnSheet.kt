package com.makay.browser.ui

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.makay.browser.browser.BrowserViewModel

@Composable
fun BrowserVpnSheet(vm: BrowserViewModel) {
    var conf by remember { mutableStateOf(vm.wireGuard.loadConfig()?.raw.orEmpty()) }
    Column(Modifier.padding(16.dp)) {
        Text("WireGuard VPN", fontWeight = FontWeight.Bold, fontSize = 20.sp)
        Text(
            "Bağlantı resmi WireGuard uygulaması üzerinden yapılır. Kill-switch ve tünel denetimi WireGuard içinde ayarlanır; PrivateKey yalnızca dosya olarak paylaşılır.",
            fontSize = 12.sp,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Spacer(Modifier.height(8.dp))
        OutlinedTextField(
            value = conf,
            onValueChange = { conf = it },
            label = { Text("WireGuard .conf") },
            modifier = Modifier.fillMaxWidth().height(180.dp)
        )
        Button(
            onClick = { vm.saveWireGuardConfig(conf) },
            modifier = Modifier.fillMaxWidth()
        ) { Text("Yapılandırmayı kaydet") }
        Button(
            onClick = { vm.connectWireGuard() },
            modifier = Modifier.fillMaxWidth()
        ) { Text("WireGuard ile bağlan") }
        TextButton(onClick = { vm.clearWireGuard(); conf = "" }) { Text("Yapılandırmayı sil") }
        Text(
            if (vm.wireGuard.isWireGuardInstalled()) "WireGuard yüklü ✓"
            else "WireGuard uygulaması önerilir (Play Store / F-Droid)",
            fontSize = 12.sp,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}
