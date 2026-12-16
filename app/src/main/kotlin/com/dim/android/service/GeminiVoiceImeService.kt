package com.dim.android.service

import android.annotation.SuppressLint
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.inputmethodservice.InputMethodService
import android.os.Handler
import android.os.Looper
import android.util.TypedValue
import android.view.Gravity
import android.view.HapticFeedbackConstants
import android.view.KeyEvent
import android.view.MotionEvent
import android.view.View
import android.view.inputmethod.EditorInfo
import android.view.inputmethod.InputMethodManager
import android.widget.Button
import android.widget.ImageButton
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.TextView
import androidx.core.graphics.toColorInt
import com.dim.android.R
import com.dim.android.data.AppThemeMode
import com.dim.android.data.ContextToneMode
import com.dim.android.data.LanguagePreset
import com.dim.android.data.TranscriptionMode
import com.dim.android.security.ImeInputSecurity
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.launch

/**
 * Full AMOLED Black & Gold DIM Keyboard (QWERTY + Numbers/Symbols + Integrated Voice Bar).
 *
 * Automatically notifies ServiceBridge.setVoiceImeActive(true/false) so the floating mic bubble
 * hides while DIM Keyboard is visible and returns when you switch back to another keyboard.
 */
class GeminiVoiceImeService : InputMethodService() {
  private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
  private val repeatHandler = Handler(Looper.getMainLooper())
  private lateinit var coordinator: DictationCoordinator
  private var stateJob: Job? = null
  private var settingsJob: Job? = null

  private lateinit var rootLayout: LinearLayout
  private lateinit var captionContainer: LinearLayout
  private lateinit var captionView: LyricsCaptionView
  private lateinit var reviewHintLabel: TextView
  private lateinit var voiceControlsRow: LinearLayout
  private lateinit var keyboardContainer: LinearLayout
  private lateinit var providerChip: TextView
  private lateinit var langChip: TextView
  private lateinit var modeChip: TextView
  private lateinit var toneChip: TextView
  private lateinit var micBtn: ImageButton
  private lateinit var toolbarMicBtn: ImageButton
  private lateinit var leftBtn: ImageButton
  private lateinit var rightBtn: ImageButton
  private lateinit var spaceBtn: Button
  private lateinit var shiftBtn: Button
  private lateinit var modeSwitchBtn: Button
  private lateinit var switchImeBtn: ImageButton

  private val letterButtons = mutableListOf<Button>()

  private var blockedPasswordField = false
  private var currentIncognito = false
  private var isSymbolsLayer = false
  private var shiftState = ShiftState.OFF
  private var lastShiftTapMs = 0L
  private var isLightTheme = false
  private var activeLangLabel = "Auto"

  private enum class ShiftState { OFF, ONCE, LOCKED }

  private val backspaceRepeatRunnable =
    object : Runnable {
      override fun run() {
        performBackspace()
        repeatHandler.postDelayed(this, 60L)
      }
    }

  override fun onCreate() {
    super.onCreate()
    ServiceBridge.init(this)
    coordinator =
      DictationCoordinator(
        this,
        ServiceBridge.getSettingsStore(this),
        ServiceBridge.getHistoryRepository(this),
      )
  }

  private fun dp(v: Int): Int = (v * resources.displayMetrics.density).toInt()

  // Theme palette (AMOLED Black + Gold default, or Light Gold)
  private fun bgColor(): Int = (if (isLightTheme) "#F8F6F1" else "#000000").toColorInt()
  private fun keyBgHex(): String = if (isLightTheme) "#FFFFFF" else "#141414"
  private fun keyStrokeHex(): String = if (isLightTheme) "#E5DEC9" else "#262626"
  private fun fnKeyBgHex(): String = if (isLightTheme) "#EFE9D8" else "#1C1A14"
  private fun fnKeyStrokeHex(): String = if (isLightTheme) "#DDD2B4" else "#332B18"
  private fun chipBgHex(): String = if (isLightTheme) "#EFE9D8" else "#14120D"
  private fun chipStrokeHex(): String = if (isLightTheme) "#DFC78A" else "#3A2F15"
  private fun keyTextHex(): String = if (isLightTheme) "#181510" else "#F8FAFC"
  private fun mutedTextHex(): String = if (isLightTheme) "#5C513D" else "#C8B894"
  private fun goldHex(): String = "#F2B94B"
  private fun onGoldHex(): String = "#120E05"

