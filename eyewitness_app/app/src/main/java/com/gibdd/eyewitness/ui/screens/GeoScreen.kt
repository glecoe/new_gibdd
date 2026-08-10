package com.gibdd.eyewitness.ui.screens

import android.Manifest
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.core.*
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.MyLocation
import androidx.compose.material.icons.filled.Sensors
import androidx.compose.material.icons.filled.StopCircle
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.gibdd.eyewitness.ui.MainViewModel
import com.gibdd.eyewitness.ui.components.MapArt
import com.gibdd.eyewitness.ui.theme.Brand
import java.util.Locale

@Composable
fun GeoScreen(vm: MainViewModel, onBack: () -> Unit) {
    val geo by vm.geo.collectAsState()
    val witnessId by vm.witnessId.collectAsState()

    val permLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { granted -> if (granted) vm.locateForGeoScreen() }

    LaunchedEffect(Unit) {
        permLauncher.launch(Manifest.permission.ACCESS_FINE_LOCATION)
    }

    Box(Modifier.fillMaxSize().background(Color(0xFFEAEEF3))) {

        // карта на весь экран
        MapArt(Modifier.fillMaxSize(), bg = Color(0xFFEAEEF3), grid = Color(0xFFDBE2EA), road = Color(0xFFD4DCE6), showPin = false)
        PulsingPin(live = geo.live, modifier = Modifier.align(Alignment.Center))

        Column(Modifier.fillMaxSize().statusBarsPadding()) {

            // верхняя строка: назад + карточка с ID
            Box(Modifier.fillMaxWidth().padding(12.dp)) {
                Icon(
                    Icons.AutoMirrored.Filled.ArrowBack, "Назад",
                    tint = Brand.Ink,
                    modifier = Modifier.align(Alignment.CenterStart).size(26.dp).clickable(onClick = onBack),
                )
                Column(
                    Modifier.align(Alignment.Center).clip(RoundedCornerShape(14.dp))
                        .background(Color.White).padding(horizontal = 18.dp, vertical = 8.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    Text("Анонимный ID", fontSize = 11.sp, color = Brand.InkMuted)
                    Text(witnessId, fontSize = 14.sp, fontWeight = FontWeight.Bold, fontFamily = Brand.IdFont)
                }
            }

            // баннер статуса
            Box(Modifier.fillMaxWidth().padding(horizontal = 14.dp), contentAlignment = Alignment.Center) {
                if (geo.live) {
                    Row(
                        Modifier.clip(RoundedCornerShape(22.dp)).background(Brand.Green)
                            .padding(horizontal = 14.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        BlinkingDot()
                        Text(
                            "Геолокация транслируется · ${formatElapsed(geo.elapsedSec)}",
                            color = Color.White, fontSize = 13.5.sp, fontWeight = FontWeight.Bold,
                        )
                    }
                } else {
                    Row(
                        Modifier.clip(RoundedCornerShape(22.dp)).background(Color.White)
                            .padding(horizontal = 14.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Box(Modifier.size(9.dp).clip(CircleShape).background(Color(0xFFB5BBC4)))
                        Text("Трансляция остановлена", color = Color(0xFF6B7480), fontSize = 13.5.sp, fontWeight = FontWeight.Bold)
                    }
                }
            }

            Spacer(Modifier.weight(1f))

            // нижний лист
            Column(
                Modifier.fillMaxWidth().clip(RoundedCornerShape(20.dp, 20.dp, 0.dp, 0.dp))
                    .background(Color.White).navigationBarsPadding()
                    .padding(start = 18.dp, end = 18.dp, top = 16.dp, bottom = 22.dp),
            ) {
                Box(
                    Modifier.size(width = 38.dp, height = 4.dp).clip(RoundedCornerShape(2.dp))
                        .background(Color(0xFFD9DEE6)).align(Alignment.CenterHorizontally),
                )
                Spacer(Modifier.height(14.dp))
                Row(verticalAlignment = Alignment.Top, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    Box(
                        Modifier.size(40.dp).clip(RoundedCornerShape(10.dp)).background(Brand.BlueTint),
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(Icons.Filled.MyLocation, null, tint = Brand.Blue, modifier = Modifier.size(22.dp))
                    }
                    Column(Modifier.weight(1f)) {
                        Text(
                            geo.addr ?: if (geo.resolving) "Определяем адрес…" else "Адрес недоступен",
                            fontSize = 15.sp, fontWeight = FontWeight.Bold, color = Brand.Ink,
                        )
                        Text(
                            coordsText(geo.lat, geo.lon),
                            fontSize = 13.sp, color = Brand.InkMuted, modifier = Modifier.padding(top = 2.dp),
                        )
                    }
                }
                Spacer(Modifier.height(16.dp))

                if (geo.live) {
                    Row(
                        Modifier.fillMaxWidth().height(50.dp).clip(RoundedCornerShape(14.dp))
                            .background(Brand.DangerBg).clickable { vm.toggleBroadcast() },
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.Center,
                    ) {
                        Icon(Icons.Filled.StopCircle, null, tint = Brand.Danger, modifier = Modifier.size(21.dp))
                        Spacer(Modifier.width(8.dp))
                        Text("Остановить трансляцию", color = Brand.Danger, fontSize = 15.sp, fontWeight = FontWeight.Bold)
                    }
                } else {
                    Row(
                        Modifier.fillMaxWidth().height(50.dp).clip(RoundedCornerShape(14.dp))
                            .background(Brand.Blue).clickable { vm.toggleBroadcast() },
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.Center,
                    ) {
                        Icon(Icons.Filled.Sensors, null, tint = Color.White, modifier = Modifier.size(21.dp))
                        Spacer(Modifier.width(8.dp))
                        Text("Транслировать геолокацию", color = Color.White, fontSize = 15.sp, fontWeight = FontWeight.Bold)
                    }
                }
            }
        }
    }
}

@Composable
private fun PulsingPin(live: Boolean, modifier: Modifier = Modifier) {
    val transition = rememberInfiniteTransition(label = "pin")
    val scale by transition.animateFloat(
        initialValue = 0.6f, targetValue = 2.4f,
        animationSpec = infiniteRepeatable(tween(2200, easing = LinearEasing), RepeatMode.Restart),
        label = "scale",
    )
    val ringAlpha by transition.animateFloat(
        initialValue = 0.55f, targetValue = 0f,
        animationSpec = infiniteRepeatable(tween(2200, easing = LinearEasing), RepeatMode.Restart),
        label = "alpha",
    )
    Box(modifier.size(88.dp), contentAlignment = Alignment.Center) {
        if (live) {
            Box(Modifier.size(44.dp).scale(scale).alpha(ringAlpha).clip(CircleShape).background(Brand.Green))
        }
        Box(Modifier.size(22.dp).clip(CircleShape).background(Color.White), contentAlignment = Alignment.Center) {
            Box(Modifier.size(14.dp).clip(CircleShape).background(Brand.Blue))
        }
    }
}

@Composable
private fun BlinkingDot() {
    val transition = rememberInfiniteTransition(label = "blink")
    val a by transition.animateFloat(
        initialValue = 1f, targetValue = 0.25f,
        animationSpec = infiniteRepeatable(tween(700), RepeatMode.Reverse),
        label = "a",
    )
    Box(Modifier.size(9.dp).alpha(a).clip(CircleShape).background(Color.White))
}

private fun formatElapsed(sec: Int): String =
    String.format(Locale.US, "%02d:%02d", sec / 60, sec % 60)

private fun coordsText(lat: Double?, lon: Double?): String =
    if (lat != null && lon != null)
        String.format(Locale.US, "%.4f, %.4f · GPS", lat, lon)
    else "координаты недоступны"
