package com.jhdev.github.util

import android.content.Context
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.PorterDuff
import android.graphics.PorterDuffXfermode
import android.graphics.Rect
import android.graphics.RectF
import android.graphics.drawable.BitmapDrawable
import android.graphics.drawable.Drawable
import android.net.Uri
import android.os.Build
import java.io.ByteArrayOutputStream
import java.io.File
import java.security.MessageDigest
import java.util.Locale
import java.util.concurrent.ConcurrentHashMap

data class ApkDetailedInfo(
  val file: File,
  val appLabel: String,
  val packageName: String,
  val versionName: String,
  val versionCode: Long,
  val minSdk: Int,
  val targetSdk: Int,
  val sha1Fingerprint: String,
  val sha256Fingerprint: String,
  val iconBitmap: Bitmap?,
  val fileSizeBytes: Long,
)

object AndroidApkMetadataReader {

  private val inspectedCache = ConcurrentHashMap<String, Pair<Long, ApkDetailedInfo>>()

  fun inspectApkFile(context: Context, apkFile: File): ApkDetailedInfo? {
    if (!apkFile.exists() || !apkFile.isFile || apkFile.length() <= 100L) return null
    val mtime = apkFile.lastModified()
    inspectedCache[apkFile.absolutePath]?.let { (cachedMtime, info) ->
      if (cachedMtime == mtime && info.fileSizeBytes == apkFile.length()) {
        ApkInstallerHelper.markApkValidated(apkFile)
        return info
      }
    }
    return runCatching {
      val pm = context.packageManager
      val flags = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
        PackageManager.GET_SIGNING_CERTIFICATES
      } else {
        @Suppress("DEPRECATION")
        PackageManager.GET_SIGNATURES
      }
      val pkgInfo = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
        pm.getPackageArchiveInfo(apkFile.absolutePath, PackageManager.PackageInfoFlags.of(flags.toLong()))
      } else {
        @Suppress("DEPRECATION")
        pm.getPackageArchiveInfo(apkFile.absolutePath, flags)
      } ?: return@runCatching null

      val appInfo = pkgInfo.applicationInfo
      appInfo?.sourceDir = apkFile.absolutePath
      appInfo?.publicSourceDir = apkFile.absolutePath

      val appLabel = appInfo?.loadLabel(pm)?.toString()?.trim().orEmpty()
        .ifBlank { pkgInfo.packageName.orEmpty() }
      val iconBitmap = appInfo?.loadIcon(pm)?.toBitmapOrNull(144)

