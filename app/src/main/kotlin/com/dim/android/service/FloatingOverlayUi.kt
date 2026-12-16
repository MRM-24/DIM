package com.dim.android.service

import android.content.Context
import android.graphics.PixelFormat
import android.graphics.drawable.GradientDrawable
import android.os.Build
import android.os.SystemClock
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager
import android.view.Gravity
import android.view.MotionEvent
import android.view.View
import android.view.WindowManager
import android.widget.FrameLayout
import android.widget.ImageButton
import android.widget.ImageView
import android.widget.LinearLayout
import androidx.core.graphics.toColorInt
import com.dim.android.R
import kotlin.math.abs
import kotlin.math.hypot

/**
 * Reusable floating mic bubble + Spotify-lyrics-style live caption pill renderer.
 * Supports configurable size/opacity and Wispr Flow-style drag-to-center-to-close.
 */
class FloatingOverlayUi(
  private val context: Context,
  private val windowManager: WindowManager,
  private val overlayWindowType: Int,
  private val onStartTap: () -> Unit,
  private val onMuteTap: () -> Unit,
  private val onDoneTap: () -> Unit,
  private val onCancelTap: () -> Unit,
  private val onDismissByDrag: () -> Unit = {},
) {
  private val container: LinearLayout
  private val layoutParams: WindowManager.LayoutParams
  private val idleButton: ImageButton
  private val activePill: LinearLayout
  private val statusDot: View
  private val captionView: LyricsCaptionView
  private val muteButton: ImageButton
  private val doneButton: ImageButton
  private val cancelButton: ImageButton

  // Center drop target shown while dragging the idle floating mic
  private val dismissTargetContainer: FrameLayout
  private val dismissTargetCircle: ImageView
  private val dismissParams: WindowManager.LayoutParams
  private var dismissTargetAttached = false
  private var hoveringOverCloseTarget = false

  @Volatile private var attached = false
  @Volatile var lastShownUptimeMs: Long = 0L
    private set
  private var currentSizeDp = 50
  private var currentOpacity = 0.92f

  val isVisible: Boolean
    get() = attached && container.isAttachedToWindow

  init {
    container =
      LinearLayout(context).apply {
        orientation = LinearLayout.HORIZONTAL
        gravity = Gravity.CENTER_VERTICAL
        filterTouchesWhenObscured = true
      }

    idleButton =
      ImageButton(context).apply {
        setImageResource(R.drawable.floating_mic_egg)
        scaleType = ImageView.ScaleType.FIT_CENTER
        contentDescription = "Start DIM Voice Input"
        filterTouchesWhenObscured = true
        background = null
        minimumWidth = 0
        minimumHeight = 0
        alpha = currentOpacity
        setPadding(0, 0, 0, 0)
        layoutParams = LinearLayout.LayoutParams(dp(currentSizeDp), dp(currentSizeDp))
      }
    attachDragAndClick(idleButton, onStartTap)

    activePill =
      LinearLayout(context).apply {
        orientation = LinearLayout.HORIZONTAL
        gravity = Gravity.CENTER_VERTICAL
        visibility = View.GONE
        filterTouchesWhenObscured = true
        background =
          GradientDrawable().apply {
            shape = GradientDrawable.RECTANGLE
            cornerRadius = dp(26).toFloat()
            setColor("#0B1120".toColorInt())
            setStroke(dp(1), "#334155".toColorInt())
          }
        setPadding(dp(12), dp(8), dp(8), dp(8))
      }

    statusDot =
      View(context).apply {
        background =
          GradientDrawable().apply {
            shape = GradientDrawable.OVAL
            setColor("#EF4444".toColorInt())
          }
        layoutParams =
          LinearLayout.LayoutParams(dp(10), dp(10)).apply {
            marginEnd = dp(8)
          }
      }

    captionView =
      LyricsCaptionView(
        context = context,
        heightDp = 42,
        widthDp = 172,
        textSizeSp = 13f,
        showCardBackground = false,
        centered = false,
      ).apply {
        (layoutParams as LinearLayout.LayoutParams).marginEnd = dp(8)
      }

    muteButton = makePillIconButton(R.drawable.ic_mic, "#1E293B", "Mute or unmute") { onMuteTap() }
    doneButton = makePillIconButton(R.drawable.ic_check, "#0284C7", "Paste transcript") { onDoneTap() }
    cancelButton = makePillIconButton(R.drawable.ic_close, "#334155", "Cancel") { onCancelTap() }

    activePill.addView(statusDot)
    activePill.addView(captionView)
    activePill.addView(muteButton)
    activePill.addView(doneButton)
    activePill.addView(cancelButton)

    container.addView(idleButton)
    container.addView(activePill)

    layoutParams =
      WindowManager.LayoutParams(
        WindowManager.LayoutParams.WRAP_CONTENT,
        WindowManager.LayoutParams.WRAP_CONTENT,
        overlayWindowType,
        WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
          WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN,
        PixelFormat.TRANSLUCENT,
      ).apply {
        gravity = Gravity.TOP or Gravity.END
        x = dp(14)
        y = dp(260)
      }

    dismissTargetCircle =
      ImageView(context).apply {
        setImageResource(R.drawable.ic_close)
        scaleType = ImageView.ScaleType.CENTER_INSIDE
        background =
          GradientDrawable().apply {
            shape = GradientDrawable.OVAL
            setColor("#CC1E293B".toColorInt())
            setStroke(dp(2), "#94A3B8".toColorInt())
          }
        setPadding(dp(18), dp(18), dp(18), dp(18))
        layoutParams = FrameLayout.LayoutParams(dp(64), dp(64), Gravity.CENTER)
      }
    dismissTargetContainer =
      FrameLayout(context).apply {
        addView(dismissTargetCircle)
      }
    dismissParams =
      WindowManager.LayoutParams(
        dp(84),
        dp(84),
        overlayWindowType,
        WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
          WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE or
          WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN,
        PixelFormat.TRANSLUCENT,
      ).apply {
        gravity = Gravity.CENTER
      }
  }

  fun applyAppearance(sizeDp: Int, opacity: Float) {
    val clampedSize = sizeDp.coerceIn(38, 72)
    val clampedOpacity = opacity.coerceIn(0.3f, 1.0f)
    if (clampedSize != currentSizeDp) {
      currentSizeDp = clampedSize
      val px = dp(clampedSize)
      idleButton.layoutParams = LinearLayout.LayoutParams(px, px)
      idleButton.setPadding(0, 0, 0, 0)
      if (isVisible) {
        runCatching { windowManager.updateViewLayout(container, layoutParams) }
      }
    }
    if (abs(clampedOpacity - currentOpacity) > 0.01f) {
      currentOpacity = clampedOpacity
      idleButton.alpha = clampedOpacity
      activePill.alpha = clampedOpacity.coerceAtLeast(0.75f)
    }
  }

  fun show() {
    container.visibility = View.VISIBLE
    val metrics = context.resources.displayMetrics
    val maxX = (metrics.widthPixels - dp(currentSizeDp)).coerceAtLeast(0)
    val maxY = (metrics.heightPixels - dp(currentSizeDp) - dp(24)).coerceAtLeast(dp(32))
    layoutParams.x = layoutParams.x.coerceIn(0, maxX)
    layoutParams.y = layoutParams.y.coerceIn(dp(32), maxY)
    if (attached && (container.isAttachedToWindow || container.parent != null)) return
    if (container.parent != null) {
      runCatching { windowManager.removeViewImmediate(container) }
    }
    runCatching {
      lastShownUptimeMs = SystemClock.uptimeMillis()
      windowManager.addView(container, layoutParams)
      attached = true
      ServiceBridge.recordDiag("overlay_shown")
    }.onFailure { err ->
      attached = false
      ServiceBridge.recordDiag("overlay_show_err:${err.javaClass.simpleName}")
    }
  }

  fun hide() {
    hideDismissTarget()
    if (!attached && !container.isAttachedToWindow && container.parent == null) return
    runCatching {
      windowManager.removeViewImmediate(container)
    }.onFailure { err ->
      ServiceBridge.recordDiag("overlay_hide_err:${err.javaClass.simpleName}")
    }
    attached = false
  }

  private fun showDismissTarget() {
    if (dismissTargetAttached) return
    runCatching {
      windowManager.addView(dismissTargetContainer, dismissParams)
      dismissTargetAttached = true
      updateDismissTargetStyle(false)
    }
  }

  private fun hideDismissTarget() {
    if (!dismissTargetAttached) return
    runCatching { windowManager.removeViewImmediate(dismissTargetContainer) }
    dismissTargetAttached = false
    hoveringOverCloseTarget = false
  }

  private fun updateDismissTargetStyle(active: Boolean) {
    val bg = dismissTargetCircle.background as? GradientDrawable
    if (active) {
      bg?.setColor("#E6EF4444".toColorInt())
      bg?.setStroke(dp(2), "#FECACA".toColorInt())
      dismissTargetCircle.animate().scaleX(1.18f).scaleY(1.18f).setDuration(90).start()
    } else {
      bg?.setColor("#CC1E293B".toColorInt())
      bg?.setStroke(dp(2), "#94A3B8".toColorInt())
      dismissTargetCircle.animate().scaleX(1.0f).scaleY(1.0f).setDuration(90).start()
    }
  }

  private fun isNearScreenCenter(rawX: Float, rawY: Float): Boolean {
    val metrics = context.resources.displayMetrics
    val centerX = metrics.widthPixels / 2f
    val centerY = metrics.heightPixels / 2f
    val radius = dp(62).toFloat()
    return hypot((rawX - centerX).toDouble(), (rawY - centerY).toDouble()) <= radius
  }

  private fun subtleHaptic() {
    runCatching {
      val vibrator =
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
          val vm = context.getSystemService(Context.VIBRATOR_MANAGER_SERVICE) as? VibratorManager
          vm?.defaultVibrator
        } else {
          @Suppress("DEPRECATION")
          context.getSystemService(Context.VIBRATOR_SERVICE) as? Vibrator
        }
      vibrator?.vibrate(VibrationEffect.createOneShot(18, VibrationEffect.DEFAULT_AMPLITUDE))
    }
  }

  fun render(state: DictationUiState) {
    when (state.phase) {
      DictationPhase.IDLE, DictationPhase.REVIEW, DictationPhase.ERROR -> {
        idleButton.visibility = View.VISIBLE
        activePill.visibility = View.GONE
      }
      DictationPhase.LISTENING -> {
        hideDismissTarget()
        idleButton.visibility = View.GONE
        activePill.visibility = View.VISIBLE
        show()
        (statusDot.background as? GradientDrawable)?.setColor("#EF4444".toColorInt())
        muteButton.setImageResource(R.drawable.ic_mic)
        (muteButton.background as? GradientDrawable)?.setColor("#1E293B".toColorInt())
        doneButton.isEnabled = true
        if (state.liveCaption.isNotBlank()) {
          captionView.setLiveLyrics(state.liveCaption)
        } else {
          captionView.setPlainStatus(state.statusMessage.ifBlank { "Listening..." })
        }
      }
      DictationPhase.MUTED -> {
        hideDismissTarget()
        idleButton.visibility = View.GONE
        activePill.visibility = View.VISIBLE
        show()
        (statusDot.background as? GradientDrawable)?.setColor("#F59E0B".toColorInt())
        muteButton.setImageResource(R.drawable.ic_mic_off)
        (muteButton.background as? GradientDrawable)?.setColor("#B45309".toColorInt())
        doneButton.isEnabled = true
        if (state.liveCaption.isNotBlank()) {
          captionView.setLiveLyrics(state.liveCaption)
        } else {
          captionView.setPlainStatus("Muted — tap mic to resume", "#FDE68A")
        }
      }
      DictationPhase.FINALIZING -> {
        hideDismissTarget()
        idleButton.visibility = View.GONE
        activePill.visibility = View.VISIBLE
        show()
        (statusDot.background as? GradientDrawable)?.setColor("#38BDF8".toColorInt())
        doneButton.isEnabled = false
        captionView.setPlainStatus("Finalizing...", "#BAE6FD")
      }
    }
  }

  private fun dp(value: Int): Int =
    (value * context.resources.displayMetrics.density).toInt()

  private fun makePillIconButton(
    iconRes: Int,
    bgHex: String,
    desc: String,
    onClick: () -> Unit,
  ): ImageButton {
    return ImageButton(context).apply {
      setImageResource(iconRes)
      scaleType = ImageView.ScaleType.CENTER_INSIDE
      contentDescription = desc
      filterTouchesWhenObscured = true
      background =
        GradientDrawable().apply {
          shape = GradientDrawable.OVAL
          setColor(bgHex.toColorInt())
        }
      setPadding(dp(8), dp(8), dp(8), dp(8))
      layoutParams =
        LinearLayout.LayoutParams(dp(36), dp(36)).apply {
          marginStart = dp(4)
        }
      setOnClickListener { onClick() }
    }
  }

  private fun attachDragAndClick(view: View, onClick: () -> Unit) {
    var startX = 0
    var startY = 0
    var touchStartX = 0f
    var touchStartY = 0f
    var moved = false

    view.setOnClickListener { onClick() }
    view.setOnTouchListener { v, event ->
      when (event.actionMasked) {
        MotionEvent.ACTION_DOWN -> {
          startX = layoutParams.x
          startY = layoutParams.y
          touchStartX = event.rawX
          touchStartY = event.rawY
          moved = false
          true
        }
        MotionEvent.ACTION_MOVE -> {
          val dx = (touchStartX - event.rawX).toInt()
          val dy = (event.rawY - touchStartY).toInt()
          if (!moved && (abs(dx) > dp(6) || abs(dy) > dp(6))) {
            moved = true
            showDismissTarget()
          }
          if (moved && isVisible) {
            val metrics = context.resources.displayMetrics
            val maxX = (metrics.widthPixels - dp(currentSizeDp)).coerceAtLeast(0)
            val maxY = (metrics.heightPixels - dp(currentSizeDp) - dp(24)).coerceAtLeast(dp(32))
            layoutParams.x = (startX + dx).coerceIn(0, maxX)
            layoutParams.y = (startY + dy).coerceIn(dp(32), maxY)
            runCatching { windowManager.updateViewLayout(container, layoutParams) }

            val overTarget = isNearScreenCenter(event.rawX, event.rawY)
            if (overTarget != hoveringOverCloseTarget) {
              hoveringOverCloseTarget = overTarget
              updateDismissTargetStyle(overTarget)
              if (overTarget) subtleHaptic()
            }
          }
          true
        }
        MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> {
          val wasOverClose = moved && hoveringOverCloseTarget
          hideDismissTarget()
          if (wasOverClose) {
            layoutParams.x = startX
            layoutParams.y = startY
            hide()
            onDismissByDrag()
          } else if (!moved && event.actionMasked == MotionEvent.ACTION_UP) {
            v.performClick()
          }
          true
        }
        else -> false
      }
    }
  }
}