  @SuppressLint("ClickableViewAccessibility", "SetTextI18n")
  override fun onCreateInputView(): View {
    val settingsStore = ServiceBridge.getSettingsStore(this)
    isLightTheme = settingsStore.settings.value.themeMode == AppThemeMode.LIGHT

    rootLayout =
      LinearLayout(this).apply {
        orientation = LinearLayout.VERTICAL
        gravity = Gravity.CENTER_HORIZONTAL
        setBackgroundColor(bgColor())
        setPadding(dp(6), dp(8), dp(6), dp(10))
        filterTouchesWhenObscured = true
      }

    // ── Top Toolbar (Quick Pills + One-Tap Voice Mic + Switch IME) ──
    val topBar =
      LinearLayout(this).apply {
        orientation = LinearLayout.HORIZONTAL
        gravity = Gravity.CENTER_VERTICAL
        setPadding(dp(2), 0, dp(2), dp(6))
        layoutParams =
          LinearLayout.LayoutParams(
            LinearLayout.LayoutParams.MATCH_PARENT,
            LinearLayout.LayoutParams.WRAP_CONTENT,
          )
      }

    providerChip =
      makeChip("Gemini") {
        val st = settingsStore.settings.value
        val configured = st.configuredProviders()
        if (configured.size > 1) {
          val idx = configured.indexOf(st.provider)
          val next = configured[(idx + 1) % configured.size]
          settingsStore.update { it.copy(provider = next) }
        }
      }

    langChip =
      makeChip("Auto") {
        val all = LanguagePreset.entries
        val cur = settingsStore.settings.value.languagePreset
        val next = all[(all.indexOf(cur) + 1) % all.size]
        settingsStore.update { it.copy(languagePreset = next) }
      }.apply {
        (layoutParams as LinearLayout.LayoutParams).marginStart = dp(5)
      }

    modeChip =
      makeChip("Smart") {
        val cur = settingsStore.settings.value.transcriptionMode
        val next =
          if (cur == TranscriptionMode.SMART) TranscriptionMode.VERBATIM
          else TranscriptionMode.SMART
        settingsStore.update { it.copy(transcriptionMode = next) }
      }.apply {
        (layoutParams as LinearLayout.LayoutParams).marginStart = dp(5)
      }

    toneChip =
      makeChip("Clean") {
        val all = ContextToneMode.entries
        val cur = settingsStore.settings.value.toneMode
        val next = all[(all.indexOf(cur) + 1) % all.size]
        settingsStore.update { it.copy(toneMode = next) }
      }.apply {
        (layoutParams as LinearLayout.LayoutParams).marginStart = dp(5)
      }

    val spacer =
      View(this).apply {
        layoutParams = LinearLayout.LayoutParams(0, 1, 1f)
      }

    toolbarMicBtn =
      ImageButton(this).apply {
        setImageResource(R.drawable.ic_mic)
        setColorFilter(onGoldHex().toColorInt())
        scaleType = ImageView.ScaleType.CENTER_INSIDE
        contentDescription = "Voice dictate"
        filterTouchesWhenObscured = true
        background = roundedRect(goldHex(), 18)
        setPadding(dp(8), dp(8), dp(8), dp(8))
        layoutParams =
          LinearLayout.LayoutParams(dp(36), dp(36)).apply {
            marginEnd = dp(6)
          }
        setOnClickListener {
          hapticTap(this)
          handleVoicePrimaryAction(settingsStore.settings.value.keyboardReviewBeforeInsert)
        }
      }

    switchImeBtn =
      ImageButton(this).apply {
        setImageResource(R.drawable.ic_language)
        setColorFilter(goldHex().toColorInt())
        scaleType = ImageView.ScaleType.CENTER_INSIDE
        contentDescription = "Switch keyboard"
        filterTouchesWhenObscured = true
        background = roundedRect(fnKeyBgHex(), 16, fnKeyStrokeHex())
        setPadding(dp(8), dp(8), dp(8), dp(8))
        layoutParams = LinearLayout.LayoutParams(dp(36), dp(36))
        setOnClickListener {
          hapticTap(this)
          val imm = getSystemService(INPUT_METHOD_SERVICE) as? InputMethodManager
          imm?.showInputMethodPicker()
        }
      }

    topBar.addView(providerChip)
    topBar.addView(langChip)
    topBar.addView(modeChip)
    topBar.addView(toneChip)
    topBar.addView(spacer)
    topBar.addView(toolbarMicBtn)
    topBar.addView(switchImeBtn)

    // ── Expandable Voice Caption & Review Drawer (visible while dictating/reviewing) ──
    captionContainer =
      LinearLayout(this).apply {
        orientation = LinearLayout.VERTICAL
        gravity = Gravity.CENTER_HORIZONTAL
        visibility = View.GONE
        setPadding(dp(4), dp(2), dp(4), dp(6))
        layoutParams =
          LinearLayout.LayoutParams(
            LinearLayout.LayoutParams.MATCH_PARENT,
            LinearLayout.LayoutParams.WRAP_CONTENT,
          )
      }

    captionView =
      LyricsCaptionView(
        context = this,
        heightDp = 76,
        textSizeSp = 14.5f,
        showCardBackground = true,
        centered = false,
      ).apply {
        (layoutParams as LinearLayout.LayoutParams).apply {
          topMargin = dp(2)
          bottomMargin = dp(4)
        }
        setPlainStatus("Tap mic to dictate with DIM")
      }

    reviewHintLabel =
      TextView(this).apply {
        setTextColor(goldHex().toColorInt())
        textSize = 11.5f
        gravity = Gravity.CENTER
        visibility = View.GONE
        setPadding(0, 0, 0, dp(4))
      }

    voiceControlsRow =
      LinearLayout(this).apply {
        orientation = LinearLayout.HORIZONTAL
        gravity = Gravity.CENTER
        setPadding(0, dp(2), 0, dp(4))
      }

    leftBtn =
      makeCircleBtn(R.drawable.ic_mic_off, "#1F1A10", 44, "Mute or Re-record") {
        hapticTap(leftBtn)
        when (coordinator.state.value.phase) {
          DictationPhase.LISTENING, DictationPhase.MUTED -> coordinator.toggleMute()
          DictationPhase.REVIEW -> {
            coordinator.discardReview()
            startDictation(settingsStore.settings.value.keyboardReviewBeforeInsert)
          }
          else -> Unit
        }
      }.apply { visibility = View.GONE }

    micBtn =
      makeCircleBtn(R.drawable.ic_mic, goldHex(), 56, "Dictate or Insert") {
        hapticTap(micBtn)
        handleVoicePrimaryAction(settingsStore.settings.value.keyboardReviewBeforeInsert)
      }.apply {
        setColorFilter(onGoldHex().toColorInt())
        layoutParams =
          LinearLayout.LayoutParams(dp(56), dp(56)).apply {
            marginStart = dp(14)
            marginEnd = dp(14)
          }
      }

    rightBtn =
      makeCircleBtn(R.drawable.ic_close, "#29221A", 44, "Cancel or Discard") {
        hapticTap(rightBtn)
        when (coordinator.state.value.phase) {
          DictationPhase.REVIEW -> coordinator.discardReview()
          else -> coordinator.cancel()
        }
      }.apply { visibility = View.GONE }

    voiceControlsRow.addView(leftBtn)
    voiceControlsRow.addView(micBtn)
    voiceControlsRow.addView(rightBtn)

    captionContainer.addView(captionView)
    captionContainer.addView(reviewHintLabel)
    captionContainer.addView(voiceControlsRow)

    // ── Full QWERTY + Numbers/Symbols Keyboard Container ──
    keyboardContainer =
      LinearLayout(this).apply {
        orientation = LinearLayout.VERTICAL
        gravity = Gravity.CENTER_HORIZONTAL
        layoutParams =
          LinearLayout.LayoutParams(
            LinearLayout.LayoutParams.MATCH_PARENT,
            LinearLayout.LayoutParams.WRAP_CONTENT,
          )
      }
    rebuildKeyboardRows()

    rootLayout.addView(topBar)
    rootLayout.addView(captionContainer)
    rootLayout.addView(keyboardContainer)

    settingsJob?.cancel()
    settingsJob =
      scope.launch {
        settingsStore.settings.collectLatest { st ->
          val nextLight = st.themeMode == AppThemeMode.LIGHT
          if (nextLight != isLightTheme) {
            isLightTheme = nextLight
            applyThemeRefresh()
          }
          providerChip.text = st.provider.shortLabel
          activeLangLabel =
            when (st.languagePreset) {
              LanguagePreset.AUTO -> "Auto"
              LanguagePreset.ENGLISH_BANGLA -> "EN+BN"
              LanguagePreset.BANGLISH -> "Banglish"
              LanguagePreset.BANGLA_ONLY -> "Bangla"
              LanguagePreset.ENGLISH_ONLY -> "English"
            }
          langChip.text = activeLangLabel
          if (::spaceBtn.isInitialized) {
            spaceBtn.text = "DIM · $activeLangLabel"
          }
          modeChip.text =
            if (st.transcriptionMode == TranscriptionMode.SMART) "Smart"
            else "Verbatim"
          toneChip.text = st.toneMode.shortLabel
          toneChip.setTextColor(
            (if (st.toneMode == ContextToneMode.CLEAN) mutedTextHex() else goldHex()).toColorInt(),
          )
        }
      }

    stateJob?.cancel()
    stateJob =
      scope.launch {
        coordinator.state.collectLatest { st ->
          when (st.phase) {
            DictationPhase.IDLE -> {
              captionContainer.visibility = if (blockedPasswordField) View.VISIBLE else View.GONE
              if (blockedPasswordField) {
                captionView.setPlainStatus("Password field blocked for security", "#FCA5A5")
              } else {
                val providerLabel = settingsStore.settings.value.provider.shortLabel
                val defaultPrompt =
                  if (currentIncognito) "Incognito (no history) • Tap mic ($providerLabel)"
                  else "Tap mic to dictate ($providerLabel)"
                captionView.setPlainStatus(
                  st.statusMessage.ifBlank { defaultPrompt },
                  keyTextHex(),
                )
              }
              reviewHintLabel.visibility = View.GONE
              micBtn.setImageResource(R.drawable.ic_mic)
              micBtn.setColorFilter(onGoldHex().toColorInt())
              micBtn.isEnabled = !blockedPasswordField
              micBtn.alpha = if (blockedPasswordField) 0.42f else 1.0f
              toolbarMicBtn.isEnabled = !blockedPasswordField
              toolbarMicBtn.alpha = if (blockedPasswordField) 0.42f else 1.0f
              toolbarMicBtn.setImageResource(R.drawable.ic_mic)
              toolbarMicBtn.setColorFilter(onGoldHex().toColorInt())
              (toolbarMicBtn.background as? GradientDrawable)?.setColor(
                (if (blockedPasswordField) "#475569" else goldHex()).toColorInt(),
              )
              (micBtn.background as? GradientDrawable)?.setColor(
                (if (blockedPasswordField) "#475569" else goldHex()).toColorInt(),
              )
              leftBtn.visibility = View.GONE
              rightBtn.visibility = View.GONE
            }
            DictationPhase.LISTENING -> {
              captionContainer.visibility = View.VISIBLE
              if (st.liveCaption.isNotBlank()) {
                captionView.setLiveLyrics(st.liveCaption)
              } else {
                captionView.setPlainStatus(st.statusMessage.ifBlank { "Listening..." }, goldHex())
              }
              reviewHintLabel.visibility = View.GONE
              val reviewOn = settingsStore.settings.value.keyboardReviewBeforeInsert
              val activeColor = if (reviewOn) "#EF4444" else "#16A34A"
              val activeIcon = if (reviewOn) R.drawable.ic_stop else R.drawable.ic_check
              micBtn.setImageResource(activeIcon)
              micBtn.setColorFilter("#FFFFFF".toColorInt())
              (micBtn.background as? GradientDrawable)?.setColor(activeColor.toColorInt())
              toolbarMicBtn.setImageResource(activeIcon)
              toolbarMicBtn.setColorFilter("#FFFFFF".toColorInt())
              (toolbarMicBtn.background as? GradientDrawable)?.setColor(activeColor.toColorInt())
              leftBtn.setImageResource(R.drawable.ic_mic)
              (leftBtn.background as? GradientDrawable)?.setColor("#1F1A10".toColorInt())
              leftBtn.visibility = View.VISIBLE
              rightBtn.visibility = View.VISIBLE
            }
            DictationPhase.MUTED -> {
              captionContainer.visibility = View.VISIBLE
              if (st.liveCaption.isNotBlank()) {
                captionView.setLiveLyrics(st.liveCaption)
              } else {
                captionView.setPlainStatus("Muted", "#FDE68A")
              }
              reviewHintLabel.visibility = View.GONE
              val reviewOn = settingsStore.settings.value.keyboardReviewBeforeInsert
              micBtn.setImageResource(if (reviewOn) R.drawable.ic_stop else R.drawable.ic_check)
              micBtn.setColorFilter("#FFFFFF".toColorInt())
              (micBtn.background as? GradientDrawable)?.setColor(
                (if (reviewOn) "#EF4444" else "#16A34A").toColorInt(),
              )
              leftBtn.setImageResource(R.drawable.ic_mic_off)
              (leftBtn.background as? GradientDrawable)?.setColor("#B45309".toColorInt())
              leftBtn.visibility = View.VISIBLE
              rightBtn.visibility = View.VISIBLE
            }
            DictationPhase.FINALIZING -> {
              captionContainer.visibility = View.VISIBLE
              captionView.setPlainStatus(st.statusMessage.ifBlank { "Finalizing..." }, goldHex())
              reviewHintLabel.visibility = View.GONE
              leftBtn.visibility = View.GONE
              rightBtn.visibility = View.GONE
            }
            DictationPhase.REVIEW -> {
              captionContainer.visibility = View.VISIBLE
              captionView.setReviewTranscript(st.reviewText)
              reviewHintLabel.text = st.statusMessage
              reviewHintLabel.visibility = View.VISIBLE
              micBtn.setImageResource(R.drawable.ic_check)
              micBtn.setColorFilter("#FFFFFF".toColorInt())
              (micBtn.background as? GradientDrawable)?.setColor("#16A34A".toColorInt())
              toolbarMicBtn.setImageResource(R.drawable.ic_check)
              toolbarMicBtn.setColorFilter("#FFFFFF".toColorInt())
              (toolbarMicBtn.background as? GradientDrawable)?.setColor("#16A34A".toColorInt())
              leftBtn.setImageResource(R.drawable.ic_mic)
              (leftBtn.background as? GradientDrawable)?.setColor("#1F1A10".toColorInt())
              leftBtn.visibility = View.VISIBLE
              rightBtn.visibility = View.VISIBLE
            }
            DictationPhase.ERROR -> {
              captionContainer.visibility = View.VISIBLE
              captionView.setPlainStatus(st.statusMessage.ifBlank { "Error" }, "#FCA5A5")
              reviewHintLabel.visibility = View.GONE
              micBtn.setImageResource(R.drawable.ic_mic)
              micBtn.setColorFilter("#FFFFFF".toColorInt())
              (micBtn.background as? GradientDrawable)?.setColor("#DC2626".toColorInt())
              toolbarMicBtn.setImageResource(R.drawable.ic_mic)
              toolbarMicBtn.setColorFilter("#FFFFFF".toColorInt())
              (toolbarMicBtn.background as? GradientDrawable)?.setColor("#DC2626".toColorInt())
              leftBtn.visibility = View.GONE
              rightBtn.visibility = View.GONE
            }
          }
        }
      }

    evaluateEditorSecurity(currentInputEditorInfo)
    return rootLayout
  }

