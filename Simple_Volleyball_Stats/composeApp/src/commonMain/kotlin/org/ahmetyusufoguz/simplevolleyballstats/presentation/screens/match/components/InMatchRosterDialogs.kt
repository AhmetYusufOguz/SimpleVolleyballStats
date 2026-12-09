package org.ahmetyusufoguz.simplevolleyballstats.presentation.screens.match.components

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.EditNote
import androidx.compose.material.icons.filled.PersonAdd
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import org.ahmetyusufoguz.simplevolleyballstats.domain.model.CourtPosition
import org.ahmetyusufoguz.simplevolleyballstats.domain.model.Player
import org.ahmetyusufoguz.simplevolleyballstats.domain.model.PlayerPosition

/**
 * Maç anında hızlı oyuncu ekleme penceresi.
 * Sadece forma numarası zorunludur; ad, rol ve oyuncu notu opsiyoneldir.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun InMatchAddPlayerDialog(
    teamName: String,
    existingNumbers: Set<Int>,
    errorMessage: String?,
    onAddPlayer: (number: Int, name: String, position: PlayerPosition?, notes: String?) -> Unit,
    onDismiss: () -> Unit
) {
    var numberText by remember { mutableStateOf("") }
    var nameText by remember { mutableStateOf("") }
    var notesText by remember { mutableStateOf("") }
    var selectedPosition by remember { mutableStateOf<PlayerPosition?>(null) }

    val numberInt = numberText.toIntOrNull()
    val isDuplicate = numberInt != null && numberInt in existingNumbers
    val isValid = numberInt != null && numberInt in 1..99 && !isDuplicate

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Surface(
            shape = RoundedCornerShape(20.dp),
            color = MaterialTheme.colorScheme.surface,
            tonalElevation = 6.dp,
            modifier = Modifier
                .fillMaxWidth(0.75f)
                .widthIn(max = 620.dp)
        ) {
            Column(
                modifier = Modifier.padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        text = "$teamName • Oyuncu Ekle",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        TextButton(onClick = onDismiss) {
                            Text("İptal")
                        }
                        Button(
                            onClick = {
                                val num = numberInt ?: return@Button
                                onAddPlayer(num, nameText.trim(), selectedPosition, notesText.trim().ifBlank { null })
                            },
                            enabled = isValid
                        ) {
                            Text("Ekle (Yedeklere)")
                        }
                    }
                }

                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = numberText,
                        onValueChange = { if (it.length <= 2) numberText = it.filter { ch -> ch.isDigit() } },
                        label = { Text("No *") },
                        placeholder = { Text("1-99") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        singleLine = true,
                        isError = isDuplicate,
                        modifier = Modifier.weight(0.25f)
                    )
                    OutlinedTextField(
                        value = nameText,
                        onValueChange = { nameText = it },
                        label = { Text("İsim (Opsiyonel)") },
                        placeholder = { Text("Boş bırakılabilir") },
                        singleLine = true,
                        modifier = Modifier.weight(0.35f)
                    )
                    OutlinedTextField(
                        value = notesText,
                        onValueChange = { notesText = it },
                        label = { Text("Oyuncu Notu (Opsiyonel)") },
                        placeholder = { Text("Raporda görünür...") },
                        singleLine = true,
                        modifier = Modifier.weight(0.40f)
                    )
                }

                if (isDuplicate) {
                    Text(
                        text = "#$numberInt numaralı oyuncu zaten takımda mevcut.",
                        color = MaterialTheme.colorScheme.error,
                        style = MaterialTheme.typography.bodySmall
                    )
                } else if (errorMessage != null) {
                    Text(
                        text = errorMessage,
                        color = MaterialTheme.colorScheme.error,
                        style = MaterialTheme.typography.bodySmall
                    )
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Text(
                        text = "Rol:",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    FilterChip(
                        selected = selectedPosition == null,
                        onClick = { selectedPosition = null },
                        label = { Text("?", fontSize = 12.sp, fontWeight = FontWeight.Bold) }
                    )
                    PlayerPosition.entries.forEach { pos ->
                        FilterChip(
                            selected = selectedPosition == pos,
                            onClick = {
                                selectedPosition = if (selectedPosition == pos) null else pos
                            },
                            label = { Text(pos.shortName, fontSize = 12.sp, fontWeight = FontWeight.Bold) }
                        )
                    }
                }
            }
        }
    }
}

/**
 * Tek bir oyuncunun ismini ve notunu hızlıca düzenleme penceresi (maç anında doğrudan açılabilir).
 */
