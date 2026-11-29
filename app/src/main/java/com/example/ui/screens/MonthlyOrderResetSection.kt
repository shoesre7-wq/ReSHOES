package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.CalendarMonth
import androidx.compose.material.icons.outlined.CleaningServices
import androidx.compose.material.icons.outlined.DeleteForever
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material.icons.outlined.Warning
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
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
import androidx.compose.ui.unit.dp
import com.example.data.remote.MonthlyOrderResetPreview
import com.example.data.remote.OrderDeletionResult
import com.example.data.remote.OrderMaintenancePlanner
import com.example.ui.ReShoesUiState
import com.example.ui.components.DestructiveButton
import com.example.ui.components.ReShoesCard
import com.example.ui.components.StatusBadge
import com.example.ui.components.reShoesInputColors
import com.example.ui.theme.AppColors
import com.example.ui.theme.AppComponentSize
import com.example.ui.theme.AppRadius
import com.example.ui.theme.AppSpacing
import com.example.ui.theme.tabular
import com.example.util.Formatters

@Composable
fun MonthlyOrderResetCard(
    uiState: ReShoesUiState,
    onResetMonthlyOrders: (
        periodMonth: String,
        includeActiveOrders: Boolean,
        resetOrderSequence: Boolean,
        onSuccess: (OrderDeletionResult) -> Unit
    ) -> Unit,
    modifier: Modifier = Modifier
) {
    val availableMonths = remember(uiState.orders) {
        OrderMaintenancePlanner.availableOrderMonths(uiState.orders)
    }
    var selectedMonth by remember(availableMonths) {
        mutableStateOf(
            availableMonths.firstOrNull { month ->
                uiState.orders.any { OrderMaintenancePlanner.orderPeriodMonth(it) == month }
            } ?: availableMonths.firstOrNull() ?: Formatters.currentPeriodMonth()
        )
    }
    var includeActiveOrders by remember(selectedMonth) { mutableStateOf(false) }
    var resetOrderSequence by remember(selectedMonth) { mutableStateOf(false) }
    var showConfirmDialog by remember { mutableStateOf(false) }
    var confirmText by remember { mutableStateOf("") }

    val preview = remember(
        selectedMonth,
        includeActiveOrders,
        uiState.orders,
        uiState.shoes,
        uiState.assignments,
        uiState.orderPhotos,
        uiState.photos,
        uiState.qcInspections,
        uiState.stageProgressHistory,
        uiState.whatsAppMessageLogs
    ) {
        OrderMaintenancePlanner.buildMonthlyResetPreview(
            periodMonth = selectedMonth,
            includeActiveOrders = includeActiveOrders,
            orders = uiState.orders,
            shoes = uiState.shoes,
            assignments = uiState.assignments,
            orderPhotos = uiState.orderPhotos,
            workPhotos = uiState.photos,
            qcInspections = uiState.qcInspections,
            stageHistory = uiState.stageProgressHistory,
            whatsAppLogs = uiState.whatsAppMessageLogs
        )
    }

    val isResetting = uiState.inFlightMutations.contains("monthly_reset_$selectedMonth")

    ReShoesCard(
        containerColor = AppColors.SurfacePrimary,
        borderColor = AppColors.Error.copy(alpha = 0.35f),
        contentPadding = PaddingValues(14.dp),
        modifier = modifier
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.weight(1f)
                ) {
                    Icon(
                        imageVector = Icons.Outlined.CalendarMonth,
                        contentDescription = null,
                        tint = AppColors.Error,
                        modifier = Modifier.size(20.dp)
                    )
                    Spacer(Modifier.width(8.dp))
                    Column {
                        Text(
                            text = "Reset Data Orderan Perbulan",
                            style = MaterialTheme.typography.titleMedium,
                            color = AppColors.TextPrimary,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = "Hapus permanen data order bulan terpilih agar database tetap ringan",
                            style = MaterialTheme.typography.labelSmall,
                            color = AppColors.TextSecondary
                        )
                    }
                }
                StatusBadge(
                    status = if (uiState.isOwner) "REWORK" else "WAITING",
                    labelOverride = if (uiState.isOwner) "Database" else "Owner"
                )
            }

            // Month selector chips
            Text(
                text = "Pilih Bulan Order",
                style = MaterialTheme.typography.labelMedium,
                color = AppColors.TextSecondary
            )
            LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                items(availableMonths, key = { it }) { month ->
                    val monthCount = uiState.orders.count { OrderMaintenancePlanner.orderPeriodMonth(it) == month }
                    val shortLabel = "${Formatters.formatPeriodMonthLabel(month)} ($monthCount)"
                    DarkFilterChip(
                        selected = selectedMonth == month,
                        label = shortLabel,
                        onClick = { selectedMonth = month },
                        modifier = Modifier.testTag("monthly_reset_chip_$month")
                    )
                }
            }

            // Live impact breakdown
            MonthlyImpactSummaryBox(preview = preview)

            if (preview.inProgressOrders > 0 && !includeActiveOrders) {
                Surface(
                    color = AppColors.WarningContainer,
                    shape = RoundedCornerShape(AppRadius.Md),
                    border = BorderStroke(1.dp, AppColors.Warning.copy(alpha = 0.35f)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.padding(10.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.Info,
                            contentDescription = null,
                            tint = AppColors.Warning,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(Modifier.width(8.dp))
                        Text(
                            text = "Ada ${preview.inProgressOrders} order masih aktif/diproses di ${preview.periodLabel} dan otomatis dilindungi.",
                            style = MaterialTheme.typography.labelSmall,
                            color = AppColors.Warning
                        )
                    }
                }
            }

            if (uiState.isOwner) {
                HorizontalDivider(
                    thickness = AppComponentSize.BorderHairline,
                    color = AppColors.DividerSubtle
                )

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Sertakan order aktif/berjalan bulan ini",
                            style = MaterialTheme.typography.bodySmall,
                            color = AppColors.TextPrimary,
                            fontWeight = FontWeight.Medium
                        )
                        Text(
                            text = "Default aman hanya menghapus order Selesai & Arsip",
                            style = MaterialTheme.typography.labelSmall,
                            color = AppColors.TextMuted
                        )
                    }
                    Switch(
                        checked = includeActiveOrders,
                        onCheckedChange = { includeActiveOrders = it },
                        colors = SwitchDefaults.colors(
                            checkedThumbColor = AppColors.TextInverted,
                            checkedTrackColor = AppColors.Error
                        ),
                        modifier = Modifier.testTag("monthly_reset_include_active_switch")
                    )
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Reset nomor urut ke ORD-0001",
                            style = MaterialTheme.typography.bodySmall,
                            color = AppColors.TextPrimary,
                            fontWeight = FontWeight.Medium
                        )
                        Text(
                            text = "Opsional untuk memulai penomoran baru di awal bulan",
                            style = MaterialTheme.typography.labelSmall,
                            color = AppColors.TextMuted
                        )
                    }
                    Switch(
                        checked = resetOrderSequence,
                        onCheckedChange = { resetOrderSequence = it },
                        colors = SwitchDefaults.colors(
                            checkedThumbColor = AppColors.TextInverted,
                            checkedTrackColor = AppColors.Primary
                        ),
                        modifier = Modifier.testTag("monthly_reset_sequence_switch")
                    )
                }

                DestructiveButton(
                    text = if (isResetting) {
                        "Membersihkan Database..."
                    } else if (preview.targetOrdersCount == 0) {
                        "Tidak Ada Order Target (${preview.periodLabel})"
                    } else {
                        "Reset ${preview.targetOrdersCount} Order (${preview.periodLabel})"
                    },
                    icon = Icons.Outlined.DeleteForever,
                    enabled = !isResetting && preview.targetOrdersCount > 0,
                    onClick = {
                        confirmText = ""
                        showConfirmDialog = true
                    },
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("monthly_reset_trigger_button")
                )
            } else {
                Surface(
                    color = AppColors.WarningContainer,
                    shape = RoundedCornerShape(AppRadius.Md),
                    border = BorderStroke(1.dp, AppColors.Warning.copy(alpha = 0.35f)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Box(
                        modifier = Modifier.padding(10.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = "Reset database bulanan hanya dapat dijalankan oleh akun Owner.",
                            style = MaterialTheme.typography.labelSmall,
                            color = AppColors.Warning,
                            fontWeight = FontWeight.Medium
                        )
                    }
                }
            }
        }
    }

    if (showConfirmDialog) {
        val isTypedMatch = confirmText.trim().equals("RESET", ignoreCase = true)
        AlertDialog(
            onDismissRequest = { showConfirmDialog = false },
            containerColor = AppColors.ModalBackground,
            shape = RoundedCornerShape(AppRadius.Modal),
            icon = {
                Icon(
                    imageVector = Icons.Outlined.Warning,
                    contentDescription = null,
                    tint = AppColors.Error
                )
            },
            title = {
                Text(
                    text = "Konfirmasi Reset ${preview.periodLabel}",
                    style = MaterialTheme.typography.titleLarge,
                    color = AppColors.TextPrimary
                )
            },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        text = "Tindakan ini akan menghapus permanen data orderan bulan ${preview.periodLabel} dari server Firestore agar beban database berkurang dan tidak dapat dibatalkan.",
                        style = MaterialTheme.typography.bodySmall,
                        color = AppColors.TextPrimary
                    )
                    Surface(
                        color = AppColors.ErrorContainer,
                        shape = RoundedCornerShape(AppRadius.Md),
                        border = BorderStroke(1.dp, AppColors.Error.copy(alpha = 0.4f)),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier.padding(10.dp),
                            verticalArrangement = Arrangement.spacedBy(3.dp)
                        ) {
                            Text(
                                text = "Data yang dihapus permanen (${preview.totalDocumentsToDelete} dokumen):",
                                style = MaterialTheme.typography.labelMedium,
                                color = AppColors.Error,
                                fontWeight = FontWeight.Bold
                            )
                            Text(
                                text = "• ${preview.targetOrdersCount} Order • ${preview.targetShoesCount} Sepatu • ${preview.targetAssignmentsCount} Tugas Kerja\n" +
                                    "• ${preview.targetOrderPhotosCount + preview.targetWorkPhotosCount} Metadata Foto • ${preview.targetQcInspectionsCount + preview.targetStageHistoryCount + preview.targetWhatsAppLogsCount} Riwayat QC/Progres/WA" +
                                    if (resetOrderSequence) "\n• Nomor urut order direset ke ORD-0001" else "",
                                style = MaterialTheme.typography.labelSmall.tabular(),
                                color = AppColors.Error
                            )
                        }
                    }
                    Text(
                        text = "Aman: Data Teknisi, Layanan, Payroll, Upah Teknisi, OPEX, Snapshot Laba Rugi, & Audit Log tetap dipertahankan.",
                        style = MaterialTheme.typography.labelSmall,
                        color = AppColors.Success,
                        fontWeight = FontWeight.Medium
                    )
                    OutlinedTextField(
                        value = confirmText,
                        onValueChange = { confirmText = it },
                        label = { Text("Ketik RESET untuk konfirmasi") },
                        placeholder = { Text("RESET") },
                        singleLine = true,
                        colors = reShoesInputColors(),
                        shape = RoundedCornerShape(AppRadius.Md),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("monthly_reset_confirm_input")
                    )
                }
            },
            confirmButton = {
                DestructiveButton(
                    text = "Eksekusi Reset",
                    icon = Icons.Outlined.CleaningServices,
                    enabled = isTypedMatch && !isResetting,
                    onClick = {
                        showConfirmDialog = false
                        onResetMonthlyOrders(
                            selectedMonth,
                            includeActiveOrders,
                            resetOrderSequence
                        ) {
                            confirmText = ""
                            includeActiveOrders = false
                            resetOrderSequence = false
                        }
                    },
                    modifier = Modifier.testTag("confirm_monthly_reset_button")
                )
            },
            dismissButton = {
                TextButton(onClick = { showConfirmDialog = false }) {
                    Text("Batal", color = AppColors.TextSecondary)
                }
            }
        )
    }
}

