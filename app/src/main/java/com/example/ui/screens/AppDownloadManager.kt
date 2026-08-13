package com.example.ui.screens

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Environment
import android.util.Log
import android.webkit.CookieManager
import android.webkit.URLUtil
import android.widget.Toast
import androidx.core.content.FileProvider
import com.squareup.moshi.Moshi
import com.squareup.moshi.Types
import com.squareup.moshi.kotlin.reflect.KotlinJsonAdapterFactory
import kotlinx.coroutines.*
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import okhttp3.OkHttpClient
import okhttp3.Request
import java.io.File
import java.io.FileOutputStream
import java.io.InputStream
import java.io.RandomAccessFile
import java.util.concurrent.ConcurrentHashMap

enum class DownloadStatus {
    PENDING,
    DOWNLOADING,
    PAUSED,
    COMPLETED,
    FAILED,
    CANCELLED
}

data class DownloadTask(
    val id: String,
    val url: String,
    val fileName: String,
    val totalBytes: Long,
    val downloadedBytes: Long,
    val status: DownloadStatus,
    val speed: String = "0 KB/s",
    val progress: Float = 0f,
    val localPath: String = "",
    val errorMessage: String? = null,
    val addedAt: Long = System.currentTimeMillis()
)

object AppDownloadManager {
    private const val TAG = "AppDownloadManager"
    private const val PREFS_NAME = "app_downloads_prefs"
    private const val KEY_TASKS = "download_tasks"
    private const val CHANNEL_ID = "movie_downloads_channel"
    private const val CHANNEL_NAME = "Movie Downloads"

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main)
    private val client = OkHttpClient.Builder().followRedirects(true).followSslRedirects(true).build()
    
    private val _tasks = MutableStateFlow<List<DownloadTask>>(emptyList())
    val tasks: StateFlow<List<DownloadTask>> = _tasks.asStateFlow()

    private val activeJobs = ConcurrentHashMap<String, Job>()
    private var isInitialized = false

    private val moshi = Moshi.Builder().addLast(KotlinJsonAdapterFactory()).build()
    private val listType = Types.newParameterizedType(List::class.java, DownloadTask::class.java)
    private val jsonAdapter = moshi.adapter<List<DownloadTask>>(listType)

    fun initialize(context: Context) {
        if (isInitialized) return
        isInitialized = true
        loadTasksFromPrefs(context)

        // Create notification channel for downloads
        if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.O) {
            val channel = android.app.NotificationChannel(
                CHANNEL_ID,
                CHANNEL_NAME,
                android.app.NotificationManager.IMPORTANCE_LOW
            ).apply {
                description = "Shows movie and video download progress"
            }
            val manager = context.getSystemService(Context.NOTIFICATION_SERVICE) as android.app.NotificationManager
            manager.createNotificationChannel(channel)
        }

        // Check for any tasks left in DOWNLOADING or PENDING status and set them as PAUSED
        val updatedList = _tasks.value.map { task ->
            if (task.status == DownloadStatus.DOWNLOADING || task.status == DownloadStatus.PENDING) {
                task.copy(status = DownloadStatus.PAUSED, speed = "Paused")
            } else {
                task
            }
        }
        _tasks.value = updatedList
        saveTasksToPrefs(context)
    }

    private fun loadTasksFromPrefs(context: Context) {
        try {
            val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            val json = prefs.getString(KEY_TASKS, null)
            if (!json.isNullOrEmpty()) {
                val loaded = jsonAdapter.fromJson(json)
                if (loaded != null) {
                    _tasks.value = loaded.sortedByDescending { it.addedAt }
                }
            }
        } catch (e: Exception) {
            Log.e(TAG, "Failed to load tasks", e)
        }
    }

    private fun saveTasksToPrefs(context: Context) {
        try {
            val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            val json = jsonAdapter.toJson(_tasks.value)
            prefs.edit().putString(KEY_TASKS, json).apply()
        } catch (e: Exception) {
            Log.e(TAG, "Failed to save tasks", e)
        }
    }

    fun startDownload(
        context: Context,
        url: String,
        userAgent: String? = null,
        contentDisposition: String? = null,
        mimetype: String? = null,
        customFileName: String? = null
    ) {
        val appCtx = context.applicationContext
        scope.launch(Dispatchers.Default) {
            val fileName = if (!customFileName.isNullOrBlank()) {
                customFileName.trim()
            } else {
                URLUtil.guessFileName(url, contentDisposition, mimetype) ?: "movie_${System.currentTimeMillis()}.mp4"
            }
            
            // Check if already downloading or completed
            val existing = _tasks.value.find { it.url == url }
            if (existing != null && (existing.status == DownloadStatus.DOWNLOADING || existing.status == DownloadStatus.COMPLETED)) {
                withContext(Dispatchers.Main) {
                    Toast.makeText(appCtx, "Download already active or completed!", Toast.LENGTH_SHORT).show()
                }
                return@launch
            }

            val taskId = existing?.id ?: System.currentTimeMillis().toString()
            val downloadsDir = appCtx.getExternalFilesDir(Environment.DIRECTORY_DOWNLOADS) ?: appCtx.filesDir
            if (!downloadsDir.exists()) downloadsDir.mkdirs()
            
            val destFile = File(downloadsDir, fileName)
            val localPath = destFile.absolutePath

            val newTask = DownloadTask(
                id = taskId,
                url = url,
                fileName = fileName,
                totalBytes = -1L,
                downloadedBytes = 0L,
                status = DownloadStatus.PENDING,
                localPath = localPath,
                addedAt = System.currentTimeMillis()
            )

            withContext(Dispatchers.Main) {
                val list = _tasks.value.toMutableList()
                list.removeAll { it.id == taskId }
                list.add(0, newTask)
                _tasks.value = list
                saveTasksToPrefs(appCtx)
                Toast.makeText(appCtx, "Starting download...", Toast.LENGTH_SHORT).show()
            }

            executeDownloadJob(appCtx, taskId, url, destFile, userAgent)
        }
    }

    fun resumeDownload(context: Context, taskId: String) {
        val appCtx = context.applicationContext
        val task = _tasks.value.find { it.id == taskId } ?: return
        if (task.status == DownloadStatus.DOWNLOADING) return

        scope.launch(Dispatchers.Default) {
            val destFile = File(task.localPath)
            executeDownloadJob(appCtx, taskId, task.url, destFile, null)
        }
    }

    fun pauseDownload(context: Context, taskId: String) {
        activeJobs[taskId]?.cancel()
        activeJobs.remove(taskId)
        updateTaskStatus(context, taskId, DownloadStatus.PAUSED, speed = "Paused")
    }

    fun cancelDownload(context: Context, taskId: String) {
        activeJobs[taskId]?.cancel()
        activeJobs.remove(taskId)
        
        val task = _tasks.value.find { it.id == taskId }
        if (task != null) {
            val file = File(task.localPath)
            if (file.exists()) {
                file.delete()
            }
        }
        updateTaskStatus(context, taskId, DownloadStatus.CANCELLED, speed = "Cancelled")
    }

    fun deleteDownload(context: Context, taskId: String) {
        activeJobs[taskId]?.cancel()
        activeJobs.remove(taskId)

        val task = _tasks.value.find { it.id == taskId }
        if (task != null) {
            val file = File(task.localPath)
            if (file.exists()) {
                file.delete()
            }
        }

        val list = _tasks.value.toMutableList()
        list.removeAll { it.id == taskId }
        _tasks.value = list
        saveTasksToPrefs(context)
    }

    private fun executeDownloadJob(
        context: Context,
        taskId: String,
        url: String,
        destFile: File,
        userAgent: String?
    ) {
        val job = scope.launch(Dispatchers.IO) {
            var inputStream: InputStream? = null
            var randomAccessFile: RandomAccessFile? = null
            try {
                updateTaskStatus(context, taskId, DownloadStatus.DOWNLOADING)
                
                val currentTask = _tasks.value.find { it.id == taskId } ?: return@launch
                val startBytes = if (destFile.exists()) destFile.length() else 0L

                val ua = userAgent ?: "Mozilla/5.0 (Linux; Android 10; K) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/124.0.0.0 Mobile"
                val cookies = CookieManager.getInstance().getCookie(url) ?: ""

                val requestBuilder = Request.Builder()
                    .url(url)
                    .header("User-Agent", ua)
                    .header("Cookie", cookies)

                if (startBytes > 0) {
                    requestBuilder.header("Range", "bytes=$startBytes-")
                }

                val response = client.newCall(requestBuilder.build()).execute()
                if (!response.isSuccessful) {
                    throw Exception("Server returned code ${response.code}")
                }

                val responseBody = response.body ?: throw Exception("Empty response body")
                val totalLength = responseBody.contentLength()
                
                val isRangeSupported = response.code == 206
                val finalTotalBytes = if (isRangeSupported) {
                    startBytes + totalLength
                } else {
                    totalLength
                }

                inputStream = responseBody.byteStream()
                
                // If server doesn't support Range, we overwrite the existing file
                val actualStartBytes = if (isRangeSupported) startBytes else 0L
                if (!isRangeSupported && destFile.exists()) {
                    destFile.delete()
                }
                
                randomAccessFile = RandomAccessFile(destFile, "rw")
                randomAccessFile.seek(actualStartBytes)

                val buffer = ByteArray(8192)
                var bytesRead: Int
                var downloaded = actualStartBytes
                var lastUpdateTime = System.currentTimeMillis()
                var bytesSinceLastUpdate = 0L

                while (isActive) {
                    bytesRead = inputStream.read(buffer)
                    if (bytesRead == -1) break

                    randomAccessFile.write(buffer, 0, bytesRead)
                    downloaded += bytesRead
                    bytesSinceLastUpdate += bytesRead

                    val currentTime = System.currentTimeMillis()
                    val timeDiff = currentTime - lastUpdateTime
                    if (timeDiff >= 800) {
                        val speedKbps = (bytesSinceLastUpdate / 1024.0) / (timeDiff / 1000.0)
                        val speedStr = if (speedKbps > 1024) {
                            String.format("%.1f MB/s", speedKbps / 1024.0)
                        } else {
                            String.format("%.0f KB/s", speedKbps)
                        }

                        val progress = if (finalTotalBytes > 0) downloaded.toFloat() / finalTotalBytes else 0f
                        
                        updateTaskProgress(context, taskId, downloaded, finalTotalBytes, progress, speedStr)
                        
                        lastUpdateTime = currentTime
                        bytesSinceLastUpdate = 0L
                    }
                }

                if (isActive) {
                    // Completed successfully
                    updateTaskProgress(context, taskId, finalTotalBytes, finalTotalBytes, 1f, "0 KB/s")
                    updateTaskStatus(context, taskId, DownloadStatus.COMPLETED, speed = "Finished")
                    withContext(Dispatchers.Main) {
                        Toast.makeText(context, "Download completed: ${destFile.name}", Toast.LENGTH_LONG).show()
                    }
                } else {
                    // Paused or Cancelled
                    updateTaskStatus(context, taskId, DownloadStatus.PAUSED, speed = "Paused")
                }

            } catch (e: CancellationException) {
                updateTaskStatus(context, taskId, DownloadStatus.PAUSED, speed = "Paused")
            } catch (e: Exception) {
                Log.e(TAG, "Download failed", e)
                updateTaskStatus(context, taskId, DownloadStatus.FAILED, speed = "Error", error = e.localizedMessage)
                withContext(Dispatchers.Main) {
                    Toast.makeText(context, "Download failed: ${e.message}", Toast.LENGTH_LONG).show()
                }
            } finally {
                try { inputStream?.close() } catch (ignored: Exception) {}
                try { randomAccessFile?.close() } catch (ignored: Exception) {}
                activeJobs.remove(taskId)
            }
        }
        
        activeJobs[taskId] = job
    }

    private fun updateTaskStatus(
        context: Context,
        taskId: String,
        status: DownloadStatus,
        speed: String = "0 KB/s",
        error: String? = null
    ) {
        scope.launch(Dispatchers.Main) {
            _tasks.value = _tasks.value.map { task ->
                if (task.id == taskId) {
                    val updated = task.copy(status = status, speed = speed, errorMessage = error)
                    showNotification(context, updated)
                    updated
                } else {
                    task
                }
            }
            saveTasksToPrefs(context)
        }
    }

    private fun updateTaskProgress(
        context: Context,
        taskId: String,
        downloaded: Long,
        total: Long,
        progress: Float,
        speed: String
    ) {
        scope.launch(Dispatchers.Main) {
            _tasks.value = _tasks.value.map { task ->
                if (task.id == taskId) {
                    val updated = task.copy(
                        downloadedBytes = downloaded,
                        totalBytes = total,
                        progress = progress,
                        speed = speed
                    )
                    showNotification(context, updated)
                    updated
                } else {
                    task
                }
            }
        }
    }

    private fun showNotification(context: Context, task: DownloadTask) {
        try {
            val manager = context.getSystemService(Context.NOTIFICATION_SERVICE) as android.app.NotificationManager
            val progressPercent = if (task.totalBytes > 0) (task.progress * 100).toInt() else 0

            val builder = androidx.core.app.NotificationCompat.Builder(context, CHANNEL_ID)
                .setSmallIcon(android.R.drawable.stat_sys_download)
                .setContentTitle(task.fileName)
                .setOnlyAlertOnce(true)
                .setAutoCancel(false)
                .setOngoing(task.status == DownloadStatus.DOWNLOADING)

            when (task.status) {
                DownloadStatus.DOWNLOADING -> {
                    builder.setContentText("${task.speed} - ${progressPercent}%")
                        .setProgress(100, progressPercent, task.totalBytes <= 0)
                        .setSmallIcon(android.R.drawable.stat_sys_download)
                }
                DownloadStatus.COMPLETED -> {
                    builder.setContentText("Download completed!")
                        .setProgress(0, 0, false)
                        .setSmallIcon(android.R.drawable.stat_sys_download_done)
                        .setOngoing(false)
                        .setAutoCancel(true)
                }
                DownloadStatus.FAILED -> {
                    builder.setContentText("Download failed: ${task.errorMessage ?: "Unknown error"}")
                        .setProgress(0, 0, false)
                        .setSmallIcon(android.R.drawable.stat_notify_error)
                        .setOngoing(false)
                        .setAutoCancel(true)
                }
                DownloadStatus.PAUSED -> {
                    builder.setContentText("Paused")
                        .setProgress(100, progressPercent, false)
                        .setSmallIcon(android.R.drawable.stat_sys_download)
                        .setOngoing(false)
                }
                DownloadStatus.CANCELLED -> {
                    manager.cancel(task.id.hashCode())
                    return
                }
                else -> {}
            }

            manager.notify(task.id.hashCode(), builder.build())
        } catch (e: Exception) {
            Log.e(TAG, "Failed to show notification", e)
        }
    }

    fun playDownloadedVideo(context: Context, task: DownloadTask) {
        try {
            val file = File(task.localPath)
            if (!file.exists()) {
                Toast.makeText(context, "File does not exist on disk!", Toast.LENGTH_SHORT).show()
                return
            }

            // Launch immersive custom media player
            val intent = Intent(context, LocalPlayerActivity::class.java).apply {
                putExtra("video_path", task.localPath)
                putExtra("video_title", task.fileName)
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            context.startActivity(intent)
        } catch (e: Exception) {
            Toast.makeText(context, "Cannot open video: ${e.message}", Toast.LENGTH_SHORT).show()
        }
    }

    fun installApk(context: Context, task: DownloadTask) {
        try {
            val file = File(task.localPath)
            if (!file.exists()) {
                Toast.makeText(context, "APK file not found on disk!", Toast.LENGTH_SHORT).show()
                return
            }

            val authority = "${context.packageName}.fileprovider"
            val uri = FileProvider.getUriForFile(context, authority, file)

            val intent = Intent(Intent.ACTION_VIEW).apply {
                setDataAndType(uri, "application/vnd.android.package-archive")
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            context.startActivity(intent)
        } catch (e: Exception) {
            Log.e(TAG, "Failed to install APK", e)
            Toast.makeText(context, "Installation failed: ${e.message}", Toast.LENGTH_LONG).show()
        }
    }
}
