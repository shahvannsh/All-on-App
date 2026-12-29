package com.allonapp.planner

import android.content.Context
import android.net.Uri
import android.provider.DocumentsContract
import androidx.work.CoroutineWorker
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.concurrent.TimeUnit

/** Daily backup to a folder the user picks (any storage provider, e.g. Drive). Keeps the last 7 files.
 * The folder and timestamps live in prefs keys that are NOT part of the backup file itself. */
object AutoBackup {
    private const val WORK = "auto_backup"
    private fun prefs(c: Context) = c.getSharedPreferences("autopilot_prefs", Context.MODE_PRIVATE)

    fun folder(c: Context): Uri? = prefs(c).getString("backup_tree_uri", null)?.let { Uri.parse(it) }
    fun setFolder(c: Context, uri: Uri) { prefs(c).edit().putString("backup_tree_uri", uri.toString()).apply() }
    fun lastBackup(c: Context): Long = prefs(c).getLong("backup_last", 0L)

    fun enable(c: Context) {
        val req = PeriodicWorkRequestBuilder<BackupWorker>(24, TimeUnit.HOURS).build()
        WorkManager.getInstance(c.applicationContext).enqueueUniquePeriodicWork(WORK, ExistingPeriodicWorkPolicy.UPDATE, req)
    }

    fun disable(c: Context) {
        prefs(c).edit().remove("backup_tree_uri").apply()
        cancelIfUnused(c)
    }

    /** Stops the daily worker only when neither the folder backup nor the Google backup needs it. */
    fun cancelIfUnused(c: Context) {
        if (folder(c) == null && !GoogleAccount.autoOn(c)) WorkManager.getInstance(c.applicationContext).cancelUniqueWork(WORK)
    }

    /** Restores the newest autopilot-backup-*.json from the chosen folder (use on a second device to sync). Replaces current data. */
    suspend fun restoreLatest(context: Context): String = withContext(Dispatchers.IO) {
        val tree = folder(context) ?: return@withContext "Choose a backup folder first"
        try {
            val resolver = context.contentResolver
            val treeId = DocumentsContract.getTreeDocumentId(tree)
            val children = DocumentsContract.buildChildDocumentsUriUsingTree(tree, treeId)
            var bestId: String? = null
            var bestName = ""
            resolver.query(
                children,
                arrayOf(DocumentsContract.Document.COLUMN_DOCUMENT_ID, DocumentsContract.Document.COLUMN_DISPLAY_NAME),
                null, null, null
            )?.use { c ->
                while (c.moveToNext()) {
                    val n = c.getString(1) ?: continue
                    if (n.startsWith("autopilot-backup-") && n > bestName) { bestName = n; bestId = c.getString(0) }
                }
            }
            val id = bestId ?: return@withContext "No backup found in that folder"
            val doc = DocumentsContract.buildDocumentUriUsingTree(tree, id)
            val json = resolver.openInputStream(doc)?.use { Backup.readLimited(it) } ?: return@withContext "Can't read $bestName"
            Backup.import(context, BackupCrypto.unprotect(context, json)).fold({ "Restored from $bestName" }, { "Restore failed: ${it.message}" })
        } catch (e: Exception) {
            "Restore failed: ${e.message}"
        }
    }

    suspend fun runNow(context: Context): String = withContext(Dispatchers.IO) {
        val tree = folder(context) ?: return@withContext "Choose a backup folder first"
        try {
            val resolver = context.contentResolver
            val treeId = DocumentsContract.getTreeDocumentId(tree)
            val parent = DocumentsContract.buildDocumentUriUsingTree(tree, treeId)
            val children = DocumentsContract.buildChildDocumentsUriUsingTree(tree, treeId)
            val name = "autopilot-backup-" + SimpleDateFormat("yyyy-MM-dd", Locale.US).format(Date()) + ".json"

            val existing = mutableListOf<Pair<String, String>>()
            resolver.query(
                children,
                arrayOf(DocumentsContract.Document.COLUMN_DOCUMENT_ID, DocumentsContract.Document.COLUMN_DISPLAY_NAME),
                null, null, null
            )?.use { c -> while (c.moveToNext()) existing += c.getString(0) to c.getString(1) }

            // Build the new backup before removing today's old one.
            val data = BackupCrypto.protect(context, Backup.export(context)).toByteArray()

            fun delete(id: String) {
                runCatching { DocumentsContract.deleteDocument(resolver, DocumentsContract.buildDocumentUriUsingTree(tree, id)) }
            }
            existing.filter { it.second == name }.forEach { delete(it.first) }

            val doc = DocumentsContract.createDocument(resolver, parent, "application/json", name)
                ?: return@withContext "Could not create the backup file"
            resolver.openOutputStream(doc)?.use { it.write(data) }

            existing.filter { it.second.startsWith("autopilot-backup-") && it.second != name }
                .sortedByDescending { it.second }.drop(6).forEach { delete(it.first) }

            prefs(context).edit().putLong("backup_last", System.currentTimeMillis()).apply()
            "Backup saved: $name"
        } catch (e: Exception) {
            "Backup failed: ${e.message}"
        }
    }
}

class BackupWorker(context: Context, params: WorkerParameters) : CoroutineWorker(context, params) {
    override suspend fun doWork(): Result {
        if (AutoBackup.folder(applicationContext) != null) AutoBackup.runNow(applicationContext)
        GoogleDrive.autoBackup(applicationContext)
        return Result.success()
    }
}
