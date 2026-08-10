package com.gibdd.officer.ui.screens

import android.widget.Toast
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.Icon
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.gibdd.officer.ui.OfficerViewModel
import com.gibdd.officer.ui.theme.Brand

private fun roleLabel(role: String) = when (role) {
    "chief" -> "Начальник"; "admin" -> "Администратор"; "inspector" -> "Инспектор"; else -> role
}

@Composable
fun SettingsScreen(vm: OfficerViewModel, onBack: () -> Unit, onLoggedOut: () -> Unit) {
    val session by vm.session.collectAsState()
    val savedUrl by vm.serverUrl.collectAsState()
    var urlInput by remember(savedUrl) { mutableStateOf(savedUrl) }
    val context = LocalContext.current

    Column(Modifier.fillMaxSize().background(Brand.ChatBg)) {
        Row(
            Modifier.fillMaxWidth().background(Brand.Blue).statusBarsPadding().padding(horizontal = 12.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Icon(Icons.AutoMirrored.Filled.ArrowBack, "Назад", tint = Color.White, modifier = Modifier.size(24.dp).clickable(onClick = onBack))
            Spacer(Modifier.width(12.dp))
            Text("Настройки", color = Color.White, fontSize = 18.sp, fontWeight = FontWeight.Bold)
        }

        Column(Modifier.fillMaxWidth().padding(16.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {

            // Карточка профиля
            Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(14.dp)).background(Brand.Surface).padding(16.dp)) {
                Text("Мой номер", fontSize = 12.sp, color = Brand.InkMuted)
                Text(session.number, fontSize = 20.sp, fontWeight = FontWeight.Bold, color = Brand.Ink, fontFamily = Brand.IdFont)
                Text(roleLabel(session.role), fontSize = 14.sp, color = Brand.Blue, modifier = Modifier.padding(top = 2.dp))
            }

            // Уведомления
            Row(
                Modifier.fillMaxWidth().clip(RoundedCornerShape(14.dp)).background(Brand.Surface).padding(16.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(Modifier.weight(1f)) {
                    Text("Уведомления", fontSize = 15.sp, fontWeight = FontWeight.Bold, color = Brand.Ink)
                    Text("Получать сигналы о новых обращениях", fontSize = 12.5.sp, color = Brand.InkMuted)
                }
                Switch(checked = session.notificationsEnabled, onCheckedChange = { vm.toggleMyNotifications(it) })
            }

            // Адрес сервера
            Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(14.dp)).background(Brand.Surface).padding(16.dp)) {
                Text("Адрес сервера", fontSize = 15.sp, fontWeight = FontWeight.Bold, color = Brand.Ink)
                Text("Формат: http://192.168.x.x:8000", fontSize = 12.sp, color = Brand.InkMuted, modifier = Modifier.padding(vertical = 4.dp))
                OutlinedTextField(value = urlInput, onValueChange = { urlInput = it }, singleLine = true, modifier = Modifier.fillMaxWidth())
                Spacer(Modifier.height(10.dp))
                Row(
                    Modifier.fillMaxWidth().clip(RoundedCornerShape(12.dp)).background(Brand.Blue)
                        .clickable {
                            if (urlInput.startsWith("http")) {
                                vm.saveServerUrl(urlInput.trim()) {
                                    Toast.makeText(context, "Сохранено", Toast.LENGTH_SHORT).show()
                                }
                            } else Toast.makeText(context, "URL должен начинаться с http", Toast.LENGTH_SHORT).show()
                        }.padding(vertical = 12.dp),
                    horizontalArrangement = Arrangement.Center,
                ) { Text("Сохранить", color = Color.White, fontSize = 15.sp, fontWeight = FontWeight.Bold) }
            }

            // Выход
            Row(
                Modifier.fillMaxWidth().clip(RoundedCornerShape(14.dp)).background(Brand.DangerBg)
                    .clickable { vm.logout(); onLoggedOut() }.padding(16.dp),
                horizontalArrangement = Arrangement.Center,
            ) { Text("Выйти из учётной записи", color = Brand.Danger, fontSize = 15.sp, fontWeight = FontWeight.Bold) }
        }
    }
}
