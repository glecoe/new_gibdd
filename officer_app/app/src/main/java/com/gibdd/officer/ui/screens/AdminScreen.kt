package com.gibdd.officer.ui.screens

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.gibdd.officer.network.EnrollmentOut
import com.gibdd.officer.network.UserOut
import com.gibdd.officer.ui.OfficerViewModel
import com.gibdd.officer.ui.theme.Brand
import com.google.zxing.BarcodeFormat
import com.journeyapps.barcodescanner.BarcodeEncoder
import java.text.SimpleDateFormat
import java.util.Locale
import java.util.TimeZone

private fun roleLabel(role: String) = when (role) {
    "chief" -> "Начальник"
    "admin" -> "Администратор"
    "inspector" -> "Инспектор"
    else -> role
}

private val isoIn = SimpleDateFormat("yyyy-MM-dd'T'HH:mm:ss", Locale.US).apply { timeZone = TimeZone.getTimeZone("UTC") }
private val dmy = SimpleDateFormat("dd.MM.yy HH:mm", Locale.getDefault())
private fun fmtDate(s: String?): String {
    if (s.isNullOrBlank()) return ""
    return try { dmy.format(isoIn.parse(s.substringBefore(".").removeSuffix("Z"))!!) } catch (_: Exception) { "" }
}

@Composable
fun AdminScreen(vm: OfficerViewModel, onBack: () -> Unit) {
    val session by vm.session.collectAsState()
    val users by vm.users.collectAsState()
    val enrollments by vm.enrollments.collectAsState()
    val created by vm.lastCreatedCode.collectAsState()

    var role by remember { mutableStateOf("inspector") }

    LaunchedEffect(Unit) { vm.loadUsers(); vm.loadEnrollments() }

    created?.let { token -> QrDialog(token, onClose = { vm.clearLastCreatedCode() }) }

    Column(Modifier.fillMaxSize().background(Brand.ChatBg)) {
        Row(
            Modifier.fillMaxWidth().background(Brand.Blue).statusBarsPadding().padding(horizontal = 12.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Icon(Icons.AutoMirrored.Filled.ArrowBack, "Назад", tint = Color.White, modifier = Modifier.size(24.dp).clickable(onClick = onBack))
            Spacer(Modifier.width(12.dp))
            Text("Управление", color = Color.White, fontSize = 18.sp, fontWeight = FontWeight.Bold)
        }

        LazyColumn(Modifier.weight(1f).fillMaxWidth(), contentPadding = PaddingValues(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {

            item { SectionTitle("Добавить сотрудника") }
            item {
                Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(14.dp)).background(Brand.Surface).padding(14.dp)) {
                    Text("Роль нового сотрудника", fontSize = 13.sp, color = Brand.InkSoft)
                    Spacer(Modifier.height(10.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        RoleChip("Инспектор", role == "inspector") { role = "inspector" }
                        if (session.isChief) RoleChip("Администратор", role == "admin") { role = "admin" }
                    }
                    Spacer(Modifier.height(14.dp))
                    Row(
                        Modifier.fillMaxWidth().clip(RoundedCornerShape(12.dp)).background(Brand.Blue)
                            .clickable { vm.createEnrollment(role) { _, _ -> } }.padding(vertical = 13.dp),
                        horizontalArrangement = Arrangement.Center,
                    ) { Text("Создать штрих-код", color = Color.White, fontSize = 15.sp, fontWeight = FontWeight.Bold) }
                    Text(
                        "Покажите штрих-код сотруднику — он отсканирует его при активации.",
                        fontSize = 12.sp, color = Brand.InkMuted, modifier = Modifier.padding(top = 8.dp),
                    )
                }
            }

            item { SectionTitle("Сотрудники (${users.size})") }
            items(users, key = { "u${it.id}" }) { u -> UserRow(u, session.isChief, vm) }

            item { SectionTitle("Выданные коды (${enrollments.size})") }
            items(enrollments, key = { "e${it.id}" }) { t -> EnrollmentRow(t, vm) }
            item { Spacer(Modifier.height(20.dp)) }
        }
    }
}

@Composable
private fun SectionTitle(text: String) {
    Text(text.uppercase(), fontSize = 13.sp, fontWeight = FontWeight.Bold, color = Color(0xFF3A4250), modifier = Modifier.padding(top = 6.dp, bottom = 2.dp))
}

@Composable
private fun RoleChip(label: String, selected: Boolean, onClick: () -> Unit) {
    Box(
        Modifier.clip(RoundedCornerShape(20.dp))
            .background(if (selected) Brand.Blue else Brand.BlueTint)
            .clickable(onClick = onClick).padding(horizontal = 16.dp, vertical = 9.dp),
    ) { Text(label, color = if (selected) Color.White else Brand.Blue, fontSize = 14.sp, fontWeight = FontWeight.Bold) }
}

@Composable
private fun UserRow(u: UserOut, isChief: Boolean, vm: OfficerViewModel) {
    val number = "#" + String.format(Locale.US, "%06d", u.id)
    Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(12.dp)).background(Brand.Surface).padding(14.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(Modifier.size(40.dp).clip(CircleShape).background(Brand.BlueTint), contentAlignment = Alignment.Center) {
                Text(number.takeLast(3), fontSize = 12.sp, fontWeight = FontWeight.Bold, color = Brand.Blue, fontFamily = Brand.IdFont)
            }
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f)) {
                Text(u.fullName?.ifBlank { null } ?: "Сотрудник $number", fontSize = 15.sp, fontWeight = FontWeight.Bold, color = Brand.Ink)
                Text("$number · ${roleLabel(u.role)}${if (!u.isActive) " · отключён" else ""}", fontSize = 12.5.sp, color = Brand.InkMuted)
            }
            if (isChief && u.role != "chief") {
                Text("Отключить", color = Brand.Danger, fontSize = 13.sp, modifier = Modifier.clickable { vm.deactivate(u.id) }.padding(6.dp))
            }
        }
        if (u.createdByName != null) {
            Text("Добавил: ${u.createdByName} · ${fmtDate(u.createdAt)}", fontSize = 12.sp, color = Brand.InkSoft, modifier = Modifier.padding(top = 6.dp))
        }
    }
}

