package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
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
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.Logout
import androidx.compose.material.icons.outlined.Archive
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.CleaningServices
import androidx.compose.material.icons.outlined.History
import androidx.compose.material.icons.outlined.Key
import androidx.compose.material.icons.outlined.LockReset
import androidx.compose.material.icons.outlined.PictureAsPdf
import androidx.compose.material.icons.outlined.PlayArrow
import androidx.compose.material.icons.outlined.Security
import androidx.compose.material.icons.outlined.Shield
import androidx.compose.material.icons.outlined.Verified
import androidx.compose.material.icons.outlined.Warning
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import com.example.data.AppRole
import com.example.data.ArchiveBatch
import com.example.data.ArchiveStatus
import com.example.data.PinAccount
import com.example.data.ReportType
import com.example.ui.ReShoesUiState
import com.example.ui.components.DestructiveButton
import com.example.ui.components.EmptyStateCard
import com.example.ui.components.PrimaryButton
import com.example.ui.components.ReShoesCard
import com.example.ui.components.ReShoesTopBar
import com.example.ui.components.SecondaryButton
import com.example.ui.components.SectionHeader
import com.example.ui.components.StatusBadge
import com.example.ui.components.reShoesInputColors
import com.example.ui.theme.AppColors
import com.example.ui.theme.AppComponentSize
import com.example.ui.theme.AppRadius
import com.example.ui.theme.AppSpacing
import com.example.ui.theme.tabular
import com.example.util.Formatters
import com.example.util.PdfReportData
import com.example.util.PdfReportGenerator

