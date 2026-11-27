package com.example.ui.screens

import android.Manifest
import android.content.pm.PackageManager
import android.net.Uri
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
import androidx.compose.material.icons.outlined.Build
import androidx.compose.material.icons.outlined.CameraAlt
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.PhotoLibrary
import androidx.compose.material.icons.outlined.PlayArrow
import androidx.compose.material.icons.outlined.Send
import androidx.compose.material.icons.outlined.SwapHoriz
import androidx.compose.material.icons.outlined.Warning
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.core.content.FileProvider
import com.example.data.AssignmentStatus
import com.example.data.PhotoType
import com.example.data.Technician
import com.example.data.WorkAssignment
import com.example.data.WorkPhoto
import com.example.ui.ReShoesUiState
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
import java.io.File

@Composable
fun TasksScreen(
    uiState: ReShoesUiState,
    onStartTask: (WorkAssignment) -> Unit,
    onUploadPhoto: (WorkAssignment, PhotoType, String, String) -> Unit,
    onSubmitToQc: (WorkAssignment, String) -> Unit,
    onReassignTask: (WorkAssignment, Technician, String) -> Unit,
    modifier: Modifier = Modifier
) {
    var statusFilter by remember { mutableStateOf("ACTIVE") }
    var selectedAssignmentId by remember { mutableStateOf<String?>(null) }
    var previewPhoto by remember { mutableStateOf<WorkPhoto?>(null) }

    val myTechId = uiState.loggedInAccount?.linkedTechnicianId
    val scopedAssignments = remember(uiState.activeAssignments, uiState.isTechnician, myTechId) {
        if (uiState.isTechnician && !myTechId.isNullOrBlank()) {
            uiState.activeAssignments.filter { it.technicianId == myTechId }
        } else {
            uiState.activeAssignments
        }
    }

    val filteredTasks = remember(scopedAssignments, statusFilter) {
        when (statusFilter) {
            "ACTIVE" -> scopedAssignments.filter {
                it.status in listOf(
                    AssignmentStatus.CLAIMED.name,
                    AssignmentStatus.IN_PROGRESS.name,
                    AssignmentStatus.REWORK.name
                )
            }
            "PENDING_QC" -> scopedAssignments.filter { it.status == AssignmentStatus.PENDING_QC.name }
            "APPROVED" -> scopedAssignments.filter { it.status == AssignmentStatus.APPROVED.name }
            else -> scopedAssignments.filter { it.status != AssignmentStatus.LOCKED.name }
        }
    }

    val selectedAssignment = remember(uiState.assignments, selectedAssignmentId) {
        uiState.assignments.firstOrNull { it.id == selectedAssignmentId }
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
                    text = "Tugas & Pengerjaan",
                    style = MaterialTheme.typography.headlineMedium,
                    color = AppColors.TextPrimary
                )
                Spacer(Modifier.height(2.dp))
                Text(
                    text = "Mulai tugas, unggah dokumentasi Before/Process/After & kirim QC",
                    style = MaterialTheme.typography.bodySmall,
                    color = AppColors.TextSecondary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Spacer(Modifier.height(10.dp))
                LazyRow(horizontalArrangement = Arrangement.spacedBy(AppSpacing.Xs)) {
                    val tabs = listOf(
                        "ACTIVE" to "Aktif & Rework",
                        "PENDING_QC" to "Menunggu QC",
                        "APPROVED" to "Disetujui QC",
                        "ALL" to "Semua"
                    )
                    items(tabs) { (key, label) ->
                        DarkFilterChip(
                            selected = statusFilter == key,
                            label = label,
                            onClick = { statusFilter = key }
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
            if (filteredTasks.isEmpty()) {
                item {
                    EmptyStateCard(
                        title = "Belum Ada Tugas di Kategori Ini",
                        subtitle = "Ambil tahapan pekerjaan dari tab Antrean (Waiting List) untuk mulai bekerja.",
                        icon = Icons.Outlined.Build
                    )
                }
            } else {
                items(filteredTasks, key = { it.id }) { task ->
                    TaskListCard(
                        task = task,
                        onClick = { selectedAssignmentId = task.id }
                    )
                }
            }
        }
    }

    if (selectedAssignment != null) {
        val taskPhotos = uiState.photos.filter { it.assignmentId == selectedAssignment.id }
        TaskDetailDialog(
            assignment = selectedAssignment,
            photos = taskPhotos,
            technicians = uiState.technicians.filter { it.active },
            canReassign = uiState.isManager,
            onDismiss = { selectedAssignmentId = null },
            onStartTask = { onStartTask(selectedAssignment) },
            onUploadPhoto = { type, base64, caption ->
                onUploadPhoto(selectedAssignment, type, base64, caption)
            },
            onSubmitToQc = { notes ->
                onSubmitToQc(selectedAssignment, notes)
                selectedAssignmentId = null
            },
            onReassign = { tech, reason ->
                onReassignTask(selectedAssignment, tech, reason)
            },
            onPhotoClick = { previewPhoto = it }
        )
    }

    if (previewPhoto != null) {
        FullScreenPhotoDialog(
            photo = previewPhoto!!,
            onDismiss = { previewPhoto = null }
        )
    }
}

@Composable
private fun TaskListCard(
    task: WorkAssignment,
    onClick: () -> Unit
) {
    ReShoesCard(
        modifier = Modifier.testTag("task_card_${task.id}"),
        containerColor = AppColors.SurfacePrimary,
        borderColor = if (task.status == AssignmentStatus.REWORK.name)
            AppColors.Error.copy(alpha = 0.45f) else AppColors.BorderDefault,
        contentPadding = PaddingValues(14.dp),
        onClick = onClick
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = "${task.shoeCode} • ${task.stageName}",
                style = MaterialTheme.typography.titleMedium.tabular(),
                color = AppColors.TextPrimary,
                fontWeight = FontWeight.SemiBold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f)
            )
            Spacer(Modifier.width(AppSpacing.Xs))
            StatusBadge(status = task.status)
        }
        Spacer(Modifier.height(4.dp))
        Text(
            text = "${task.serviceName} • Teknisi: ${task.technicianName ?: "Belum ditugaskan"}",
            style = MaterialTheme.typography.bodySmall,
            color = AppColors.TextSecondary,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
        if (task.status == AssignmentStatus.REWORK.name && !task.qcRejectionReason.isNullOrBlank()) {
            Spacer(Modifier.height(8.dp))
            Surface(
                color = AppColors.ErrorContainer,
                shape = RoundedCornerShape(AppRadius.Md),
                border = BorderStroke(1.dp, AppColors.Error.copy(alpha = 0.35f)),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier.padding(10.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        imageVector = Icons.Outlined.Warning,
                        contentDescription = "Alasan Rework",
                        tint = AppColors.Error,
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(Modifier.width(8.dp))
                    Text(
                        text = "Revisi QC (#${task.reworkCount}): ${task.qcRejectionReason}",
                        style = MaterialTheme.typography.bodySmall,
                        color = AppColors.Error
                    )
                }
            }
        }
        Spacer(Modifier.height(10.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = "Upah: ${Formatters.formatRupiah(task.wageSnapshotRp)}",
                style = MaterialTheme.typography.labelLarge.tabular(),
                color = AppColors.Success,
                fontWeight = FontWeight.SemiBold
            )
            Text(
                text = "${task.photoCount} foto • Ketuk kelola",
                style = MaterialTheme.typography.labelSmall.tabular(),
                color = AppColors.TextMuted
            )
        }
    }
}

