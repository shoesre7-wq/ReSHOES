package com.example.data.remote

import android.util.Log
import androidx.room.withTransaction
import com.example.data.AppRole
import com.example.data.DefaultMasterData
import com.example.data.DefaultPosTemplates
import com.example.data.PrinterReceiptSettings
import com.example.data.ServiceCode
import com.example.data.local.JsonCodec
import com.example.data.local.ReShoesDatabase
import com.example.util.Formatters
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.FirebaseUser
import com.google.firebase.auth.auth
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.MetadataChanges
import com.google.firebase.firestore.Query
import com.google.firebase.firestore.QuerySnapshot
import com.google.firebase.firestore.snapshots
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withContext
import java.util.Locale
import java.util.UUID

private const val SYNC_TAG = "ReShoesCloudSync"

/**
 * Central Firestore Repository managing:
 * 1. Verified Google identity -> Workshop membership bootstrap / invite claim / real-time active watch
 * 2. Role-scoped real-time snapshot listeners mirroring Firestore into local Room cache
 * 3. Owner 6-account centralized RBAC management (1 Owner + 1 Admin + 4 Technicians)
 */
class FirestoreCentralRepository(
    val firestore: FirebaseFirestore,
    val localDb: ReShoesDatabase,
    val auth: FirebaseAuth = Firebase.auth
) {
    private val syncJobs = mutableListOf<Job>()
    private var syncedMemberUid: String? = null
    private var syncedRoleKey: String? = null

    fun newCloudId(prefix: String): String =
        "${prefix}_${UUID.randomUUID().toString().replace("-", "").take(12)}"

    fun requireUid(): String =
        auth.currentUser?.uid ?: throw SecurityException("Sesi Google tidak aktif. Silakan masuk kembali.")

    fun buildAuditMap(
        actorUid: String,
        actorName: String,
        actorRole: String,
        action: String,
        entityType: String,
        entityId: String,
        details: String
    ): Map<String, Any> = mapOf(
        "workshopId" to WorkshopCloudConstants.WORKSHOP_ID,
        "actorUid" to actorUid,
        "actorName" to actorName.trim().ifBlank { "ReShoes User" }.take(80),
        "actorRole" to actorRole.take(30),
        "action" to action.take(60),
        "entityType" to entityType.take(60),
        "entityId" to entityId.take(128),
        "details" to details.trim().ifBlank { action }.take(590),
        "createdAt" to FieldValue.serverTimestamp()
    )

    // =========================================================================
    // 1. MEMBERSHIP RESOLUTION, OWNER BOOTSTRAP & REAL-TIME ACCESS GUARD
    // =========================================================================

    fun resolveAndObserveMembership(user: FirebaseUser): Flow<CloudMembershipState> = flow {
        emit(CloudMembershipState.Loading)
        val uid = user.uid
        val email = user.email?.trim()?.lowercase(Locale.US).orEmpty()
        val displayName = user.displayName?.trim().takeUnless { it.isNullOrBlank() }
            ?: email.substringBefore("@").ifBlank { "Pengguna ReShoes" }

        val memberRef = firestore.collection("workshop_members").document(uid)

        try {
            val existingDoc = memberRef.get().await()
            if (!existingDoc.exists()) {
                val isOwnerEmail = email == WorkshopCloudConstants.OWNER_BOOTSTRAP_EMAIL && user.isEmailVerified
                if (isOwnerEmail) {
                    val ownerPayload = mapOf<String, Any>(
                        "workshopId" to WorkshopCloudConstants.WORKSHOP_ID,
                        "uid" to uid,
                        "email" to email,
                        "displayName" to displayName.take(80),
                        "role" to AppRole.OWNER.name,
                        "slotCode" to "OWNER",
                        "active" to true,
                        "createdAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                    memberRef.set(ownerPayload).await()
                    seedCentralWorkshopMasterIfEmpty(uid, displayName)
                } else if (email.isNotBlank() && user.isEmailVerified) {
                    val inviteKey = WorkshopCloudConstants.sanitizeInviteKey(email)
                    val inviteRef = firestore.collection("workshop_invites").document(inviteKey)
                    val inviteDoc = try {
                        inviteRef.get().await()
                    } catch (_: Exception) {
                        null
                    }
                    val invite = inviteDoc?.let { FirestoreDocumentMappers.toWorkshopInvite(it) }
                    if (invite != null && invite.active && invite.email.equals(email, ignoreCase = true)) {
                        val claimedName = invite.displayName.ifBlank { displayName }.take(80)
                        val memberMap = mutableMapOf<String, Any>(
                            "workshopId" to WorkshopCloudConstants.WORKSHOP_ID,
                            "uid" to uid,
                            "email" to email,
                            "displayName" to claimedName,
                            "role" to invite.role,
                            "slotCode" to invite.slotCode,
                            "inviteKey" to inviteKey,
                            "active" to true,
                            "createdAt" to FieldValue.serverTimestamp(),
                            "updatedAt" to FieldValue.serverTimestamp()
                        )
                        if (!invite.linkedTechnicianId.isNullOrBlank()) {
                            memberMap["linkedTechnicianId"] = invite.linkedTechnicianId
                        }
                        val batch = firestore.batch()
                        batch.set(memberRef, memberMap)
                        batch.update(
                            inviteRef,
                            mapOf(
                                "claimedByUid" to uid,
                                "updatedAt" to FieldValue.serverTimestamp()
                            )
                        )
                        batch.commit().await()
                    }
                }
            } else if (email == WorkshopCloudConstants.OWNER_BOOTSTRAP_EMAIL && user.isEmailVerified) {
                seedCentralWorkshopMasterIfEmpty(uid, displayName)
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, FirestoreOperationType.GET, "workshop_members/$uid", auth)
            emit(CloudMembershipState.Error(friendlyFirestoreErrorMessage(e)))
            return@flow
        }

        // Real-time watch on caller's membership doc (immediate revocation if Owner sets active=false)
        memberRef.snapshots(MetadataChanges.INCLUDE)
            .map { snapshot ->
                val member = FirestoreDocumentMappers.toWorkshopMember(snapshot)
                when {
                    member == null -> CloudMembershipState.Uninvited(uid, email, displayName)
                    !member.active -> CloudMembershipState.Deactivated(member)
                    else -> CloudMembershipState.Active(member)
                }
            }
            .catch { error ->
                if (error is CancellationException) throw error
                if (auth.currentUser?.uid == uid) {
                    handleFirestoreError(error, FirestoreOperationType.GET, "workshop_members/$uid", auth)
                    emit(CloudMembershipState.Error(friendlyFirestoreErrorMessage(error)))
                }
            }
            .collect { state -> emit(state) }
    }

    private suspend fun seedCentralWorkshopMasterIfEmpty(ownerUid: String, ownerName: String) {
        try {
            val settingsRef = firestore.collection("system_settings").document("settings_default")
            val settingsSnap = settingsRef.get().await()
            val batch = firestore.batch()
            var hasWrites = false

            if (!settingsSnap.exists()) {
                batch.set(
                    settingsRef,
                    mapOf(
                        "workshopId" to WorkshopCloudConstants.WORKSHOP_ID,
                        "shopName" to "ReShoes Shoecare",
                        "maxActiveTasksPerTech" to 3L,
                        "orderSequence" to 0L,
                        "biMonthlyCycleMonths" to 2L,
                        "nextArchiveSchedule" to Formatters.nextArchiveScheduleLabel(),
                        "updatedByUid" to ownerUid,
                        "createdAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )
                hasWrites = true

                // Seed 5 service templates
                DefaultMasterData.defaultServiceTemplates().forEach { (code, pair) ->
                    val (desc, stages) = pair
                    val tplId = "tpl_${code.name.lowercase(Locale.US)}"
                    batch.set(
                        firestore.collection("service_templates").document(tplId),
                        mapOf(
                            "workshopId" to WorkshopCloudConstants.WORKSHOP_ID,
                            "code" to code.name,
                            "name" to code.displayName,
                            "description" to desc,
                            "version" to 1L,
                            "active" to true,
                            "stagesJson" to JsonCodec.encodeStages(stages),
                            "updatedByUid" to ownerUid,
                            "createdAt" to FieldValue.serverTimestamp(),
                            "updatedAt" to FieldValue.serverTimestamp()
                        )
                    )
                }

                // Seed 4 default technician profiles matching 4 Technician slots
                val defaultTechs = listOf(
                    Triple("tech_01", "Teknisi 01 (Andi)", listOf(ServiceCode.REGLUE.name, ServiceCode.DEEP_CLEAN.name, ServiceCode.SWAP_SOLE.name)),
                    Triple("tech_02", "Teknisi 02 (Budi)", listOf(ServiceCode.DEEP_CLEAN.name, ServiceCode.UNYELLOWING.name, ServiceCode.REGLUE.name)),
                    Triple("tech_03", "Teknisi 03 (Citra)", listOf(ServiceCode.REPAINT.name, ServiceCode.DEEP_CLEAN.name, ServiceCode.UNYELLOWING.name)),
                    Triple("tech_04", "Teknisi 04 (Dimas)", ServiceCode.entries.map { it.name })
                )
                defaultTechs.forEach { (techId, techName, skills) ->
                    batch.set(
                        firestore.collection("technicians").document(techId),
                        mapOf(
                            "workshopId" to WorkshopCloudConstants.WORKSHOP_ID,
                            "name" to techName,
                            "roleTitle" to AppRole.TECHNICIAN.name,
                            "skills" to skills,
                            "active" to true,
                            "maxActiveTasks" to 3L,
                            "updatedByUid" to ownerUid,
                            "createdAt" to FieldValue.serverTimestamp(),
                            "updatedAt" to FieldValue.serverTimestamp()
                        )
                    )
                }
            }

            val printerRef = firestore.collection("printer_receipt_settings").document("default_printer_receipt")
            if (!printerRef.get().await().exists()) {
                val d = PrinterReceiptSettings()
                batch.set(
                    printerRef,
                    mapOf(
                        "workshopId" to WorkshopCloudConstants.WORKSHOP_ID,
                        "connectionType" to d.connectionType,
                        "bluetoothDeviceName" to d.bluetoothDeviceName,
                        "bluetoothDeviceAddress" to d.bluetoothDeviceAddress,
                        "paperWidthMm" to d.paperWidthMm,
                        "fontSize" to d.fontSize,
                        "marginMm" to d.marginMm,
                        "lineSpacingPx" to d.lineSpacingPx,
                        "copies" to d.copies,
                        "businessName" to d.businessName,
                        "tagline" to d.tagline,
                        "addressContact" to d.addressContact,
                        "receiptTitle" to d.receiptTitle,
                        "policyNotes" to d.policyNotes,
                        "closingMessage" to d.closingMessage,
                        "showLogo" to d.showLogo,
                        "showCustomerPhone" to d.showCustomerPhone,
                        "showCashierName" to d.showCashierName,
                        "showDeadlineEstimate" to d.showDeadlineEstimate,
                        "updatedByUid" to ownerUid,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )
                hasWrites = true
            }

            val waExisting = firestore.collection("whatsapp_templates")
                .whereEqualTo("workshopId", WorkshopCloudConstants.WORKSHOP_ID)
                .limit(1)
                .get()
                .await()
            if (waExisting.isEmpty) {
                DefaultPosTemplates.defaultWhatsAppTemplates(System.currentTimeMillis()).forEach { tpl ->
                    batch.set(
                        firestore.collection("whatsapp_templates").document(tpl.templateKey),
                        mapOf(
                            "workshopId" to WorkshopCloudConstants.WORKSHOP_ID,
                            "templateKey" to tpl.templateKey,
                            "title" to tpl.title,
                            "body" to tpl.body,
                            "active" to tpl.active,
                            "requireAdminApproval" to tpl.requireAdminApproval,
                            "updatedByUid" to ownerUid,
                            "updatedAt" to FieldValue.serverTimestamp()
                        )
                    )
                }
                hasWrites = true
            }

            val targetRef = firestore.collection("owner_financial_targets").document("target_default")
            if (!targetRef.get().await().exists()) {
                batch.set(
                    targetRef,
                    mapOf(
                        "workshopId" to WorkshopCloudConstants.WORKSHOP_ID,
                        "periodLabel" to "DEFAULT",
                        "targetMonthlyRevenueRp" to 25_000_000L,
                        "targetContributionMarginPct" to 55.0,
                        "targetOperatingProfitMarginPct" to 30.0,
                        "maxOpexRatioPct" to 25.0,
                        "updatedByUid" to ownerUid,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )
                hasWrites = true
            }

            if (hasWrites) {
                val auditId = newCloudId("log")
                batch.set(
                    firestore.collection("audit_logs").document(auditId),
                    buildAuditMap(
                        actorUid = ownerUid,
                        actorName = ownerName,
                        actorRole = AppRole.OWNER.name,
                        action = "CENTRAL_DB_BOOTSTRAPPED",
                        entityType = "system_settings",
                        entityId = "settings_default",
                        details = "Database pusat ReShoes diinisialisasi oleh Owner ($ownerName)"
                    )
                )
                batch.commit().await()
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.w(SYNC_TAG, "Central master seed check note: ${e.message}")
        }
    }

    // =========================================================================
    // 2. ROLE-SCOPED REAL-TIME FIRESTORE -> ROOM MIRROR SYNC
    // =========================================================================

    fun startRealtimeSync(
        member: WorkshopMember,
        scope: CoroutineScope,
        onSyncUpdate: (SyncStage, Int, Long?, String?) -> Unit
    ) {
        val roleKey = "${member.uid}|${member.role}|${member.linkedTechnicianId.orEmpty()}|${member.active}"
        if (syncedMemberUid == member.uid && syncedRoleKey == roleKey && syncJobs.isNotEmpty()) {
            return
        }
        stopRealtimeSync()
        syncedMemberUid = member.uid
        syncedRoleKey = roleKey

        val activeUid = member.uid
        val role = member.appRole
        val dao = localDb.dao()
        val posDao = localDb.posOperationsDao()
        val ownerDao = localDb.ownerFinancialDao()

        // Clear role-sensitive local caches before syncing so shared devices never leak restricted records
        scope.launch(Dispatchers.IO) {
            if (role != AppRole.OWNER) {
                ownerDao.clearOperatingExpensesCache()
                ownerDao.clearFinancialSnapshotsCache()
                ownerDao.clearOtherFinancialEntriesCache()
            }
            if (role == AppRole.TECHNICIAN) {
                dao.clearEarningsCache()
                dao.clearPayrollsCache()
                dao.clearPayrollPaymentsCache()
                dao.clearFinancialAdjustmentsCache()
                dao.clearAuditLogsCache()
                dao.clearArchiveBatchesCache()
            }
        }

        fun workshopQuery(collection: String): Query =
            firestore.collection(collection).whereEqualTo("workshopId", WorkshopCloudConstants.WORKSHOP_ID)

        fun attach(
            collectionPath: String,
            query: Query,
            mirror: suspend (QuerySnapshot) -> Unit
        ) {
            val job = scope.launch {
                query.snapshots(MetadataChanges.INCLUDE)
                    .catch { error ->
                        if (error is CancellationException) throw error
                        if (auth.currentUser?.uid == activeUid) {
                            handleFirestoreError(error, FirestoreOperationType.LIST, collectionPath, auth)
                            onSyncUpdate(
                                SyncStage.ERROR,
                                syncJobs.size,
                                null,
                                friendlyFirestoreErrorMessage(error)
                            )
                        }
                    }
                    .collect { snapshot ->
                        try {
                            withContext(Dispatchers.IO) { mirror(snapshot) }
                            val stage = when {
                                snapshot.metadata.hasPendingWrites() -> SyncStage.PENDING_WRITES
                                snapshot.metadata.isFromCache -> SyncStage.OFFLINE_CACHE
                                else -> SyncStage.SYNCED
                            }
                            onSyncUpdate(stage, syncJobs.size, System.currentTimeMillis(), null)
                        } catch (e: CancellationException) {
                            throw e
                        } catch (e: Exception) {
                            Log.e(SYNC_TAG, "Room mirror failure for $collectionPath: ${e.message}", e)
                        }
                    }
            }
            syncJobs.add(job)
        }

        // Shared workshop operational collections (all active roles)
        attach("system_settings", workshopQuery("system_settings")) { snap ->
            snap.documents.firstOrNull()?.let { dao.upsertSettings(FirestoreDocumentMappers.toSystemSettings(it)) }
        }
        attach("technicians", workshopQuery("technicians")) { snap ->
            val items = snap.documents.map { FirestoreDocumentMappers.toTechnician(it) }
            if (items.isNotEmpty()) dao.upsertTechnicians(items)
        }
        attach("service_templates", workshopQuery("service_templates")) { snap ->
            val items = snap.documents.map { FirestoreDocumentMappers.toServiceTemplate(it) }
            if (items.isNotEmpty()) dao.upsertServiceTemplates(items)
        }
        attach("orders", workshopQuery("orders")) { snap ->
            dao.upsertOrders(snap.documents.map { FirestoreDocumentMappers.toOrder(it) })
        }
        attach("shoes", workshopQuery("shoes")) { snap ->
            dao.upsertShoes(snap.documents.map { FirestoreDocumentMappers.toShoe(it) })
        }
        attach("work_assignments", workshopQuery("work_assignments")) { snap ->
            dao.upsertAssignments(snap.documents.map { FirestoreDocumentMappers.toWorkAssignment(it) })
        }
        attach("work_photos", workshopQuery("work_photos")) { snap ->
            dao.upsertWorkPhotos(snap.documents.map { FirestoreDocumentMappers.toWorkPhoto(it) })
        }
        attach("order_photos", workshopQuery("order_photos")) { snap ->
            posDao.insertOrderPhotos(snap.documents.map { FirestoreDocumentMappers.toOrderPhoto(it) })
        }
        attach("qc_inspections", workshopQuery("qc_inspections")) { snap ->
            dao.upsertQcInspections(snap.documents.map { FirestoreDocumentMappers.toQcInspection(it) })
        }
        attach("printer_receipt_settings", workshopQuery("printer_receipt_settings")) { snap ->
            snap.documents.firstOrNull()?.let {
                posDao.upsertPrinterReceiptSettings(FirestoreDocumentMappers.toPrinterReceiptSettings(it))
            }
        }
        attach("whatsapp_templates", workshopQuery("whatsapp_templates")) { snap ->
            val items = snap.documents.map { FirestoreDocumentMappers.toWhatsAppTemplate(it) }
            if (items.isNotEmpty()) posDao.upsertWhatsAppTemplates(items)
        }
        attach("whatsapp_message_logs", workshopQuery("whatsapp_message_logs")) { snap ->
            posDao.upsertWhatsAppMessageLogs(snap.documents.map { FirestoreDocumentMappers.toWhatsAppMessageLog(it) })
        }
        attach("stage_progress_history", workshopQuery("stage_progress_history")) { snap ->
            posDao.upsertStageProgressHistoryList(snap.documents.map { FirestoreDocumentMappers.toStageProgressHistory(it) })
        }

        // Earnings & Payroll (1:1 parity with firestore.rules: Manager gets all, Technician gets own technicianId only)
        val linkedTechId = member.linkedTechnicianId
        if (role == AppRole.OWNER || role == AppRole.ADMIN) {
            attach("technician_earnings", workshopQuery("technician_earnings")) { snap ->
                dao.upsertEarnings(snap.documents.map { FirestoreDocumentMappers.toTechnicianEarning(it) })
            }
            attach("payrolls", workshopQuery("payrolls")) { snap ->
                dao.upsertPayrolls(snap.documents.map { FirestoreDocumentMappers.toPayroll(it) })
            }
            attach("payroll_payments", workshopQuery("payroll_payments")) { snap ->
                dao.upsertPayrollPayments(snap.documents.map { FirestoreDocumentMappers.toPayrollPayment(it) })
            }
            attach("financial_adjustments", workshopQuery("financial_adjustments")) { snap ->
                dao.upsertFinancialAdjustments(snap.documents.map { FirestoreDocumentMappers.toFinancialAdjustment(it) })
            }
            attach("archive_batches", workshopQuery("archive_batches")) { snap ->
                dao.upsertArchiveBatches(snap.documents.map { FirestoreDocumentMappers.toArchiveBatch(it) })
            }
            attach("audit_logs", workshopQuery("audit_logs")) { snap ->
                dao.upsertAuditLogs(snap.documents.map { FirestoreDocumentMappers.toAuditLog(it) })
            }
        } else if (role == AppRole.TECHNICIAN && !linkedTechId.isNullOrBlank()) {
            attach(
                "technician_earnings",
                workshopQuery("technician_earnings").whereEqualTo("technicianId", linkedTechId)
            ) { snap ->
                localDb.withTransaction {
                    dao.clearEarningsCache()
                    dao.upsertEarnings(snap.documents.map { FirestoreDocumentMappers.toTechnicianEarning(it) })
                }
            }
            attach(
                "payrolls",
                workshopQuery("payrolls").whereEqualTo("technicianId", linkedTechId)
            ) { snap ->
                localDb.withTransaction {
                    dao.clearPayrollsCache()
                    dao.upsertPayrolls(snap.documents.map { FirestoreDocumentMappers.toPayroll(it) })
                }
            }
            attach(
                "payroll_payments",
                workshopQuery("payroll_payments").whereEqualTo("technicianId", linkedTechId)
            ) { snap ->
                localDb.withTransaction {
                    dao.clearPayrollPaymentsCache()
                    dao.upsertPayrollPayments(snap.documents.map { FirestoreDocumentMappers.toPayrollPayment(it) })
                }
            }
            attach(
                "financial_adjustments",
                workshopQuery("financial_adjustments").whereEqualTo("technicianId", linkedTechId)
            ) { snap ->
                localDb.withTransaction {
                    dao.clearFinancialAdjustmentsCache()
                    dao.upsertFinancialAdjustments(snap.documents.map { FirestoreDocumentMappers.toFinancialAdjustment(it) })
                }
            }
        }

        // Strictly Owner-Only Financial Intelligence Center
        if (role == AppRole.OWNER) {
            attach("owner_operating_expenses", workshopQuery("owner_operating_expenses")) { snap ->
                localDb.withTransaction {
                    ownerDao.clearOperatingExpensesCache()
                    ownerDao.upsertOperatingExpenses(snap.documents.map { FirestoreDocumentMappers.toOwnerOperatingExpense(it) })
                }
            }
            attach("owner_financial_targets", workshopQuery("owner_financial_targets")) { snap ->
                snap.documents.firstOrNull()?.let {
                    ownerDao.upsertFinancialTarget(FirestoreDocumentMappers.toOwnerFinancialTarget(it))
                }
            }
            attach("financial_period_snapshots", workshopQuery("financial_period_snapshots")) { snap ->
                ownerDao.upsertFinancialSnapshots(snap.documents.map { FirestoreDocumentMappers.toFinancialPeriodSnapshot(it) })
            }
            attach("owner_other_financial_entries", workshopQuery("owner_other_financial_entries")) { snap ->
                localDb.withTransaction {
                    ownerDao.clearOtherFinancialEntriesCache()
                    ownerDao.upsertOtherFinancialEntries(snap.documents.map { FirestoreDocumentMappers.toOwnerOtherFinancialEntry(it) })
                }
            }
        }

        onSyncUpdate(SyncStage.SYNCING, syncJobs.size, null, null)
    }

    fun stopRealtimeSync() {
        syncJobs.forEach { it.cancel() }
        syncJobs.clear()
        syncedMemberUid = null
        syncedRoleKey = null
    }

    // =========================================================================
    // 3. OWNER 6-ACCOUNT CENTRALIZED MANAGEMENT (1 OWNER + 1 ADMIN + 4 TECHS)
    // =========================================================================

    fun observeWorkshopMembers(ownerUid: String): Flow<List<WorkshopMember>> =
        firestore.collection("workshop_members")
            .whereEqualTo("workshopId", WorkshopCloudConstants.WORKSHOP_ID)
            .snapshots(MetadataChanges.INCLUDE)
            .map { snap ->
                snap.documents
                    .mapNotNull { FirestoreDocumentMappers.toWorkshopMember(it) }
                    .sortedWith(compareBy<WorkshopMember> {
                        when (it.appRole) {
                            AppRole.OWNER -> 0
                            AppRole.ADMIN -> 1
                            else -> 2
                        }
                    }.thenBy { it.slotCode })
            }
            .catch { error ->
                if (error is CancellationException) throw error
                if (auth.currentUser?.uid == ownerUid) {
                    handleFirestoreError(error, FirestoreOperationType.LIST, "workshop_members", auth)
                }
                emit(emptyList())
            }

    fun observeWorkshopInvites(ownerUid: String): Flow<List<WorkshopInvite>> =
        firestore.collection("workshop_invites")
            .whereEqualTo("workshopId", WorkshopCloudConstants.WORKSHOP_ID)
            .snapshots(MetadataChanges.INCLUDE)
            .map { snap ->
                snap.documents
                    .mapNotNull { FirestoreDocumentMappers.toWorkshopInvite(it) }
                    .sortedBy { it.slotCode }
            }
            .catch { error ->
                if (error is CancellationException) throw error
                if (auth.currentUser?.uid == ownerUid) {
                    handleFirestoreError(error, FirestoreOperationType.LIST, "workshop_invites", auth)
                }
                emit(emptyList())
            }

    suspend fun inviteWorkshopAccount(
        actor: WorkshopMember,
        email: String,
        displayName: String,
        role: AppRole,
        slotCode: String,
        linkedTechnicianId: String?,
        currentMembers: List<WorkshopMember>,
        currentInvites: List<WorkshopInvite>
    ): Result<Unit> = withContext(Dispatchers.IO) {
        runCatching {
            val uid = requireUid()
            require(actor.appRole == AppRole.OWNER) { "Hanya Owner yang dapat mengelola undangan akun." }
            require(role == AppRole.ADMIN || role == AppRole.TECHNICIAN) {
                "Role undangan hanya boleh Admin atau Teknisi."
            }
            val normalizedEmail = email.trim().lowercase(Locale.US)
            require(normalizedEmail.contains("@") && normalizedEmail.contains(".") && normalizedEmail.length >= 5) {
                "Masukkan alamat email Google yang valid."
            }
            require(normalizedEmail != WorkshopCloudConstants.OWNER_BOOTSTRAP_EMAIL) {
                "Email Owner utama sudah terdaftar otomatis."
            }
            val cleanName = displayName.trim()
            require(cleanName.isNotBlank()) { "Nama tampilan akun wajib diisi." }
            if (role == AppRole.TECHNICIAN) {
                require(!linkedTechnicianId.isNullOrBlank()) { "Pilih profil teknisi yang terhubung untuk akun Teknisi." }
            }

            // Enforce exact 6-account ceiling (1 Owner + 1 Admin + 4 Technicians)
            val activeMembers = currentMembers.filter { it.active }
            val pendingUnclaimedInvites = currentInvites.filter {
                it.active && it.claimedByUid.isNullOrBlank() && !it.email.equals(normalizedEmail, ignoreCase = true)
            }
            val totalReserved = activeMembers.size + pendingUnclaimedInvites.size
            require(totalReserved < WorkshopCloudConstants.MAX_ACTIVE_ACCOUNTS) {
                "Batas maksimal ${WorkshopCloudConstants.MAX_ACTIVE_ACCOUNTS} akun aktif ReShoes (1 Owner, 1 Admin, 4 Teknisi) telah tercapai."
            }

            if (role == AppRole.ADMIN) {
                val adminCount = activeMembers.count { it.appRole == AppRole.ADMIN } +
                    pendingUnclaimedInvites.count { it.appRole == AppRole.ADMIN }
                require(adminCount < WorkshopCloudConstants.MAX_ADMIN_ACCOUNTS) {
                    "Slot Admin sudah terisi penuh (maksimal 1 akun Admin aktif)."
                }
            } else {
                val techCount = activeMembers.count { it.appRole == AppRole.TECHNICIAN } +
                    pendingUnclaimedInvites.count { it.appRole == AppRole.TECHNICIAN }
                require(techCount < WorkshopCloudConstants.MAX_TECHNICIAN_ACCOUNTS) {
                    "Slot Teknisi sudah terisi penuh (maksimal 4 akun Teknisi aktif)."
                }
            }

            val inviteKey = WorkshopCloudConstants.sanitizeInviteKey(normalizedEmail)
            val inviteRef = firestore.collection("workshop_invites").document(inviteKey)
            val payload = mutableMapOf<String, Any>(
                "workshopId" to WorkshopCloudConstants.WORKSHOP_ID,
                "email" to normalizedEmail,
                "displayName" to cleanName.take(80),
                "role" to role.name,
                "slotCode" to slotCode.trim().ifBlank { if (role == AppRole.ADMIN) "ADMIN" else "TEK-01" }.take(24),
                "active" to true,
                "createdByUid" to uid,
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            )
            if (role == AppRole.TECHNICIAN && !linkedTechnicianId.isNullOrBlank()) {
                payload["linkedTechnicianId"] = linkedTechnicianId
            }

            val batch = firestore.batch()
            batch.set(inviteRef, payload)
            batch.set(
                firestore.collection("audit_logs").document(newCloudId("log")),
                buildAuditMap(
                    actorUid = uid,
                    actorName = actor.displayName,
                    actorRole = actor.role,
                    action = "ACCOUNT_INVITED",
                    entityType = "workshop_invites",
                    entityId = inviteKey,
                    details = "Owner mengundang $normalizedEmail ($cleanName) sebagai ${role.labelId} [$slotCode]"
                )
            )
            batch.commit().await()
            Unit
        }.onFailure { err ->
            if (err is CancellationException) throw err
            handleFirestoreError(err, FirestoreOperationType.WRITE, "workshop_invites", auth)
        }
    }

    suspend fun toggleMemberActive(
        actor: WorkshopMember,
        target: WorkshopMember,
        newActive: Boolean,
        currentMembers: List<WorkshopMember>
    ): Result<Unit> = withContext(Dispatchers.IO) {
        runCatching {
            val uid = requireUid()
            require(actor.appRole == AppRole.OWNER) { "Hanya Owner yang dapat mengaktifkan/menonaktifkan akun." }
            require(target.appRole != AppRole.OWNER) { "Akun Owner utama tidak dapat dinonaktifkan." }

            if (newActive && !target.active) {
                val activeMembers = currentMembers.filter { it.active }
                require(activeMembers.size < WorkshopCloudConstants.MAX_ACTIVE_ACCOUNTS) {
                    "Maksimal 6 akun aktif. Nonaktifkan akun lain terlebih dahulu."
                }
                if (target.appRole == AppRole.ADMIN) {
                    require(activeMembers.count { it.appRole == AppRole.ADMIN } < WorkshopCloudConstants.MAX_ADMIN_ACCOUNTS) {
                        "Maksimal 1 akun Admin aktif."
                    }
                } else {
                    require(activeMembers.count { it.appRole == AppRole.TECHNICIAN } < WorkshopCloudConstants.MAX_TECHNICIAN_ACCOUNTS) {
                        "Maksimal 4 akun Teknisi aktif."
                    }
                }
            }

            val memberRef = firestore.collection("workshop_members").document(target.uid)
            val batch = firestore.batch()
            batch.update(
                memberRef,
                mapOf(
                    "active" to newActive,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            )
            batch.set(
                firestore.collection("audit_logs").document(newCloudId("log")),
                buildAuditMap(
                    actorUid = uid,
                    actorName = actor.displayName,
                    actorRole = actor.role,
                    action = if (newActive) "ACCOUNT_ACTIVATED" else "ACCOUNT_DEACTIVATED",
                    entityType = "workshop_members",
                    entityId = target.uid,
                    details = "Owner ${if (newActive) "mengaktifkan" else "menonaktifkan"} akun ${target.displayName} (${target.email})"
                )
            )
            batch.commit().await()
            Unit
        }.onFailure { err ->
            if (err is CancellationException) throw err
            handleFirestoreError(err, FirestoreOperationType.UPDATE, "workshop_members/${target.uid}", auth)
        }
    }

    suspend fun deleteWorkshopInvite(actor: WorkshopMember, invite: WorkshopInvite): Result<Unit> =
        withContext(Dispatchers.IO) {
            runCatching {
                val uid = requireUid()
                require(actor.appRole == AppRole.OWNER) { "Hanya Owner yang dapat menghapus undangan." }
                val batch = firestore.batch()
                batch.delete(firestore.collection("workshop_invites").document(invite.id))
                batch.set(
                    firestore.collection("audit_logs").document(newCloudId("log")),
                    buildAuditMap(
                        actorUid = uid,
                        actorName = actor.displayName,
                        actorRole = actor.role,
                        action = "INVITE_REMOVED",
                        entityType = "workshop_invites",
                        entityId = invite.id,
                        details = "Owner mencabut undangan untuk ${invite.email} (${invite.slotCode})"
                    )
                )
                batch.commit().await()
                Unit
            }.onFailure { err ->
                if (err is CancellationException) throw err
                handleFirestoreError(err, FirestoreOperationType.DELETE, "workshop_invites/${invite.id}", auth)
            }
        }

    suspend fun deleteWorkshopMember(actor: WorkshopMember, target: WorkshopMember): Result<Unit> =
        withContext(Dispatchers.IO) {
            runCatching {
                val uid = requireUid()
                require(actor.appRole == AppRole.OWNER) { "Hanya Owner yang dapat menghapus akun anggota." }
                require(target.appRole != AppRole.OWNER) { "Akun Owner utama tidak dapat dihapus." }
                val batch = firestore.batch()
                batch.delete(firestore.collection("workshop_members").document(target.uid))
                if (!target.inviteKey.isNullOrBlank()) {
                    batch.delete(firestore.collection("workshop_invites").document(target.inviteKey))
                }
                batch.set(
                    firestore.collection("audit_logs").document(newCloudId("log")),
                    buildAuditMap(
                        actorUid = uid,
                        actorName = actor.displayName,
                        actorRole = actor.role,
                        action = "ACCOUNT_REMOVED",
                        entityType = "workshop_members",
                        entityId = target.uid,
                        details = "Owner menghapus akun ${target.displayName} (${target.email}) dari akses workshop"
                    )
                )
                batch.commit().await()
                Unit
            }.onFailure { err ->
                if (err is CancellationException) throw err
                handleFirestoreError(err, FirestoreOperationType.DELETE, "workshop_members/${target.uid}", auth)
            }
        }
}
