package com.dim.android.ui.components

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.util.LruCache
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import java.io.File
import java.security.MessageDigest
import java.util.concurrent.TimeUnit
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import com.dim.android.security.SecurityGuard
import okhttp3.Request

object RemoteImageLoader {
  private val memoryCache =
    object : LruCache<String, Bitmap>(16 * 1024 * 1024) { // 16 MB
      override fun sizeOf(key: String, value: Bitmap): Int = value.byteCount
    }

  private val client =
    OkHttpClient.Builder()
      .connectTimeout(8, TimeUnit.SECONDS)
      .readTimeout(10, TimeUnit.SECONDS)
      .followRedirects(true)
      .followSslRedirects(true)
      .build()

  suspend fun loadBitmap(context: Context, url: String): Bitmap? {
    if (!SecurityGuard.isSafeHttpsUrl(url)) return null
    memoryCache.get(url)?.let { return it }

    return withContext(Dispatchers.IO) {
      val cacheDir = File(context.cacheDir, "dim_img_cache").apply { mkdirs() }
      val cacheFile = File(cacheDir, sha256Short(url) + ".img")

      if (cacheFile.exists() && cacheFile.length() > 0L) {
        val decoded = decodeSampled(cacheFile.readBytes())
        if (decoded != null) {
          memoryCache.put(url, decoded)
          return@withContext decoded
        }
      }

      runCatching {
        val req =
          Request.Builder()
            .url(url)
            .header("User-Agent", "Mozilla/5.0 (Linux; Android 14) DIM/3.0")
            .build()
        client.newCall(req).execute().use { resp ->
          if (!resp.isSuccessful) return@withContext null
          val bytes = resp.body?.bytes() ?: return@withContext null
          if (bytes.isEmpty() || bytes.size > 4 * 1024 * 1024) return@withContext null
          val bmp = decodeSampled(bytes) ?: return@withContext null
          runCatching { cacheFile.writeBytes(bytes) }
          memoryCache.put(url, bmp)
          bmp
        }
      }.getOrNull()
    }
  }

  private fun decodeSampled(bytes: ByteArray, maxDim: Int = 720): Bitmap? {
    val opts = BitmapFactory.Options().apply { inJustDecodeBounds = true }
    BitmapFactory.decodeByteArray(bytes, 0, bytes.size, opts)
    if (opts.outWidth <= 0 || opts.outHeight <= 0) return null
    var sample = 1
    while (opts.outWidth / sample > maxDim || opts.outHeight / sample > maxDim) {
      sample *= 2
    }
    val decodeOpts = BitmapFactory.Options().apply { inSampleSize = sample }
    return BitmapFactory.decodeByteArray(bytes, 0, bytes.size, decodeOpts)
  }

  private fun sha256Short(input: String): String {
    val digest = MessageDigest.getInstance("SHA-256").digest(input.toByteArray())
    return digest.take(12).joinToString("") { "%02x".format(it) }
  }
}

@Composable
fun RemoteImage(
  url: String?,
  contentDescription: String?,
  modifier: Modifier = Modifier,
  contentScale: ContentScale = ContentScale.Crop,
  placeholderColor: Color = MaterialTheme.colorScheme.surfaceContainerHigh,
  fallback: @Composable () -> Unit = {},
) {
  val context = LocalContext.current
  var imageBitmap by remember(url) { mutableStateOf<ImageBitmap?>(null) }

  LaunchedEffect(url) {
    imageBitmap =
      if (!url.isNullOrBlank()) {
        RemoteImageLoader.loadBitmap(context, url)?.asImageBitmap()
      } else {
        null
      }
  }

  val bmp = imageBitmap
  if (bmp != null) {
    Image(
      bitmap = bmp,
      contentDescription = contentDescription,
      contentScale = contentScale,
      modifier = modifier,
    )
  } else {
    Box(
      modifier = modifier.background(placeholderColor),
      contentAlignment = Alignment.Center,
    ) {
      fallback()
    }
  }
}