@Composable
fun QuickPlayerNoteDialog(
    player: Player,
    onSave: (newName: String, newNotes: String?) -> Unit,
    onDismiss: () -> Unit
) {
    var tempName by remember(player) { mutableStateOf(player.name) }
    var tempNotes by remember(player) { mutableStateOf(player.notes ?: "") }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Surface(
            shape = RoundedCornerShape(20.dp),
            color = MaterialTheme.colorScheme.surface,
            tonalElevation = 6.dp,
            modifier = Modifier
                .fillMaxWidth(0.72f)
                .widthIn(max = 560.dp)
        ) {
            Column(
                modifier = Modifier
                    .padding(16.dp)
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        text = "#${player.number} ${player.name.ifBlank { "Oyuncu" }} • İsim & Not",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier.weight(1f)
                    )
                    TextButton(onClick = onDismiss) {
                        Text("İptal")
                    }
                    Spacer(Modifier.width(4.dp))
                    Button(onClick = {
                        onSave(tempName.trim(), tempNotes.trim().ifBlank { null })
                    }) {
                        Text("Kaydet")
                    }
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    OutlinedTextField(
                        value = tempName,
                        onValueChange = { tempName = it },
                        label = { Text("Oyuncu Adı (Opsiyonel)") },
                        singleLine = true,
                        modifier = Modifier.weight(0.42f)
                    )
                    OutlinedTextField(
                        value = tempNotes,
                        onValueChange = { tempNotes = it },
                        label = { Text("Oyuncu Notu (Her raporda görünür)") },
                        placeholder = { Text("Örn: Servisi üzerine at, çapraza hücum ediyor...") },
                        minLines = 2,
                        maxLines = 4,
                        modifier = Modifier.weight(0.58f)
                    )
                }
            }
        }
    }
}

