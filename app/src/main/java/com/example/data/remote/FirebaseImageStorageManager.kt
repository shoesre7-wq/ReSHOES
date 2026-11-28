package com.example.data.remote

import android.content.Context
import android.util.Log
import com.example.data.OrderPhoto
import com.example.data.PhotoUploadStatus
import com.example.data.WorkPhoto
import com.example.data.local.ReShoesDatabase
import com.example.util.OrderPhotoStorage
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.storage.FirebaseStorage
import com.google.firebase.storage.StorageMetadata
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.tasks.await
import java.io.File

data class OrderPhotoUploadTask(
    val photoId: String,
    val orderId: String,
    val localFilePath: String,
    val localThumbPath: String?,
    val storagePath: String,
    val thumbnailPath: String,
    val mimeType: String,
    val fileSizeBytes: Long
)

data class WorkPhotoUploadTask(
    val photoId: String,
    val assignmentId: String,
    val localFilePath: String,
    val localThumbPath: String?,
    val storagePath: String,
    val thumbnailPath: String,
    val mimeType: String,
    val fileSizeBytes: Long
)

data class ImageUploadQueueState(
    val inFlightIds: Set<String> = emptySet(),
    val failedOrderPhotoIds: Set<String> = emptySet(),
    val failedWorkPhotoIds: Set<String> = emptySet(),
    val lastError: String? = null,
    val lastCompletedAtMillis: Long? = null
) {
    val activeUploadCount: Int get() = inFlightIds.size
    val failedCount: Int get() = failedOrderPhotoIds.size + failedWorkPhotoIds.size
    val hasActiveUploads: Boolean get() = inFlightIds.isNotEmpty()
    val hasFailures: Boolean get() = failedCount > 0
}

/**
 * Asynchronous Firebase Storage uploader decoupled from Firestore transaction commits.
 *
 * Guarantees:
 * - Transactions are already committed before uploads begin; upload failure NEVER deletes transactions.
 * - Deterministic Storage paths prevent duplicate files across retries.
 * - Already-UPLOADED photos are strictly skipped on retry.
 * - Syncs downloadUrl + thumbnailUrl + storagePath + uploadStatus back to Firestore so all 6 accounts see photos in real time.
 */