      val versionCode = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
        pkgInfo.longVersionCode
      } else {
        @Suppress("DEPRECATION")
        pkgInfo.versionCode.toLong()
      }
      val minSdk = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.N) {
        appInfo?.minSdkVersion ?: 0
      } else {
        0
      }
      val targetSdk = appInfo?.targetSdkVersion ?: 0

      val certBytes: ByteArray? = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
        val signingInfo = pkgInfo.signingInfo
        val signer = signingInfo?.apkContentsSigners?.firstOrNull()
          ?: signingInfo?.signingCertificateHistory?.firstOrNull()
        signer?.toByteArray()
      } else {
        @Suppress("DEPRECATION")
        pkgInfo.signatures?.firstOrNull()?.toByteArray()
      }

      val sha1 = certBytes?.let { computeDigestColonHex(it, "SHA-1") }.orEmpty()
      val sha256 = certBytes?.let { computeDigestColonHex(it, "SHA-256") }.orEmpty()

      ApkInstallerHelper.markApkValidated(apkFile)
      ApkDetailedInfo(
        file = apkFile,
        appLabel = appLabel,
        packageName = pkgInfo.packageName.orEmpty(),
        versionName = pkgInfo.versionName.orEmpty().ifBlank { "1.0" },
        versionCode = versionCode,
        minSdk = minSdk,
        targetSdk = targetSdk,
        sha1Fingerprint = sha1,
        sha256Fingerprint = sha256,
        iconBitmap = iconBitmap,
        fileSizeBytes = apkFile.length(),
      ).also { info ->
        inspectedCache[apkFile.absolutePath] = mtime to info
      }
    }.getOrNull()
  }

  fun decodeBitmapBytes(bytes: ByteArray?, maxDimensionPx: Int = 256): Bitmap? {
    if (bytes == null || bytes.isEmpty()) return null
    return runCatching {
      val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
      BitmapFactory.decodeByteArray(bytes, 0, bytes.size, bounds)
      if (bounds.outWidth <= 0 || bounds.outHeight <= 0) return null
      var sample = 1
      while ((bounds.outWidth / sample) > maxDimensionPx * 2 || (bounds.outHeight / sample) > maxDimensionPx * 2) {
        sample *= 2
      }
      val opts = BitmapFactory.Options().apply { inSampleSize = sample }
      BitmapFactory.decodeByteArray(bytes, 0, bytes.size, opts)
    }.getOrNull()
  }

  fun generateLauncherIconAssets(
    context: Context,
    imageUri: Uri,
    modulePrefix: String,
    backgroundColorArgb: Int,
    addAdaptiveSafeInset: Boolean = true,
  ): Result<Map<String, ByteArray>> = runCatching {
    val cleanModule = modulePrefix.trim('/').ifBlank { "app" }
    val resRoot = "$cleanModule/src/main/res"

    val decoded = decodeSquareSourceBitmap(context, imageUri, 512)
      ?: throw IllegalStateException("Could not decode the selected image. Choose a PNG, JPG, or WebP image.")

    val output = linkedMapOf<String, ByteArray>()

    // 1. Legacy mipmap densities (both standard & round icons)
    val densities = listOf(
      "mipmap-mdpi" to 48,
      "mipmap-hdpi" to 72,
      "mipmap-xhdpi" to 96,
      "mipmap-xxhdpi" to 144,
      "mipmap-xxxhdpi" to 192,
    )
    densities.forEach { (folder, px) ->
      val legacySquare = composeLegacyIconBitmap(decoded, px, backgroundColorArgb, roundClip = false)
      output["$resRoot/$folder/ic_launcher.png"] = legacySquare.toPngBytes()
      legacySquare.recycle()

      val roundBitmap = composeLegacyIconBitmap(decoded, px, backgroundColorArgb, roundClip = true)
      output["$resRoot/$folder/ic_launcher_round.png"] = roundBitmap.toPngBytes()
      roundBitmap.recycle()
    }

    // 2. Adaptive icon foreground (432x432 with optional Android 108dp safe-zone inset)
    val adaptiveFg = composeAdaptiveForegroundBitmap(decoded, 432, addAdaptiveSafeInset)
    output["$resRoot/drawable-nodpi/ic_launcher_foreground.png"] = adaptiveFg.toPngBytes()
    adaptiveFg.recycle()

    // 3. Adaptive icon background XML & v26 adaptive-icon wrappers
    val bgXml = AndroidProjectConfigPatcher.buildSolidColorBackgroundXml(backgroundColorArgb)
    output["$resRoot/drawable/ic_launcher_background.xml"] = bgXml.toByteArray(Charsets.UTF_8)

    val adaptiveXml = AndroidProjectConfigPatcher.buildAdaptiveIconXml(
      backgroundRes = "@drawable/ic_launcher_background",
      foregroundRes = "@drawable/ic_launcher_foreground",
    ).toByteArray(Charsets.UTF_8)
    output["$resRoot/mipmap-anydpi-v26/ic_launcher.xml"] = adaptiveXml
    output["$resRoot/mipmap-anydpi-v26/ic_launcher_round.xml"] = adaptiveXml

    decoded.recycle()
    output
  }

  fun buildIconPreviewBitmap(
    context: Context,
    imageUri: Uri,
    backgroundColorArgb: Int,
    roundClip: Boolean,
  ): Bitmap? = runCatching {
    val src = decodeSquareSourceBitmap(context, imageUri, 256) ?: return null
    val composed = composeLegacyIconBitmap(src, 192, backgroundColorArgb, roundClip = roundClip)
    src.recycle()
    composed
  }.getOrNull()

  private fun decodeSquareSourceBitmap(context: Context, uri: Uri, targetSize: Int): Bitmap? {
    val resolver = context.contentResolver
    val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
    resolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it, null, bounds) }
    if (bounds.outWidth <= 0 || bounds.outHeight <= 0) return null

    var sample = 1
    while ((bounds.outWidth / sample) > targetSize * 2 && (bounds.outHeight / sample) > targetSize * 2) {
      sample *= 2
    }
    val decodeOpts = BitmapFactory.Options().apply { inSampleSize = sample }
    val raw = resolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it, null, decodeOpts) }
      ?: return null

    val minSide = minOf(raw.width, raw.height)
    val left = (raw.width - minSide) / 2
    val top = (raw.height - minSide) / 2
    val cropped = Bitmap.createBitmap(raw, left, top, minSide, minSide)
    val scaled = Bitmap.createScaledBitmap(cropped, targetSize, targetSize, true)
    if (cropped !== raw) cropped.recycle()
    if (scaled !== cropped) raw.recycle()
    return scaled
  }

  private fun composeLegacyIconBitmap(
    sourceSquare: Bitmap,
    sizePx: Int,
    bgColor: Int,
    roundClip: Boolean,
  ): Bitmap {
    val result = Bitmap.createBitmap(sizePx, sizePx, Bitmap.Config.ARGB_8888)
    val canvas = Canvas(result)
    val paint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG)

    if (roundClip) {
      val radius = sizePx / 2f
      paint.color = bgColor
      canvas.drawCircle(radius, radius, radius, paint)

      val mask = Bitmap.createBitmap(sizePx, sizePx, Bitmap.Config.ARGB_8888)
      val maskCanvas = Canvas(mask)
      val maskPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.WHITE }
      maskCanvas.drawCircle(radius, radius, radius, maskPaint)

      val scaledSrc = Bitmap.createScaledBitmap(sourceSquare, sizePx, sizePx, true)
      val fgLayer = Bitmap.createBitmap(sizePx, sizePx, Bitmap.Config.ARGB_8888)
      val fgCanvas = Canvas(fgLayer)
      fgCanvas.drawBitmap(scaledSrc, 0f, 0f, Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG))
      val xferPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        xfermode = PorterDuffXfermode(PorterDuff.Mode.DST_IN)
      }
      fgCanvas.drawBitmap(mask, 0f, 0f, xferPaint)
      canvas.drawBitmap(fgLayer, 0f, 0f, null)

      mask.recycle()
      scaledSrc.recycle()
      fgLayer.recycle()
    } else {
      val corner = sizePx * 0.22f
      val rect = RectF(0f, 0f, sizePx.toFloat(), sizePx.toFloat())
      paint.color = bgColor
      canvas.drawRoundRect(rect, corner, corner, paint)

      val pad = (sizePx * 0.08f).toInt()
      val destRect = Rect(pad, pad, sizePx - pad, sizePx - pad)
      canvas.drawBitmap(sourceSquare, null, destRect, paint)
    }
    return result
  }

  private fun composeAdaptiveForegroundBitmap(
    sourceSquare: Bitmap,
    sizePx: Int,
    addSafeInset: Boolean,
  ): Bitmap {
    val result = Bitmap.createBitmap(sizePx, sizePx, Bitmap.Config.ARGB_8888)
    val canvas = Canvas(result)
    val marginFraction = if (addSafeInset) 0.18f else 0.08f
    val pad = (sizePx * marginFraction).toInt()
    val dest = Rect(pad, pad, sizePx - pad, sizePx - pad)
    val paint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG)
    canvas.drawBitmap(sourceSquare, null, dest, paint)
    return result
  }

  private fun Bitmap.toPngBytes(): ByteArray =
    ByteArrayOutputStream().use { out ->
      compress(Bitmap.CompressFormat.PNG, 100, out)
      out.toByteArray()
    }

  private fun Drawable.toBitmapOrNull(sizePx: Int): Bitmap? = runCatching {
    if (this is BitmapDrawable && bitmap != null) {
      return@runCatching bitmap
    }
    val bmp = Bitmap.createBitmap(sizePx, sizePx, Bitmap.Config.ARGB_8888)
    val canvas = Canvas(bmp)
    setBounds(0, 0, canvas.width, canvas.height)
    draw(canvas)
    bmp
  }.getOrNull()

  fun computeDigestColonHex(bytes: ByteArray, algorithm: String): String {
    val digest = MessageDigest.getInstance(algorithm).digest(bytes)
    return digest.joinToString(":") { String.format(Locale.US, "%02X", it) }
  }
}
