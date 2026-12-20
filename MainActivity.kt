package com.cyxarik.vpn

import android.app.Activity
import android.content.Intent
import android.net.VpnService
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.wireguard.android.backend.GoBackend
import com.wireguard.android.backend.Tunnel
import com.wireguard.config.Config
import java.io.ByteArrayInputStream

private val Black = Color(0xFF080808)
private val Panel = Color(0xFF171717)
private val Silver = Color(0xFFE2E2E2)
private val Green = Color(0xFF78D69A)

class MainActivity : ComponentActivity() {
    private var backend: GoBackend? = null
    private val tunnel = CyxarikTunnel()
    private var configText by mutableStateOf("")
    private var connected by mutableStateOf(false)
    private var status by mutableStateOf("Добавь конфигурацию WireGuard")

    private val vpnPermission = registerForActivityResult(
        ActivityResultContracts.StartActivityForResult()
    ) { result ->
        if (result.resultCode == Activity.RESULT_OK) connectWireGuard()
        else status = "Разрешение VPN не выдано"
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        backend = GoBackend(this)
        setContent {
            MaterialTheme(colorScheme = darkColorScheme(
                background = Black, surface = Panel, primary = Silver
            )) {
                VPNHome(
                    connected = connected,
                    status = status,
                    onConfig = { configText = it },
                    onToggle = {
                        if (connected) disconnectWireGuard()
                        else {
                            if (configText.isBlank()) {
                                status = "Сначала вставь конфигурацию WireGuard"
                            } else {
                                val intent = VpnService.prepare(this)
                                if (intent != null) vpnPermission.launch(intent)
                                else connectWireGuard()
                            }
                        }
                    }
                )
            }
        }
    }

    private fun connectWireGuard() {
        try {
            val config = Config.parse(ByteArrayInputStream(configText.toByteArray()))
            backend?.setState(tunnel, Tunnel.State.UP, config)
            connected = true
            status = "Подключено · WireGuard"
        } catch (e: Exception) {
            connected = false
            status = "Ошибка конфигурации или подключения"
        }
    }

    private fun disconnectWireGuard() {
        try {
            backend?.setState(tunnel, Tunnel.State.DOWN, null)
            connected = false
            status = "Отключено"
        } catch (e: Exception) {
            status = "Не удалось отключить VPN"
        }
    }

    override fun onDestroy() {
        if (connected) disconnectWireGuard()
        super.onDestroy()
    }
}

private class CyxarikTunnel : Tunnel {
    override fun getName() = "CYXARIK"
    override fun onStateChange(newState: Tunnel.State) {}
}

@Composable
private fun VPNHome(
    connected: Boolean,
    status: String,
    onConfig: (String) -> Unit,
    onToggle: () -> Unit
) {
    var showConfig by remember { mutableStateOf(false) }
    val portalAlpha by animateFloatAsState(if (connected) 1f else 0.72f, label = "portal")
    Surface(Modifier.fillMaxSize(), color = Black) {
        Column(
            modifier = Modifier.fillMaxSize().padding(horizontal = 20.dp, vertical = 18.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                Text("CYXARIK", color = Silver, fontSize = 23.sp, fontWeight = FontWeight.Black)
                Text("VPN  •  0.1", color = Color.Gray, fontSize = 12.sp)
            }
            Spacer(Modifier.height(16.dp))
            Box(Modifier.fillMaxWidth().weight(1f).clip(RoundedCornerShape(26.dp))) {
                Image(
                    painter = painterResource(R.drawable.portal_morty),
                    contentDescription = "Злой Морти выходит из портала",
                    modifier = Modifier.fillMaxSize().alpha(portalAlpha),
                    contentScale = ContentScale.Crop
                )
                Text(
                    if (connected) "ПОРТАЛ ОТКРЫТ" else "ГОТОВ К ПОДКЛЮЧЕНИЮ",
                    color = Silver, fontWeight = FontWeight.Bold,
                    modifier = Modifier.align(Alignment.BottomCenter).padding(16.dp)
                        .background(Color(0xCC080808), RoundedCornerShape(12.dp)).padding(12.dp)
                )
            }
            Spacer(Modifier.height(18.dp))
            Text(status, color = if (connected) Green else Color.LightGray, fontSize = 14.sp)
            Spacer(Modifier.height(12.dp))
            Button(
                onClick = onToggle,
                colors = ButtonDefaults.buttonColors(
                    containerColor = if (connected) Color(0xFF242424) else Silver,
                    contentColor = if (connected) Silver else Black
                ),
                modifier = Modifier.fillMaxWidth().height(58.dp),
                shape = RoundedCornerShape(18.dp)
            ) {
                Text(if (connected) "ОТКЛЮЧИТЬ" else "ПОДКЛЮЧИТЬ", fontWeight = FontWeight.Bold)
            }
            Spacer(Modifier.height(10.dp))
            Row(
                Modifier.fillMaxWidth().clip(RoundedCornerShape(16.dp))
                    .background(Panel).padding(16.dp),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Column {
                    Text("СЕРВЕР", color = Color.Gray, fontSize = 11.sp)
                    Text("Германия 🇩🇪", color = Silver, fontWeight = FontWeight.SemiBold)
                }
                Text("WireGuard", color = Color.Gray)
            }
            TextButton(onClick = { showConfig = !showConfig }) {
                Text(if (showConfig) "Скрыть конфигурацию" else "Настроить WireGuard")
            }
            if (showConfig) {
                var text by remember { mutableStateOf("") }
                OutlinedTextField(
                    value = text, onValueChange = { text = it; onConfig(it) },
                    modifier = Modifier.fillMaxWidth().height(150.dp),
                    label = { Text("Вставь конфигурацию .conf") },
                    placeholder = { Text("[Interface] ... [Peer] ...") }
                )
                Text(
                    "Не отправляй конфигурацию и приватный ключ друзьям. У каждого устройства должен быть свой ключ.",
                    color = Color.Gray, fontSize = 11.sp
                )
            }
        }
    }
}
