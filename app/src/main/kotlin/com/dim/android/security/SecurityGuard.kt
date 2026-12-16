package com.dim.android.security

import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.core.net.toUri

/**
 * Centralized defensive security guard preventing third-party intent hijacking,
 * unsafe external URI schemes, and oversized/malformed untrusted imports.
 */
object SecurityGuard {
  const val MAX_BACKUP_JSON_BYTES: Int = 2 * 1024 * 1024 // 2 MB cap
  const val MAX_AUDIO_IMPORT_BYTES: Long = 100L * 1024L * 1024L // 100 MB cap

  private val SAFE_HOST_REGEX = Regex("^[a-zA-Z0-9.-]+\\.[a-zA-Z]{2,}$")

  /**
   * Returns true only for strictly valid HTTPS URLs with a real hostname and
   * no embedded credentials or control characters.
   */
  fun isSafeHttpsUrl(rawUrl: String?): Boolean {
    if (rawUrl.isNullOrBlank()) return false
    val trimmed = rawUrl.trim()
    if (trimmed.length > 2048) return false
    if (trimmed.any { it.isISOControl() || it.isWhitespace() }) return false
    val uri = runCatching { trimmed.toUri() }.getOrNull() ?: return false
    if (!uri.scheme.equals("https", ignoreCase = true)) return false
    val host = uri.host?.trim().orEmpty()
    if (host.isBlank() || !SAFE_HOST_REGEX.matches(host)) return false
    if (!uri.userInfo.isNullOrBlank()) return false
    return true
  }

  /**
   * Opens an external web URL safely in the user's browser using CATEGORY_BROWSABLE
   * and strict HTTPS-only validation so untrusted feeds can never launch internal
   * components, file:// URIs, javascript: payloads, or intent:// schemes.
   */
  fun safeOpenExternalUrl(context: Context, rawUrl: String?): Boolean {
    if (!isSafeHttpsUrl(rawUrl)) return false
    val uri: Uri = rawUrl!!.trim().toUri()
    val intent =
      Intent(Intent.ACTION_VIEW, uri).apply {
        addCategory(Intent.CATEGORY_BROWSABLE)
        addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
      }
    return runCatching {
      context.startActivity(intent)
      true
    }.getOrDefault(false)
  }

  /**
   * Validates that a backup payload is within safe memory limits and looks like a
   * JSON object before passing it to the parser.
   */
  fun isValidBackupPayload(rawJson: String): Boolean {
    if (rawJson.isBlank()) return false
    val byteSize = rawJson.toByteArray(Charsets.UTF_8).size
    if (byteSize > MAX_BACKUP_JSON_BYTES) return false
    val trimmed = rawJson.trim()
    return trimmed.startsWith("{") && trimmed.endsWith("}")
  }
}
