package com.example.ui.screens

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.AddAPhoto
import androidx.compose.material.icons.outlined.Cancel
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.FactCheck
import androidx.compose.material.icons.outlined.Shield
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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.AssignmentStatus
import com.example.data.QcInspection
import com.example.data.WorkAssignment
import com.example.data.WorkPhoto
import com.example.ui.ReShoesUiState
import com.example.ui.components.DestructiveButton
import com.example.ui.components.EmptyStateCard
import com.example.ui.components.FullScreenPhotoDialog
import com.example.ui.components.PrimaryButton
import com.example.ui.components.ReShoesCard
import com.example.ui.components.SecondaryButton
import com.example.ui.components.StatusBadge
import com.example.ui.components.WorkPhotoThumbnail
import com.example.ui.components.reShoesInputColors
import com.example.ui.theme.AppColors
import com.example.ui.theme.AppComponentSize
import com.example.ui.theme.AppRadius
import com.example.ui.theme.AppSpacing
import com.example.ui.theme.tabular
import com.example.util.Formatters
import com.example.util.OrderPhotoStorage
import com.example.util.PreparedWorkPhoto

@Composable
fun QualityControlScreen(
    uiState: ReShoesUiState,
    onProcessQc: (WorkAssignment, String, String, Boolean, String, String, PreparedWorkPhoto?) -> Unit,
    onRetryWorkPhoto: (WorkPhoto) -> Unit = {},
    modifier: Modifier = Modifier
) {
    var activeTab by remember { mutableStateOf("QUEUE") }
    var inspectingAssignment by remember { mutableStateOf<WorkAssignment?>(null) }
    var previewPhoto by remember { mutableStateOf<WorkPhoto?>(null) }

    val pendingQueue = remember(uiState.activeAssignments) {
        uiState.activeAssignments.filter { it.status == AssignmentStatus.PENDING_QC.name }
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(AppColors.Background)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .background(AppColors.SurfacePrimary)
        ) {
            Column(modifier = Modifier.padding(horizontal = AppSpacing.Md, vertical = AppSpacing.Sm)) {
                Text(
                    text = "Quality Control (QC)",
                    style = MaterialTheme.typography.headlineMedium,
                    color = AppColors.TextPrimary
                )
                Spacer(Modifier.height(2.dp))
                Text(
                    text = "Persetujuan QC mengakui upah teknisi & membuka tahap berikutnya otomatis",
                    style = MaterialTheme.typography.bodySmall,
                    color = AppColors.TextSecondary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Spacer(Modifier.height(10.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(AppSpacing.Xs)) {
                    DarkFilterChip(
                        selected = activeTab == "QUEUE",
                        label = "Menunggu QC (${pendingQueue.size})",
                        onClick = { activeTab = "QUEUE" }
                    )
                    DarkFilterChip(
                        selected = activeTab == "HISTORY",
                        label = "Riwayat QC (${uiState.qcInspections.size})",
                        onClick = { activeTab = "HISTORY" }
                    )
                }
            }
            HorizontalDivider(thickness = AppComponentSize.BorderHairline, color = AppColors.DividerSubtle)
        }

        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(AppSpacing.Md),
            verticalArrangement = Arrangement.spacedBy(AppSpacing.Sm)
        ) {
            if (activeTab == "QUEUE") {
                if (pendingQueue.isEmpty()) {
                    item {
                        EmptyStateCard(
                            title = "Antrean QC Kosong",
                            subtitle = "Semua tahapan yang dikirim teknisi ke QC akan muncul di sini untuk diperiksa.",
                            icon = Icons.Outlined.FactCheck
                        )
                    }
                } else {
                    items(pendingQueue, key = { it.id }) { item ->
                        QcPendingCard(
                            assignment = item,
                            photoCount = uiState.photos.count { it.assignmentId == item.id },
                            onInspectClick = { inspectingAssignment = item }
                        )
                    }
                }
            } else {
                if (uiState.qcInspections.isEmpty()) {
                    item {
                        EmptyStateCard(
                            title = "Belum Ada Riwayat QC",
                            subtitle = "Setiap persetujuan atau penolakan QC tersimpan permanen sebagai jejak audit.",
                            icon = Icons.Outlined.Shield
                        )
                    }
                } else {
                    items(uiState.qcInspections, key = { it.id }) { qc ->
                        QcHistoryCard(qc = qc)
                    }
                }
            }
        }
    }

    val target = inspectingAssignment
    if (target != null) {
        val photos = uiState.photos.filter { it.assignmentId == target.id }
        val selfInspectorId = "qc_${uiState.currentUserId.take(16)}"
        val candidateInspectors = buildList {
            add(selfInspectorId to "${uiState.currentUserName} (QC Inspector)")
            uiState.technicians.filter { it.active && it.id != target.technicianId }.forEach {
                add(it.id to "${it.name} (${it.roleTitle})")
            }
        }
        QcInspectionDialog(
            assignment = target,
            photos = photos,
            candidateInspectors = candidateInspectors,
            onDismiss = { inspectingAssignment = null },
            onPhotoClick = { previewPhoto = it },
            onRetryWorkPhoto = onRetryWorkPhoto,
            onSubmitDecision = { inspectorId, inspectorName, approved, notes, rejectReason, evidencePhoto ->
                onProcessQc(target, inspectorId, inspectorName, approved, notes, rejectReason, evidencePhoto)
                inspectingAssignment = null
            }
        )
    }

    if (previewPhoto != null) {
        val currentPreview = previewPhoto!!
        FullScreenPhotoDialog(
            photo = currentPreview,
            onRetryUpload = { onRetryWorkPhoto(currentPreview) },
            onDismiss = { previewPhoto = null }
        )
    }
}

