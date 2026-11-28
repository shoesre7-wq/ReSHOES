package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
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
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.AddTask
import androidx.compose.material.icons.outlined.CalendarToday
import androidx.compose.material.icons.outlined.HourglassEmpty
import androidx.compose.material.icons.outlined.Payments
import androidx.compose.material.icons.outlined.Schedule
import androidx.compose.material.icons.outlined.VerifiedUser
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.RadioButton
import androidx.compose.material3.RadioButtonDefaults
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
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.AssignmentStatus
import com.example.data.OrderPhoto
import com.example.data.ServiceCode
import com.example.data.Technician
import com.example.data.WorkAssignment
import com.example.ui.ReShoesUiState
import com.example.ui.components.EmptyStateCard
import com.example.ui.components.PrimaryButton
import com.example.ui.components.ReShoesCard
import com.example.ui.components.StatusBadge
import com.example.ui.theme.AppColors
import com.example.ui.theme.AppComponentSize
import com.example.ui.theme.AppRadius
import com.example.ui.theme.AppSpacing
import com.example.ui.theme.tabular
import com.example.util.Formatters

@Composable
fun WaitingListScreen(
    uiState: ReShoesUiState,
    onClaimTask: (WorkAssignment, Technician) -> Unit,
    modifier: Modifier = Modifier
) {
    var selectedService by remember { mutableStateOf("ALL") }
    var claimingAssignment by remember { mutableStateOf<WorkAssignment?>(null) }
    var previewPhotoPair by remember { mutableStateOf<Pair<OrderPhoto, String>?>(null) }

    val waitingItems = remember(uiState.activeAssignments, selectedService) {
        uiState.activeAssignments
            .filter { it.status == AssignmentStatus.WAITING.name }
            .filter { selectedService == "ALL" || it.serviceCode == selectedService }
    }
    val ordersById = remember(uiState.orders) { uiState.orders.associateBy { it.id } }
    val shoesById = remember(uiState.shoes) { uiState.shoes.associateBy { it.id } }
    val photosByOrderId = remember(uiState.orderPhotos) { uiState.orderPhotos.groupBy { it.orderId } }

    val activeTechnicians = remember(uiState.technicians) {
        uiState.technicians.filter { it.active }
    }
    val maxActiveCap = uiState.settings?.maxActiveTasksPerTech ?: 3L

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(AppColors.Background)
    ) {
        // Compact Dark Header + Service Filter Bar
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .background(AppColors.SurfacePrimary)
        ) {
            Column(modifier = Modifier.padding(horizontal = AppSpacing.Md, vertical = AppSpacing.Sm)) {
                Text(
                    text = "Waiting List Produksi",
                    style = MaterialTheme.typography.headlineMedium,
                    color = AppColors.TextPrimary
                )
                Spacer(Modifier.height(2.dp))
                Text(
                    text = "${waitingItems.size} tahapan siap diklaim • Maks $maxActiveCap tugas aktif/teknisi",
                    style = MaterialTheme.typography.bodySmall.tabular(),
                    color = AppColors.TextSecondary
                )
                Spacer(Modifier.height(10.dp))
                LazyRow(horizontalArrangement = Arrangement.spacedBy(AppSpacing.Xs)) {
                    item {
                        DarkFilterChip(
                            selected = selectedService == "ALL",
                            label = "Semua",
                            onClick = { selectedService = "ALL" }
                        )
                    }
                    items(ServiceCode.entries) { service ->
                        DarkFilterChip(
                            selected = selectedService == service.name,
                            label = service.displayName,
                            onClick = { selectedService = service.name }
                        )
                    }
                }
            }
            HorizontalDivider(thickness = AppComponentSize.BorderHairline, color = AppColors.DividerSubtle)
        }

        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(AppSpacing.Md),
            verticalArrangement = Arrangement.spacedBy(AppSpacing.Sm)
        ) {
            if (waitingItems.isEmpty()) {
                item {
                    EmptyStateCard(
                        title = "Waiting List Kosong",
                        subtitle = "Buat order sepatu baru dari Dashboard atau selesaikan tahap sebelumnya untuk membuka antrean tahap berikutnya.",
                        icon = Icons.Outlined.HourglassEmpty
                    )
                }
            } else {
                items(waitingItems, key = { it.id }) { item ->
                    val parentOrder = ordersById[item.orderId]
                    val parentShoe = shoesById[item.shoeId]
                    val orderPhotos = photosByOrderId[item.orderId].orEmpty()
                    val shoePhotos = orderPhotos.filter { it.shoeId == item.shoeId }
                    val primaryPhoto = shoePhotos.firstOrNull { it.isPrimary }
                        ?: shoePhotos.firstOrNull()
                        ?: orderPhotos.firstOrNull { it.shoeId == null && it.isPrimary }
                        ?: orderPhotos.firstOrNull { it.shoeId == null }
                        ?: orderPhotos.firstOrNull()
                    WaitingAssignmentCard(
                        assignment = item,
                        customerName = parentOrder?.customerName ?: parentShoe?.customerName ?: "-",
                        entryDateMillis = parentOrder?.createdAt ?: item.createdAt,
                        primaryPhoto = primaryPhoto,
                        onPhotoClick = { photo ->
                            previewPhotoPair = photo to "${item.orderNumber} • ${item.shoeCode}"
                        },
                        onClaimClick = {
                            val myTech = uiState.currentTechnician
                            if (uiState.isTechnician && myTech != null) {
                                onClaimTask(item, myTech)
                            } else if (activeTechnicians.size == 1) {
                                onClaimTask(item, activeTechnicians.first())
                            } else {
                                claimingAssignment = item
                            }
                        }
                    )
                }
            }
        }
    }

    previewPhotoPair?.let { (photo, orderNum) ->
        OrderPhotoFullScreenDialog(
            photo = photo,
            orderNumber = orderNum,
            onDismiss = { previewPhotoPair = null }
        )
    }

    val pendingClaim = claimingAssignment
    if (pendingClaim != null) {
        var chosenTechId by remember(pendingClaim.id) {
            mutableStateOf(
                activeTechnicians.firstOrNull { it.skills.contains(pendingClaim.requiredSkill) }?.id
                    ?: activeTechnicians.firstOrNull()?.id
                    ?: ""
            )
        }
        AlertDialog(
            onDismissRequest = { claimingAssignment = null },
            containerColor = AppColors.ModalBackground,
            titleContentColor = AppColors.TextPrimary,
            textContentColor = AppColors.TextSecondary,
            shape = RoundedCornerShape(AppRadius.Modal),
            title = {
                Text(
                    text = "Klaim Tahap ${pendingClaim.stageName}",
                    style = MaterialTheme.typography.titleLarge,
                    color = AppColors.TextPrimary
                )
            },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        text = "${pendingClaim.shoeCode} • ${pendingClaim.serviceName} (${Formatters.formatRupiah(pendingClaim.wageSnapshotRp)})",
                        style = MaterialTheme.typography.bodyMedium.tabular(),
                        color = AppColors.TextPrimary,
                        fontWeight = FontWeight.SemiBold
                    )
                    Text(
                        text = "Pilih teknisi penanggung jawab (transaksi atomik mencegah klaim ganda):",
                        style = MaterialTheme.typography.bodySmall,
                        color = AppColors.TextMuted
                    )
                    activeTechnicians.forEach { tech ->
                        val activeLoad = uiState.activeAssignments.count {
                            it.technicianId == tech.id && it.status in listOf(
                                AssignmentStatus.CLAIMED.name,
                                AssignmentStatus.IN_PROGRESS.name,
                                AssignmentStatus.REWORK.name
                            )
                        }
                        val hasSkill = tech.skills.contains(pendingClaim.requiredSkill)
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            RadioButton(
                                selected = chosenTechId == tech.id,
                                onClick = { chosenTechId = tech.id },
                                colors = RadioButtonDefaults.colors(
                                    selectedColor = AppColors.Primary,
                                    unselectedColor = AppColors.TextMuted
                                )
                            )
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = tech.name,
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = AppColors.TextPrimary,
                                    fontWeight = FontWeight.Medium
                                )
                                Text(
                                    text = "Beban: $activeLoad/${tech.maxActiveTasks} • " +
                                        if (hasSkill) "Kompetensi cocok" else "Belum ada skill ${pendingClaim.serviceName}",
                                    style = MaterialTheme.typography.labelSmall.tabular(),
                                    color = if (hasSkill) AppColors.Success else AppColors.Error
                                )
                            }
                        }
                    }
                }
            },
            confirmButton = {
                PrimaryButton(
                    text = "Ambil Pekerjaan",
                    onClick = {
                        val chosen = activeTechnicians.firstOrNull { it.id == chosenTechId }
                        if (chosen != null) {
                            onClaimTask(pendingClaim, chosen)
                        }
                        claimingAssignment = null
                    }
                )
            },
            dismissButton = {
                TextButton(onClick = { claimingAssignment = null }) {
                    Text("Batal", color = AppColors.TextSecondary)
                }
            }
        )
    }
}