  private fun applyThemeRefresh() {
    if (!::rootLayout.isInitialized) return
    rootLayout.setBackgroundColor(bgColor())
    listOf(providerChip, langChip, modeChip, toneChip).forEach { chip ->
      chip.background = roundedRect(chipBgHex(), 16, chipStrokeHex())
      chip.setTextColor(mutedTextHex().toColorInt())
    }
    switchImeBtn.background = roundedRect(fnKeyBgHex(), 16, fnKeyStrokeHex())
    rebuildKeyboardRows()
  }

  private fun handleVoicePrimaryAction(reviewBeforeInsert: Boolean) {
    when (coordinator.state.value.phase) {
      DictationPhase.LISTENING, DictationPhase.MUTED -> coordinator.finishAndDeliver()
      DictationPhase.REVIEW -> coordinator.commitReview()
      else -> startDictation(reviewBeforeInsert)
    }
  }

  @SuppressLint("ClickableViewAccessibility")
  private fun rebuildKeyboardRows() {
    keyboardContainer.removeAllViews()
    letterButtons.clear()

    val row1Keys =
      if (isSymbolsLayer) listOf("1", "2", "3", "4", "5", "6", "7", "8", "9", "0")
      else listOf("q", "w", "e", "r", "t", "y", "u", "i", "o", "p")
    val row2Keys =
      if (isSymbolsLayer) listOf("@", "#", "$", "%", "&", "-", "+", "(", ")")
      else listOf("a", "s", "d", "f", "g", "h", "j", "k", "l")
    val row3Keys =
      if (isSymbolsLayer) listOf("=", "/", ":", ";", "\"", "'", "!", "?")
      else listOf("z", "x", "c", "v", "b", "n", "m")

    // Row 1
    keyboardContainer.addView(buildCharRow(row1Keys, horizontalInsetDp = 0))

    // Row 2 (centered slightly inset)
    keyboardContainer.addView(buildCharRow(row2Keys, horizontalInsetDp = 14))

    // Row 3 (Shift / Sym + Keys + Backspace)
    val row3 =
      LinearLayout(this).apply {
        orientation = LinearLayout.HORIZONTAL
        gravity = Gravity.CENTER_VERTICAL
        layoutParams =
          LinearLayout.LayoutParams(
            LinearLayout.LayoutParams.MATCH_PARENT,
            LinearLayout.LayoutParams.WRAP_CONTENT,
          ).apply {
            topMargin = dp(5)
          }
      }

    if (!isSymbolsLayer) {
      shiftBtn =
        Button(this).apply {
          text = if (shiftState == ShiftState.LOCKED) "⇪" else "⇧"
          isAllCaps = false
          setTextSize(TypedValue.COMPLEX_UNIT_SP, 17f)
          setPadding(0, 0, 0, 0)
          filterTouchesWhenObscured = true
          layoutParams =
            LinearLayout.LayoutParams(0, dp(44), 1.45f).apply {
              marginEnd = dp(3)
            }
          setOnClickListener {
            hapticTap(this)
            val now = System.currentTimeMillis()
            shiftState =
              when {
                shiftState == ShiftState.LOCKED -> ShiftState.OFF
                shiftState == ShiftState.ONCE && (now - lastShiftTapMs) < 420L -> ShiftState.LOCKED
                shiftState == ShiftState.ONCE -> ShiftState.OFF
                else -> ShiftState.ONCE
              }
            lastShiftTapMs = now
            refreshShiftUi()
          }
        }
      row3.addView(shiftBtn)
    }

    row3Keys.forEach { ch ->
      row3.addView(makeKeyCap(ch, weight = 1f))
    }

    val backspaceBtn =
      ImageButton(this).apply {
        setImageResource(R.drawable.ic_backspace)
        setColorFilter(goldHex().toColorInt())
        scaleType = ImageView.ScaleType.CENTER_INSIDE
        contentDescription = "Backspace"
        filterTouchesWhenObscured = true
        background = roundedRect(fnKeyBgHex(), 9, fnKeyStrokeHex())
        setPadding(dp(8), dp(8), dp(8), dp(8))
        layoutParams =
          LinearLayout.LayoutParams(0, dp(44), 1.45f).apply {
            marginStart = dp(3)
          }
        setOnTouchListener { v, event ->
          when (event.actionMasked) {
            MotionEvent.ACTION_DOWN -> {
              v.isPressed = true
              hapticTap(v)
              performBackspace()
              repeatHandler.removeCallbacks(backspaceRepeatRunnable)
              repeatHandler.postDelayed(backspaceRepeatRunnable, 340L)
              true
            }
            MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> {
              v.isPressed = false
              repeatHandler.removeCallbacks(backspaceRepeatRunnable)
              true
            }
            else -> false
          }
        }
      }
    row3.addView(backspaceBtn)
    keyboardContainer.addView(row3)

    // Row 4 (?123 / ABC, comma, Spacebar, period, Gold Enter)
    val row4 =
      LinearLayout(this).apply {
        orientation = LinearLayout.HORIZONTAL
        gravity = Gravity.CENTER_VERTICAL
        layoutParams =
          LinearLayout.LayoutParams(
            LinearLayout.LayoutParams.MATCH_PARENT,
            LinearLayout.LayoutParams.WRAP_CONTENT,
          ).apply {
            topMargin = dp(5)
          }
      }

    modeSwitchBtn =
      Button(this).apply {
        text = if (isSymbolsLayer) "ABC" else "?123"
        isAllCaps = false
        setTextColor(goldHex().toColorInt())
        setTypeface(typeface, Typeface.BOLD)
        setTextSize(TypedValue.COMPLEX_UNIT_SP, 13f)
        background = roundedRect(fnKeyBgHex(), 9, fnKeyStrokeHex())
        setPadding(0, 0, 0, 0)
        filterTouchesWhenObscured = true
        layoutParams =
          LinearLayout.LayoutParams(0, dp(44), 1.55f).apply {
            marginEnd = dp(3)
          }
        setOnClickListener {
          hapticTap(this)
          isSymbolsLayer = !isSymbolsLayer
          rebuildKeyboardRows()
        }
      }

    val commaBtn = makeKeyCap(",", weight = 0.9f, isFn = true)
    spaceBtn =
      Button(this).apply {
        text = "DIM · $activeLangLabel"
        isAllCaps = false
        setTextColor(mutedTextHex().toColorInt())
        setTextSize(TypedValue.COMPLEX_UNIT_SP, 12.5f)
        background = roundedRect(keyBgHex(), 9, keyStrokeHex())
        setPadding(0, 0, 0, 0)
        filterTouchesWhenObscured = true
        layoutParams =
          LinearLayout.LayoutParams(0, dp(44), 4.2f).apply {
            marginStart = dp(2)
            marginEnd = dp(2)
          }
        setOnClickListener {
          hapticTap(this)
          commitKeyText(" ")
        }
      }
    val periodBtn = makeKeyCap(".", weight = 0.9f, isFn = true)

    val enterBtn =
      ImageButton(this).apply {
        setImageResource(R.drawable.ic_keyboard_return)
        setColorFilter(onGoldHex().toColorInt())
        scaleType = ImageView.ScaleType.CENTER_INSIDE
        contentDescription = "Enter or Send"
        filterTouchesWhenObscured = true
        background = roundedRect(goldHex(), 10)
        setPadding(dp(10), dp(10), dp(10), dp(10))
        layoutParams =
          LinearLayout.LayoutParams(0, dp(44), 1.65f).apply {
            marginStart = dp(3)
          }
        setOnClickListener {
          hapticTap(this)
          performEnterOrAction()
        }
      }

    row4.addView(modeSwitchBtn)
    row4.addView(commaBtn)
    row4.addView(spaceBtn)
    row4.addView(periodBtn)
    row4.addView(enterBtn)
    keyboardContainer.addView(row4)

    if (!isSymbolsLayer) {
      refreshShiftUi()
    }
  }

