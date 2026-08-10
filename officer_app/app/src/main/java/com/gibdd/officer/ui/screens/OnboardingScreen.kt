package com.gibdd.officer.ui.screens

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.QrCodeScanner
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.gibdd.officer.ui.OfficerViewModel
import com.gibdd.officer.ui.theme.Brand
import com.journeyapps.barcodescanner.ScanContract
import com.journeyapps.barcodescanner.ScanOptions

@Composable
fun OnboardingScreen(vm: OfficerViewModel, onOpenSettings: () -> Unit) {
    val enrolling by vm.enrolling.collectAsState()
    val error by vm.enrollError.collectAsState()
    var manual by remember { mutableStateOf("") }
    var showManual by remember { mutableStateOf(false) }

    val scanLauncher = rememberLauncherForActivityResult(ScanContract()) { result ->
        result.contents?.let { vm.enroll(it) }
    }
    fun launchScan() {
        val opts = ScanOptions().apply {
            setPrompt("Наведите камеру на штрих-код активации")
            setBeepEnabled(false)
            setOrientationLocked(true)
            setDesiredBarcodeFormats(ScanOptions.QR_CODE, ScanOptions.CODE_128)
        }
        scanLauncher.launch(opts)
    }

    Box(Modifier.fillMaxSize().background(Brand.Blue)) {
        Icon(
            Icons.Filled.Settings, "Настройки", tint = Brand.BlueHint,
            modifier = Modifier.align(Alignment.TopEnd).statusBarsPadding().padding(16.dp)
                .size(26.dp).clickable(onClick = onOpenSettings),
        )

        Column(
            Modifier.fillMaxSize().padding(28.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center,
        ) {
            Box(
                Modifier.size(72.dp).clip(RoundedCornerShape(18.dp)).background(Color(0x33FFFFFF)),
                contentAlignment = Alignment.Center,
            ) { Icon(Icons.Filled.Shield, null, tint = Color.White, modifier = Modifier.size(40.dp)) }

            Spacer(Modifier.height(20.dp))
            Text("Активация сотрудника", color = Color.White, fontSize = 22.sp, fontWeight = FontWeight.Bold)
            Spacer(Modifier.height(8.dp))
            Text(
                "Отсканируйте штрих-код, который выдал начальник или администратор. " +
                    "Устройство будет привязано к вашему номеру и роли.",
                color = Brand.BlueHint, fontSize = 14.sp, lineHeight = 20.sp, textAlign = TextAlign.Center,
            )

            Spacer(Modifier.height(28.dp))

            if (enrolling) {
                CircularProgressIndicator(color = Color.White)
            } else {
                Row(
                    Modifier.fillMaxWidth().clip(RoundedCornerShape(14.dp)).background(Color.White)
                        .clickable { launchScan() }.padding(vertical = 15.dp),
                    horizontalArrangement = Arrangement.Center,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Icon(Icons.Filled.QrCodeScanner, null, tint = Brand.Blue, modifier = Modifier.size(22.dp))
                    Spacer(Modifier.width(10.dp))
                    Text("Сканировать штрих-код", color = Brand.Blue, fontSize = 16.sp, fontWeight = FontWeight.Bold)
                }
                Spacer(Modifier.height(12.dp))
                Text(
                    if (showManual) "Скрыть ввод вручную" else "Ввести код вручную",
                    color = Color.White, fontSize = 14.sp,
                    modifier = Modifier.clickable { showManual = !showManual }.padding(8.dp),
                )
                if (showManual) {
                    Box(
                        Modifier.fillMaxWidth().clip(RoundedCornerShape(12.dp)).background(Color(0x26FFFFFF))
                            .padding(horizontal = 14.dp, vertical = 12.dp),
                    ) {
                        if (manual.isEmpty()) Text("Код активации", color = Brand.BlueHint, fontSize = 15.sp, fontFamily = Brand.IdFont)
                        BasicTextField(
                            value = manual, onValueChange = { manual = it.uppercase() },
                            textStyle = TextStyle(color = Color.White, fontSize = 15.sp, fontFamily = Brand.IdFont),
                            cursorBrush = androidx.compose.ui.graphics.SolidColor(Color.White),
                            modifier = Modifier.fillMaxWidth(),
                        )
                    }
                    Spacer(Modifier.height(10.dp))
                    Row(
                        Modifier.fillMaxWidth().clip(RoundedCornerShape(12.dp)).background(Brand.BlueDeep)
                            .clickable { vm.enroll(manual) }.padding(vertical = 13.dp),
                        horizontalArrangement = Arrangement.Center,
                    ) { Text("Активировать", color = Color.White, fontSize = 15.sp, fontWeight = FontWeight.Bold) }
                }
            }

            if (error != null) {
                Spacer(Modifier.height(16.dp))
                Text(error!!, color = Color(0xFFFFD2D2), fontSize = 14.sp, textAlign = TextAlign.Center)
            }
        }
    }
}
