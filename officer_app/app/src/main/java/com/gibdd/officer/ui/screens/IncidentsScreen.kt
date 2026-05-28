package com.gibdd.officer.ui.screens

import android.widget.Toast
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.gibdd.officer.network.IncidentOut
import com.gibdd.officer.ui.OfficerViewModel
import kotlinx.coroutines.delay

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun IncidentsScreen(
    vm: OfficerViewModel,
    onOpenAdmin: () -> Unit,
    onOpenSettings: () -> Unit,
    onOpenMap: (lat: Double, lon: Double, incidentId: Int, description: String?) -> Unit,
    onOpenMedia: (incidentId: Int, startIndex: Int) -> Unit,
    onLogout: () -> Unit,
) {
    val session by vm.session.collectAsState()
    val onPatrol by vm.onPatrol.collectAsState()
    val incidents by vm.incidents.collectAsState()
    val context = LocalContext.current

    val isAdminOrChief = session.role == "admin" || session.role == "chief"

    // Инцидент, для которого показываем диалог подтверждения бана
    var banTarget by remember { mutableStateOf<IncidentOut?>(null) }

    LaunchedEffect(Unit) {
        vm.refreshPatrolStatus()
        vm.loadIncidents()
    }

    // Опрос сервера, пока на патруле
    LaunchedEffect(onPatrol) {
        while (onPatrol) {
            vm.loadIncidents()
            delay(15_000)
        }
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    Column {
                        Text("Сообщения очевидцев")
                        Text(
                            roleLabel(session.role) + (if (session.name.isNotBlank()) " · ${session.name}" else ""),
                            style = MaterialTheme.typography.labelSmall,
                        )
                    }
                },
                actions = {
                    if (isAdminOrChief) {
                        IconButton(onClick = onOpenAdmin) {
                            Icon(Icons.Default.AdminPanelSettings, contentDescription = "Админ")
                        }
                    }
                    IconButton(onClick = onOpenSettings) {
                        Icon(Icons.Default.Settings, contentDescription = "Настройки")
                    }
                    IconButton(onClick = onLogout) {
                        Icon(Icons.Default.Logout, contentDescription = "Выход")
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.primary,
                    titleContentColor = MaterialTheme.colorScheme.onPrimary,
                    actionIconContentColor = MaterialTheme.colorScheme.onPrimary,
                ),
            )
        }
    ) { padding ->
        Column(Modifier.padding(padding).fillMaxSize()) {

            PatrolButton(onPatrol = onPatrol, onClick = { vm.togglePatrol() })

            if (!onPatrol) {
                Text(
                    "Вы не на патруле. Уведомления о новых сообщениях не приходят.",
                    style = MaterialTheme.typography.bodySmall,
                    color = Color.Gray,
                    modifier = Modifier.padding(horizontal = 16.dp),
                )
            }

            Spacer(Modifier.height(8.dp))

            if (incidents.isEmpty()) {
                Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    Text("Сообщений нет", color = Color.Gray)
                }
            } else {
                LazyColumn(
                    contentPadding = PaddingValues(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    items(incidents, key = { it.id }) { item ->
                        IncidentCard(
                            item = item,
                            onOpenMap = { lat, lon ->
                                onOpenMap(lat, lon, item.id, item.description)
                            },
                            onOpenMedia = { index -> onOpenMedia(item.id, index) },
                            onBan = { banTarget = item },
                        )
                    }
                }
            }
        }
    }

    // Диалог подтверждения бана
    banTarget?.let { target ->
        AlertDialog(
            onDismissRequest = { banTarget = null },
            title = { Text("Заблокировать очевидца?") },
            text = {
                Text(
                    "Автор сообщения #${target.id} будет заблокирован и не сможет " +
                            "отправлять сообщения. Первая блокировка — на 1 день, повторная — на 30 дней."
                )
            },
            confirmButton = {
                TextButton(onClick = {
                    vm.banAuthor(target.authorId) { ok, err ->
                        Toast.makeText(
                            context,
                            if (ok) "Пользователь заблокирован" else (err ?: "Ошибка"),
                            Toast.LENGTH_SHORT,
                        ).show()
                    }
                    banTarget = null
                }) { Text("Заблокировать", color = MaterialTheme.colorScheme.error) }
            },
            dismissButton = {
                TextButton(onClick = { banTarget = null }) { Text("Отмена") }
            },
        )
    }
}

