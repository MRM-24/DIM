package com.dim.android.security

import android.app.Activity
import android.content.ClipData
import android.content.ClipDescription
import android.content.ClipboardManager
import android.content.Context
import android.os.Build
import android.os.PersistableBundle
import android.text.InputType
import android.view.View
import android.view.WindowManager
import android.view.inputmethod.EditorInfo

/**
 * UI, clipboard, IME password-field, and error-redaction security helpers:
 * - FLAG_SECURE prevents screenshots/screen-recording of sensitive screens (API key dialog).
 * - filterTouchesWhenObscured blocks tapjacking from malicious overlay windows.
 * - Clipboard helpers mark temporary/fallback clips with EXTRA_IS_SENSITIVE and clear cleanly.
 * - sanitizeErrorMessage scrubs URLs, query strings (?key=...), and API key tokens before UI display.
 */
object SecurityGuards {
  private val URL_WITH_QUERY_REGEX = Regex("https?://[^\\s]+|wss?://[^\\s]+", RegexOption.IGNORE_CASE)
  private val QUERY_CREDENTIAL_REGEX =
    Regex("([?&](?:key|api_key|access_token|token)=)[^\\s&#\"']+", RegexOption.IGNORE_CASE)
  private val API_KEY_TOKEN_REGEX =
    Regex("\\b(?:AIza[0-9A-Za-z_\\-]{10,}|gsk_[0-9A-Za-z_\\-]{10,}|sk-[0-9A-Za-z_\\-]{10,})\\b")
  private val BEARER_REGEX = Regex("(Bearer\\s+)[^\\s,;\"']+", RegexOption.IGNORE_CASE)

  fun setWindowSecure(activity: Activity?, secure: Boolean) {
    val window = activity?.window ?: return
    if (secure) {
      window.addFlags(WindowManager.LayoutParams.FLAG_SECURE)
    } else {
      window.clearFlags(WindowManager.LayoutParams.FLAG_SECURE)
    }
  }

  fun enableAntiTapjacking(activity: Activity?) {
    enableAntiTapjacking(activity?.window?.decorView?.rootView)
  }

  fun enableAntiTapjacking(rootView: View?) {
    rootView?.filterTouchesWhenObscured = true
  }

  fun buildSensitiveClipData(label: String, text: String): ClipData {
    val clip = ClipData.newPlainText(label, text)
    val sensitiveKey =
      if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
        ClipDescription.EXTRA_IS_SENSITIVE
      } else {
        "android.content.extra.IS_SENSITIVE"
      }
    clip.description.extras =
      PersistableBundle().apply {
        putBoolean(sensitiveKey, true)
      }
    return clip
  }

  fun copySensitiveToClipboard(
    context: Context,
    text: String,
    label: String = "dim",
  ): Boolean {
    if (text.isEmpty()) return false
    val cb = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager ?: return false
    return runCatching {
      cb.setPrimaryClip(buildSensitiveClipData(label, text))
      true
    }.getOrDefault(false)
  }

  fun clearClipboardCompat(clipboard: ClipboardManager) {
    runCatching {
      if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
        clipboard.clearPrimaryClip()
      } else {
        clipboard.setPrimaryClip(ClipData.newPlainText("", ""))
      }
    }
  }

  fun sanitizeErrorMessage(raw: String?, fallback: String = "Request failed"): String {
    val text = raw?.trim().orEmpty()
    if (text.isEmpty()) return fallback
    val scrubbed =
      text
        .replace(QUERY_CREDENTIAL_REGEX, "$1[REDACTED]")
        .replace(URL_WITH_QUERY_REGEX) { match ->
          runCatching { java.net.URI(match.value).host }
            .getOrNull()
            ?.takeIf { it.isNotBlank() }
            ?: "[url]"
        }
        .replace(BEARER_REGEX, "$1[REDACTED]")
        .replace(API_KEY_TOKEN_REGEX, "[REDACTED_KEY]")
        .trim()
    return if (scrubbed.isEmpty()) fallback else scrubbed.take(220)
  }
}

object ImeInputSecurity {
  fun isPasswordInput(info: EditorInfo?): Boolean {
    if (info == null) return false
    return isPasswordInputType(info.inputType)
  }

  fun isPasswordInputType(inputType: Int): Boolean {
    val inputClass = inputType and InputType.TYPE_MASK_CLASS
    val variation = inputType and InputType.TYPE_MASK_VARIATION
    return when (inputClass) {
      InputType.TYPE_CLASS_TEXT ->
        variation == InputType.TYPE_TEXT_VARIATION_PASSWORD ||
          variation == InputType.TYPE_TEXT_VARIATION_VISIBLE_PASSWORD ||
          variation == InputType.TYPE_TEXT_VARIATION_WEB_PASSWORD
      InputType.TYPE_CLASS_NUMBER ->
        variation == InputType.TYPE_NUMBER_VARIATION_PASSWORD
      else -> false
    }
  }

  fun isNoPersonalizedLearning(info: EditorInfo?): Boolean {
    if (info == null) return false
    return isNoPersonalizedLearningOptions(info.imeOptions)
  }

  fun isNoPersonalizedLearningOptions(imeOptions: Int): Boolean =
    (imeOptions and EditorInfo.IME_FLAG_NO_PERSONALIZED_LEARNING) != 0
}
