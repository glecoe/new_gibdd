package com.gibdd.officer.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AdminPanelSettings
import androidx.compose.material.icons.filled.ChatBubble
import androidx.compose.material.icons.filled.LocationOn
import androidx.compose.material.icons.filled.PhotoCamera
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.gibdd.officer.data.Conversation
import com.gibdd.officer.data.MsgKind
import com.gibdd.officer.ui.OfficerViewModel
import com.gibdd.officer.ui.theme.Brand

@Composable
fun ConversationsScreen(
    vm: OfficerViewModel,
    onOpenAdmin: () -> Unit,
    onOpenSettings: () -> Unit,
    onOpenConversation: (Int) -> Unit,
) {
    val session by vm.session.collectAsState()
    val conversations by vm.conversations.collectAsState()
    var query by remember { mutableStateOf("") }

    LaunchedEffect(Unit) { vm.loadIncidents() }

    val filtered = remember(conversations, query) {
        if (query.isBlank()) conversations
        else conversations.filter {
            it.number.contains(query, true) || it.lastText.contains(query, true)
        }
    }

    Column(Modifier.fillMaxSize().background(Brand.Surface)) {

        // Шапка
        Column(Modifier.fillMaxWidth().background(Brand.Blue).statusBarsPadding().padding(10.dp, 10.dp, 10.dp, 14.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(
                    Icons.Filled.Settings, "Настройки", tint = Color.White,
                    modifier = Modifier.size(23.dp).clickable(onClick = onOpenSettings),
                )
                Column(Modifier.weight(1f), horizontalAlignment = Alignment.CenterHorizontally) {
                    Text("Инспектор · ID", fontSize = 11.sp, color = Brand.BlueHint)
                    Text(session.number, fontSize = 14.sp, fontWeight = FontWeight.Bold, color = Color.White, fontFamily = Brand.IdFont)
                }
                if (session.isAdminOrChief) {
                    Icon(
                        Icons.Filled.AdminPanelSettings, "Управление", tint = Color.White,
                        modifier = Modifier.size(23.dp).clickable(onClick = onOpenAdmin),
                    )
                } else {
                    Spacer(Modifier.size(23.dp))
                }
            }
            Spacer(Modifier.height(12.dp))
            Row(
                Modifier.fillMaxWidth().clip(RoundedCornerShape(11.dp)).background(Color(0x29FFFFFF))
                    .padding(horizontal = 12.dp, vertical = 9.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Icon(Icons.Filled.Search, null, tint = Brand.BlueHint, modifier = Modifier.size(20.dp))
                Spacer(Modifier.width(8.dp))
                Box(Modifier.weight(1f)) {
                    if (query.isEmpty()) Text("Поиск по ID или тексту", fontSize = 14.sp, color = Brand.BlueHint)
                    BasicTextField(
                        value = query, onValueChange = { query = it },
                        textStyle = TextStyle(color = Color.White, fontSize = 14.sp),
                        cursorBrush = androidx.compose.ui.graphics.SolidColor(Color.White),
                        modifier = Modifier.fillMaxWidth(),
                    )
                }
            }
        }

        Row(
            Modifier.fillMaxWidth().padding(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 6.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Text("ВХОДЯЩИЕ ОБРАЩЕНИЯ", fontSize = 13.sp, fontWeight = FontWeight.Bold, color = Color(0xFF3A4250), letterSpacing = 0.04.sp)
            Text("${conversations.size} активных", fontSize = 12.sp, color = Brand.InkMuted)
        }

        if (filtered.isEmpty()) {
            Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                Text("Обращений пока нет", color = Brand.InkMuted, fontSize = 15.sp)
            }
        } else {
            LazyColumn(Modifier.weight(1f).fillMaxWidth()) {
                items(filtered, key = { it.authorId }) { conv ->
                    ConversationRow(conv) { onOpenConversation(conv.authorId) }
                }
            }
        }
    }
}

private fun iconFor(kind: MsgKind): ImageVector = when (kind) {
    MsgKind.GEO -> Icons.Filled.LocationOn
    MsgKind.PHOTO -> Icons.Filled.PhotoCamera
    MsgKind.TEXT -> Icons.Filled.ChatBubble
}

@Composable
private fun ConversationRow(conv: Conversation, onClick: () -> Unit) {
    Row(
        Modifier.fillMaxWidth().clickable(onClick = onClick).padding(horizontal = 16.dp, vertical = 13.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(Modifier.size(46.dp)) {
            Box(
                Modifier.fillMaxSize().clip(CircleShape).background(Brand.BlueTint),
                contentAlignment = Alignment.Center,
            ) { Text(conv.shortId, fontSize = 13.sp, fontWeight = FontWeight.Bold, color = Brand.Blue, fontFamily = Brand.IdFont) }
            if (conv.live) {
                Box(
                    Modifier.align(Alignment.BottomEnd).size(14.dp).clip(CircleShape).background(Color.White),
                    contentAlignment = Alignment.Center,
                ) { Box(Modifier.size(10.dp).clip(CircleShape).background(Brand.Green)) }
            }
        }
        Spacer(Modifier.width(13.dp))
        Column(Modifier.weight(1f)) {
            Text("Очевидец ${conv.number}", fontSize = 15.sp, fontWeight = FontWeight.Bold, color = Brand.Ink)
            Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(top = 2.dp)) {
                Icon(iconFor(conv.lastKind), null, tint = Brand.InkMuted, modifier = Modifier.size(15.dp))
                Spacer(Modifier.width(5.dp))
                Text(conv.lastText, fontSize = 13.5.sp, color = Brand.InkSoft, maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
        }
        Spacer(Modifier.width(8.dp))
        Column(horizontalAlignment = Alignment.End) {
            Text(conv.time, fontSize = 12.sp, color = Brand.InkMuted)
            if (conv.unread > 0) {
                Spacer(Modifier.height(5.dp))
                Box(
                    Modifier.defaultMinSize(minWidth = 20.dp, minHeight = 20.dp).clip(CircleShape).background(Brand.Blue)
                        .padding(horizontal = 6.dp),
                    contentAlignment = Alignment.Center,
                ) { Text("${conv.unread}", color = Color.White, fontSize = 12.sp, fontWeight = FontWeight.Bold) }
            }
        }
    }
    Box(Modifier.fillMaxWidth().height(1.dp).background(Brand.RowDivider))
}