/**
 * Maç anında takım kadrosu, rol ve oyuncu notu düzenleme penceresi.
 * - Tüm oyuncuların (sahadakiler + yedekler) rolünü (P, PÇ, KS, OO, L, ?) tek dokunuşla günceller
 * - Oyuncu adını ve oyuncu notunu düzenlemeye izin verir
 * - Üstten "+ Oyuncu Ekle" penceresini açabilir
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun InMatchRosterEditDialog(
    teamName: String,
    players: List<Player>,
    courtPositions: Map<CourtPosition, Player>,
    onUpdatePlayer: (Player, String, PlayerPosition?, String?) -> Unit,
    onOpenAddPlayer: () -> Unit,
    onDismiss: () -> Unit
) {
    val courtPositionByPlayerId = remember(courtPositions) {
        courtPositions.entries.associate { (pos, player) -> player.id to pos }
    }
    var editingPlayer by remember { mutableStateOf<Player?>(null) }

    if (editingPlayer != null) {
        val target = editingPlayer!!
        QuickPlayerNoteDialog(
            player = target,
            onSave = { newName, newNotes ->
                onUpdatePlayer(target, newName, target.position, newNotes)
                editingPlayer = null
            },
            onDismiss = { editingPlayer = null }
        )
    }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Surface(
            shape = RoundedCornerShape(20.dp),
            color = MaterialTheme.colorScheme.surface,
            tonalElevation = 6.dp,
            modifier = Modifier
                .fillMaxWidth(0.86f)
                .fillMaxHeight(0.90f)
        ) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(16.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "$teamName • Kadro, Roller ve Notlar",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = "Oyuncuların rolünü seçebilir, kalem ikonuna basarak isim veya taktiksel not ekleyebilirsiniz.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }

                    FilledTonalButton(
                        onClick = onOpenAddPlayer,
                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp)
                    ) {
                        Icon(Icons.Default.PersonAdd, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Oyuncu Ekle", fontSize = 12.sp)
                    }

                    Spacer(Modifier.width(8.dp))

                    TextButton(onClick = onDismiss) {
                        Text("Kapat")
                    }
                }

                Spacer(Modifier.height(8.dp))
                HorizontalDivider()
                Spacer(Modifier.height(8.dp))

                LazyColumn(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    items(players.sortedBy { it.number }, key = { it.id }) { player ->
                        val courtPos = courtPositionByPlayerId[player.id]
                        Surface(
                            shape = RoundedCornerShape(10.dp),
                            color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 10.dp, vertical = 8.dp)
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    // Numara rozeti
                                    Box(
                                        modifier = Modifier
                                            .size(34.dp)
                                            .background(
                                                if (courtPos != null) MaterialTheme.colorScheme.primary
                                                else MaterialTheme.colorScheme.outline,
                                                CircleShape
                                            ),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Text(
                                            text = "${player.number}",
                                            color = MaterialTheme.colorScheme.onPrimary,
                                            fontWeight = FontWeight.Bold,
                                            fontSize = 13.sp
                                        )
                                    }

                                    // İsim + Sahada/Yedek bilgisi
                                    Column(modifier = Modifier.width(140.dp)) {
                                        Row(verticalAlignment = Alignment.CenterVertically) {
                                            Text(
                                                text = player.name.ifBlank { "#${player.number}" },
                                                style = MaterialTheme.typography.bodyMedium,
                                                fontWeight = FontWeight.Bold,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                            IconButton(
                                                onClick = { editingPlayer = player },
                                                modifier = Modifier.size(24.dp)
                                            ) {
                                                Icon(
                                                    Icons.Default.EditNote,
                                                    contentDescription = "İsim ve Not Düzenle",
                                                    tint = MaterialTheme.colorScheme.primary,
                                                    modifier = Modifier.size(16.dp)
                                                )
                                            }
                                        }
                                        Text(
                                            text = if (courtPos != null) "Sahada (${courtPos.number} no)" else "Yedek",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = if (courtPos != null) MaterialTheme.colorScheme.primary
                                            else MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }

                                    // Rol chip'leri
                                    Row(
                                        modifier = Modifier.weight(1f),
                                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                                    ) {
                                        FilterChip(
                                            selected = player.position == null,
                                            onClick = { onUpdatePlayer(player, player.name, null, player.notes) },
                                            label = { Text("?", fontSize = 11.sp, fontWeight = FontWeight.Bold) }
                                        )
                                        PlayerPosition.entries.forEach { pos ->
                                            FilterChip(
                                                selected = player.position == pos,
                                                onClick = { onUpdatePlayer(player, player.name, pos, player.notes) },
                                                label = { Text(pos.shortName, fontSize = 11.sp, fontWeight = FontWeight.Bold) }
                                            )
                                        }
                                    }

                                    // Hızlı Not Ekle/Düzenle butonu
                                    OutlinedButton(
                                        onClick = { editingPlayer = player },
                                        contentPadding = PaddingValues(horizontal = 8.dp, vertical = 2.dp),
                                        modifier = Modifier.height(30.dp)
                                    ) {
                                        Icon(Icons.Default.Edit, contentDescription = null, modifier = Modifier.size(12.dp))
                                        Spacer(Modifier.width(4.dp))
                                        Text(if (player.notes.isNullOrBlank()) "Not Ekle" else "Notu Düzenle", fontSize = 11.sp)
                                    }
                                }

                                if (!player.notes.isNullOrBlank()) {
                                    Spacer(Modifier.height(4.dp))
                                    Text(
                                        text = "📝 Not: ${player.notes}",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.primary,
                                        fontWeight = FontWeight.Medium,
                                        modifier = Modifier.padding(start = 42.dp)
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}
