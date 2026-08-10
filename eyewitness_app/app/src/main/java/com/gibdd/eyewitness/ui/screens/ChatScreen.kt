package com.gibdd.eyewitness.ui.screens

import android.Manifest
import android.content.Context
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.result.contract.ActivityResultContracts.PickVisualMedia
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AddCircle
import androidx.compose.material.icons.filled.ArrowUpward
import androidx.compose.material.icons.filled.LocationOn
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.PhotoCamera
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.FileProvider
import coil.compose.AsyncImage
import com.gibdd.eyewitness.data.ChatMessage
import com.gibdd.eyewitness.data.MessageKind
import com.gibdd.eyewitness.ui.MainViewModel
import com.gibdd.eyewitness.ui.components.MapArt
import com.gibdd.eyewitness.ui.theme.Brand
import java.io.File

@Composable
fun ChatScreen(
    vm: MainViewModel,
    onOpenPhoto: () -> Unit,
    onOpenGeo: () -> Unit,
    onOpenSettings: () -> Unit,
) {
    val context = LocalContext.current
    val witnessId by vm.witnessId.collectAsState()
    val messages by vm.messages.collectAsState()
    val draft by vm.draft.collectAsState()
    val listState = rememberLazyListState()

    var cameraUri by remember { mutableStateOf<android.net.Uri?>(null) }

    val galleryLauncher = rememberLauncherForActivityResult(PickVisualMedia()) { uri ->
        if (uri != null) { vm.setPendingPhoto(uri); onOpenPhoto() }
    }
    val cameraLauncher = rememberLauncherForActivityResult(ActivityResultContracts.TakePicture()) { ok ->
        if (ok && cameraUri != null) { vm.setPendingPhoto(cameraUri); onOpenPhoto() }
    }
    val cameraPermLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) { val uri = createImageUri(context); cameraUri = uri; cameraLauncher.launch(uri) }
    }

    LaunchedEffect(messages.size) {
        if (messages.isNotEmpty()) listState.animateScrollToItem(messages.size + 1)
    }

    Column(Modifier.fillMaxSize().background(Brand.ChatBg)) {

        Row(
            Modifier.fillMaxWidth().background(Brand.Surface).statusBarsPadding()
                .padding(start = 12.dp, end = 12.dp, top = 8.dp, bottom = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Box(
                Modifier.size(36.dp).clip(RoundedCornerShape(9.dp)).background(Brand.BlueTint),
                contentAlignment = Alignment.Center,
            ) { Icon(Icons.Filled.Shield, null, tint = Brand.Blue, modifier = Modifier.size(21.dp)) }
            Column(Modifier.weight(1f), horizontalAlignment = Alignment.CenterHorizontally) {
                Text("Анонимный ID", fontSize = 11.sp, color = Brand.InkMuted)
                Text(witnessId, fontSize = 14.sp, fontWeight = FontWeight.Bold, color = Brand.Ink, fontFamily = Brand.IdFont)
            }
            Box(
                Modifier.size(36.dp).clip(CircleShape).clickableNoRipple(onOpenSettings),
                contentAlignment = Alignment.Center,
            ) { Icon(Icons.Filled.MoreVert, "Настройки", tint = Color(0xFF9098A2)) }
        }
        Box(Modifier.fillMaxWidth().height(1.dp).background(Brand.Divider))

        LazyColumn(
            state = listState,
            modifier = Modifier.weight(1f).fillMaxWidth(),
            contentPadding = PaddingValues(horizontal = 14.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            item { InfoBanner() }
            item { DateChip("Сегодня") }
            items(messages, key = { it.id }) { msg -> OutgoingRow(msg) }
        }

        Row(
            Modifier.fillMaxWidth().background(Brand.Surface).navigationBarsPadding()
                .padding(horizontal = 10.dp, vertical = 9.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Icon(
                Icons.Filled.AddCircle, "Галерея", tint = Brand.Blue,
                modifier = Modifier.size(25.dp).clickableNoRipple {
                    galleryLauncher.launch(PickVisualMediaRequest(PickVisualMedia.ImageOnly))
                },
            )
            Icon(
                Icons.Filled.PhotoCamera, "Камера", tint = Color(0xFF6B7480),
                modifier = Modifier.size(24.dp).clickableNoRipple {
                    cameraPermLauncher.launch(Manifest.permission.CAMERA)
                },
            )
            Icon(
                Icons.Filled.LocationOn, "Геолокация", tint = Color(0xFF6B7480),
                modifier = Modifier.size(24.dp).clickableNoRipple(onOpenGeo),
            )
            Box(
                Modifier.weight(1f).clip(RoundedCornerShape(20.dp)).background(Brand.ChatBg)
                    .padding(horizontal = 14.dp, vertical = 10.dp),
            ) {
                if (draft.isEmpty()) Text("Сообщение…", color = Brand.InkMuted, fontSize = 15.sp)
                BasicTextField(
                    value = draft,
                    onValueChange = vm::onDraftChange,
                    textStyle = MaterialTheme.typography.bodyLarge.copy(color = Brand.Ink, fontSize = 15.sp),
                    modifier = Modifier.fillMaxWidth(),
                )
            }
            Box(
                Modifier.size(42.dp).clip(CircleShape).background(Brand.Blue).clickableNoRipple { vm.sendText() },
                contentAlignment = Alignment.Center,
            ) { Icon(Icons.Filled.ArrowUpward, "Отправить", tint = Color.White, modifier = Modifier.size(22.dp)) }
        }
    }
}

@Composable
private fun InfoBanner() {
    Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
        Text(
            "Сообщения видят только инспекторы ГИБДД. Это анонимный канал — ответы не приходят.",
            modifier = Modifier.fillMaxWidth(0.9f).clip(RoundedCornerShape(12.dp))
                .background(Brand.InfoBubble).padding(horizontal = 14.dp, vertical = 9.dp),
            color = Brand.InfoText, fontSize = 12.5.sp, lineHeight = 17.sp, textAlign = TextAlign.Center,
        )
    }
}

@Composable
private fun DateChip(text: String) {
    Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
        Text(text, fontSize = 12.sp, color = Brand.InkMuted)
    }
}