  private fun buildCharRow(keys: List<String>, horizontalInsetDp: Int): LinearLayout {
    val row =
      LinearLayout(this).apply {
        orientation = LinearLayout.HORIZONTAL
        gravity = Gravity.CENTER_VERTICAL
        if (horizontalInsetDp > 0) {
          setPadding(dp(horizontalInsetDp), 0, dp(horizontalInsetDp), 0)
        }
        layoutParams =
          LinearLayout.LayoutParams(
            LinearLayout.LayoutParams.MATCH_PARENT,
            LinearLayout.LayoutParams.WRAP_CONTENT,
          ).apply {
            topMargin = dp(5)
          }
      }
    keys.forEach { ch ->
      row.addView(makeKeyCap(ch, weight = 1f))
    }
    return row
  }

  private fun makeKeyCap(label: String, weight: Float, isFn: Boolean = false): Button {
    val isAlpha = label.length == 1 && label[0].isLetter()
    val btn =
      Button(this).apply {
        text = if (isAlpha && shiftState != ShiftState.OFF) label.uppercase() else label
        isAllCaps = false
        setTextColor(keyTextHex().toColorInt())
        setTextSize(TypedValue.COMPLEX_UNIT_SP, if (isFn) 16f else 17.5f)
        background =
          if (isFn) roundedRect(fnKeyBgHex(), 9, fnKeyStrokeHex())
          else roundedRect(keyBgHex(), 9, keyStrokeHex())
        filterTouchesWhenObscured = true
        setPadding(0, 0, 0, 0)
        minimumWidth = 0
        minWidth = 0
        layoutParams =
          LinearLayout.LayoutParams(0, dp(44), weight).apply {
            marginStart = dp(2)
            marginEnd = dp(2)
          }
        setOnClickListener {
          hapticTap(this)
          val out =
            if (isAlpha && shiftState != ShiftState.OFF) label.uppercase()
            else label
          commitKeyText(out)
          if (isAlpha && shiftState == ShiftState.ONCE) {
            shiftState = ShiftState.OFF
            refreshShiftUi()
          }
        }
      }
    if (isAlpha) {
      btn.tag = label
      letterButtons.add(btn)
    }
    return btn
  }