@Composable
internal fun DarkFilterChip(
    selected: Boolean,
    label: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    FilterChip(
        selected = selected,
        onClick = onClick,
        modifier = modifier,
        label = {
            Text(
                text = label,
                style = MaterialTheme.typography.labelMedium,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        },
        shape = RoundedCornerShape(AppRadius.Md),
        colors = FilterChipDefaults.filterChipColors(
            containerColor = AppColors.SurfaceSecondary,
            labelColor = AppColors.TextSecondary,
            selectedContainerColor = AppColors.PrimaryTint,
            selectedLabelColor = AppColors.PrimaryHover
        ),
        border = FilterChipDefaults.filterChipBorder(
            enabled = true,
            selected = selected,
            borderColor = AppColors.BorderDefault,
            selectedBorderColor = AppColors.Primary,
            borderWidth = 1.dp,
            selectedBorderWidth = 1.dp
        )
    )
}

@Composable
private fun WaitingAssignmentCard(
    assignment: WorkAssignment,
    customerName: String,
    entryDateMillis: Long,
    primaryPhoto: OrderPhoto?,
    onPhotoClick: (OrderPhoto) -> Unit,
    onClaimClick: () -> Unit
) {
    ReShoesCard(
        containerColor = AppColors.SurfacePrimary,
        borderColor = AppColors.BorderDefault,
        contentPadding = PaddingValues(14.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.Top,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            OrderPhotoThumbnailBox(
                photo = primaryPhoto,
                size = 68.dp,
                onClick = primaryPhoto?.let { p -> { onPhotoClick(p) } },
                modifier = Modifier.testTag("waiting_photo_${assignment.id}")
            )
            Column(modifier = Modifier.weight(1f)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "${assignment.orderNumber} • ${assignment.shoeCode}",
                        style = MaterialTheme.typography.titleMedium.tabular(),
                        color = AppColors.TextPrimary,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f)
                    )
                    Spacer(Modifier.width(6.dp))
                    StatusBadge(status = assignment.status)
                }
                Spacer(Modifier.height(2.dp))
                Text(
                    text = "$customerName${if (!assignment.shoeSummary.isNullOrBlank()) " • ${assignment.shoeSummary}" else ""}",
                    style = MaterialTheme.typography.bodySmall,
                    color = AppColors.TextSecondary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Spacer(Modifier.height(6.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "Masuk: ${Formatters.formatDate(entryDateMillis)}",
                        style = MaterialTheme.typography.labelSmall.tabular(),
                        color = AppColors.TextMuted
                    )
                    Surface(
                        color = AppColors.SuccessContainer,
                        shape = RoundedCornerShape(AppRadius.Md),
                        border = BorderStroke(1.dp, AppColors.Success.copy(alpha = 0.3f))
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.Payments,
                                contentDescription = "Tarif upah",
                                tint = AppColors.Success,
                                modifier = Modifier.size(13.dp)
                            )
                            Spacer(Modifier.width(4.dp))
                            Text(
                                text = Formatters.formatRupiah(assignment.wageSnapshotRp),
                                style = MaterialTheme.typography.labelSmall.tabular(),
                                color = AppColors.Success,
                                fontWeight = FontWeight.SemiBold
                            )
                        }
                    }
                }
            }
        }

        Spacer(Modifier.height(10.dp))

        Surface(
            color = AppColors.SurfaceSecondary,
            shape = RoundedCornerShape(AppRadius.Md),
            border = BorderStroke(1.dp, AppColors.BorderDefault),
            modifier = Modifier.fillMaxWidth()
        ) {
            Row(
                modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "${assignment.serviceName} • Tahap ${assignment.stageOrder + 1}: ${assignment.stageName}",
                    style = MaterialTheme.typography.labelMedium,
                    color = AppColors.TextPrimary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f)
                )
                if (assignment.requireQc) {
                    Spacer(Modifier.width(6.dp))
                    Icon(
                        imageVector = Icons.Outlined.VerifiedUser,
                        contentDescription = "Wajib QC",
                        tint = AppColors.PrimaryHover,
                        modifier = Modifier.size(16.dp)
                    )
                }
            }
        }

        Spacer(Modifier.height(10.dp))

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(AppSpacing.Md),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(
                    imageVector = Icons.Outlined.Schedule,
                    contentDescription = null,
                    tint = AppColors.TextMuted,
                    modifier = Modifier.size(14.dp)
                )
                Spacer(Modifier.width(4.dp))
                Text(
                    text = "${assignment.estimatedMinutes} menit",
                    style = MaterialTheme.typography.labelSmall.tabular(),
                    color = AppColors.TextSecondary
                )
            }
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(
                    imageVector = Icons.Outlined.CalendarToday,
                    contentDescription = null,
                    tint = AppColors.TextMuted,
                    modifier = Modifier.size(14.dp)
                )
                Spacer(Modifier.width(4.dp))
                Text(
                    text = "Deadline: ${Formatters.formatDate(assignment.deadlineMillis)}",
                    style = MaterialTheme.typography.labelSmall.tabular(),
                    color = AppColors.TextSecondary
                )
            }
        }

        Spacer(Modifier.height(12.dp))

        PrimaryButton(
            text = "Ambil Pekerjaan",
            icon = Icons.Outlined.AddTask,
            onClick = onClaimClick,
            modifier = Modifier
                .fillMaxWidth()
                .testTag("claim_task_${assignment.id}")
        )
    }
}