@Composable
private fun MonthlyImpactSummaryBox(preview: MonthlyOrderResetPreview) {
    Surface(
        color = AppColors.SurfaceSecondary,
        shape = RoundedCornerShape(AppRadius.Md),
        border = BorderStroke(AppComponentSize.BorderHairline, AppColors.BorderDefault),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier.padding(10.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "Ringkasan ${preview.periodLabel}",
                    style = MaterialTheme.typography.labelLarge,
                    color = AppColors.TextPrimary,
                    fontWeight = FontWeight.SemiBold
                )
                Text(
                    text = "${preview.totalDocumentsToDelete} dok. dibersihkan",
                    style = MaterialTheme.typography.labelMedium.tabular(),
                    color = if (preview.totalDocumentsToDelete > 0) AppColors.Error else AppColors.TextMuted,
                    fontWeight = FontWeight.Bold
                )
            }
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(AppSpacing.Xs)
            ) {
                ImpactStatCell(
                    label = "Order Target",
                    value = "${preview.targetOrdersCount}/${preview.totalOrdersInMonth}",
                    modifier = Modifier.weight(1f)
                )
                ImpactStatCell(
                    label = "Sepatu",
                    value = "${preview.targetShoesCount}",
                    modifier = Modifier.weight(1f)
                )
                ImpactStatCell(
                    label = "Tugas",
                    value = "${preview.targetAssignmentsCount}",
                    modifier = Modifier.weight(1f)
                )
                ImpactStatCell(
                    label = "Foto & Log",
                    value = "${preview.targetOrderPhotosCount + preview.targetWorkPhotosCount + preview.targetQcInspectionsCount + preview.targetStageHistoryCount + preview.targetWhatsAppLogsCount}",
                    modifier = Modifier.weight(1f)
                )
            }
            Text(
                text = "Selesai/Arsip: ${preview.completedOrArchivedOrders} • Masih Aktif: ${preview.inProgressOrders} • Nilai Tagihan Target: ${Formatters.formatRupiah(preview.totalBillRpInTarget)}",
                style = MaterialTheme.typography.labelSmall.tabular(),
                color = AppColors.TextMuted
            )
        }
    }
}

@Composable
private fun ImpactStatCell(
    label: String,
    value: String,
    modifier: Modifier = Modifier
) {
    Surface(
        color = AppColors.SurfacePrimary,
        shape = RoundedCornerShape(AppRadius.Sm),
        border = BorderStroke(AppComponentSize.BorderHairline, AppColors.DividerSubtle),
        modifier = modifier
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 6.dp),
            verticalArrangement = Arrangement.spacedBy(2.dp)
        ) {
            Text(
                text = value,
                style = MaterialTheme.typography.titleSmall.tabular(),
                color = AppColors.TextPrimary,
                fontWeight = FontWeight.Bold
            )
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                color = AppColors.TextMuted,
                maxLines = 1
            )
        }
    }
}
