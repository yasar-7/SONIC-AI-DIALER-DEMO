package com.example.sonicdialer.data.repository

import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.core.content.FileProvider
import com.example.sonicdialer.data.local.CallRecordingDao
import com.example.sonicdialer.data.local.CallRecordingEntity
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.withContext
import java.io.File

class CallRecordingRepository(
  private val context: Context,
  private val recordingDao: CallRecordingDao
) {
  val recordingsFlow: Flow<List<CallRecordingEntity>> = recordingDao.observeAll()

  fun getRecordingsDir(): File {
    val dir = File(context.filesDir, "recordings")
    if (!dir.exists()) dir.mkdirs()
    return dir
  }

  suspend fun saveRecording(entity: CallRecordingEntity): Long = withContext(Dispatchers.IO) {
    recordingDao.insert(entity)
  }

  suspend fun renameRecording(recording: CallRecordingEntity, newBaseName: String): Boolean =
    withContext(Dispatchers.IO) {
      val sanitized = newBaseName.trim().replace(Regex("[^a-zA-Z0-9_\\- ]"), "_")
      if (sanitized.isBlank()) return@withContext false
      val oldFile = File(recording.filePath)
      val ext = oldFile.extension.ifBlank { "m4a" }
      val newFileName = "$sanitized.$ext"
      val newFile = File(oldFile.parentFile ?: getRecordingsDir(), newFileName)
      val renamed = if (oldFile.exists()) oldFile.renameTo(newFile) else true
      if (renamed) {
        recordingDao.rename(recording.id, newFileName, newFile.absolutePath)
      }
      renamed
    }

  suspend fun deleteRecording(recording: CallRecordingEntity) = withContext(Dispatchers.IO) {
    runCatching { File(recording.filePath).delete() }
    recordingDao.deleteById(recording.id)
  }

  fun createShareIntent(recording: CallRecordingEntity): Intent? {
    val file = File(recording.filePath)
    if (!file.exists()) return null
    val uri: Uri = FileProvider.getUriForFile(
      context,
      "${context.packageName}.fileprovider",
      file
    )
    return Intent(Intent.ACTION_SEND).apply {
      type = "audio/mp4"
      putExtra(Intent.EXTRA_STREAM, uri)
      putExtra(Intent.EXTRA_SUBJECT, recording.fileName)
      addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
    }
  }
}