  private fun refreshShiftUi() {
    if (!::shiftBtn.isInitialized) return
    val active = shiftState != ShiftState.OFF
    shiftBtn.text = if (shiftState == ShiftState.LOCKED) "⇪" else "⇧"
    shiftBtn.background =
      if (active) roundedRect(goldHex(), 9)
      else roundedRect(fnKeyBgHex(), 9, fnKeyStrokeHex())
    shiftBtn.setTextColor((if (active) onGoldHex() else goldHex()).toColorInt())
    letterButtons.forEach { btn ->
      val base = (btn.tag as? String) ?: return@forEach
      btn.text = if (active) base.uppercase() else base.lowercase()
    }
  }

  private fun hapticTap(view: View) {
    if (ServiceBridge.getSettingsStore(this).settings.value.hapticFeedback) {
      view.performHapticFeedback(HapticFeedbackConstants.KEYBOARD_TAP)
    }
  }

  private fun evaluateEditorSecurity(info: EditorInfo?) {
    blockedPasswordField = ImeInputSecurity.isPasswordInput(info)
    currentIncognito = ImeInputSecurity.isNoPersonalizedLearning(info)
    if (blockedPasswordField && ::coordinator.isInitialized) {
      coordinator.cancel()
    }
    if (!::micBtn.isInitialized || !::captionView.isInitialized) return
    val phase = coordinator.state.value.phase
    if (blockedPasswordField) {
      captionContainer.visibility = View.VISIBLE
      micBtn.isEnabled = false
      micBtn.alpha = 0.42f
      toolbarMicBtn.isEnabled = false
      toolbarMicBtn.alpha = 0.42f
      (micBtn.background as? GradientDrawable)?.setColor("#475569".toColorInt())
      (toolbarMicBtn.background as? GradientDrawable)?.setColor("#475569".toColorInt())
      captionView.setPlainStatus("Password field blocked for security", "#FCA5A5")
    } else if (phase == DictationPhase.IDLE) {
      captionContainer.visibility = View.GONE
      micBtn.isEnabled = true
      micBtn.alpha = 1.0f
      toolbarMicBtn.isEnabled = true
      toolbarMicBtn.alpha = 1.0f
      (micBtn.background as? GradientDrawable)?.setColor(goldHex().toColorInt())
      (toolbarMicBtn.background as? GradientDrawable)?.setColor(goldHex().toColorInt())
    }
  }