@Composable
fun ArchiveScreen(
    uiState: ReShoesUiState,
    onRunDryRun: () -> Unit,
    onGenerateArchive: () -> Unit,
    onVerifyArchive: (ArchiveBatch) -> Unit,
    onApproveReset: (ArchiveBatch) -> Unit,
    onExecuteReset: (ArchiveBatch) -> Unit,
    onBack: () -> Unit,
    modifier: Modifier = Modifier
) {
    BackHandler { onBack() }

    val context = LocalContext.current
    var resetConfirmBatch by remember { mutableStateOf<ArchiveBatch?>(null) }

    val settings = uiState.settings
    val dryRun = uiState.lastDryRunSummary

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(AppColors.Background)
    ) {
        ReShoesTopBar(
            title = "Arsip 2-Bulanan & Reset",
            subtitle = "Arsipkan data operasional tanpa menghapus keuangan & audit",
            onBack = onBack,
            modifier = Modifier.testTag("archive_back_button")
        )

        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(AppSpacing.Md),
            verticalArrangement = Arrangement.spacedBy(AppSpacing.Sm)
        ) {
            item {
                ReShoesCard(
                    containerColor = AppColors.PrimaryTint,
                    borderColor = AppColors.Primary.copy(alpha = 0.4f),
                    contentPadding = PaddingValues(14.dp)
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            imageVector = Icons.Outlined.Shield,
                            contentDescription = null,
                            tint = AppColors.PrimaryHover,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(Modifier.width(8.dp))
                        Text(
                            text = "Kebijakan Proteksi Data ReShoes",
                            style = MaterialTheme.typography.titleMedium,
                            color = AppColors.TextPrimary,
                            fontWeight = FontWeight.Bold
                        )
                    }
                    Spacer(Modifier.height(6.dp))
                    Text(
                        text = "• Data operasional selesai dipindah ke Historical Archive (bukan dihapus permanen).\n" +
                            "• Data Teknisi, Layanan, Payroll, Earnings, Pembayaran, Adjustment, dan Audit Log TIDAK PERNAH dihapus.\n" +
                            "• Persetujuan & Eksekusi Reset hanya dapat dijalankan oleh akun Owner.",
                        style = MaterialTheme.typography.bodySmall,
                        color = AppColors.TextSecondary
                    )
                }
            }

            item {
                ReShoesCard(
                    containerColor = AppColors.SurfacePrimary,
                    borderColor = AppColors.BorderDefault,
                    contentPadding = PaddingValues(14.dp)
                ) {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text(
                            text = "Status Siklus Dua Bulanan",
                            style = MaterialTheme.typography.titleMedium,
                            color = AppColors.TextPrimary
                        )
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                            Text("Periode Aktif", style = MaterialTheme.typography.bodySmall, color = AppColors.TextSecondary)
                            Text(Formatters.currentPeriodMonth(), style = MaterialTheme.typography.labelLarge.tabular(), color = AppColors.PrimaryHover)
                        }
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                            Text("Arsip Terakhir", style = MaterialTheme.typography.bodySmall, color = AppColors.TextSecondary)
                            Text(settings?.lastArchivePeriod ?: "Belum pernah", style = MaterialTheme.typography.labelLarge.tabular(), color = AppColors.TextPrimary)
                        }
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                            Text("Jadwal Berikutnya", style = MaterialTheme.typography.bodySmall, color = AppColors.TextSecondary)
                            Text(
                                text = settings?.nextArchiveSchedule ?: "Setiap ${settings?.biMonthlyCycleMonths ?: 2} bulan",
                                style = MaterialTheme.typography.labelLarge.tabular(),
                                color = AppColors.TextPrimary
                            )
                        }

                        Spacer(Modifier.height(4.dp))
                        Row(horizontalArrangement = Arrangement.spacedBy(AppSpacing.Xs)) {
                            SecondaryButton(
                                text = "Dry-Run",
                                icon = Icons.Outlined.PlayArrow,
                                onClick = onRunDryRun,
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("archive_dry_run_button")
                            )
                            PrimaryButton(
                                text = "Buat Arsip",
                                icon = Icons.Outlined.Archive,
                                onClick = onGenerateArchive,
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("archive_generate_button")
                            )
                        }
                    }
                }
            }

            if (dryRun != null) {
                item {
                    ReShoesCard(
                        containerColor = if (dryRun.canExecute) AppColors.SuccessContainer else AppColors.WarningContainer,
                        borderColor = (if (dryRun.canExecute) AppColors.Success else AppColors.Warning).copy(alpha = 0.45f),
                        contentPadding = PaddingValues(14.dp)
                    ) {
                        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(
                                    imageVector = if (dryRun.canExecute) Icons.Outlined.CheckCircle else Icons.Outlined.Warning,
                                    contentDescription = null,
                                    tint = if (dryRun.canExecute) AppColors.Success else AppColors.Warning,
                                    modifier = Modifier.size(18.dp)
                                )
                                Spacer(Modifier.width(8.dp))
                                Text(
                                    text = if (dryRun.canExecute) "Dry-Run Lulus — Siap Arsip & Reset" else "Dry-Run: Ada Item Tertunda",
                                    style = MaterialTheme.typography.titleMedium,
                                    color = if (dryRun.canExecute) AppColors.Success else AppColors.Warning
                                )
                            }
                            Text(
                                text = "Siap Arsip: ${dryRun.eligibleOrders} order (${dryRun.eligibleShoes} sepatu, ${dryRun.eligibleAssignments} tahap)",
                                style = MaterialTheme.typography.bodySmall.tabular(),
                                color = AppColors.TextPrimary
                            )
                            Text(
                                text = "Pemblokir — Pending QC: ${dryRun.blockedPendingQc} • Rework: ${dryRun.blockedRework} • Payroll Belum Lunas: ${dryRun.blockedUnpaidPayrolls}",
                                style = MaterialTheme.typography.bodySmall.tabular(),
                                color = if (dryRun.canExecute) AppColors.Success else AppColors.Error,
                                fontWeight = FontWeight.Medium
                            )
                        }
                    }
                }
            }

            item {
                SectionHeader(title = "Riwayat Batch Arsip (${uiState.archiveBatches.size})")
            }

            if (uiState.archiveBatches.isEmpty()) {
                item {
                    EmptyStateCard(
                        title = "Belum Ada Batch Arsip",
                        subtitle = "Jalankan Dry-Run lalu Buat Arsip untuk mendokumentasikan periode produksi sebelum reset operasional.",
                        icon = Icons.Outlined.Archive
                    )
                }
            } else {
                items(uiState.archiveBatches, key = { it.id }) { batch ->
                    val statusEnum = ArchiveStatus.safeFrom(batch.status)
                    ReShoesCard(
                        containerColor = AppColors.SurfacePrimary,
                        borderColor = AppColors.BorderDefault,
                        contentPadding = PaddingValues(14.dp)
                    ) {
                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = batch.periodLabel,
                                        style = MaterialTheme.typography.titleMedium.tabular(),
                                        color = AppColors.TextPrimary,
                                        fontWeight = FontWeight.Bold
                                    )
                                    Text(
                                        text = "Hash: ${batch.integrityHash.take(16)}…",
                                        style = MaterialTheme.typography.labelSmall.tabular(),
                                        color = AppColors.TextMuted
                                    )
                                }
                                StatusBadge(status = batch.status, labelOverride = statusEnum.labelId)
                            }

                            Text(
                                text = "${batch.orderCount} order • ${batch.shoeCount} sepatu • ${batch.assignmentCount} tahap • ${batch.photoCount} foto",
                                style = MaterialTheme.typography.bodySmall.tabular(),
                                color = AppColors.TextSecondary
                            )
                            Text(
                                text = "Total Upah: ${Formatters.formatRupiah(batch.totalEarningsRp)} • Dibayar: ${Formatters.formatRupiah(batch.totalPaidRp)}",
                                style = MaterialTheme.typography.labelMedium.tabular(),
                                color = AppColors.TextPrimary
                            )
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                StatusBadge(
                                    status = if (batch.qcClear) "APPROVED" else "REWORK",
                                    labelOverride = if (batch.qcClear) "QC Clear" else "Pending QC"
                                )
                                StatusBadge(
                                    status = if (batch.payrollClear) "PAID" else "PARTIALLY_PAID",
                                    labelOverride = if (batch.payrollClear) "Payroll Lunas" else "Belum Lunas"
                                )
                            }

                            HorizontalDivider(
                                thickness = AppComponentSize.BorderHairline,
                                color = AppColors.DividerSubtle
                            )

                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(AppSpacing.Xs)
                            ) {
                                SecondaryButton(
                                    text = "PDF",
                                    icon = Icons.Outlined.PictureAsPdf,
                                    onClick = {
                                        val file = PdfReportGenerator.generateReportPdf(
                                            context,
                                            PdfReportData(
                                                reportType = ReportType.ARCHIVE_REPORT,
                                                periodLabel = batch.periodLabel,
                                                filterSummary = "Batch ID: ${batch.id} | Status: ${statusEnum.labelId}",
                                                generatedBy = uiState.currentUserName,
                                                orders = uiState.orders,
                                                shoes = uiState.shoes,
                                                assignments = uiState.assignments,
                                                technicians = uiState.technicians,
                                                qcInspections = uiState.qcInspections,
                                                earnings = uiState.earnings,
                                                payrolls = uiState.payrolls,
                                                archiveBatches = listOf(batch)
                                            )
                                        )
                                        PdfReportGenerator.sharePdf(context, file, "Arsip ${batch.periodLabel}")
                                    }
                                )

                                when (statusEnum) {
                                    ArchiveStatus.GENERATED -> {
                                        PrimaryButton(
                                            text = "Verifikasi Arsip",
                                            icon = Icons.Outlined.Verified,
                                            onClick = { onVerifyArchive(batch) },
                                            modifier = Modifier
                                                .weight(1f)
                                                .testTag("verify_archive_${batch.id}")
                                        )
                                    }
                                    ArchiveStatus.VERIFIED -> {
                                        if (uiState.isOwner) {
                                            Button(
                                                onClick = { onApproveReset(batch) },
                                                modifier = Modifier
                                                    .weight(1f)
                                                    .height(AppComponentSize.ButtonHeight)
                                                    .testTag("approve_reset_${batch.id}"),
                                                shape = RoundedCornerShape(AppRadius.Lg),
                                                colors = ButtonDefaults.buttonColors(
                                                    containerColor = AppColors.Success,
                                                    contentColor = AppColors.TextInverted
                                                )
                                            ) {
                                                Icon(Icons.Outlined.Security, contentDescription = null, modifier = Modifier.size(16.dp))
                                                Spacer(Modifier.width(6.dp))
                                                Text("Setujui Reset", style = MaterialTheme.typography.labelLarge)
                                            }
                                        } else {
                                            Surface(
                                                color = AppColors.WarningContainer,
                                                shape = RoundedCornerShape(AppRadius.Lg),
                                                border = BorderStroke(1.dp, AppColors.Warning.copy(alpha = 0.35f)),
                                                modifier = Modifier
                                                    .weight(1f)
                                                    .height(AppComponentSize.ButtonHeight)
                                            ) {
                                                Box(contentAlignment = Alignment.Center) {
                                                    Text(
                                                        text = "Menunggu Owner",
                                                        style = MaterialTheme.typography.labelMedium,
                                                        color = AppColors.Warning
                                                    )
                                                }
                                            }
                                        }
                                    }
                                    ArchiveStatus.APPROVED -> {
                                        if (uiState.isOwner) {
                                            DestructiveButton(
                                                text = "Eksekusi Reset",
                                                icon = Icons.Outlined.CleaningServices,
                                                onClick = { resetConfirmBatch = batch },
                                                modifier = Modifier
                                                    .weight(1f)
                                                    .testTag("execute_reset_${batch.id}")
                                            )
                                        } else {
                                            Surface(
                                                color = AppColors.WarningContainer,
                                                shape = RoundedCornerShape(AppRadius.Lg),
                                                border = BorderStroke(1.dp, AppColors.Warning.copy(alpha = 0.35f)),
                                                modifier = Modifier
                                                    .weight(1f)
                                                    .height(AppComponentSize.ButtonHeight)
                                            ) {
                                                Box(contentAlignment = Alignment.Center) {
                                                    Text(
                                                        text = "Khusus Owner",
                                                        style = MaterialTheme.typography.labelMedium,
                                                        color = AppColors.Warning
                                                    )
                                                }
                                            }
                                        }
                                    }
                                    ArchiveStatus.RESET_EXECUTED -> {
                                        Surface(
                                            color = AppColors.SuccessContainer,
                                            shape = RoundedCornerShape(AppRadius.Lg),
                                            border = BorderStroke(1.dp, AppColors.Success.copy(alpha = 0.35f)),
                                            modifier = Modifier
                                                .weight(1f)
                                                .height(AppComponentSize.ButtonHeight)
                                        ) {
                                            Box(contentAlignment = Alignment.Center) {
                                                Text(
                                                    text = "Reset Operasional Selesai",
                                                    style = MaterialTheme.typography.labelMedium,
                                                    color = AppColors.Success,
                                                    fontWeight = FontWeight.SemiBold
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
        }
    }

    resetConfirmBatch?.let { batch ->
        AlertDialog(
            onDismissRequest = { resetConfirmBatch = null },
            containerColor = AppColors.ModalBackground,
            shape = RoundedCornerShape(AppRadius.Modal),
            icon = { Icon(Icons.Outlined.Warning, contentDescription = null, tint = AppColors.Error) },
            title = {
                Text(
                    text = "Konfirmasi Pembersihan Data",
                    style = MaterialTheme.typography.titleLarge,
                    color = AppColors.TextPrimary
                )
            },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        text = "Apakah Anda yakin ingin membersihkan data operasional periode ini? Pastikan seluruh data telah diarsipkan dan diverifikasi.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = AppColors.TextPrimary
                    )
                    Surface(
                        color = AppColors.ErrorContainer,
                        shape = RoundedCornerShape(AppRadius.Md),
                        border = BorderStroke(1.dp, AppColors.Error.copy(alpha = 0.4f))
                    ) {
                        Text(
                            text = "Order, sepatu, dan tugas selesai periode ${batch.periodLabel} akan dipindah ke Historical Archive. Payroll, earnings, dan audit tetap aman.",
                            style = MaterialTheme.typography.bodySmall,
                            color = AppColors.Error,
                            modifier = Modifier.padding(10.dp)
                        )
                    }
                }
            },
            confirmButton = {
                DestructiveButton(
                    text = "Ya, Jalankan Reset",
                    onClick = {
                        val target = batch
                        resetConfirmBatch = null
                        onExecuteReset(target)
                    },
                    modifier = Modifier.testTag("confirm_execute_reset_button")
                )
            },
            dismissButton = {
                TextButton(onClick = { resetConfirmBatch = null }) {
                    Text("Batal", color = AppColors.TextSecondary)
                }
            }
        )
    }
}