@Composable
private fun EnrollmentRow(t: EnrollmentOut, vm: OfficerViewModel) {
    Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(12.dp)).background(Brand.Surface).padding(14.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text(t.code, fontSize = 14.sp, fontWeight = FontWeight.Bold, color = Brand.Ink, fontFamily = Brand.IdFont)
                Text(roleLabel(t.role), fontSize = 12.5.sp, color = Brand.InkMuted)
            }
            val status = if (t.used) "использован" else "ожидает"
            Text(status, fontSize = 12.sp, color = if (t.used) Brand.Green else Brand.InkSoft)
            if (!t.used) {
                Spacer(Modifier.width(10.dp))
                Text("Отозвать", color = Brand.Danger, fontSize = 13.sp, modifier = Modifier.clickable { vm.revokeEnrollment(t.id) }.padding(start = 4.dp))
            }
        }
        val tail = if (t.used && t.usedByName != null) "Активировал: ${t.usedByName} · ${fmtDate(t.usedAt)}"
        else "Создал: ${t.createdByName ?: "—"} · ${fmtDate(t.createdAt)}"
        Text(tail, fontSize = 12.sp, color = Brand.InkSoft, modifier = Modifier.padding(top = 6.dp))
    }
}

@Composable
private fun QrDialog(token: EnrollmentOut, onClose: () -> Unit) {
    val bitmap = remember(token.code) {
        try { BarcodeEncoder().encodeBitmap(token.code, BarcodeFormat.QR_CODE, 600, 600) } catch (_: Exception) { null }
    }
    AlertDialog(
        onDismissRequest = onClose,
        confirmButton = { TextButton(onClick = onClose) { Text("Готово") } },
        title = { Text("Штрих-код · ${roleLabel(token.role)}") },
        text = {
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                if (bitmap != null) {
                    Image(bitmap.asImageBitmap(), "QR", modifier = Modifier.size(220.dp))
                }
                Spacer(Modifier.height(10.dp))
                Text(token.code, fontSize = 15.sp, fontWeight = FontWeight.Bold, fontFamily = Brand.IdFont, color = Brand.Ink)
                Spacer(Modifier.height(6.dp))
                Text("Дайте сотруднику отсканировать этот код в приложении. Код одноразовый.", fontSize = 12.5.sp, color = Brand.InkMuted)
            }
        },
    )
}
