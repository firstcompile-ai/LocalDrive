package com.localdrive.app.data.worker

import android.app.NotificationChannel
import android.app.NotificationManager
import android.content.Context
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.work.CoroutineWorker
import androidx.work.Data
import androidx.work.WorkerParameters
import androidx.work.workDataOf
import com.localdrive.app.R
import com.localdrive.app.data.fs.ArchiveManager
import com.localdrive.app.data.model.ConflictPolicy
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File

class ExtractArchiveWorker(
    appContext: Context,
    params: WorkerParameters
) : CoroutineWorker(appContext, params) {

    override suspend fun doWork(): Result = withContext(Dispatchers.IO) {
        val archivePath = inputData.getString(KEY_ARCHIVE_PATH) ?: return@withContext Result.failure()
        val destPath = inputData.getString(KEY_DEST_PATH) ?: return@withContext Result.failure()
        val selected = inputData.getStringArray(KEY_SELECTED_ENTRIES)?.toSet()
        val policyName = inputData.getString(KEY_CONFLICT_POLICY) ?: ConflictPolicy.AUTO_RENAME.name
        val policy = runCatching { ConflictPolicy.valueOf(policyName) }.getOrDefault(ConflictPolicy.AUTO_RENAME)

        val archive = File(archivePath)
        val destDir = File(destPath)
        ensureChannel()
        val notifManager = applicationContext.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        val notifId = archivePath.hashCode()

        val result = ArchiveManager.extract(
            archive = archive,
            destDir = destDir,
            selectedEntries = selected,
            conflictPolicy = policy,
            onProgress = { pct, label, count ->
                val percentInt = (pct * 100).toInt().coerceIn(0, 100)
                setProgressAsync(
                    workDataOf(
                        KEY_PROGRESS to pct,
                        KEY_DETAIL to label,
                        KEY_COUNT to count
                    )
                )
                val notif = NotificationCompat.Builder(applicationContext, CHANNEL_ID)
                    .setSmallIcon(R.drawable.ic_archive)
                    .setContentTitle("Extracting ${archive.name}")
                    .setContentText(label)
                    .setProgress(100, percentInt, false)
                    .setOngoing(true)
                    .build()
                runCatching { notifManager.notify(notifId, notif) }
            },
            isCancelled = { isStopped }
        )

        return@withContext result.fold(
            onSuccess = { count ->
                val done = NotificationCompat.Builder(applicationContext, CHANNEL_ID)
                    .setSmallIcon(R.drawable.ic_check)
                    .setContentTitle("Extraction complete")
                    .setContentText("Extracted $count file(s) from ${archive.name}")
                    .setAutoCancel(true)
                    .build()
                runCatching { notifManager.notify(notifId, done) }
                Result.success(workDataOf(KEY_COUNT to count, KEY_DEST_PATH to destPath))
            },
            onFailure = { err ->
                val fail = NotificationCompat.Builder(applicationContext, CHANNEL_ID)
                    .setSmallIcon(R.drawable.ic_info)
                    .setContentTitle("Extraction failed")
                    .setContentText(err.message ?: "Unable to extract ${archive.name}")
                    .setAutoCancel(true)
                    .build()
                runCatching { notifManager.notify(notifId, fail) }
                Result.failure(workDataOf(KEY_ERROR to (err.message ?: "Extraction failed")))
            }
        )
    }

    private fun ensureChannel() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val nm = applicationContext.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
            val ch = NotificationChannel(CHANNEL_ID, "Archive Extraction", NotificationManager.IMPORTANCE_LOW)
            nm.createNotificationChannel(ch)
        }
    }

    companion object {
        const val CHANNEL_ID = "localdrive_extract_channel"
        const val KEY_ARCHIVE_PATH = "archive_path"
        const val KEY_DEST_PATH = "dest_path"
        const val KEY_SELECTED_ENTRIES = "selected_entries"
        const val KEY_CONFLICT_POLICY = "conflict_policy"
        const val KEY_PROGRESS = "progress"
        const val KEY_DETAIL = "detail"
        const val KEY_COUNT = "count"
        const val KEY_ERROR = "error"

        fun buildInput(
            archivePath: String,
            destPath: String,
            selectedEntries: Set<String>?,
            conflictPolicy: ConflictPolicy
        ): Data = Data.Builder()
            .putString(KEY_ARCHIVE_PATH, archivePath)
            .putString(KEY_DEST_PATH, destPath)
            .apply {
                if (!selectedEntries.isNullOrEmpty()) {
                    putStringArray(KEY_SELECTED_ENTRIES, selectedEntries.toTypedArray())
                }
            }
            .putString(KEY_CONFLICT_POLICY, conflictPolicy.name)
            .build()
    }
}