  private fun startDictation(reviewBeforeDeliver: Boolean) {
    val info = currentInputEditorInfo
    if (ImeInputSecurity.isPasswordInput(info)) {
      evaluateEditorSecurity(info)
      return
    }
    val incognito = ImeInputSecurity.isNoPersonalizedLearning(info)
    coordinator.start(
      reviewBeforeDeliver = reviewBeforeDeliver,
      skipHistory = incognito,
      shouldSaveHistory = { !ImeInputSecurity.isPasswordInput(currentInputEditorInfo) && !incognito },
    ) { text ->
      currentInputConnection?.commitText(text, 1)
    }
  }

  private fun commitKeyText(text: String) {
    currentInputConnection?.commitText(text, 1)
  }

  private fun performBackspace() {
    val ic = currentInputConnection ?: return
    val selected = ic.getSelectedText(0)
    if (!selected.isNullOrEmpty()) {
      ic.commitText("", 1)
      return
    }
    ic.deleteSurroundingText(1, 0)
  }

  private fun performEnterOrAction() {
    val ic = currentInputConnection ?: return
    val actionId = currentInputEditorInfo?.imeOptions?.and(EditorInfo.IME_MASK_ACTION) ?: 0
    if (
      actionId == EditorInfo.IME_ACTION_SEND ||
        actionId == EditorInfo.IME_ACTION_SEARCH ||
        actionId == EditorInfo.IME_ACTION_GO ||
        actionId == EditorInfo.IME_ACTION_DONE
    ) {
      ic.performEditorAction(actionId)
    } else {
      ic.sendKeyEvent(KeyEvent(KeyEvent.ACTION_DOWN, KeyEvent.KEYCODE_ENTER))
      ic.sendKeyEvent(KeyEvent(KeyEvent.ACTION_UP, KeyEvent.KEYCODE_ENTER))
    }
  }