@Composable
private fun TaskDetailDialog(
    assignment: WorkAssignment,
    photos: List<WorkPhoto>,
    technicians: List<Technician>,
    canReassign: Boolean,
    onDismiss: () -> Unit,
    onStartTask: () -> Unit,
    onUploadPhoto: (PhotoType, String, String) -> Unit,
    onSubmitToQc: (String) -> Unit,
    onReassign: (Technician, String) -> Unit,
    onPhotoClick: (WorkPhoto) -> Unit
) {
    val context = LocalContext.current
    var workNotes by remember(assignment.id) { mutableStateOf(assignment.workNotes ?: "") }
    var selectedPhotoType by remember { mutableStateOf(PhotoType.BEFORE) }
    var showReassignDialog by remember { mutableStateOf(false) }
    var pendingCameraUri by remember { mutableStateOf<Uri?>(null) }
    var photoStatusMsg by remember { mutableStateOf<String?>(null) }

    val photoPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) {
            val base64 = Formatters.compressUriToBase64(context, uri)
            if (base64 != null) {
                onUploadPhoto(selectedPhotoType, base64, "${selectedPhotoType.labelId} - ${assignment.stageName}")
                photoStatusMsg = null
            } else {
                photoStatusMsg = "Gagal mengompresi foto dari galeri"
            }
        }
    }

    val takePictureLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.TakePicture()
    ) { success ->
        val uri = pendingCameraUri
        if (success && uri != null) {
            val base64 = Formatters.compressUriToBase64(context, uri)
            if (base64 != null) {
                onUploadPhoto(selectedPhotoType, base64, "${selectedPhotoType.labelId} - ${assignment.stageName}")
                photoStatusMsg = null
            } else {
                photoStatusMsg = "Gagal mengompresi foto kamera"
            }
        }
    }

    fun launchCameraCapture() {
        val dir = File(context.cacheDir, "photos").apply { mkdirs() }
        val file = File(dir, "capture_${System.currentTimeMillis()}.jpg")
        val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
        pendingCameraUri = uri
        takePictureLauncher.launch(uri)
    }

    val cameraPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) {
            launchCameraCapture()
        } else {
            photoStatusMsg = "Izin kamera ditolak. Anda tetap dapat memilih foto melalui Galeri."
        }
    }

    val hasBefore = photos.any { it.photoType == PhotoType.BEFORE.name }
    val hasProcess = photos.any { it.photoType == PhotoType.PROCESS.name }
    val hasAfter = photos.any { it.photoType == PhotoType.AFTER.name }
    val canWork = assignment.status in listOf(
        AssignmentStatus.CLAIMED.name,
        AssignmentStatus.IN_PROGRESS.name,
        AssignmentStatus.REWORK.name
    )

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = AppColors.ModalBackground,
        titleContentColor = AppColors.TextPrimary,
        textContentColor = AppColors.TextSecondary,
        shape = RoundedCornerShape(AppRadius.Modal),
        title = {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "${assignment.shoeCode} — ${assignment.stageName}",
                        style = MaterialTheme.typography.titleLarge.tabular(),
                        color = AppColors.TextPrimary
                    )
                    Text(
                        text = "${assignment.serviceName} • ${Formatters.formatRupiah(assignment.wageSnapshotRp)}",
                        style = MaterialTheme.typography.bodySmall.tabular(),
                        color = AppColors.TextSecondary
                    )
                }
                Spacer(Modifier.width(AppSpacing.Xs))
                StatusBadge(status = assignment.status)
            }
        },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(AppSpacing.Sm)
            ) {
                if (assignment.status == AssignmentStatus.REWORK.name && !assignment.qcRejectionReason.isNullOrBlank()) {
                    Surface(
                        color = AppColors.ErrorContainer,
                        shape = RoundedCornerShape(AppRadius.Md),
                        border = BorderStroke(1.dp, AppColors.Error.copy(alpha = 0.4f)),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            text = "Catatan Revisi QC: ${assignment.qcRejectionReason}\n(Rework tidak menambah upah otomatis)",
                            style = MaterialTheme.typography.bodySmall,
                            color = AppColors.Error,
                            modifier = Modifier.padding(10.dp)
                        )
                    }
                }

                // Required Photo Checklist
                Surface(
                    color = AppColors.SurfaceSecondary,
                    shape = RoundedCornerShape(AppRadius.Lg),
                    border = BorderStroke(1.dp, AppColors.BorderDefault),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Text("Syarat Dokumentasi Foto", style = MaterialTheme.typography.titleMedium, color = AppColors.TextPrimary)
                        Text(
                            text = "• Before: ${if (assignment.requirePhotoBefore) (if (hasBefore) "Lengkap" else "Wajib") else "Opsional"}\n" +
                                "• Process: ${if (assignment.requirePhotoProcess) (if (hasProcess) "Lengkap" else "Wajib") else "Opsional"}\n" +
                                "• After: ${if (assignment.requirePhotoAfter) (if (hasAfter) "Lengkap" else "Wajib") else "Opsional"}",
                            style = MaterialTheme.typography.bodySmall,
                            color = AppColors.TextSecondary
                        )
                    }
                }

                if (canWork) {
                    if (assignment.status == AssignmentStatus.CLAIMED.name || assignment.status == AssignmentStatus.REWORK.name) {
                        PrimaryButton(
                            text = if (assignment.status == AssignmentStatus.REWORK.name) "Mulai Perbaikan Rework" else "Mulai Pengerjaan",
                            icon = Icons.Outlined.PlayArrow,
                            onClick = onStartTask,
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("start_task_button")
                        )
                    }

                    Text("Unggah Foto Dokumentasi", style = MaterialTheme.typography.titleMedium, color = AppColors.TextPrimary)
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        listOf(PhotoType.BEFORE, PhotoType.PROCESS, PhotoType.AFTER).forEach { type ->
                            DarkFilterChip(
                                selected = selectedPhotoType == type,
                                label = type.name,
                                onClick = { selectedPhotoType = type }
                            )
                        }
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(AppSpacing.Xs)) {
                        SecondaryButton(
                            text = "Kamera",
                            icon = Icons.Outlined.CameraAlt,
                            onClick = {
                                val granted = ContextCompat.checkSelfPermission(
                                    context,
                                    Manifest.permission.CAMERA
                                ) == PackageManager.PERMISSION_GRANTED
                                if (granted) launchCameraCapture()
                                else cameraPermissionLauncher.launch(Manifest.permission.CAMERA)
                            },
                            modifier = Modifier
                                .weight(1f)
                                .testTag("capture_camera_button")
                        )
                        SecondaryButton(
                            text = "Galeri",
                            icon = Icons.Outlined.PhotoLibrary,
                            onClick = {
                                photoPickerLauncher.launch(
                                    PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                                )
                            },
                            modifier = Modifier
                                .weight(1f)
                                .testTag("pick_gallery_button")
                        )
                    }
                    if (photoStatusMsg != null) {
                        Text(photoStatusMsg!!, style = MaterialTheme.typography.labelSmall, color = AppColors.Error)
                    }
                }

                if (photos.isNotEmpty()) {
                    Text("Foto Terunggah (${photos.size})", style = MaterialTheme.typography.titleMedium, color = AppColors.TextPrimary)
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        items(photos, key = { it.id }) { p ->
                            WorkPhotoThumbnail(photo = p, onClick = { onPhotoClick(p) })
                        }
                    }
                }

                OutlinedTextField(
                    value = workNotes,
                    onValueChange = { workNotes = it },
                    label = { Text("Catatan Teknisi") },
                    placeholder = { Text("Tulis detail pengerjaan atau kondisi sepatu...") },
                    enabled = canWork,
                    minLines = 2,
                    colors = reShoesInputColors(),
                    shape = RoundedCornerShape(AppRadius.Lg),
                    modifier = Modifier.fillMaxWidth()
                )

                if (canReassign && technicians.size > 1 && assignment.status != AssignmentStatus.APPROVED.name) {
                    TextButton(
                        onClick = { showReassignDialog = true },
                        modifier = Modifier.align(Alignment.End)
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.SwapHoriz,
                            contentDescription = null,
                            tint = AppColors.PrimaryHover,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(Modifier.width(4.dp))
                        Text("Reassign ke Teknisi Lain", color = AppColors.PrimaryHover)
                    }
                }
            }
        },
        confirmButton = {
            if (assignment.status in listOf(AssignmentStatus.IN_PROGRESS.name, AssignmentStatus.REWORK.name)) {
                PrimaryButton(
                    text = "Kirim ke QC",
                    icon = Icons.Outlined.Send,
                    onClick = { onSubmitToQc(workNotes) },
                    modifier = Modifier.testTag("submit_to_qc_button")
                )
            } else {
                PrimaryButton(
                    text = "Selesai",
                    icon = Icons.Outlined.CheckCircle,
                    onClick = onDismiss
                )
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Tutup", color = AppColors.TextSecondary)
            }
        }
    )

    if (showReassignDialog) {
        var targetTechId by remember { mutableStateOf(technicians.firstOrNull { it.id != assignment.technicianId }?.id ?: "") }
        var reason by remember { mutableStateOf("") }
        AlertDialog(
            onDismissRequest = { showReassignDialog = false },
            containerColor = AppColors.ModalBackground,
            shape = RoundedCornerShape(AppRadius.Modal),
            title = { Text("Reassign Pekerjaan", style = MaterialTheme.typography.titleLarge, color = AppColors.TextPrimary) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    technicians.forEach { t ->
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            RadioButton(
                                selected = targetTechId == t.id,
                                onClick = { targetTechId = t.id },
                                colors = RadioButtonDefaults.colors(
                                    selectedColor = AppColors.Primary,
                                    unselectedColor = AppColors.TextMuted
                                )
                            )
                            Text(t.name, style = MaterialTheme.typography.bodyMedium, color = AppColors.TextPrimary)
                        }
                    }
                    OutlinedTextField(
                        value = reason,
                        onValueChange = { reason = it },
                        label = { Text("Alasan Reassignment (Wajib)") },
                        colors = reShoesInputColors(),
                        shape = RoundedCornerShape(AppRadius.Lg),
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            },
            confirmButton = {
                PrimaryButton(
                    text = "Simpan",
                    onClick = {
                        val chosen = technicians.firstOrNull { it.id == targetTechId }
                        if (chosen != null && reason.trim().length >= 3) {
                            onReassign(chosen, reason)
                            showReassignDialog = false
                        }
                    }
                )
            },
            dismissButton = {
                TextButton(onClick = { showReassignDialog = false }) {
                    Text("Batal", color = AppColors.TextSecondary)
                }
            }
        )
    }
}
