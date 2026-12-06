package com.dim.android.service

import android.annotation.SuppressLint
import android.graphics.drawable.GradientDrawable
import android.inputmethodservice.InputMethodService
import android.os.Handler
import android.os.Looper
import android.view.Gravity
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
 * Full-featured Voice IME keyboard with:
 * - Spotify-lyrics-style live scrolling captions
 * - Post-dictation scrollable Review state before inserting (configurable)
 * - Quick provider/language/mode/tone pills, tap-and-hold Backspace, punctuation, Space, and Enter.
 */
class GeminiVoiceImeService : InputMethodService() {
  private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
  private val repeatHandler = Handler(Looper.getMainLooper())
  private lateinit var coordinator: DictationCoordinator
  private var stateJob: Job? = null
  private var settingsJob: Job? = null

  private lateinit var captionView: LyricsCaptionView
  private lateinit var reviewHintLabel: TextView
  private lateinit var providerChip: TextView
  private lateinit var langChip: TextView
  private lateinit var modeChip: TextView
  private lateinit var toneChip: TextView
  private lateinit var micBtn: ImageButton
  private lateinit var leftBtn: ImageButton
  private lateinit var rightBtn: ImageButton
  private var blockedPasswordField = false
  private var currentIncognito = false

  private val backspaceRepeatRunnable =
    object : Runnable {
      override fun run() {
        performBackspace()
        repeatHandler.postDelayed(this, 65L)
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

  @SuppressLint("ClickableViewAccessibility", "SetTextI18n")
  override fun onCreateInputView(): View {
    val settingsStore = ServiceBridge.getSettingsStore(this)

    val root =
      LinearLayout(this).apply {
        orientation = LinearLayout.VERTICAL
        gravity = Gravity.CENTER_HORIZONTAL
        setBackgroundColor("#0B1120".toColorInt())
        setPadding(dp(12), dp(10), dp(12), dp(14))
        filterTouchesWhenObscured = true
      }

    val topBar =
      LinearLayout(this).apply {
        orientation = LinearLayout.HORIZONTAL
        gravity = Gravity.CENTER_VERTICAL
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
        (layoutParams as LinearLayout.LayoutParams).marginStart = dp(6)
      }

    modeChip =
      makeChip("Smart") {
        val cur = settingsStore.settings.value.transcriptionMode
        val next =
          if (cur == TranscriptionMode.SMART) TranscriptionMode.VERBATIM
          else TranscriptionMode.SMART
        settingsStore.update { it.copy(transcriptionMode = next) }
      }.apply {
        (layoutParams as LinearLayout.LayoutParams).marginStart = dp(6)
      }

    toneChip =
      makeChip("Clean") {
        val all = ContextToneMode.entries
        val cur = settingsStore.settings.value.toneMode
        val next = all[(all.indexOf(cur) + 1) % all.size]
        settingsStore.update { it.copy(toneMode = next) }
      }.apply {
        (layoutParams as LinearLayout.LayoutParams).marginStart = dp(6)
      }

    val spacer =
      View(this).apply {
        layoutParams = LinearLayout.LayoutParams(0, 1, 1f)
      }

    val switchImeBtn =
      ImageButton(this).apply {
        setImageResource(R.drawable.ic_language)
        scaleType = ImageView.ScaleType.CENTER_INSIDE
        contentDescription = "Switch keyboard"
        filterTouchesWhenObscured = true
        background = roundedRect("#1E293B", 16)
        setPadding(dp(8), dp(8), dp(8), dp(8))
        layoutParams = LinearLayout.LayoutParams(dp(36), dp(36))
        setOnClickListener {
          val imm = getSystemService(INPUT_METHOD_SERVICE) as? InputMethodManager
          imm?.showInputMethodPicker()
        }
      }

    topBar.addView(providerChip)
    topBar.addView(langChip)
    topBar.addView(modeChip)
    topBar.addView(toneChip)
    topBar.addView(spacer)
    topBar.addView(switchImeBtn)

    captionView =
      LyricsCaptionView(
        context = this,
        heightDp = 92,
        textSizeSp = 15f,
        showCardBackground = true,
        centered = false,
      ).apply {
        (layoutParams as LinearLayout.LayoutParams).apply {
          topMargin = dp(8)
          bottomMargin = dp(4)
        }
        setPlainStatus("Tap mic to dictate with DIM Live")
      }

    reviewHintLabel =
      TextView(this).apply {
        setTextColor("#38BDF8".toColorInt())
        textSize = 11.5f
        gravity = Gravity.CENTER
        visibility = View.GONE
        setPadding(0, 0, 0, dp(4))
      }

    val controls =
      LinearLayout(this).apply {
        orientation = LinearLayout.HORIZONTAL
        gravity = Gravity.CENTER
        setPadding(0, dp(2), 0, dp(10))
      }

    leftBtn =
      makeCircleBtn(R.drawable.ic_mic_off, "#1E293B", 48, "Mute or Re-record") {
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
      makeCircleBtn(R.drawable.ic_mic, "#0284C7", 64, "Dictate or Insert") {
        when (coordinator.state.value.phase) {
          DictationPhase.LISTENING, DictationPhase.MUTED -> coordinator.finishAndDeliver()
          DictationPhase.REVIEW -> coordinator.commitReview()
          else -> startDictation(settingsStore.settings.value.keyboardReviewBeforeInsert)
        }
      }.apply {
        layoutParams =
          LinearLayout.LayoutParams(dp(64), dp(64)).apply {
            marginStart = dp(16)
            marginEnd = dp(16)
          }
      }

    rightBtn =
      makeCircleBtn(R.drawable.ic_close, "#334155", 48, "Cancel or Discard") {
        when (coordinator.state.value.phase) {
          DictationPhase.REVIEW -> coordinator.discardReview()
          else -> coordinator.cancel()
        }
      }.apply { visibility = View.GONE }

    controls.addView(leftBtn)
    controls.addView(micBtn)
    controls.addView(rightBtn)

    val editRow =
      LinearLayout(this).apply {
        orientation = LinearLayout.HORIZONTAL
        gravity = Gravity.CENTER_VERTICAL
        layoutParams =
          LinearLayout.LayoutParams(
            LinearLayout.LayoutParams.MATCH_PARENT,
            LinearLayout.LayoutParams.WRAP_CONTENT,
          )
      }

    val commaBtn = makeKeyButton(",") { commitKeyText(", ") }
    val periodBtn = makeKeyButton(".") { commitKeyText(". ") }
    val questionBtn = makeKeyButton("?") { commitKeyText("? ") }
    val spaceBtn =
      Button(this).apply {
        text = "Space"
        isAllCaps = false
        setTextColor("#E2E8F0".toColorInt())
        textSize = 13f
        background = roundedRect("#1E293B", 10)
        filterTouchesWhenObscured = true
        layoutParams =
          LinearLayout.LayoutParams(0, dp(42), 1f).apply {
            marginStart = dp(4)
            marginEnd = dp(4)
          }
        setOnClickListener { commitKeyText(" ") }
      }

    val backspaceBtn =
      ImageButton(this).apply {
        setImageResource(R.drawable.ic_backspace)
        scaleType = ImageView.ScaleType.CENTER_INSIDE
        contentDescription = "Backspace"
        filterTouchesWhenObscured = true
        background = roundedRect("#334155", 10)
        setPadding(dp(10), dp(10), dp(10), dp(10))
        layoutParams =
          LinearLayout.LayoutParams(dp(54), dp(42)).apply {
            marginEnd = dp(4)
          }
        setOnTouchListener { v, event ->
          when (event.actionMasked) {
            MotionEvent.ACTION_DOWN -> {
              v.isPressed = true
              performBackspace()
              repeatHandler.removeCallbacks(backspaceRepeatRunnable)
              repeatHandler.postDelayed(backspaceRepeatRunnable, 360L)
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

    val enterBtn =
      ImageButton(this).apply {
        setImageResource(R.drawable.ic_keyboard_return)
        scaleType = ImageView.ScaleType.CENTER_INSIDE
        contentDescription = "Enter or Send"
        filterTouchesWhenObscured = true
        background = roundedRect("#0369A1", 10)
        setPadding(dp(10), dp(10), dp(10), dp(10))
        layoutParams = LinearLayout.LayoutParams(dp(54), dp(42))
        setOnClickListener { performEnterOrAction() }
      }

    editRow.addView(commaBtn)
    editRow.addView(periodBtn)
    editRow.addView(questionBtn)
    editRow.addView(spaceBtn)
    editRow.addView(backspaceBtn)
    editRow.addView(enterBtn)

    root.addView(topBar)
    root.addView(captionView)
    root.addView(reviewHintLabel)
    root.addView(controls)
    root.addView(editRow)

    settingsJob?.cancel()
    settingsJob =
      scope.launch {
        settingsStore.settings.collectLatest { st ->
          providerChip.text = st.provider.shortLabel
          langChip.text =
            when (st.languagePreset) {
              LanguagePreset.AUTO -> "Auto"
              LanguagePreset.ENGLISH_BANGLA -> "EN+BN"
              LanguagePreset.BANGLA_ONLY -> "Bangla"
              LanguagePreset.ENGLISH_ONLY -> "English"
            }
          modeChip.text =
            if (st.transcriptionMode == TranscriptionMode.SMART) "Smart"
            else "Verbatim"
          toneChip.text = st.toneMode.shortLabel
          toneChip.setTextColor(
            (if (st.toneMode == ContextToneMode.CLEAN) "#BAE6FD" else "#FFD166").toColorInt(),
          )
        }
      }

    stateJob?.cancel()
    stateJob =
      scope.launch {
        coordinator.state.collectLatest { st ->
          when (st.phase) {
            DictationPhase.IDLE -> {
              if (blockedPasswordField) {
                captionView.setPlainStatus("Password field blocked for security", "#FCA5A5")
              } else {
                val providerLabel = settingsStore.settings.value.provider.shortLabel
                val defaultPrompt =
                  if (currentIncognito) "Incognito (no history) • Tap mic ($providerLabel)"
                  else "Tap mic to dictate ($providerLabel)"
                captionView.setPlainStatus(
                  st.statusMessage.ifBlank { defaultPrompt },
                  "#E2E8F0",
                )
              }
              reviewHintLabel.visibility = View.GONE
              micBtn.setImageResource(R.drawable.ic_mic)
              micBtn.isEnabled = !blockedPasswordField
              micBtn.alpha = if (blockedPasswordField) 0.42f else 1.0f
              (micBtn.background as? GradientDrawable)?.setColor(
                (if (blockedPasswordField) "#475569" else "#0284C7").toColorInt(),
              )
              leftBtn.visibility = View.GONE
              rightBtn.visibility = View.GONE
            }
            DictationPhase.LISTENING -> {
              if (st.liveCaption.isNotBlank()) {
                captionView.setLiveLyrics(st.liveCaption)
              } else {
                captionView.setPlainStatus(st.statusMessage.ifBlank { "Listening..." }, "#BAE6FD")
              }
              reviewHintLabel.visibility = View.GONE
              val reviewOn = settingsStore.settings.value.keyboardReviewBeforeInsert
              micBtn.setImageResource(if (reviewOn) R.drawable.ic_stop else R.drawable.ic_check)
              (micBtn.background as? GradientDrawable)?.setColor(
                (if (reviewOn) "#EF4444" else "#16A34A").toColorInt(),
              )
              leftBtn.setImageResource(R.drawable.ic_mic)
              (leftBtn.background as? GradientDrawable)?.setColor("#1E293B".toColorInt())
              leftBtn.visibility = View.VISIBLE
              rightBtn.visibility = View.VISIBLE
            }
            DictationPhase.MUTED -> {
              if (st.liveCaption.isNotBlank()) {
                captionView.setLiveLyrics(st.liveCaption)
              } else {
                captionView.setPlainStatus("Muted", "#FDE68A")
              }
              reviewHintLabel.visibility = View.GONE
              val reviewOn = settingsStore.settings.value.keyboardReviewBeforeInsert
              micBtn.setImageResource(if (reviewOn) R.drawable.ic_stop else R.drawable.ic_check)
              (micBtn.background as? GradientDrawable)?.setColor(
                (if (reviewOn) "#EF4444" else "#16A34A").toColorInt(),
              )
              leftBtn.setImageResource(R.drawable.ic_mic_off)
              (leftBtn.background as? GradientDrawable)?.setColor("#B45309".toColorInt())
              leftBtn.visibility = View.VISIBLE
              rightBtn.visibility = View.VISIBLE
            }
            DictationPhase.FINALIZING -> {
              captionView.setPlainStatus("Finalizing...", "#BAE6FD")
              reviewHintLabel.visibility = View.GONE
              leftBtn.visibility = View.GONE
              rightBtn.visibility = View.GONE
            }
            DictationPhase.REVIEW -> {
              captionView.setReviewTranscript(st.reviewText)
              reviewHintLabel.text = st.statusMessage
              reviewHintLabel.visibility = View.VISIBLE
              micBtn.setImageResource(R.drawable.ic_check)
              (micBtn.background as? GradientDrawable)?.setColor("#16A34A".toColorInt())
              leftBtn.setImageResource(R.drawable.ic_mic)
              (leftBtn.background as? GradientDrawable)?.setColor("#1E293B".toColorInt())
              leftBtn.visibility = View.VISIBLE
              rightBtn.visibility = View.VISIBLE
            }
            DictationPhase.ERROR -> {
              captionView.setPlainStatus(st.statusMessage.ifBlank { "Error" }, "#FCA5A5")
              reviewHintLabel.visibility = View.GONE
              micBtn.setImageResource(R.drawable.ic_mic)
              (micBtn.background as? GradientDrawable)?.setColor("#DC2626".toColorInt())
              leftBtn.visibility = View.GONE
              rightBtn.visibility = View.GONE
            }
          }
        }
      }

    evaluateEditorSecurity(currentInputEditorInfo)
    return root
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
      micBtn.isEnabled = false
      micBtn.alpha = 0.42f
      (micBtn.background as? GradientDrawable)?.setColor("#475569".toColorInt())
      captionView.setPlainStatus("Password field blocked for security", "#FCA5A5")
    } else if (phase == DictationPhase.IDLE) {
      micBtn.isEnabled = true
      micBtn.alpha = 1.0f
      (micBtn.background as? GradientDrawable)?.setColor("#0284C7".toColorInt())
      val providerLabel = ServiceBridge.getSettingsStore(this).settings.value.provider.shortLabel
      val prompt =
        if (currentIncognito) "Incognito (no history) • Tap mic ($providerLabel)"
        else "Tap mic to dictate ($providerLabel)"
      captionView.setPlainStatus(prompt, "#E2E8F0")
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

  private fun roundedRect(hex: String, radiusDp: Int): GradientDrawable =
    GradientDrawable().apply {
      shape = GradientDrawable.RECTANGLE
      cornerRadius = dp(radiusDp).toFloat()
      setColor(hex.toColorInt())
    }

  private fun makeChip(label: String, onClick: () -> Unit): TextView {
    return TextView(this).apply {
      text = label
      setTextColor("#BAE6FD".toColorInt())
      textSize = 12f
      background = roundedRect("#1E293B", 16)
      setPadding(dp(10), dp(6), dp(10), dp(6))
      filterTouchesWhenObscured = true
      layoutParams =
        LinearLayout.LayoutParams(
          LinearLayout.LayoutParams.WRAP_CONTENT,
          LinearLayout.LayoutParams.WRAP_CONTENT,
        )
      setOnClickListener { onClick() }
    }
  }

  private fun makeKeyButton(label: String, onClick: () -> Unit): Button {
    return Button(this).apply {
      text = label
      isAllCaps = false
      setTextColor("#F8FAFC".toColorInt())
      textSize = 16f
      background = roundedRect("#1E293B", 10)
      filterTouchesWhenObscured = true
      setPadding(0, 0, 0, 0)
      layoutParams =
        LinearLayout.LayoutParams(dp(42), dp(42)).apply {
          marginEnd = dp(4)
        }
      setOnClickListener { onClick() }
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
      setPadding(dp(14), dp(14), dp(14), dp(14))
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