@Composable
private fun PatrolButton(onPatrol: Boolean, onClick: () -> Unit) {
    val color = if (onPatrol) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.tertiary
    Button(
        onClick = onClick,
        modifier = Modifier
            .fillMaxWidth()
            .padding(16.dp)
            .height(56.dp),
        shape = RoundedCornerShape(12.dp),
        colors = ButtonDefaults.buttonColors(containerColor = color),
    ) {
        Icon(
            if (onPatrol) Icons.Default.Stop else Icons.Default.PlayArrow,
            contentDescription = null,
        )
        Spacer(Modifier.width(8.dp))
        Text(
            if (onPatrol) "Закончить патруль" else "Начать патруль",
            fontWeight = FontWeight.Bold,
        )
    }
}

@Composable
private fun IncidentCard(
    item: IncidentOut,
    onOpenMap: (lat: Double, lon: Double) -> Unit,
    onOpenMedia: (startIndex: Int) -> Unit,
    onBan: () -> Unit,
) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        elevation = CardDefaults.cardElevation(defaultElevation = 2.dp),
    ) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(
                Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text("Сообщение #${item.id}", fontWeight = FontWeight.Bold)
                Text(
                    item.createdAt.take(19).replace("T", " "),
                    style = MaterialTheme.typography.labelSmall,
                    color = Color.Gray,
                )
            }

            if (!item.description.isNullOrBlank()) {
                Text(item.description, style = MaterialTheme.typography.bodyMedium)
            }

            // Превью медиа: тап открывает фуллскрин-вьювер
            if (item.media.isNotEmpty()) {
                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    itemsIndexed(item.media) { index, media ->
                        Box(
                            modifier = Modifier
                                .size(100.dp)
                                .clip(RoundedCornerShape(8.dp))
                                .clickable { onOpenMedia(index) },
                        ) {
                            AsyncImage(
                                model = media.url,
                                contentDescription = null,
                                modifier = Modifier.fillMaxSize(),
                                contentScale = ContentScale.Crop,
                            )
                            if (media.mediaType == "video") {
                                Box(
                                    modifier = Modifier
                                        .fillMaxSize()
                                        .background(Color.Black.copy(alpha = 0.3f)),
                                    contentAlignment = Alignment.Center,
                                ) {
                                    Icon(
                                        Icons.Default.PlayCircle,
                                        contentDescription = "Видео",
                                        tint = Color.White,
                                        modifier = Modifier.size(40.dp),
                                    )
                                }
                            }
                        }
                    }
                }
            }

            if (item.latitude != null && item.longitude != null) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(6.dp))
                        .clickable { onOpenMap(item.latitude, item.longitude) }
                        .padding(vertical = 4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Icon(
                        Icons.Default.LocationOn,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp),
                        tint = MaterialTheme.colorScheme.primary,
                    )
                    Spacer(Modifier.width(4.dp))
                    Text(
                        "%.5f, %.5f · Показать на карте".format(item.latitude, item.longitude),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.primary,
                    )
                }
            }

            // Кнопка блокировки автора сообщения
            OutlinedButton(
                onClick = onBan,
                colors = ButtonDefaults.outlinedButtonColors(
                    contentColor = MaterialTheme.colorScheme.error,
                ),
            ) {
                Icon(Icons.Default.Block, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(4.dp))
                Text("Заблокировать очевидца")
            }
        }
    }
}

private fun roleLabel(role: String): String = when (role) {
    "inspector" -> "Инспектор"
    "admin" -> "Администратор"
    "chief" -> "Начальник"
    else -> role
}