@Composable
private fun QcPendingCard(
    assignment: WorkAssignment,
    photoCount: Int,
    onInspectClick: () -> Unit
) {
    ReShoesCard(
        modifier = Modifier.testTag("qc_card_${assignment.id}"),
        containerColor = AppColors.SurfacePrimary,
        borderColor = AppColors.BorderDefault,
        contentPadding = PaddingValues(14.dp),
        onClick = onInspectClick
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = "${assignment.shoeCode} • ${assignment.stageName}",
                style = MaterialTheme.typography.titleMedium.tabular(),
                color = AppColors.TextPrimary,
                fontWeight = FontWeight.SemiBold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f)
            )
            Spacer(Modifier.width(AppSpacing.Xs))
            StatusBadge(status = assignment.status)
        }
        Spacer(Modifier.height(4.dp))
        Text(
            text = "${assignment.serviceName} • Teknisi: ${assignment.technicianName ?: "-"}",
            style = MaterialTheme.typography.bodySmall,
            color = AppColors.TextSecondary
        )
        if (!assignment.workNotes.isNullOrBlank()) {
            Spacer(Modifier.height(6.dp))
            Text(
                text = "Catatan: ${assignment.workNotes}",
                style = MaterialTheme.typography.bodySmall,
                color = AppColors.TextPrimary
            )
        }
        Spacer(Modifier.height(10.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = "$photoCount foto • ${Formatters.formatRupiah(assignment.wageSnapshotRp)}",
                style = MaterialTheme.typography.labelSmall.tabular(),
                color = AppColors.TextMuted
            )
            PrimaryButton(
                text = "Periksa QC",
                onClick = onInspectClick
            )
        }
    }
}

@Composable
private fun QcHistoryCard(qc: QcInspection) {
    ReShoesCard(
        containerColor = AppColors.SurfacePrimary,
        borderColor = AppColors.BorderDefault,
        contentPadding = PaddingValues(14.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = "${qc.shoeCode} • ${qc.stageName}",
                style = MaterialTheme.typography.titleMedium.tabular(),
                color = AppColors.TextPrimary,
                modifier = Modifier.weight(1f)
            )
            Spacer(Modifier.width(AppSpacing.Xs))
            StatusBadge(status = qc.result)
        }
        Spacer(Modifier.height(4.dp))
        Text(
            text = "${qc.serviceName} • Teknisi: ${qc.technicianName} • Inspektor: ${qc.inspectorName}",
            style = MaterialTheme.typography.bodySmall,
            color = AppColors.TextSecondary
        )
        if (!qc.rejectionReason.isNullOrBlank()) {
            Spacer(Modifier.height(4.dp))
            Text(
                text = "Alasan Tolak: ${qc.rejectionReason}",
                style = MaterialTheme.typography.bodySmall,
                color = AppColors.Error
            )
        }
        if (!qc.notes.isNullOrBlank()) {
            Spacer(Modifier.height(2.dp))
            Text(
                text = "Catatan: ${qc.notes}",
                style = MaterialTheme.typography.bodySmall,
                color = AppColors.TextPrimary
            )
        }
        Spacer(Modifier.height(6.dp))
        Text(
            text = Formatters.formatDateTime(qc.createdAt),
            style = MaterialTheme.typography.labelSmall.tabular(),
            color = AppColors.TextMuted
        )
    }
}