@Composable
fun AuditAndProfileScreen(
    uiState: ReShoesUiState,
    onUpdateSettings: (String, Long, Long) -> Unit,
    onChangeAccountPin: (targetAccountId: String, currentPinIfSelf: String?, newPin: String, onSuccess: () -> Unit) -> Unit,
    onSignOut: () -> Unit,
    onBack: () -> Unit,
    showBackButton: Boolean = true,
    modifier: Modifier = Modifier
) {
    if (showBackButton) {
        BackHandler { onBack() }
    }

    val loggedIn = uiState.loggedInAccount
    val settings = uiState.settings
    var shopName by remember(settings?.shopName) { mutableStateOf(settings?.shopName ?: "ReShoes Shoecare") }
    var maxTasks by remember(settings?.maxActiveTasksPerTech) {
        mutableStateOf((settings?.maxActiveTasksPerTech ?: 3L).toString())
    }
    var cycleMonths by remember(settings?.biMonthlyCycleMonths) {
        mutableStateOf((settings?.biMonthlyCycleMonths ?: 2L).toString())
    }
    var pinDialogTarget by remember { mutableStateOf<PinAccount?>(null) }
    var showSignOutConfirm by remember { mutableStateOf(false) }

    val manageablePinAccounts = remember(uiState.pinAccounts, loggedIn) {
        when (loggedIn?.appRole) {
            AppRole.OWNER -> uiState.pinAccounts
            AppRole.ADMIN -> uiState.pinAccounts.filter {
                it.id == loggedIn.id || it.appRole == AppRole.TECHNICIAN
            }
            else -> uiState.pinAccounts.filter { it.id == loggedIn?.id }
        }
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(AppColors.Background)
    ) {
        ReShoesTopBar(
            title = if (uiState.isManager) "Akun, PIN & Audit Log" else "Akun & Ubah PIN",
            subtitle = if (uiState.isManager) "Pengaturan PIN Owner, Admin, 6 Teknisi & jejak aktivitas"
            else "Kelola PIN pribadi dan ganti sesi akun",
            onBack = if (showBackButton) onBack else null,
            modifier = Modifier.testTag("audit_back_button")
        )

        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(AppSpacing.Md),
            verticalArrangement = Arrangement.spacedBy(AppSpacing.Sm)
        ) {
            // Active Session Card
            item {
                ReShoesCard(
                    containerColor = AppColors.SurfacePrimary,
                    borderColor = AppColors.BorderDefault,
                    contentPadding = PaddingValues(14.dp)
                ) {
                    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Box(
                                modifier = Modifier
                                    .size(44.dp)
                                    .clip(CircleShape)
                                    .background(AppColors.PrimaryTint)
                                    .border(1.dp, AppColors.Primary.copy(alpha = 0.5f), CircleShape),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    text = uiState.currentUserName.take(2).uppercase(),
                                    style = MaterialTheme.typography.titleMedium,
                                    color = AppColors.PrimaryHover,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                            Spacer(Modifier.width(AppSpacing.Sm))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = uiState.currentUserName,
                                    style = MaterialTheme.typography.titleMedium,
                                    color = AppColors.TextPrimary,
                                    fontWeight = FontWeight.Bold
                                )
                                Text(
                                    text = "Kode Akun: ${loggedIn?.accountCode ?: "-"} • Login PIN Lokal",
                                    style = MaterialTheme.typography.bodySmall.tabular(),
                                    color = AppColors.TextSecondary
                                )
                            }
                            StatusBadge(
                                status = "APPROVED",
                                labelOverride = uiState.activeViewRole.labelId
                            )
                        }

                        HorizontalDivider(
                            thickness = AppComponentSize.BorderHairline,
                            color = AppColors.DividerSubtle
                        )

                        DestructiveButton(
                            text = "Ganti Akun / Kunci Layar",
                            icon = Icons.AutoMirrored.Outlined.Logout,
                            onClick = { showSignOutConfirm = true },
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("sign_out_button")
                        )
                    }
                }
            }

            // PIN Management Card
            item {
                ReShoesCard(
                    containerColor = AppColors.SurfacePrimary,
                    borderColor = AppColors.BorderDefault,
                    contentPadding = PaddingValues(14.dp)
                ) {
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(
                                imageVector = Icons.Outlined.Key,
                                contentDescription = null,
                                tint = AppColors.PrimaryHover,
                                modifier = Modifier.size(20.dp)
                            )
                            Spacer(Modifier.width(8.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = if (uiState.isOwner) "Kelola PIN Semua Akun (${manageablePinAccounts.size})"
                                    else if (uiState.isAdmin) "Kelola PIN Admin & Tim Teknisi"
                                    else "PIN Pribadi Saya",
                                    style = MaterialTheme.typography.titleMedium,
                                    color = AppColors.TextPrimary
                                )
                                Text(
                                    text = "Setiap akun memiliki PIN 6 digit tersendiri terenkripsi PBKDF2.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = AppColors.TextSecondary
                                )
                            }
                        }

                        HorizontalDivider(
                            thickness = AppComponentSize.BorderHairline,
                            color = AppColors.DividerSubtle
                        )

                        manageablePinAccounts.forEachIndexed { idx, acc ->
                            val isSelf = acc.id == loggedIn?.id
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(vertical = 4.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                                    ) {
                                        Text(
                                            text = "${acc.displayName}${if (isSelf) " (Anda)" else ""}",
                                            style = MaterialTheme.typography.bodyMedium,
                                            color = AppColors.TextPrimary,
                                            fontWeight = FontWeight.SemiBold
                                        )
                                        StatusBadge(
                                            status = if (acc.isDefaultPin) "IN_PROGRESS" else "APPROVED",
                                            labelOverride = if (acc.isDefaultPin) "PIN Awal" else "Kustom"
                                        )
                                    }
                                    Text(
                                        text = "${acc.accountCode} • ${acc.appRole.labelId}",
                                        style = MaterialTheme.typography.labelSmall.tabular(),
                                        color = AppColors.TextMuted
                                    )
                                }
                                SecondaryButton(
                                    text = if (isSelf) "Ubah" else "Reset",
                                    icon = Icons.Outlined.LockReset,
                                    onClick = { pinDialogTarget = acc },
                                    modifier = Modifier.testTag("change_pin_${acc.id}")
                                )
                            }
                            if (idx < manageablePinAccounts.lastIndex) {
                                HorizontalDivider(
                                    thickness = AppComponentSize.BorderHairline,
                                    color = AppColors.DividerSubtle
                                )
                            }
                        }
                    }
                }
            }

            // Workshop Settings Card (Owner only)
            if (uiState.isOwner) {
                item {
                    ReShoesCard(
                        containerColor = AppColors.SurfacePrimary,
                        borderColor = AppColors.BorderDefault,
                        contentPadding = PaddingValues(14.dp)
                    ) {
                        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            Text(
                                text = "Pengaturan Workshop (Owner)",
                                style = MaterialTheme.typography.titleMedium,
                                color = AppColors.TextPrimary
                            )
                            OutlinedTextField(
                                value = shopName,
                                onValueChange = { shopName = it },
                                label = { Text("Nama Workshop") },
                                singleLine = true,
                                colors = reShoesInputColors(),
                                shape = RoundedCornerShape(AppRadius.Lg),
                                modifier = Modifier.fillMaxWidth()
                            )
                            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                OutlinedTextField(
                                    value = maxTasks,
                                    onValueChange = { maxTasks = it.filter { c -> c.isDigit() } },
                                    label = { Text("Maks Tugas/Teknisi") },
                                    singleLine = true,
                                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                                    colors = reShoesInputColors(),
                                    shape = RoundedCornerShape(AppRadius.Lg),
                                    modifier = Modifier.weight(1f)
                                )
                                OutlinedTextField(
                                    value = cycleMonths,
                                    onValueChange = { cycleMonths = it.filter { c -> c.isDigit() } },
                                    label = { Text("Siklus Arsip (Bln)") },
                                    singleLine = true,
                                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                                    colors = reShoesInputColors(),
                                    shape = RoundedCornerShape(AppRadius.Lg),
                                    modifier = Modifier.weight(1f)
                                )
                            }
                            PrimaryButton(
                                text = "Simpan Pengaturan",
                                onClick = {
                                    val mt = (maxTasks.toLongOrNull() ?: 3L).coerceIn(1L, 20L)
                                    val cm = (cycleMonths.toLongOrNull() ?: 2L).coerceIn(1L, 12L)
                                    onUpdateSettings(shopName.trim().ifEmpty { "ReShoes Shoecare" }, mt, cm)
                                },
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("save_settings_button")
                            )
                        }
                    }
                }
            }

            // Immutable Audit Log Section (Owner & Admin)
            if (uiState.isManager) {
                item {
                    SectionHeader(
                        title = "Audit Log Permanen (${uiState.auditLogs.size})",
                        subtitle = "Riwayat aktivitas keamanan & operasional"
                    )
                }

                if (uiState.auditLogs.isEmpty()) {
                    item {
                        EmptyStateCard(
                            title = "Belum Ada Catatan Audit",
                            subtitle = "Setiap login PIN, perubahan order, klaim tugas, QC, payroll, dan arsip tercatat otomatis di sini.",
                            icon = Icons.Outlined.History
                        )
                    }
                } else {
                    items(uiState.auditLogs, key = { it.id }) { log ->
                        ReShoesCard(
                            containerColor = AppColors.SurfacePrimary,
                            borderColor = AppColors.BorderDefault,
                            contentPadding = PaddingValues(12.dp)
                        ) {
                            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Surface(
                                        color = AppColors.SurfaceElevated,
                                        shape = RoundedCornerShape(AppRadius.Sm),
                                        border = BorderStroke(1.dp, AppColors.BorderStrong)
                                    ) {
                                        Text(
                                            text = log.action,
                                            style = MaterialTheme.typography.labelSmall,
                                            color = AppColors.PrimaryHover,
                                            fontWeight = FontWeight.SemiBold,
                                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp)
                                        )
                                    }
                                    Text(
                                        text = Formatters.formatDateTime(log.createdAt),
                                        style = MaterialTheme.typography.labelSmall.tabular(),
                                        color = AppColors.TextMuted
                                    )
                                }
                                Text(
                                    text = log.details,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = AppColors.TextPrimary
                                )
                                Text(
                                    text = "${log.actorName} (${AppRole.safeFrom(log.actorRole).labelId}) • ${log.entityType}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = AppColors.TextMuted
                                )
                            }
                        }
                    }
                }
            }
        }
    }

    pinDialogTarget?.let { target ->
        val isSelf = target.id == loggedIn?.id
        ChangePinDialog(
            target = target,
            requireCurrentPin = isSelf,
            onDismiss = { pinDialogTarget = null },
            onSubmit = { currentPin, newPin ->
                onChangeAccountPin(target.id, currentPin, newPin) {
                    pinDialogTarget = null
                }
            }
        )
    }

    if (showSignOutConfirm) {
        AlertDialog(
            onDismissRequest = { showSignOutConfirm = false },
            containerColor = AppColors.ModalBackground,
            shape = RoundedCornerShape(AppRadius.Modal),
            title = {
                Text(
                    text = "Ganti Akun / Kunci Layar?",
                    style = MaterialTheme.typography.titleLarge,
                    color = AppColors.TextPrimary
                )
            },
            text = {
                Text(
                    text = "Sesi akun ${uiState.currentUserName} akan ditutup dan kembali ke layar masuk PIN.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = AppColors.TextSecondary
                )
            },
            confirmButton = {
                DestructiveButton(
                    text = "Keluar",
                    onClick = {
                        showSignOutConfirm = false
                        onSignOut()
                    }
                )
            },
            dismissButton = {
                TextButton(onClick = { showSignOutConfirm = false }) {
                    Text("Batal", color = AppColors.TextSecondary)
                }
            }
        )
    }
}