  private fun roundedRect(hex: String, radiusDp: Int, strokeHex: String? = null): GradientDrawable =
    GradientDrawable().apply {
      shape = GradientDrawable.RECTANGLE
      cornerRadius = dp(radiusDp).toFloat()
      setColor(hex.toColorInt())
      if (strokeHex != null) {
        setStroke(dp(1), strokeHex.toColorInt())
      }
    }

  private fun makeChip(label: String, onClick: () -> Unit): TextView {
    return TextView(this).apply {
      text = label
      setTextColor(mutedTextHex().toColorInt())
      textSize = 11.5f
      background = roundedRect(chipBgHex(), 14, chipStrokeHex())
      setPadding(dp(9), dp(5), dp(9), dp(5))
      filterTouchesWhenObscured = true
      layoutParams =
        LinearLayout.LayoutParams(
          LinearLayout.LayoutParams.WRAP_CONTENT,
          LinearLayout.LayoutParams.WRAP_CONTENT,
        )
      setOnClickListener {
        hapticTap(this)
        onClick()
      }
    }
  }

  private fun makeCircleBtn(
    iconRes: Int,
    bgHex: String,
    sizeDp: Int,
    desc: String,
    onClick: () -> Unit,
  ): ImageButton {
    return ImageButton(this).apply {
      setImageResource(iconRes)
      scaleType = ImageView.ScaleType.CENTER_INSIDE
      contentDescription = desc
      filterTouchesWhenObscured = true
      background =
        GradientDrawable().apply {
          shape = GradientDrawable.OVAL
          setColor(bgHex.toColorInt())
        }
      setPadding(dp(12), dp(12), dp(12), dp(12))
      layoutParams = LinearLayout.LayoutParams(dp(sizeDp), dp(sizeDp))
      setOnClickListener { onClick() }
    }
  }

  override fun onWindowShown() {
    super.onWindowShown()
    ServiceBridge.setVoiceImeActive(true)
  }

  override fun onWindowHidden() {
    ServiceBridge.setVoiceImeActive(false)
    super.onWindowHidden()
  }

  override fun onStartInputView(info: EditorInfo?, restarting: Boolean) {
    super.onStartInputView(info, restarting)
    ServiceBridge.setVoiceImeActive(true)
    evaluateEditorSecurity(info)
  }

  override fun onFinishInputView(finishingInput: Boolean) {
    ServiceBridge.setVoiceImeActive(false)
    super.onFinishInputView(finishingInput)
  }

  override fun onDestroy() {
    ServiceBridge.setVoiceImeActive(false)
    repeatHandler.removeCallbacksAndMessages(null)
    coordinator.cancel()
    stateJob?.cancel()
    settingsJob?.cancel()
    scope.cancel()
    super.onDestroy()
  }
}
