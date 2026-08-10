package com.gibdd.officer.ui.screens

import android.widget.Toast
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Block
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.LocationOn
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import com.gibdd.officer.data.MsgKind
import com.gibdd.officer.data.OfficerMsg
import com.gibdd.officer.ui.OfficerViewModel
import com.gibdd.officer.ui.theme.Brand

@Composable
fun ConversationScreen(
    vm: OfficerViewModel,
    onBack: () -> Unit,
    onOpenMedia: (Int, Int) -> Unit,
    onOpenMap: (Double, Double, Int, String?) -> Unit,
) {
    val conv by vm.selectedConversation.collectAsState()
    val context = LocalContext.current
    var confirmBan by remember { mutableStateOf(false) }

    val c = conv
    if (c == null) {
        Box(Modifier.fillMaxSize().background(Brand.ChatBg), contentAlignment = Alignment.Center) {
            Text("Обращение не выбрано", color = Brand.InkMuted)
        }
        return
    }

    if (confirmBan) {
        AlertDialog(
            onDismissRequest = { confirmBan = false },
            title = { Text("Заблокировать очевидца?") },
            text = { Text("Очевидец ${c.number} не сможет отправлять сообщения. Первая блокировка — на 1 день, повторная — на 30 дней.") },
            confirmButton = {
                TextButton(onClick = {
                    confirmBan = false
                    vm.banAuthor(c.authorId) { ok, err ->
                        Toast.makeText(context, if (ok) "Очевидец заблокирован" else (err ?: "Ошибка"), Toast.LENGTH_SHORT).show()
                    }
                }) { Text("Заблокировать", color = Brand.Danger) }
            },
            dismissButton = { TextButton(onClick = { confirmBan = false }) { Text("Отмена") } },
        )
    }

    Column(Modifier.fillMaxSize().background(Brand.ChatBg)) {

        // Шапка
        Row(
            Modifier.fillMaxWidth().background(Brand.Blue).statusBarsPadding().padding(horizontal = 12.dp, vertical = 9.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Icon(
                Icons.AutoMirrored.Filled.ArrowBack, "Назад", tint = Color.White,
                modifier = Modifier.size(24.dp).clickable(onClick = onBack),
            )
            Spacer(Modifier.width(10.dp))
            Box(
                Modifier.size(38.dp).clip(CircleShape).background(Color(0x2EFFFFFF)),
                contentAlignment = Alignment.Center,
            ) { Text(c.shortId, fontSize = 12.sp, fontWeight = FontWeight.Bold, color = Color.White, fontFamily = Brand.IdFont) }
            Spacer(Modifier.width(10.dp))
            Column(Modifier.weight(1f)) {
                Text("Очевидец ${c.number}", fontSize = 15.sp, fontWeight = FontWeight.Bold, color = Color.White)
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Filled.Lock, null, tint = Brand.BlueHint, modifier = Modifier.size(13.dp))
                    Spacer(Modifier.width(4.dp))
                    Text("Только чтение", fontSize = 12.sp, color = Brand.BlueHint)
                }
            }
            Icon(
                Icons.Filled.Block, "Заблокировать", tint = Color.White,
                modifier = Modifier.size(23.dp).clickable { confirmBan = true },
            )
        }

        // Сообщения
        LazyColumn(
            modifier = Modifier.weight(1f).fillMaxWidth(),
            contentPadding = PaddingValues(horizontal = 14.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            item {
                Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
                    Text("Обращение · сегодня", fontSize = 12.sp, color = Brand.InkMuted)
                }
            }
            items(c.messages, key = { it.id }) { msg ->
                IncomingRow(msg, onOpenMedia = onOpenMedia, onOpenMap = onOpenMap)
            }
        }

        // Подвал — только чтение
        Row(
            Modifier.fillMaxWidth().background(Brand.Surface).navigationBarsPadding().padding(horizontal = 16.dp, vertical = 13.dp),
            horizontalArrangement = Arrangement.Center,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Icon(Icons.Filled.Lock, null, tint = Brand.InkMuted, modifier = Modifier.size(18.dp))
            Spacer(Modifier.width(8.dp))
            Text("Чтение обращения. Ответ очевидцу недоступен.", fontSize = 13.5.sp, color = Brand.InkMuted)
        }
    }
}

@Composable
private fun IncomingRow(
    msg: OfficerMsg,
    onOpenMedia: (Int, Int) -> Unit,
    onOpenMap: (Double, Double, Int, String?) -> Unit,
) {
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.Start) {
        when (msg.kind) {
            MsgKind.TEXT -> Column(
                Modifier.widthIn(max = 290.dp).clip(RoundedCornerShape(16.dp, 16.dp, 16.dp, 4.dp))
                    .background(Brand.Surface).padding(start = 13.dp, end = 13.dp, top = 9.dp, bottom = 7.dp),
            ) {
                Text(msg.text ?: "", color = Brand.Ink, fontSize = 15.sp, lineHeight = 20.sp)
                Text(msg.time, fontSize = 10.5.sp, color = Color(0xFFA0A7B0), modifier = Modifier.align(Alignment.End).padding(top = 3.dp))
            }

            MsgKind.PHOTO -> Column(
                Modifier.clip(RoundedCornerShape(16.dp, 16.dp, 16.dp, 4.dp)).background(Brand.Surface).padding(4.dp)
                    .clickable { onOpenMedia(msg.incidentId, 0) },
                horizontalAlignment = Alignment.End,
            ) {
                Box(
                    Modifier.size(width = 220.dp, height = 150.dp).clip(RoundedCornerShape(12.dp)).background(Color(0xFFE3E8EF)),
                    contentAlignment = Alignment.Center,
                ) {
                    val url = msg.media.firstOrNull()?.url
                    if (url != null) AsyncImage(model = url, contentDescription = "Фото", modifier = Modifier.fillMaxSize())
                    else Text("ФОТО С МЕСТА", color = Color(0xFF8A94A2), fontSize = 11.sp, fontFamily = Brand.IdFont)
                }
                if (msg.media.size > 1)
                    Text("+${msg.media.size - 1} ещё", color = Brand.InkMuted, fontSize = 11.sp, modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp))
                Text(msg.time, fontSize = 10.5.sp, color = Color(0xFFA0A7B0), modifier = Modifier.padding(end = 4.dp))
            }

            MsgKind.GEO -> Column(
                Modifier.width(236.dp).clip(RoundedCornerShape(16.dp, 16.dp, 16.dp, 4.dp)).background(Brand.Surface).padding(4.dp)
                    .clickable { onOpenMap(msg.lat ?: 0.0, msg.lon ?: 0.0, msg.incidentId, null) },
            ) {
                Box(Modifier.fillMaxWidth().height(118.dp).clip(RoundedCornerShape(12.dp)).background(Color(0xFFEAEEF3)), contentAlignment = Alignment.Center) {
                    Icon(Icons.Filled.LocationOn, null, tint = Brand.Blue, modifier = Modifier.size(30.dp))
                }
                Row(Modifier.padding(start = 7.dp, end = 7.dp, top = 7.dp, bottom = 2.dp), verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Filled.LocationOn, null, tint = Brand.Blue, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(6.dp))
                    Text(msg.addr ?: "Геолокация", color = Brand.Ink, fontSize = 12.5.sp, modifier = Modifier.weight(1f))
                    Text(msg.time, fontSize = 10.5.sp, color = Color(0xFFA0A7B0))
                }
                Text("Открыть на карте", color = Brand.Blue, fontSize = 12.sp, modifier = Modifier.padding(start = 13.dp, bottom = 4.dp))
            }
        }
    }
}