@Composable
private fun ChangePinDialog(
    target: PinAccount,
    requireCurrentPin: Boolean,
    onDismiss: () -> Unit,
    onSubmit: (currentPin: String?, newPin: String) -> Unit
) {
    var currentPin by remember { mutableStateOf("") }
    var newPin by remember { mutableStateOf("") }
    var confirmPin by remember { mutableStateOf("") }
    var errorMsg by remember { mutableStateOf<String?>(null) }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = AppColors.ModalBackground,
        shape = RoundedCornerShape(AppRadius.Modal),
        title = {
            Text(
                text = if (requireCurrentPin) "Ubah PIN Anda" else "Reset PIN — ${target.displayName}",
                style = MaterialTheme.typography.titleLarge,
                color = AppColors.TextPrimary
            )
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                    text = "Masukkan 6 digit angka untuk PIN baru akun ${target.accountCode} (${target.appRole.labelId}).",
                    style = MaterialTheme.typography.bodySmall,
                    color = AppColors.TextSecondary
                )
                if (requireCurrentPin) {
                    OutlinedTextField(
                        value = currentPin,
                        onValueChange = {
                            if (it.length <= 6 && it.all(Char::isDigit)) {
                                currentPin = it
                                errorMsg = null
                            }
                        },
                        label = { Text("PIN Lama (6 digit)") },
                        singleLine = true,
                        visualTransformation = PasswordVisualTransformation(),
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword),
                        colors = reShoesInputColors(),
                        shape = RoundedCornerShape(AppRadius.Lg),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("pin_dialog_current_input")
                    )
                }
                OutlinedTextField(
                    value = newPin,
                    onValueChange = {
                        if (it.length <= 6 && it.all(Char::isDigit)) {
                            newPin = it
                            errorMsg = null
                        }
                    },
                    label = { Text("PIN Baru (6 digit)") },
                    singleLine = true,
                    visualTransformation = PasswordVisualTransformation(),
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword),
                    colors = reShoesInputColors(),
                    shape = RoundedCornerShape(AppRadius.Lg),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("pin_dialog_new_input")
                )
                OutlinedTextField(
                    value = confirmPin,
                    onValueChange = {
                        if (it.length <= 6 && it.all(Char::isDigit)) {
                            confirmPin = it
                            errorMsg = null
                        }
                    },
                    label = { Text("Konfirmasi PIN Baru") },
                    singleLine = true,
                    visualTransformation = PasswordVisualTransformation(),
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword),
                    colors = reShoesInputColors(),
                    shape = RoundedCornerShape(AppRadius.Lg),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("pin_dialog_confirm_input")
                )
                if (errorMsg != null) {
                    Text(
                        text = errorMsg ?: "",
                        color = AppColors.Error,
                        style = MaterialTheme.typography.bodySmall
                    )
                }
            }
        },
        confirmButton = {
            PrimaryButton(
                text = "Simpan PIN",
                onClick = {
                    if (requireCurrentPin && currentPin.length != 6) {
                        errorMsg = "PIN lama wajib 6 digit angka."
                        return@PrimaryButton
                    }
                    if (newPin.length != 6) {
                        errorMsg = "PIN baru wajib 6 digit angka."
                        return@PrimaryButton
                    }
                    if (newPin != confirmPin) {
                        errorMsg = "Konfirmasi PIN baru tidak cocok."
                        return@PrimaryButton
                    }
                    onSubmit(if (requireCurrentPin) currentPin else null, newPin)
                },
                modifier = Modifier.testTag("pin_dialog_submit_button")
            )
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Batal", color = AppColors.TextSecondary)
            }
        }
    )
}
