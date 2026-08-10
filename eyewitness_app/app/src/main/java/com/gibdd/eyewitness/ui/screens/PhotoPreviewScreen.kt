package com.gibdd.eyewitness.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowUpward
import androidx.compose.material.icons.filled.Close
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import com.gibdd.eyewitness.ui.MainViewModel
import com.gibdd.eyewitness.ui.theme.Brand

private val DarkBg = Color(0xFF0E1116)
private val DarkField = Color(0xFF1B2027)

@Composable
fun PhotoPreviewScreen(vm: MainViewModel, onDone: () -> Unit) {
    val uri by vm.pendingPhoto.collectAsState()
    var caption by remember { mutableStateOf("") }

    LaunchedEffect(uri) { if (uri == null) onDone() }
    val photo = uri ?: return

    Column(Modifier.fillMaxSize().background(DarkBg).statusBarsPadding().navigationBarsPadding()) {
        Row(
            Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Icon(
                Icons.Filled.Close, "Отмена", tint = Color.White,
                modifier = Modifier.size(24.dp).clickable { vm.clearPendingPhoto(); onDone() },
            )
            Text("Прикрепить фото", color = Color.White, fontSize = 16.sp, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f))
        }

        Box(
            Modifier.weight(1f).fillMaxWidth().padding(horizontal = 14.dp, vertical = 4.dp)
                .clip(RoundedCornerShape(14.dp)).background(Color(0xFF1B2027)),
            contentAlignment = Alignment.Center,
        ) {
            AsyncImage(model = photo, contentDescription = "Снимок", modifier = Modifier.fillMaxSize())
            Box(
                Modifier.align(Alignment.TopStart).padding(12.dp).clip(RoundedCornerShape(20.dp))
                    .background(Color(0x73000000)).padding(horizontal = 9.dp, vertical = 5.dp),
            ) { Text("Фото с места происшествия", color = Color.White, fontSize = 11.sp) }
        }

        Box(
            Modifier.fillMaxWidth().padding(start = 14.dp, end = 14.dp, top = 8.dp)
                .clip(RoundedCornerShape(20.dp)).background(DarkField).padding(horizontal = 14.dp, vertical = 11.dp),
        ) {
            if (caption.isEmpty()) Text("Добавьте описание…", color = Color(0xFF8A94A2), fontSize = 14.sp)
            BasicTextField(
                value = caption, onValueChange = { caption = it },
                textStyle = TextStyle(color = Color.White, fontSize = 14.sp),
                cursorBrush = androidx.compose.ui.graphics.SolidColor(Brand.Blue),
                modifier = Modifier.fillMaxWidth(),
            )
        }

        Row(
            Modifier.fillMaxWidth().padding(start = 14.dp, end = 14.dp, top = 12.dp, bottom = 18.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Spacer(Modifier.weight(1f))
            Row(
                Modifier.height(48.dp).clip(RoundedCornerShape(24.dp)).background(Brand.Blue)
                    .clickable { vm.sendPhoto(photo, caption); vm.clearPendingPhoto(); onDone() }
                    .padding(horizontal = 20.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Text("Отправить", color = Color.White, fontSize = 15.sp, fontWeight = FontWeight.Bold)
                Icon(Icons.Filled.ArrowUpward, null, tint = Color.White, modifier = Modifier.size(20.dp))
            }
        }
    }
}
