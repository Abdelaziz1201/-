package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.ChatBubbleOutline
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Forum
import androidx.compose.material.icons.rounded.Inventory2
import androidx.compose.material.icons.rounded.LocationOn
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.data.LostItemCategory
import com.example.data.LostItemChatMessage
import com.example.data.LostItemChatThread
import com.example.data.LostItemReport
import com.example.data.LostItemStatus
import com.example.data.UiState
import com.example.i18n.LocalAppLanguage
import com.example.i18n.localizedLabel
import com.example.i18n.tr
import com.example.ui.components.LostItemChatBottomSheet

private enum class LostFilter { ALL, OPEN, FOUND }

@Composable
fun LostFoundScreen(
    itemsState: UiState<List<LostItemReport>>,
    currentUserId: String,
    isAdmin: Boolean,
    isBusy: Boolean,
    onCreateReport: (
        title: String,
        category: LostItemCategory,
        description: String,
        area: String,
        rideDateLabel: String,
        contactHint: String
    ) -> Unit,
    onUpdateStatus: (itemId: String, status: LostItemStatus) -> Unit,
    onDeleteItem: (itemId: String) -> Unit,
    selectedChatItem: LostItemReport? = null,
    selectedChatParticipantId: String? = null,
    chatThreads: List<LostItemChatThread> = emptyList(),
    chatMessages: List<LostItemChatMessage> = emptyList(),
    isSendingChatMessage: Boolean = false,
    onOpenChat: (LostItemReport) -> Unit = {},
    onSelectChatThread: (String) -> Unit = {},
    onBackToChatThreads: () -> Unit = {},
    onSendChatMessage: (String) -> Unit = {},
    onCloseChat: () -> Unit = {}
) {
    val lang = LocalAppLanguage.current
    var filter by remember { mutableStateOf(LostFilter.ALL) }
    var showCreateDialog by remember { mutableStateOf(false) }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .testTag("lost_found_screen")
    ) {
        Column(modifier = Modifier.fillMaxSize()) {
            // Header
            Surface(
                color = MaterialTheme.colorScheme.surfaceContainerLow,
                tonalElevation = 1.dp,
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(horizontal = 16.dp, vertical = 14.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            imageVector = Icons.Rounded.Inventory2,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(26.dp)
                        )
                        Spacer(modifier = Modifier.width(10.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = tr("ركن الضائعات", "Objets perdus", "Lost & Found"),
                                style = MaterialTheme.typography.titleLarge,
                                fontWeight = FontWeight.ExtraBold,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Text(
                                text = tr(
                                    "أبلغ عن أي غرض مفقود أو معثور عليه في طاكسيات الناظور",
                                    "Signalez un objet perdu ou trouvé dans un taxi à Nador",
                                    "Report lost or found items in Nador taxis"
                                ),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }

                    Spacer(modifier = Modifier.height(10.dp))

                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        FilterChip(
                            selected = filter == LostFilter.ALL,
                            onClick = { filter = LostFilter.ALL },
                            label = { Text(tr("الكل", "Tous", "All")) },
                            modifier = Modifier.testTag("lost_filter_all")
                        )
                        FilterChip(
                            selected = filter == LostFilter.OPEN,
                            onClick = { filter = LostFilter.OPEN },
                            label = { Text(tr("مفتوح", "Ouvert", "Open")) },
                            modifier = Modifier.testTag("lost_filter_open")
                        )
                        FilterChip(
                            selected = filter == LostFilter.FOUND,
                            onClick = { filter = LostFilter.FOUND },
                            label = { Text(tr("تم العثور", "Retrouvé", "Found")) },
                            modifier = Modifier.testTag("lost_filter_found")
                        )
                    }
                }
            }

            when (itemsState) {
                is UiState.Loading -> {
                    Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                        CircularProgressIndicator(color = MaterialTheme.colorScheme.primary)
                    }
                }
                is UiState.Error -> {
                    Box(modifier = Modifier.fillMaxSize().padding(24.dp), contentAlignment = Alignment.Center) {
                        Text(
                            text = itemsState.message,
                            color = MaterialTheme.colorScheme.error,
                            style = MaterialTheme.typography.bodyMedium
                        )
                    }
                }
                is UiState.Success -> {
                    val filtered = itemsState.data.filter { item ->
                        val status = LostItemStatus.safeValueOf(item.status)
                        when (filter) {
                            LostFilter.ALL -> true
                            LostFilter.OPEN -> status == LostItemStatus.OPEN
                            LostFilter.FOUND -> status == LostItemStatus.FOUND
                        }
                    }
                    if (filtered.isEmpty()) {
                        Box(
                            modifier = Modifier
                                .fillMaxSize()
                                .padding(32.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                Icon(
                                    imageVector = Icons.Rounded.Search,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.size(48.dp)
                                )
                                Spacer(modifier = Modifier.height(10.dp))
                                Text(
                                    text = tr(
                                        "لا توجد بلاغات ضائعات حالياً",
                                        "Aucun signalement pour le moment",
                                        "No lost item reports yet"
                                    ),
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                                Spacer(modifier = Modifier.height(4.dp))
                                Text(
                                    text = tr(
                                        "اضغط زر (+) لإضافة بلاغ جديد",
                                        "Appuyez sur (+) pour ajouter un signalement",
                                        "Tap (+) to add a new report"
                                    ),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    } else {
                        LazyColumn(
                            modifier = Modifier.fillMaxSize(),
                            contentPadding = PaddingValues(16.dp, 14.dp, 16.dp, 96.dp),
                            verticalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            items(filtered, key = { it.id }) { item ->
                                LostItemCard(
                                    item = item,
                                    isOwner = item.reporterId == currentUserId,
                                    canDelete = item.reporterId == currentUserId || isAdmin,
                                    onOpenChat = { onOpenChat(item) },
                                    onMarkFound = { onUpdateStatus(item.id, LostItemStatus.FOUND) },
                                    onClose = { onUpdateStatus(item.id, LostItemStatus.CLOSED) },
                                    onDelete = { onDeleteItem(item.id) }
                                )
                            }
                        }
                    }
                }
            }
        }

        FloatingActionButton(
            onClick = { showCreateDialog = true },
            containerColor = MaterialTheme.colorScheme.primary,
            contentColor = MaterialTheme.colorScheme.onPrimary,
            modifier = Modifier
                .align(Alignment.BottomEnd)
                .padding(18.dp)
                .testTag("add_lost_item_fab")
        ) {
            Icon(
                imageVector = Icons.Rounded.Add,
                contentDescription = tr("إضافة بلاغ", "Ajouter", "Add report")
            )
        }
    }

    if (showCreateDialog) {
        CreateLostItemDialog(
            isBusy = isBusy,
            onDismiss = { showCreateDialog = false },
            onSubmit = { title, cat, desc, area, dateLabel, contactHint ->
                onCreateReport(title, cat, desc, area, dateLabel, contactHint)
                showCreateDialog = false
            }
        )
    }
    if (selectedChatItem != null) {
        LostItemChatBottomSheet(
            item = selectedChatItem,
            currentUserId = currentUserId,
            isOwnerOrAdmin = selectedChatItem.reporterId == currentUserId,
            threads = chatThreads,
            activeParticipantId = selectedChatParticipantId,
            messages = chatMessages,
            isSending = isSendingChatMessage,
            onSelectThread = onSelectChatThread,
            onBackToThreads = onBackToChatThreads,
            onSendMessage = onSendChatMessage,
            onDismiss = onCloseChat
        )
    }
}

@Composable
private fun LostItemCard(
    item: LostItemReport,
    isOwner: Boolean,
    canDelete: Boolean,
    onOpenChat: () -> Unit,
    onMarkFound: () -> Unit,
    onClose: () -> Unit,
    onDelete: () -> Unit
) {
    val lang = LocalAppLanguage.current
    val category = LostItemCategory.safeValueOf(item.category)
    val status = LostItemStatus.safeValueOf(item.status)
    val statusColor = when (status) {
        LostItemStatus.OPEN -> MaterialTheme.colorScheme.primary
        LostItemStatus.FOUND -> Color(0xFF16A34A)
        LostItemStatus.CLOSED -> MaterialTheme.colorScheme.onSurfaceVariant
    }

    Card(
        modifier = Modifier
            .fillMaxWidth()
            .testTag("lost_item_card_${item.id}"),
        shape = RoundedCornerShape(18.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
    ) {
        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Surface(
                    shape = RoundedCornerShape(50),
                    color = MaterialTheme.colorScheme.surfaceContainerHigh
                ) {
                    Text(
                        text = category.localizedLabel(lang),
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                }
                Surface(
                    shape = RoundedCornerShape(50),
                    color = statusColor.copy(alpha = 0.14f)
                ) {
                    Text(
                        text = status.localizedLabel(lang),
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.Bold,
                        color = statusColor
                    )
                }
            }

            Text(
                text = item.title,
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.ExtraBold,
                color = MaterialTheme.colorScheme.onSurface
            )

            if (item.description.isNotBlank()) {
                Text(
                    text = item.description,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            if (item.area.isNotBlank() || item.rideDateLabel.isNotBlank()) {
                Row(
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    if (item.area.isNotBlank()) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(
                                Icons.Rounded.LocationOn,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(15.dp)
                            )
                            Spacer(modifier = Modifier.width(3.dp))
                            Text(
                                text = item.area,
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                    if (item.rideDateLabel.isNotBlank()) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(
                                Icons.Rounded.Schedule,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.size(14.dp)
                            )
                            Spacer(modifier = Modifier.width(3.dp))
                            Text(
                                text = item.rideDateLabel,
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            }

            if (item.contactHint.isNotBlank()) {
                Text(
                    text = tr(
                        "وسيلة التواصل: ${item.contactHint}",
                        "Contact : ${item.contactHint}",
                        "Contact: ${item.contactHint}"
                    ),
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.onSurface
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(
                    text = item.reporterName,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )

                Row(verticalAlignment = Alignment.CenterVertically) {
                    if (isOwner && status == LostItemStatus.OPEN) {
                        OutlinedButton(
                            onClick = onMarkFound,
                            shape = RoundedCornerShape(10.dp),
                            modifier = Modifier.height(48.dp)
                        ) {
                            Icon(
                                Icons.Rounded.CheckCircle,
                                contentDescription = null,
                                modifier = Modifier.size(16.dp)
                            )
                            Spacer(modifier = Modifier.width(4.dp))
                            Text(tr("تم العثور", "Retrouvé", "Found"), style = MaterialTheme.typography.labelMedium)
                        }
                    } else if (isOwner && status == LostItemStatus.FOUND) {
                        TextButton(onClick = onClose) {
                            Text(tr("إغلاق", "Fermer", "Close"))
                        }
                    }
                    if (canDelete) {
                        IconButton(onClick = onDelete) {
                            Icon(
                                Icons.Rounded.DeleteOutline,
                                contentDescription = tr("حذف", "Supprimer", "Delete"),
                                tint = MaterialTheme.colorScheme.error
                            )
                        }
                    }
                }
            }

            HorizontalDivider(
                color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f),
                modifier = Modifier.padding(top = 2.dp, bottom = 2.dp)
            )

            Button(
                onClick = onOpenChat,
                shape = RoundedCornerShape(12.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = if (isOwner) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.primary,
                    contentColor = if (isOwner) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onPrimary
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(48.dp)
                    .testTag("lost_item_chat_button_${item.id}")
            ) {
                Icon(
                    imageVector = if (isOwner) Icons.Rounded.Forum else Icons.Rounded.ChatBubbleOutline,
                    contentDescription = null,
                    modifier = Modifier.size(19.dp)
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = if (isOwner) {
                        tr(
                            "المحادثات مع المتواصلين",
                            "Discussions reçues",
                            "View Messages"
                        )
                    } else {
                        tr(
                            "محادثة للتواصل مع المعلن",
                            "Contacter l'annonceur",
                            "Chat with Poster"
                        )
                    },
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.Bold
                )
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun CreateLostItemDialog(
    isBusy: Boolean,
    onDismiss: () -> Unit,
    onSubmit: (
        title: String,
        category: LostItemCategory,
        description: String,
        area: String,
        rideDateLabel: String,
        contactHint: String
    ) -> Unit
) {
    val lang = LocalAppLanguage.current
    var title by remember { mutableStateOf("") }
    var category by remember { mutableStateOf(LostItemCategory.PHONE) }
    var description by remember { mutableStateOf("") }
    var area by remember { mutableStateOf("") }
    var dateLabel by remember { mutableStateOf("") }
    var contactHint by remember { mutableStateOf("") }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
        shape = RoundedCornerShape(22.dp),
        title = {
            Text(
                text = tr("بلاغ جديد عن غرض مفقود", "Nouveau signalement", "New Lost Item Report"),
                fontWeight = FontWeight.ExtraBold
            )
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(
                    value = title,
                    onValueChange = { title = it.take(80) },
                    label = { Text(tr("اسم الغرض *", "Nom de l'objet *", "Item name *")) },
                    singleLine = true,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.fillMaxWidth().testTag("lost_title_input")
                )
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(2.dp)
                ) {
                    LostItemCategory.entries.forEach { cat ->
                        FilterChip(
                            selected = category == cat,
                            onClick = { category = cat },
                            label = { Text(cat.localizedLabel(lang), style = MaterialTheme.typography.labelSmall) }
                        )
                    }
                }
                OutlinedTextField(
                    value = description,
                    onValueChange = { description = it.take(400) },
                    label = { Text(tr("وصف ومميزات الغرض", "Description", "Description")) },
                    maxLines = 3,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.fillMaxWidth().testTag("lost_desc_input")
                )
                OutlinedTextField(
                    value = area,
                    onValueChange = { area = it.take(80) },
                    label = { Text(tr("المنطقة / المسار في الناظور", "Zone / trajet à Nador", "Area / route in Nador")) },
                    singleLine = true,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = dateLabel,
                    onValueChange = { dateLabel = it.take(60) },
                    label = { Text(tr("التاريخ أو الوقت التقريبي", "Date / heure approx.", "Approx. date / time")) },
                    singleLine = true,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = contactHint,
                    onValueChange = { contactHint = it.take(80) },
                    label = { Text(tr("ملاحظة للتواصل (تجنب نشر بيانات حساسة)", "Note de contact", "Contact hint")) },
                    singleLine = true,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.fillMaxWidth()
                )
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    if (title.isNotBlank()) {
                        onSubmit(title, category, description, area, dateLabel, contactHint)
                    }
                },
                enabled = title.isNotBlank() && !isBusy,
                shape = RoundedCornerShape(12.dp),
                colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.primary),
                modifier = Modifier.height(48.dp).testTag("submit_lost_item_button")
            ) {
                Text(tr("نشر البلاغ", "Publier", "Publish"), fontWeight = FontWeight.Bold)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text(tr("إلغاء", "Annuler", "Cancel"))
            }
        }
    )
}