class FirebaseImageStorageManager(
    private val context: Context,
    private val db: FirebaseFirestore,
    private val roomDb: ReShoesDatabase,
    private val scope: CoroutineScope,
    private val onUploadFailure: (String) -> Unit = {},
    private val onSessionExpired: () -> Unit = {}
) {
    private val storage: FirebaseStorage by lazy { FirebaseStorage.getInstance() }
    private val mutex = Mutex()
    private val activeIds = mutableSetOf<String>()

    private val _queueState = MutableStateFlow(ImageUploadQueueState())
    val queueState: StateFlow<ImageUploadQueueState> = _queueState.asStateFlow()

    fun enqueueOrderPhotos(tasks: List<OrderPhotoUploadTask>) {
        tasks.forEach { task ->
            scope.launch(Dispatchers.IO) {
                uploadOrderPhotoInternal(task)
            }
        }
    }

    fun enqueueWorkPhoto(task: WorkPhotoUploadTask) {
        scope.launch(Dispatchers.IO) {
            uploadWorkPhotoInternal(task)
        }
    }

    fun retryOrderPhoto(photo: OrderPhoto) {
        if (photo.uploadStatusEnum == PhotoUploadStatus.UPLOADED && !photo.downloadUrl.isNullOrBlank()) {
            return // Never re-upload already succeeded photos
        }
        val storagePath = photo.storagePath?.takeIf { it.isNotBlank() }
            ?: OrderPhotoStorage.orderPhotoStoragePath(WorkshopCloudConstants.WORKSHOP_ID, photo.orderId, photo.id, photo.mimeType)
        val thumbnailPath = photo.thumbnailPath?.takeIf { it.isNotBlank() }
            ?: OrderPhotoStorage.orderPhotoThumbnailPath(WorkshopCloudConstants.WORKSHOP_ID, photo.orderId, photo.id)
        val thumbCandidate = File(File(context.filesDir, "photo_thumbs"), "${photo.id.take(32)}_thumb.jpg")
        val task = OrderPhotoUploadTask(
            photoId = photo.id,
            orderId = photo.orderId,
            localFilePath = photo.filePath,
            localThumbPath = thumbCandidate.absolutePath.takeIf { thumbCandidate.exists() },
            storagePath = storagePath,
            thumbnailPath = thumbnailPath,
            mimeType = photo.mimeType,
            fileSizeBytes = photo.fileSizeBytes
        )
        enqueueOrderPhotos(listOf(task))
    }

    fun retryWorkPhoto(photo: WorkPhoto) {
        if (photo.uploadStatusEnum == PhotoUploadStatus.UPLOADED && !photo.downloadUrl.isNullOrBlank()) {
            return // Never re-upload already succeeded photos
        }
        val localPath = photo.localFilePath.orEmpty()
        val storagePath = photo.storagePath?.takeIf { it.isNotBlank() }
            ?: OrderPhotoStorage.workPhotoStoragePath(WorkshopCloudConstants.WORKSHOP_ID, photo.assignmentId, photo.id, photo.mimeType)
        val thumbnailPath = photo.thumbnailPath?.takeIf { it.isNotBlank() }
            ?: OrderPhotoStorage.workPhotoThumbnailPath(WorkshopCloudConstants.WORKSHOP_ID, photo.assignmentId, photo.id)
        val thumbCandidate = File(File(context.filesDir, "photo_thumbs"), "${photo.id.take(32)}_thumb.jpg")
        val task = WorkPhotoUploadTask(
            photoId = photo.id,
            assignmentId = photo.assignmentId,
            localFilePath = localPath,
            localThumbPath = thumbCandidate.absolutePath.takeIf { thumbCandidate.exists() },
            storagePath = storagePath,
            thumbnailPath = thumbnailPath,
            mimeType = photo.mimeType,
            fileSizeBytes = photo.fileSizeBytes
        )
        enqueueWorkPhoto(task)
    }

    fun retryAllFailed(orderPhotos: List<OrderPhoto>, workPhotos: List<WorkPhoto>) {
        orderPhotos
            .filter { it.uploadStatusEnum == PhotoUploadStatus.FAILED }
            .forEach { retryOrderPhoto(it) }
        workPhotos
            .filter { it.uploadStatusEnum == PhotoUploadStatus.FAILED }
            .forEach { retryWorkPhoto(it) }
    }

    private suspend fun tryAcquireSlot(photoId: String): Boolean = mutex.withLock {
        if (photoId in activeIds) return false
        activeIds.add(photoId)
        _queueState.update { state ->
            state.copy(
                inFlightIds = activeIds.toSet(),
                failedOrderPhotoIds = state.failedOrderPhotoIds - photoId,
                failedWorkPhotoIds = state.failedWorkPhotoIds - photoId
            )
        }
        true
    }

    private suspend fun releaseSlot(photoId: String) = mutex.withLock {
        activeIds.remove(photoId)
        _queueState.update { state -> state.copy(inFlightIds = activeIds.toSet()) }
    }

    private suspend fun uploadOrderPhotoInternal(task: OrderPhotoUploadTask) {
        // Idempotency guard: skip if already uploaded in cache
        val cached = roomDb.posOperationsDao().getOrderPhotoById(task.photoId)
        if (cached != null && cached.uploadStatus == PhotoUploadStatus.UPLOADED.name && !cached.downloadUrl.isNullOrBlank()) {
            return
        }
        if (!tryAcquireSlot(task.photoId)) return

        try {
            // Mark UPLOADING locally
            roomDb.posOperationsDao().updateOrderPhotoUploadState(
                id = task.photoId,
                storagePath = task.storagePath,
                downloadUrl = cached?.downloadUrl,
                thumbnailPath = task.thumbnailPath,
                thumbnailUrl = cached?.thumbnailUrl,
                uploadStatus = PhotoUploadStatus.UPLOADING.name,
                uploadError = null
            )

            val fullFile = File(task.localFilePath)
            if (!fullFile.exists() || fullFile.length() <= 0L) {
                throw IllegalStateException("File foto lokal tidak ditemukan di perangkat ini. Unggah ulang foto dari perangkat asal.")
            }
            val fullBytes = fullFile.readBytes()
            if (fullBytes.size.toLong() > OrderPhotoStorage.MAX_COMPRESSED_PHOTO_BYTES) {
                throw IllegalStateException("Ukuran foto melebihi batas 2 MB.")
            }

            // 1. Upload full compressed image to deterministic Storage path (prevents duplicates on retry)
            val fullRef = storage.reference.child(task.storagePath)
            val fullMeta = StorageMetadata.Builder()
                .setContentType(task.mimeType)
                .setCustomMetadata("photoId", task.photoId)
                .setCustomMetadata("orderId", task.orderId)
                .build()
            fullRef.putBytes(fullBytes, fullMeta).await()
            val downloadUrl = fullRef.downloadUrl.await().toString()

            // 2. Upload thumbnail to deterministic Storage path
            val thumbBytes = task.localThumbPath?.let { p ->
                val f = File(p)
                if (f.exists() && f.length() > 0L) f.readBytes() else null
            } ?: OrderPhotoStorage.generateThumbnailBytesFromLocalFile(task.localFilePath)

            val thumbnailUrl = if (thumbBytes != null && thumbBytes.isNotEmpty()) {
                val thumbRef = storage.reference.child(task.thumbnailPath)
                val thumbMeta = StorageMetadata.Builder()
                    .setContentType("image/jpeg")
                    .setCustomMetadata("photoId", task.photoId)
                    .build()
                thumbRef.putBytes(thumbBytes, thumbMeta).await()
                thumbRef.downloadUrl.await().toString()
            } else {
                downloadUrl
            }

            // 3. Commit confirmed Storage URLs + UPLOADED status to Firestore so all users sync immediately
            db.collection("order_photos").document(task.photoId)
                .update(
                    mapOf(
                        "storagePath" to task.storagePath,
                        "downloadUrl" to downloadUrl,
                        "thumbnailPath" to task.thumbnailPath,
                        "thumbnailUrl" to thumbnailUrl,
                        "uploadStatus" to PhotoUploadStatus.UPLOADED.name,
                        "uploadError" to null,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()

            // 4. Mirror immediately to Room cache
            roomDb.posOperationsDao().updateOrderPhotoUploadState(
                id = task.photoId,
                storagePath = task.storagePath,
                downloadUrl = downloadUrl,
                thumbnailPath = task.thumbnailPath,
                thumbnailUrl = thumbnailUrl,
                uploadStatus = PhotoUploadStatus.UPLOADED.name,
                uploadError = null
            )

            _queueState.update { state ->
                state.copy(
                    failedOrderPhotoIds = state.failedOrderPhotoIds - task.photoId,
                    lastCompletedAtMillis = System.currentTimeMillis()
                )
            }
        } catch (e: Exception) {
            Log.e(TAG, "Order photo upload failed for ${task.photoId}", e)
            val errMsg = friendlyStorageErrorMessage(e)
            if (isSessionExpiredError(e)) onSessionExpired()

            // Never delete transaction! Mark FAILED locally and best-effort in Firestore.
            runCatching {
                roomDb.posOperationsDao().updateOrderPhotoUploadState(
                    id = task.photoId,
                    storagePath = task.storagePath,
                    downloadUrl = null,
                    thumbnailPath = task.thumbnailPath,
                    thumbnailUrl = null,
                    uploadStatus = PhotoUploadStatus.FAILED.name,
                    uploadError = errMsg
                )
            }
            runCatching {
                db.collection("order_photos").document(task.photoId)
                    .update(
                        mapOf(
                            "storagePath" to task.storagePath,
                            "thumbnailPath" to task.thumbnailPath,
                            "uploadStatus" to PhotoUploadStatus.FAILED.name,
                            "uploadError" to errMsg,
                            "updatedAt" to FieldValue.serverTimestamp()
                        )
                    ).await()
            }
            _queueState.update { state ->
                state.copy(
                    failedOrderPhotoIds = state.failedOrderPhotoIds + task.photoId,
                    lastError = errMsg
                )
            }
            onUploadFailure(errMsg)
        } finally {
            releaseSlot(task.photoId)
        }
    }

    private suspend fun uploadWorkPhotoInternal(task: WorkPhotoUploadTask) {
        val cached = roomDb.dao().getWorkPhotoById(task.photoId)
        if (cached != null && cached.uploadStatus == PhotoUploadStatus.UPLOADED.name && !cached.downloadUrl.isNullOrBlank()) {
            return
        }
        if (!tryAcquireSlot(task.photoId)) return

        try {
            roomDb.dao().updateWorkPhotoUploadState(
                id = task.photoId,
                storagePath = task.storagePath,
                downloadUrl = cached?.downloadUrl,
                thumbnailPath = task.thumbnailPath,
                thumbnailUrl = cached?.thumbnailUrl,
                uploadStatus = PhotoUploadStatus.UPLOADING.name,
                uploadError = null
            )

            val fullFile = File(task.localFilePath)
            if (!fullFile.exists() || fullFile.length() <= 0L) {
                throw IllegalStateException("File foto pekerjaan tidak ditemukan di perangkat ini.")
            }
            val fullBytes = fullFile.readBytes()
            if (fullBytes.size.toLong() > OrderPhotoStorage.MAX_COMPRESSED_PHOTO_BYTES) {
                throw IllegalStateException("Ukuran foto melebihi batas 2 MB.")
            }

            val fullRef = storage.reference.child(task.storagePath)
            val fullMeta = StorageMetadata.Builder()
                .setContentType(task.mimeType)
                .setCustomMetadata("photoId", task.photoId)
                .setCustomMetadata("assignmentId", task.assignmentId)
                .build()
            fullRef.putBytes(fullBytes, fullMeta).await()
            val downloadUrl = fullRef.downloadUrl.await().toString()

            val thumbBytes = task.localThumbPath?.let { p ->
                val f = File(p)
                if (f.exists() && f.length() > 0L) f.readBytes() else null
            } ?: OrderPhotoStorage.generateThumbnailBytesFromLocalFile(task.localFilePath)

            val thumbnailUrl = if (thumbBytes != null && thumbBytes.isNotEmpty()) {
                val thumbRef = storage.reference.child(task.thumbnailPath)
                val thumbMeta = StorageMetadata.Builder()
                    .setContentType("image/jpeg")
                    .setCustomMetadata("photoId", task.photoId)
                    .build()
                thumbRef.putBytes(thumbBytes, thumbMeta).await()
                thumbRef.downloadUrl.await().toString()
            } else {
                downloadUrl
            }

            db.collection("work_photos").document(task.photoId)
                .update(
                    mapOf(
                        "storagePath" to task.storagePath,
                        "downloadUrl" to downloadUrl,
                        "thumbnailPath" to task.thumbnailPath,
                        "thumbnailUrl" to thumbnailUrl,
                        "uploadStatus" to PhotoUploadStatus.UPLOADED.name,
                        "uploadError" to null,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()

            roomDb.dao().updateWorkPhotoUploadState(
                id = task.photoId,
                storagePath = task.storagePath,
                downloadUrl = downloadUrl,
                thumbnailPath = task.thumbnailPath,
                thumbnailUrl = thumbnailUrl,
                uploadStatus = PhotoUploadStatus.UPLOADED.name,
                uploadError = null
            )

            _queueState.update { state ->
                state.copy(
                    failedWorkPhotoIds = state.failedWorkPhotoIds - task.photoId,
                    lastCompletedAtMillis = System.currentTimeMillis()
                )
            }
        } catch (e: Exception) {
            Log.e(TAG, "Work photo upload failed for ${task.photoId}", e)
            val errMsg = friendlyStorageErrorMessage(e)
            if (isSessionExpiredError(e)) onSessionExpired()

            runCatching {
                roomDb.dao().updateWorkPhotoUploadState(
                    id = task.photoId,
                    storagePath = task.storagePath,
                    downloadUrl = null,
                    thumbnailPath = task.thumbnailPath,
                    thumbnailUrl = null,
                    uploadStatus = PhotoUploadStatus.FAILED.name,
                    uploadError = errMsg
                )
            }
            runCatching {
                db.collection("work_photos").document(task.photoId)
                    .update(
                        mapOf(
                            "storagePath" to task.storagePath,
                            "thumbnailPath" to task.thumbnailPath,
                            "uploadStatus" to PhotoUploadStatus.FAILED.name,
                            "uploadError" to errMsg,
                            "updatedAt" to FieldValue.serverTimestamp()
                        )
                    ).await()
            }
            _queueState.update { state ->
                state.copy(
                    failedWorkPhotoIds = state.failedWorkPhotoIds + task.photoId,
                    lastError = errMsg
                )
            }
            onUploadFailure(errMsg)
        } finally {
            releaseSlot(task.photoId)
        }
    }

    companion object {
        private const val TAG = "FirebaseImgStorage"

        /**
         * Pure JVM-testable retry filter: selects ONLY FAILED photos that are not currently in-flight,
         * strictly skipping UPLOADED and UPLOADING items to avoid re-uploads and duplicates.
         */
        fun filterRetryablePhotoIds(
            photoStatusPairs: List<Pair<String, String>>,
            inFlightIds: Set<String>
        ): List<String> = photoStatusPairs
            .asSequence()
            .filter { (id, status) ->
                status == PhotoUploadStatus.FAILED.name && id !in inFlightIds
            }
            .map { it.first }
            .distinct()
            .toList()
    }
}
