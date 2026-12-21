package com.example.sonicdialer.theme

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream

/**
 * Copies user-picked Photo Picker images into private app storage (filesDir/theme_assets)
 * at a memory-safe downsampled resolution (max 1080px) so temporary URI grants never expire
 * across reboots and 4 GB RAM devices never hit OOM.
 */
object ThemeAssetStorage {
  private const val DIR_NAME = "theme_assets"
  private const val CONTACT_PHOTO_DIR = "contact_photos"
  private const val ANIM_PACK_DIR = "animation_packs"
  private const val REMOTE_CACHE_FILE = "remote_themes_cache.json"
  private const val MAX_DIM_PX = 1080
  private const val CONTACT_MAX_DIM_PX = 512

  private const val CUSTOM_FONT_DIR = "custom_fonts"
  private const val WORKSPACES_DIR = "workspaces"

  data class StorageUsageBreakdown(
    val themeAssetsBytes: Long = 0L,
    val contactPhotosBytes: Long = 0L,
    val remoteThemesCacheBytes: Long = 0L,
    val animationPacksBytes: Long = 0L,
    val callRecordingsBytes: Long = 0L,
    val customFontsBytes: Long = 0L,
    val workspacesBytes: Long = 0L
  ) {
    val totalManagedBytes: Long
      get() = themeAssetsBytes + contactPhotosBytes + remoteThemesCacheBytes +
        animationPacksBytes + callRecordingsBytes + customFontsBytes + workspacesBytes
  }

  suspend fun importPickedImage(
    context: Context,
    sourceUri: Uri,
    prefix: String = "bg"
  ): Result<String> = importDownscaledImage(context, sourceUri, DIR_NAME, prefix, MAX_DIM_PX)

  suspend fun importContactPhoto(
    context: Context,
    sourceUri: Uri,
    contactKey: String
  ): Result<String> = importDownscaledImage(
    context,
    sourceUri,
    CONTACT_PHOTO_DIR,
    "contact_$contactKey",
    CONTACT_MAX_DIM_PX
  )

  private suspend fun importDownscaledImage(
    context: Context,
    sourceUri: Uri,
    targetDirName: String,
    prefix: String,
    maxDimPx: Int
  ): Result<String> = withContext(Dispatchers.IO) {
    runCatching {
      val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
      context.contentResolver.openInputStream(sourceUri)?.use { input ->
        BitmapFactory.decodeStream(input, null, bounds)
      }
      require(bounds.outWidth > 0 && bounds.outHeight > 0) {
        "Unable to read selected image dimensions."
      }

      var sample = 1
      while ((bounds.outWidth / sample) > maxDimPx || (bounds.outHeight / sample) > maxDimPx) {
        sample *= 2
      }
      val decodeOpts = BitmapFactory.Options().apply {
        inSampleSize = sample
        inPreferredConfig = Bitmap.Config.ARGB_8888
      }
      val decoded = context.contentResolver.openInputStream(sourceUri)?.use { input ->
        BitmapFactory.decodeStream(input, null, decodeOpts)
      } ?: error("Selected image could not be decoded.")

      val dir = File(context.filesDir, targetDirName).apply { mkdirs() }
      val safePrefix = prefix.replace(Regex("[^a-zA-Z0-9_-]"), "_").take(28).ifBlank { "asset" }
      val outFile = File(dir, "${safePrefix}_${System.currentTimeMillis()}.jpg")
      FileOutputStream(outFile).use { fos ->
        decoded.compress(Bitmap.CompressFormat.JPEG, 88, fos)
      }
      decoded.recycle()
      outFile.absolutePath
    }
  }

  fun fileExists(path: String?): Boolean {
    if (path.isNullOrBlank()) return false
    return runCatching {
      val f = File(path)
      f.exists() && f.length() > 0L
    }.getOrDefault(false)
  }

  fun deleteFileIfExists(path: String?) {
    if (path.isNullOrBlank()) return
    runCatching {
      val f = File(path)
      if (f.exists()) f.delete()
    }
  }

  fun pruneUnusedAssets(context: Context, referencedPaths: Set<String>) {
    runCatching {
      val dir = File(context.filesDir, DIR_NAME)
      if (!dir.exists()) return
      dir.listFiles()?.forEach { file ->
        if (!referencedPaths.contains(file.absolutePath)) {
          file.delete()
        }
      }
    }
  }

  fun clearRemoteThemeCache(context: Context) {
    runCatching { File(context.filesDir, REMOTE_CACHE_FILE).delete() }
  }

  fun clearAllThemeAssets(context: Context) {
    runCatching { File(context.filesDir, DIR_NAME).deleteRecursively() }
  }

  fun clearAllContactPhotos(context: Context) {
    runCatching { File(context.filesDir, CONTACT_PHOTO_DIR).deleteRecursively() }
  }

  fun clearAnimationCache(context: Context) {
    runCatching { File(context.filesDir, ANIM_PACK_DIR).deleteRecursively() }
  }

  fun computeStorageUsage(context: Context): StorageUsageBreakdown {
    return StorageUsageBreakdown(
      themeAssetsBytes = dirSize(File(context.filesDir, DIR_NAME)),
      contactPhotosBytes = dirSize(File(context.filesDir, CONTACT_PHOTO_DIR)),
      remoteThemesCacheBytes = fileSize(File(context.filesDir, REMOTE_CACHE_FILE)),
      animationPacksBytes = dirSize(File(context.filesDir, ANIM_PACK_DIR)),
      callRecordingsBytes = dirSize(File(context.filesDir, "call_recordings")) +
        dirSize(File(context.getExternalFilesDir(null), "call_recordings")),
      customFontsBytes = dirSize(File(context.filesDir, CUSTOM_FONT_DIR)),
      workspacesBytes = dirSize(File(context.filesDir, WORKSPACES_DIR))
    )
  }

  private fun dirSize(dir: File?): Long {
    if (dir == null || !dir.exists()) return 0L
    return dir.walkTopDown().filter { it.isFile }.sumOf { it.length() }
  }

  private fun fileSize(file: File): Long = if (file.exists() && file.isFile) file.length() else 0L
}
