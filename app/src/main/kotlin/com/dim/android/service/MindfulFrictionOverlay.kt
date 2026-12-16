package com.dim.android.service

import android.annotation.SuppressLint
import android.content.Context
import android.graphics.PixelFormat
import android.graphics.Typeface
import android.graphics.drawable.Drawable
import android.graphics.drawable.GradientDrawable
import android.os.CountDownTimer
import android.view.Gravity
import android.view.KeyEvent
import android.view.View
import android.view.WindowManager
import android.widget.Button
import android.widget.FrameLayout
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.ProgressBar
import android.widget.TextView
import androidx.core.graphics.toColorInt
import com.dim.android.data.FrictionResetCycle
import com.dim.android.data.FrictionWellbeingState

/**
 * Full-screen Obsidian + Golden Egg glassmorphic pause overlay shown via TYPE_ACCESSIBILITY_OVERLAY
 * when a user opens a friction-guarded app without an active temporary pass.
 */
@SuppressLint("SetTextI18n")
class MindfulFrictionOverlay(
  private val context: Context,
  private val windowManager: WindowManager,
  private val onGoHome: (packageName: String?, appLabel: String?) -> Unit,
  private val onProceed: (packageName: String, appLabel: String?) -> Unit,
) {
  private val rootLayout: InterceptingRootLayout
  private val appIconView: ImageView
  private val appNameLabel: TextView
  private val dailyLimitLabel: TextView
  private val streakBadgeLabel: TextView
  private val promptLabel: TextView
  private val countdownLabel: TextView
  private val countdownProgress: ProgressBar
  private val stayFocusedButton: Button
  private val proceedButton: Button
  private val streakWarningLabel: TextView
  private val layoutParams: WindowManager.LayoutParams

  private var timer: CountDownTimer? = null
  private var attached = false
  private var currentPackageName: String? = null
  private var currentAppLabel: String? = null
  private var currentCooldownMinutes: Int = 5
  private var outcomeRecorded = false

  val isShowing: Boolean
    get() = attached && (rootLayout.isAttachedToWindow || rootLayout.parent != null)

  val activePackage: String?
    get() = if (isShowing) currentPackageName else null

  init {
    rootLayout =
      InterceptingRootLayout(context) {
        triggerGoHome()
      }.apply {
        setBackgroundColor("#F2090A0F".toColorInt())
        filterTouchesWhenObscured = true
        isFocusable = true
        isFocusableInTouchMode = true
        setPadding(dp(20), dp(32), dp(20), dp(32))
      }

    val card =
      LinearLayout(context).apply {
        orientation = LinearLayout.VERTICAL
        gravity = Gravity.CENTER_HORIZONTAL
        background =
          GradientDrawable(
            GradientDrawable.Orientation.TOP_BOTTOM,
            intArrayOf("#FA141927".toColorInt(), "#FA0E121D".toColorInt()),
          ).apply {
            shape = GradientDrawable.RECTANGLE
            cornerRadius = dp(24).toFloat()
            setStroke(dp(1), "#40F7B731".toColorInt())
          }
        setPadding(dp(22), dp(24), dp(22), dp(22))
        layoutParams =
          FrameLayout.LayoutParams(
            FrameLayout.LayoutParams.MATCH_PARENT,
            FrameLayout.LayoutParams.WRAP_CONTENT,
            Gravity.CENTER,
          )
      }

    val headerRow =
      LinearLayout(context).apply {
        orientation = LinearLayout.HORIZONTAL
        gravity = Gravity.CENTER_VERTICAL
        layoutParams =
          LinearLayout.LayoutParams(
            LinearLayout.LayoutParams.MATCH_PARENT,
            LinearLayout.LayoutParams.WRAP_CONTENT,
          )
      }

    appIconView =
      ImageView(context).apply {
        scaleType = ImageView.ScaleType.FIT_CENTER
        layoutParams =
          LinearLayout.LayoutParams(dp(42), dp(42)).apply {
            marginEnd = dp(12)
          }
      }

    val headerTextCol =
      LinearLayout(context).apply {
        orientation = LinearLayout.VERTICAL
        layoutParams =
          LinearLayout.LayoutParams(
            0,
            LinearLayout.LayoutParams.WRAP_CONTENT,
            1f,
          )
      }

    val eyebrowLabel =
      TextView(context).apply {
        text = "MINDFUL PAUSE • DIM"
        setTextColor("#FFD166".toColorInt())
        textSize = 11f
        typeface = Typeface.DEFAULT_BOLD
        letterSpacing = 0.06f
      }

    appNameLabel =
      TextView(context).apply {
        setTextColor("#F3F5FA".toColorInt())
        textSize = 18f
        typeface = Typeface.DEFAULT_BOLD
        maxLines = 1
      }

    headerTextCol.addView(eyebrowLabel)
    headerTextCol.addView(appNameLabel)
    headerRow.addView(appIconView)
    headerRow.addView(headerTextCol)

    val divider =
      View(context).apply {
        setBackgroundColor("#24FFFFFF".toColorInt())
        layoutParams =
          LinearLayout.LayoutParams(
            LinearLayout.LayoutParams.MATCH_PARENT,
            dp(1),
          ).apply {
            topMargin = dp(16)
            bottomMargin = dp(14)
          }
      }

    dailyLimitLabel =
      TextView(context).apply {
        setTextColor("#FCA5A5".toColorInt())
        textSize = 12f
        typeface = Typeface.DEFAULT_BOLD
        gravity = Gravity.CENTER
        setPadding(dp(12), dp(6), dp(12), dp(6))
        visibility = View.GONE
        background =
          GradientDrawable().apply {
            shape = GradientDrawable.RECTANGLE
            cornerRadius = dp(12).toFloat()
            setColor("#24F87171".toColorInt())
            setStroke(dp(1), "#66F87171".toColorInt())
          }
        layoutParams =
          LinearLayout.LayoutParams(
            LinearLayout.LayoutParams.MATCH_PARENT,
            LinearLayout.LayoutParams.WRAP_CONTENT,
          ).apply {
            bottomMargin = dp(8)
          }
      }

    streakBadgeLabel =
      TextView(context).apply {
        textSize = 12f
        typeface = Typeface.DEFAULT_BOLD
        gravity = Gravity.CENTER
        setPadding(dp(12), dp(7), dp(12), dp(7))
        layoutParams =
          LinearLayout.LayoutParams(
            LinearLayout.LayoutParams.MATCH_PARENT,
            LinearLayout.LayoutParams.WRAP_CONTENT,
          ).apply {
            bottomMargin = dp(14)
          }
      }

    promptLabel =
      TextView(context).apply {
        setTextColor("#F3F5FA".toColorInt())
        textSize = 18.5f
        typeface = Typeface.DEFAULT_BOLD
        gravity = Gravity.CENTER
        setLineSpacing(dp(4).toFloat(), 1.2f)
        layoutParams =
          LinearLayout.LayoutParams(
            LinearLayout.LayoutParams.MATCH_PARENT,
            LinearLayout.LayoutParams.WRAP_CONTENT,
          ).apply {
            bottomMargin = dp(18)
          }
      }

    countdownLabel =
      TextView(context).apply {
        setTextColor("#FFD166".toColorInt())
        textSize = 13f
        typeface = Typeface.DEFAULT_BOLD
        gravity = Gravity.CENTER
        layoutParams =
          LinearLayout.LayoutParams(
            LinearLayout.LayoutParams.MATCH_PARENT,
            LinearLayout.LayoutParams.WRAP_CONTENT,
          ).apply {
            bottomMargin = dp(8)
          }
      }

    countdownProgress =
      ProgressBar(context, null, android.R.attr.progressBarStyleHorizontal).apply {
        max = 1000
        progress = 0
        progressDrawable?.setTint("#F7B731".toColorInt())
        layoutParams =
          LinearLayout.LayoutParams(
            LinearLayout.LayoutParams.MATCH_PARENT,
            dp(6),
          ).apply {
            bottomMargin = dp(20)
          }
      }

    stayFocusedButton =
      Button(context).apply {
        text = "Stay Focused (Go Home)"
        isAllCaps = false
        setTextColor("#1D1300".toColorInt())
        textSize = 15f
        typeface = Typeface.DEFAULT_BOLD
        filterTouchesWhenObscured = true
        background =
          GradientDrawable().apply {
            shape = GradientDrawable.RECTANGLE
            cornerRadius = dp(16).toFloat()
            setColor("#F7B731".toColorInt())
          }
        layoutParams =
          LinearLayout.LayoutParams(
            LinearLayout.LayoutParams.MATCH_PARENT,
            dp(48),
          ).apply {
            bottomMargin = dp(10)
          }
        setOnClickListener {
          triggerGoHome()
        }
      }

    proceedButton =
      Button(context).apply {
        isAllCaps = false
        textSize = 14f
        typeface = Typeface.DEFAULT_BOLD
        filterTouchesWhenObscured = true
        layoutParams =
          LinearLayout.LayoutParams(
            LinearLayout.LayoutParams.MATCH_PARENT,
            dp(46),
          )
        setOnClickListener {
          triggerProceed()
        }
      }

    streakWarningLabel =
      TextView(context).apply {
        setTextColor("#FFB74D".toColorInt())
        textSize = 12f
        typeface = Typeface.DEFAULT_BOLD
        gravity = Gravity.CENTER
        visibility = View.GONE
        layoutParams =
          LinearLayout.LayoutParams(
            LinearLayout.LayoutParams.MATCH_PARENT,
            LinearLayout.LayoutParams.WRAP_CONTENT,
          ).apply {
            topMargin = dp(10)
          }
      }

    card.addView(headerRow)
    card.addView(divider)
    card.addView(dailyLimitLabel)
    card.addView(streakBadgeLabel)
    card.addView(promptLabel)
    card.addView(countdownLabel)
    card.addView(countdownProgress)
    card.addView(stayFocusedButton)
    card.addView(proceedButton)
    card.addView(streakWarningLabel)
    rootLayout.addView(card)

    layoutParams =
      WindowManager.LayoutParams(
        WindowManager.LayoutParams.MATCH_PARENT,
        WindowManager.LayoutParams.MATCH_PARENT,
        WindowManager.LayoutParams.TYPE_ACCESSIBILITY_OVERLAY,
        WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN,
        PixelFormat.TRANSLUCENT,
      ).apply {
        gravity = Gravity.CENTER
        softInputMode = WindowManager.LayoutParams.SOFT_INPUT_STATE_ALWAYS_HIDDEN
      }
  }

  fun show(
    packageName: String,
    appLabel: String,
    appIcon: Drawable?,
    prompt: String,
    waitSeconds: Int,
    cooldownMinutes: Int,
    wellbeing: FrictionWellbeingState = FrictionWellbeingState(),
    dailyUsedMs: Long = 0L,
    dailyLimitMinutes: Int = 0,
  ) {
    if (isShowing && currentPackageName == packageName) return
    timer?.cancel()
    timer = null

    currentPackageName = packageName
    currentAppLabel = appLabel
    currentCooldownMinutes = cooldownMinutes.coerceIn(1, 120)
    outcomeRecorded = false
    val safeWaitSec = waitSeconds.coerceIn(1, 60)

    appNameLabel.text = appLabel
    if (appIcon != null) {
      appIconView.setImageDrawable(appIcon)
      appIconView.visibility = View.VISIBLE
    } else {
      appIconView.visibility = View.GONE
    }
    if (dailyLimitMinutes > 0) {
      val usedMin = (dailyUsedMs / 60_000L).toInt().coerceAtLeast(0)
      dailyLimitLabel.text = "Daily limit reached: ${usedMin}m / ${dailyLimitMinutes}m used today"
      dailyLimitLabel.visibility = View.VISIBLE
    } else {
      dailyLimitLabel.visibility = View.GONE
    }
    renderWellbeingStreak(packageName, appLabel, wellbeing)
    promptLabel.text = prompt
    countdownProgress.max = safeWaitSec * 1000
    countdownProgress.progress = 0

    updateProceedLockedState(safeWaitSec)

    if (!isShowing) {
      if (rootLayout.parent != null) {
        runCatching { windowManager.removeViewImmediate(rootLayout) }
      }
      val added =
        runCatching {
          windowManager.addView(rootLayout, layoutParams)
          attached = true
          rootLayout.requestFocus()
          true
        }.getOrElse { err ->
          attached = false
          ServiceBridge.recordDiag("friction_show_err:${err.javaClass.simpleName}")
          false
        }
      if (!added) return
    }

    val totalMs = safeWaitSec * 1000L
    timer =
      object : CountDownTimer(totalMs, 100L) {
        override fun onTick(millisUntilFinished: Long) {
          val elapsed = (totalMs - millisUntilFinished).toInt().coerceIn(0, totalMs.toInt())
          countdownProgress.progress = elapsed
          val remSec = ((millisUntilFinished + 999L) / 1000L).toInt().coerceAtLeast(1)
          updateProceedLockedState(remSec)
        }

        override fun onFinish() {
          countdownProgress.progress = totalMs.toInt()
          updateProceedUnlockedState()
        }
      }.start()
  }

  fun hide() {
    timer?.cancel()
    timer = null
    currentPackageName = null
    currentAppLabel = null
    if (!attached && !rootLayout.isAttachedToWindow && rootLayout.parent == null) return
    runCatching { windowManager.removeViewImmediate(rootLayout) }
    attached = false
  }

  private fun triggerGoHome() {
    val pkg = currentPackageName
    val label = currentAppLabel
    val shouldRecord = !outcomeRecorded && !pkg.isNullOrBlank()
    outcomeRecorded = true
    hide()
    onGoHome(if (shouldRecord) pkg else null, if (shouldRecord) label else null)
  }

  private fun triggerProceed() {
    val pkg = currentPackageName ?: return
    val label = currentAppLabel
    val shouldRecord = !outcomeRecorded
    outcomeRecorded = true
    hide()
    if (shouldRecord) {
      onProceed(pkg, label)
    }
  }

  private fun renderWellbeingStreak(
    packageName: String,
    appLabel: String,
    wellbeing: FrictionWellbeingState,
  ) {
    val cycleLabel = if (wellbeing.resetCycle == FrictionResetCycle.WEEKLY) "week" else "month"
    val appStat = wellbeing.appStats[packageName]
    val hasStreak = wellbeing.currentStreak > 0
    val hasHistory = wellbeing.totalResisted > 0 || (appStat != null && appStat.attempts > 0)

    streakBadgeLabel.text =
      when {
        appStat != null && appStat.attempts > 0 ->
          "${wellbeing.currentStreak} Resist Streak · $appLabel: resisted ${appStat.resisted} of ${appStat.attempts} this $cycleLabel"
        hasHistory ->
          "${wellbeing.currentStreak} Resist Streak · ${wellbeing.totalResisted} of ${wellbeing.totalAttempts} resisted this $cycleLabel"
        else ->
          "Start your focus streak! Close & stay on track"
      }

    val fillHex = if (hasStreak) "#2234D399" else "#20F7B731"
    val strokeHex = if (hasStreak) "#5934D399" else "#4CF7B731"
    val textHex = if (hasStreak) "#34D399" else "#FFD166"
    streakBadgeLabel.setTextColor(textHex.toColorInt())
    streakBadgeLabel.background =
      GradientDrawable().apply {
        shape = GradientDrawable.RECTANGLE
        cornerRadius = dp(12).toFloat()
        setColor(fillHex.toColorInt())
        setStroke(dp(1), strokeHex.toColorInt())
      }

    if (hasStreak) {
      streakWarningLabel.text = "Proceeding resets your ${wellbeing.currentStreak}-open streak"
      streakWarningLabel.visibility = View.VISIBLE
    } else {
      streakWarningLabel.visibility = View.GONE
    }
  }

  private fun updateProceedLockedState(remSeconds: Int) {
    countdownLabel.text = "Wait ${remSeconds}s..."
    countdownLabel.setTextColor("#FFD166".toColorInt())
    proceedButton.isEnabled = false
    proceedButton.text = "Wait ${remSeconds}s..."
    proceedButton.setTextColor("#A4AEC3".toColorInt())
    proceedButton.background =
      GradientDrawable().apply {
        shape = GradientDrawable.RECTANGLE
        cornerRadius = dp(16).toFloat()
        setColor("#A6181E2E".toColorInt())
        setStroke(dp(1), "#28FFFFFF".toColorInt())
      }
  }

  private fun updateProceedUnlockedState() {
    countdownLabel.text = "Pause complete. Choose intentionally."
    countdownLabel.setTextColor("#34D399".toColorInt())
    proceedButton.isEnabled = true
    proceedButton.text = "Proceed for ${currentCooldownMinutes}m"
    proceedButton.setTextColor("#34D399".toColorInt())
    proceedButton.background =
      GradientDrawable().apply {
        shape = GradientDrawable.RECTANGLE
        cornerRadius = dp(16).toFloat()
        setColor(android.graphics.Color.argb(36, 52, 211, 153))
        setStroke(dp(1), android.graphics.Color.argb(102, 52, 211, 153))
      }
  }

  private fun dp(value: Int): Int =
    (value * context.resources.displayMetrics.density).toInt()

  private class InterceptingRootLayout(
    context: Context,
    private val onBackPressed: () -> Unit,
  ) : FrameLayout(context) {
    override fun dispatchKeyEvent(event: KeyEvent): Boolean {
      if (event.keyCode == KeyEvent.KEYCODE_BACK && event.action == KeyEvent.ACTION_UP) {
        onBackPressed()
        return true
      }
      return super.dispatchKeyEvent(event)
    }
  }
}