@Composable
private fun OutgoingRow(msg: ChatMessage) {
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
        when (msg.kind) {
            MessageKind.TEXT -> TextBubble(msg)
            MessageKind.PHOTO -> PhotoBubble(msg)
            MessageKind.GEO -> GeoBubble(msg)
        }
    }
}

@Composable
private fun TimeLabel(msg: ChatMessage, onBlue: Boolean) {
    val color = if (onBlue) Brand.BlueHint else Brand.InkMuted
    Text(
        if (msg.failed) "не отправлено" else if (msg.pending) "отправка…" else msg.time,
        fontSize = 10.5.sp,
        color = if (msg.failed) Color(0xFFFFD2D2) else color,
        modifier = Modifier.padding(top = 3.dp),
    )
}

@Composable
private fun TextBubble(msg: ChatMessage) {
    Column(
        Modifier.widthIn(max = 280.dp).clip(RoundedCornerShape(16.dp, 16.dp, 4.dp, 16.dp))
            .background(Brand.Blue).padding(start = 13.dp, end = 13.dp, top = 9.dp, bottom = 7.dp),
        horizontalAlignment = Alignment.End,
    ) {
        if (!msg.text.isNullOrEmpty()) Text(msg.text, color = Color.White, fontSize = 15.sp, lineHeight = 20.sp)
        TimeLabel(msg, onBlue = true)
    }
}

@Composable
private fun PhotoBubble(msg: ChatMessage) {
    Column(
        Modifier.clip(RoundedCornerShape(16.dp, 16.dp, 4.dp, 16.dp)).background(Brand.Blue).padding(4.dp),
        horizontalAlignment = Alignment.End,
    ) {
        val model = msg.localPhotoUri ?: msg.photoUrl
        Box(
            Modifier.size(width = 220.dp, height = 150.dp).clip(RoundedCornerShape(12.dp)).background(Color(0xFFE3E8EF)),
            contentAlignment = Alignment.Center,
        ) {
            if (model != null) AsyncImage(model = model, contentDescription = "Фото", modifier = Modifier.fillMaxSize())
            else Text("ФОТО С МЕСТА", color = Color(0xFF8A94A2), fontSize = 11.sp, fontFamily = Brand.IdFont)
        }
        if (!msg.text.isNullOrEmpty())
            Text(msg.text, color = Color.White, fontSize = 14.sp, modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp))
        Box(Modifier.padding(end = 4.dp)) { TimeLabel(msg, onBlue = true) }
    }
}

@Composable
private fun GeoBubble(msg: ChatMessage) {
    Column(
        Modifier.width(236.dp).clip(RoundedCornerShape(16.dp, 16.dp, 4.dp, 16.dp)).background(Brand.Blue).padding(4.dp),
    ) {
        Box(Modifier.fillMaxWidth().height(118.dp).clip(RoundedCornerShape(12.dp))) { MapArt(Modifier.fillMaxSize()) }
        Row(
            Modifier.padding(start = 7.dp, end = 7.dp, top = 7.dp, bottom = 2.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            Icon(Icons.Filled.LocationOn, null, tint = Color.White, modifier = Modifier.size(16.dp))
            Text(
                msg.addr ?: "Геолокация", color = Color.White, fontSize = 12.5.sp, lineHeight = 15.sp,
                modifier = Modifier.weight(1f), maxLines = 2, overflow = TextOverflow.Ellipsis,
            )
            TimeLabel(msg, onBlue = true)
        }
    }
}

@Composable
private fun Modifier.clickableNoRipple(onClick: () -> Unit): Modifier {
    val interaction = remember { MutableInteractionSource() }
    return this.clickable(interactionSource = interaction, indication = null, onClick = onClick)
}

private fun createImageUri(context: Context): android.net.Uri {
    val dir = File(context.cacheDir, "images").apply { mkdirs() }
    val file = File(dir, "cam_${System.currentTimeMillis()}.jpg")
    return FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
}