@Composable
private fun QcInspectionDialog(
    assignment: WorkAssignment,
    photos: List<WorkPhoto>,
    candidateInspectors: List<Pair<String, String>>,
    onDismiss: () -> Unit,
    onPhotoClick: (WorkPhoto) -> Unit,
    onRetryWorkPhoto: (WorkPhoto) -> Unit,
    onSubmitDecision: (String, String, Boolean, String, String, PreparedWorkPhoto?) -> Unit
) {
    val context = LocalContext.current
    var notes by remember { mutableStateOf("") }
    var rejectReason by remember { mutableStateOf("") }
    var evidencePhoto by remember { mutableStateOf<PreparedWorkPhoto?>(null) }
    val selectedInspector = remember(candidateInspectors) { candidateInspectors.first() }
    var errorTip by remember { mutableStateOf<String?>(null) }

    val evidencePicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) {
            when (
                val res = OrderPhotoStorage.validateAndPrepareWorkPhotoFromUri(
                    context = context,
                    uri = uri,
                    caption = "Bukti QC ${assignment.shoeCode}"
                )
            ) {
                is OrderPhotoStorage.WorkPhotoValidationResult.Valid -> {
                    evidencePhoto = res.photo
                    errorTip = null
                }
                is OrderPhotoStorage.WorkPhotoValidationResult.Invalid -> {
                    errorTip = res.message
                }
            }
        }
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = AppColors.ModalBackground,
        shape = RoundedCornerShape(AppRadius.Modal),
        title = {
            Column {
                Text(
                    text = "Inspeksi QC: ${assignment.shoeCode}",
                    style = MaterialTheme.typography.titleLarge.tabular(),
                    color = AppColors.TextPrimary
                )
                Text(
                    text = "${assignment.serviceName} • ${assignment.stageName} (${assignment.technicianName ?: "-"})",
                    style = MaterialTheme.typography.bodySmall,
                    color = AppColors.TextSecondary
                )
            }
        },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Surface(
                    color = AppColors.SurfaceSecondary,
                    shape = RoundedCornerShape(AppRadius.Md),
                    border = BorderStroke(1.dp, AppColors.BorderDefault),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = "Inspektor: ${selectedInspector.second}\nTarif upah tahap (terkunci): ${Formatters.formatRupiah(assignment.wageSnapshotRp)}",
                        style = MaterialTheme.typography.bodySmall.tabular(),
                        color = AppColors.TextPrimary,
                        modifier = Modifier.padding(10.dp)
                    )
                }

                if (photos.isNotEmpty()) {
                    Text(
                        text = "Dokumentasi Teknisi (Ketuk untuk perbesar)",
                        style = MaterialTheme.typography.titleMedium,
                        color = AppColors.TextPrimary
                    )
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        items(photos, key = { it.id }) { p ->
                            WorkPhotoThumbnail(
                                photo = p,
                                size = 76.dp,
                                onRetryUpload = { onRetryWorkPhoto(p) },
                                onClick = { onPhotoClick(p) }
                            )
                        }
                    }
                } else {
                    Text("Tidak ada foto terlampir.", style = MaterialTheme.typography.bodySmall, color = AppColors.TextMuted)
                }

                OutlinedTextField(
                    value = notes,
                    onValueChange = { notes = it },
                    label = { Text("Catatan QC") },
                    placeholder = { Text("Contoh: Lem rapi, permukaan bersih...") },
                    colors = reShoesInputColors(),
                    shape = RoundedCornerShape(AppRadius.Lg),
                    modifier = Modifier.fillMaxWidth()
                )

                OutlinedTextField(
                    value = rejectReason,
                    onValueChange = { rejectReason = it },
                    label = { Text("Alasan Penolakan (Wajib jika Tolak/Rework)") },
                    placeholder = { Text("Contoh: Lem masih terbuka di sisi depan...") },
                    colors = reShoesInputColors(),
                    shape = RoundedCornerShape(AppRadius.Lg),
                    modifier = Modifier.fillMaxWidth()
                )

                SecondaryButton(
                    text = if (evidencePhoto == null) "Lampirkan Foto Bukti QC" else "Foto Bukti QC Siap Diunggah (${(evidencePhoto!!.fileSizeBytes / 1024L).coerceAtLeast(1L)} KB)",
                    icon = Icons.Outlined.AddAPhoto,
                    onClick = {
                        evidencePicker.launch(
                            PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                        )
                    },
                    modifier = Modifier.fillMaxWidth()
                )

                if (errorTip != null) {
                    Surface(
                        color = AppColors.ErrorContainer,
                        shape = RoundedCornerShape(AppRadius.Md),
                        border = BorderStroke(1.dp, AppColors.Error.copy(alpha = 0.4f)),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            text = errorTip!!,
                            color = AppColors.Error,
                            style = MaterialTheme.typography.bodySmall,
                            modifier = Modifier.padding(8.dp)
                        )
                    }
                }
            }
        },
        confirmButton = {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                DestructiveButton(
                    text = "Tolak",
                    icon = Icons.Outlined.Cancel,
                    onClick = {
                        if (rejectReason.trim().length < 3) {
                            errorTip = "Isi alasan penolakan minimal 3 karakter sebelum menolak."
                        } else {
                            onSubmitDecision(selectedInspector.first, selectedInspector.second, false, notes, rejectReason, evidencePhoto)
                        }
                    },
                    modifier = Modifier.testTag("qc_reject_button")
                )
                Button(
                    onClick = {
                        onSubmitDecision(selectedInspector.first, selectedInspector.second, true, notes, "", evidencePhoto)
                    },
                    shape = RoundedCornerShape(AppRadius.Lg),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = AppColors.Success,
                        contentColor = AppColors.TextInverted
                    ),
                    modifier = Modifier.testTag("qc_approve_button")
                ) {
                    Icon(Icons.Outlined.CheckCircle, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(4.dp))
                    Text("Setujui", style = MaterialTheme.typography.labelLarge)
                }
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Batal", color = AppColors.TextSecondary)
            }
        }
    )
}
