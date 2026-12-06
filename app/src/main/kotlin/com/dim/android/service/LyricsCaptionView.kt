package com.dim.android.service

import android.annotation.SuppressLint
import android.content.Context
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.text.Spannable
import android.text.SpannableStringBuilder
import android.text.style.ForegroundColorSpan
import android.text.style.StyleSpan
import android.view.Gravity
import android.view.MotionEvent
import android.view.View
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import androidx.core.graphics.toColorInt

/**
 * Pure formatting helper for Spotify-lyrics-style live subtitles:
 * splits trailing spoken words so older words stay dimmed and the latest words highlight.
 */
object CaptionHighlighter {
  fun splitHighlightRange(text: String, highlightWordCount: Int = 3): IntRange? {
    val trimmedEnd = text.trimEnd()
    if (trimmedEnd.isEmpty()) return null
    var wordsSeen = 0
    var inWord = false
    var startIndex = 0
    for (i in trimmedEnd.length - 1 downTo 0) {
      val ws = trimmedEnd[i].isWhitespace()
      if (!ws && !inWord) {
        inWord = true
      } else if (ws && inWord) {
        wordsSeen++
        if (wordsSeen >= highlightWordCount) {
          startIndex = i + 1
          break
        }
        inWord = false
      }
    }
    return startIndex until trimmedEnd.length
  }
}

/**
 * Spotify-lyrics-style scrolling subtitle container:
 * - Wraps inside a finger-scrollable ScrollView with soft top fade.
 * - During live speech, highlights trailing spoken words and auto-scrolls to bottom.
 * - During Review mode, displays full finalized text so the user can freely scroll up & down.
 */
@SuppressLint("ClickableViewAccessibility", "ViewConstructor")
class LyricsCaptionView(
  context: Context,
  heightDp: Int,
  widthDp: Int? = null,
  textSizeSp: Float = 14f,
  showCardBackground: Boolean = true,
  centered: Boolean = true,
) : ScrollView(context) {
  private val label: TextView

  init {
    val density = context.resources.displayMetrics.density
    fun dp(v: Int): Int = (v * density).toInt()

    isVerticalScrollBarEnabled = true
    isHorizontalScrollBarEnabled = false
    isVerticalFadingEdgeEnabled = true
    setFadingEdgeLength(dp(16))
    isSmoothScrollingEnabled = true
    overScrollMode = OVER_SCROLL_IF_CONTENT_SCROLLS
    isFocusable = false
    isFocusableInTouchMode = false

    if (showCardBackground) {
      background =
        GradientDrawable().apply {
          shape = GradientDrawable.RECTANGLE
          cornerRadius = dp(12).toFloat()
          setColor("#111827".toColorInt())
          setStroke(dp(1), "#1E293B".toColorInt())
        }
      setPadding(dp(12), dp(8), dp(12), dp(8))
    }

    layoutParams =
      LinearLayout.LayoutParams(
        widthDp?.let { dp(it) } ?: LinearLayout.LayoutParams.MATCH_PARENT,
        dp(heightDp),
      )

    label =
      TextView(context).apply {
        setTextColor("#94A3B8".toColorInt())
        textSize = textSizeSp
        gravity = if (centered) Gravity.CENTER_HORIZONTAL else Gravity.START
        setLineSpacing(dp(2).toFloat(), 1.15f)
        layoutParams =
          LayoutParams(
            LayoutParams.MATCH_PARENT,
            LayoutParams.WRAP_CONTENT,
          )
      }
    addView(label)

    // Ensure touch scrolling inside InputMethodService isn't intercepted by parent containers.
    setOnTouchListener { v, event ->
      if (event.actionMasked == MotionEvent.ACTION_DOWN || event.actionMasked == MotionEvent.ACTION_MOVE) {
        if (canScrollVertically(1) || canScrollVertically(-1)) {
          v.parent?.requestDisallowInterceptTouchEvent(true)
        }
      }
      false
    }
  }

  fun setPlainStatus(text: String, colorHex: String = "#E2E8F0") {
    label.setTextColor(colorHex.toColorInt())
    label.text = text
    post { scrollTo(0, 0) }
  }

  fun setReviewTranscript(text: String) {
    label.setTextColor("#F8FAFC".toColorInt())
    label.text = text.trim()
  }

  fun setLiveLyrics(text: String) {
    if (text.isBlank()) return
    val span = SpannableStringBuilder(text)
    val range = CaptionHighlighter.splitHighlightRange(text, highlightWordCount = 3)
    if (range != null && range.first >= 0 && range.last < text.length) {
      if (range.first > 0) {
        span.setSpan(
          ForegroundColorSpan("#94A3B8".toColorInt()),
          0,
          range.first,
          Spannable.SPAN_EXCLUSIVE_EXCLUSIVE,
        )
      }
      span.setSpan(
        ForegroundColorSpan("#38BDF8".toColorInt()),
        range.first,
        range.last + 1,
        Spannable.SPAN_EXCLUSIVE_EXCLUSIVE,
      )
      span.setSpan(
        StyleSpan(Typeface.BOLD),
        range.first,
        range.last + 1,
        Spannable.SPAN_EXCLUSIVE_EXCLUSIVE,
      )
    }
    label.text = span
    post { fullScroll(View.FOCUS_DOWN) }
  }
}
