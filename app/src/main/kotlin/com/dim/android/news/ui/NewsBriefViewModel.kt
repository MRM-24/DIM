package com.dim.android.news.ui

import android.app.Application
import android.speech.tts.TextToSpeech
import android.speech.tts.UtteranceProgressListener
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.dim.android.audio.CommuteVoiceResolver
import com.dim.android.data.CommuteBriefDepth
import com.dim.android.data.CommuteVoiceType
import com.dim.android.data.DictationSettings
import com.dim.android.market.data.MarketCatalog
import com.dim.android.market.data.MarketRepository
import com.dim.android.market.model.MarketSnapshot
import com.dim.android.market.model.ProduceUnit
import com.dim.android.news.data.CachedNewsBundle
import com.dim.android.news.data.NewsFeedFetcher
import com.dim.android.news.data.NewsRepository
import com.dim.android.news.model.CurrencySnapshot
import com.dim.android.news.model.DailyFact
import com.dim.android.news.model.NewsArticle
import com.dim.android.news.model.NewsCatalog
import com.dim.android.news.model.NewsSection
import com.dim.android.service.ServiceBridge
import java.util.Locale
import kotlin.math.abs
import kotlin.math.roundToInt
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

data class MarketPulseItem(
  val id: String,
  val name: String,
  val priceLabel: String,
  val unitLabel: String,
  val deltaPct: Int = 0,
  val isFromUserList: Boolean = false,
  val qtyHint: String? = null,
)

data class NewsBriefUiState(
  val articles: List<NewsArticle> = emptyList(),
  val filteredArticles: List<NewsArticle> = emptyList(),
  val selectedSection: NewsSection = NewsSection.ALL,
  val searchQuery: String = "",
  val savedIds: Set<String> = emptySet(),
  val isRefreshing: Boolean = false,
  val isRefreshingFacts: Boolean = false,
  val isLiveFacts: Boolean = false,
  val lastUpdatedMs: Long = 0L,
  val errorMessage: String? = null,
  val currencySnapshot: CurrencySnapshot = CurrencySnapshot(),
  val dailyFacts: List<DailyFact> = NewsCatalog.factsForToday(),
  val marketPulse: List<MarketPulseItem> = emptyList(),
  val hasUserMarketList: Boolean = false,
  val marketSourceLabel: String = "",
  val isSpeakingBrief: Boolean = false,
  val commuteBriefDepth: CommuteBriefDepth = CommuteBriefDepth.HEADLINES_ONLY,
)

class NewsBriefViewModel(application: Application) : AndroidViewModel(application) {
  private val appCtx = application.applicationContext
  private val repository = NewsRepository(appCtx)
  private val marketRepository = MarketRepository(appCtx)
  private val settingsStore = ServiceBridge.getSettingsStore(appCtx)
  private val fetcher = NewsFeedFetcher()

  private val selectedSection = MutableStateFlow(NewsSection.ALL)
  private val searchQuery = MutableStateFlow("")
  private val isRefreshing = MutableStateFlow(false)
  private val isRefreshingFacts = MutableStateFlow(false)
  private val errorMessage = MutableStateFlow<String?>(null)
  private val liveFacts = MutableStateFlow<List<DailyFact>>(emptyList())
  private val factShuffleStep = MutableStateFlow(0)
  private val isSpeakingBrief = MutableStateFlow(false)
  private var tts: TextToSpeech? = null
  private var ttsReady = false
  private var lastUtteranceId: String = ""

  private val cacheState =
    repository.cacheFlow.stateIn(
      scope = viewModelScope,
      started = SharingStarted.WhileSubscribed(5_000),
      initialValue = CachedNewsBundle(),
    )

  private val marketState =
    combine(marketRepository.snapshotFlow, marketRepository.cartFlow) { snap, cart ->
      snap to cart
    }.stateIn(
      scope = viewModelScope,
      started = SharingStarted.WhileSubscribed(5_000),
      initialValue = MarketSnapshot() to emptyMap(),
    )

  private val factsCombined =
    combine(liveFacts, factShuffleStep, isRefreshingFacts) { live, step, refreshingF ->
      Triple(live, step, refreshingF)
    }

  private val audioCombined =
    combine(isSpeakingBrief, settingsStore.settings) { speaking, settings ->
      speaking to settings
    }

  val uiState: StateFlow<NewsBriefUiState> =
    combine(
      cacheState,
      selectedSection,
      searchQuery,
      isRefreshing,
      errorMessage,
      factsCombined,
      marketState,
      audioCombined,
    ) { values ->
      val bundle = values[0] as CachedNewsBundle
      val section = values[1] as NewsSection
      val query = values[2] as String
      val refreshing = values[3] as Boolean
      val error = values[4] as String?
      @Suppress("UNCHECKED_CAST")
      val factsTriple = values[5] as Triple<List<DailyFact>, Int, Boolean>
      val live = factsTriple.first
      val step = factsTriple.second
      val refreshingF = factsTriple.third
      @Suppress("UNCHECKED_CAST")
      val marketPair = values[6] as Pair<MarketSnapshot, Map<String, Double>>
      val marketSnap = marketPair.first
      val userCart = marketPair.second
      @Suppress("UNCHECKED_CAST")
      val audioPair = values[7] as Pair<Boolean, DictationSettings>
      val speaking = audioPair.first
      val settings = audioPair.second

      val pulse = buildMarketPulse(marketSnap, userCart)
      val q = query.trim().lowercase()
      val filtered =
        bundle.articles.filter { article ->
          val matchesSection =
            when (section) {
              NewsSection.ALL -> true
              NewsSection.SAVED -> article.id in bundle.savedIds
              else -> article.section.equals(section.key, ignoreCase = true)
            }
          val matchesQuery =
            q.isBlank() ||
              article.title.lowercase().contains(q) ||
              article.summary.lowercase().contains(q) ||
              article.source.lowercase().contains(q)
          matchesSection && matchesQuery
        }
      NewsBriefUiState(
        articles = bundle.articles,
        filteredArticles = filtered,
        selectedSection = section,
        searchQuery = query,
        savedIds = bundle.savedIds,
        isRefreshing = refreshing,
        isRefreshingFacts = refreshingF,
        isLiveFacts = live.isNotEmpty(),
        lastUpdatedMs = bundle.lastUpdatedMs,
        errorMessage = error,
        currencySnapshot = bundle.currencySnapshot,
        dailyFacts = if (live.isNotEmpty()) live else NewsCatalog.factsForToday(shuffleStep = step),
        marketPulse = pulse,
        hasUserMarketList = userCart.isNotEmpty(),
        marketSourceLabel = marketSnap.sourceLabel,
        isSpeakingBrief = speaking,
        commuteBriefDepth = settings.commuteBriefDepth,
      )
    }.stateIn(
      scope = viewModelScope,
      started = SharingStarted.WhileSubscribed(5_000),
      initialValue = NewsBriefUiState(),
    )

  private var initialAutoRefreshChecked = false

  fun ensureFresh() {
    if (initialAutoRefreshChecked) return
    initialAutoRefreshChecked = true
    viewModelScope.launch {
      val current = repository.cacheFlow.first()
      val staleMs = 30L * 60L * 1000L
      if (current.articles.isEmpty() || System.currentTimeMillis() - current.lastUpdatedMs > staleMs) {
        refreshNow()
      } else if (liveFacts.value.isEmpty()) {
        refreshFactsNow()
      }
    }
  }

  fun refreshNow() {
    if (isRefreshing.value) return
    viewModelScope.launch {
      isRefreshing.value = true
      errorMessage.value = null
      try {
        val fetched = fetcher.fetchAllFeeds()
        if (fetched.isNotEmpty()) {
          repository.saveArticles(fetched, System.currentTimeMillis())
        } else if (cacheState.value.articles.isEmpty()) {
          errorMessage.value = "Could not reach news feeds. Check your connection and try again."
        }
        val fx = fetcher.fetchCurrencyRates()
        if (fx != null) {
          repository.saveCurrency(fx)
        }
        val freshFacts = fetcher.fetchLiveDailyFacts()
        if (freshFacts.isNotEmpty()) {
          liveFacts.value = freshFacts
        } else {
          factShuffleStep.value += 1
        }
      } catch (_: Throwable) {
        if (cacheState.value.articles.isEmpty()) {
          errorMessage.value = "Unable to refresh right now. Showing cached stories if available."
        }
      } finally {
        isRefreshing.value = false
      }
    }
  }

  fun refreshFactsNow() {
    if (isRefreshingFacts.value) return
    viewModelScope.launch {
      isRefreshingFacts.value = true
      try {
        val fresh = fetcher.fetchLiveDailyFacts()
        if (fresh.isNotEmpty()) {
          liveFacts.value = fresh
        } else {
          liveFacts.value = emptyList()
          factShuffleStep.value += 1
        }
      } catch (_: Throwable) {
        liveFacts.value = emptyList()
        factShuffleStep.value += 1
      } finally {
        isRefreshingFacts.value = false
      }
    }
  }

  fun selectSection(section: NewsSection) {
    selectedSection.value = section
  }

  fun setSearchQuery(query: String) {
    searchQuery.value = query
  }

  fun toggleSaved(articleId: String) {
    viewModelScope.launch {
      repository.toggleSaved(articleId)
    }
  }

  fun toggleCommuteAudioBrief() {
    if (isSpeakingBrief.value) {
      stopCommuteAudioBrief()
      return
    }
    val stateSnapshot = uiState.value
    val settings = settingsStore.settings.value
    val script = buildCommuteBriefScript(stateSnapshot, settings.commuteBriefDepth)

    speakWithSettings(
      script = script,
      voiceType = settings.commuteVoiceType,
      speechRate = settings.commuteSpeechRate,
    )
  }

  fun stopCommuteAudioBrief() {
    runCatching { tts?.stop() }
    isSpeakingBrief.value = false
  }

  private fun speakWithSettings(
    script: String,
    voiceType: CommuteVoiceType,
    speechRate: Float,
  ) {
    if (tts != null && ttsReady) {
      applyTtsConfigAndSpeak(tts!!, script, voiceType, speechRate)
      return
    }
    isSpeakingBrief.value = true
    tts =
      TextToSpeech(appCtx) { status ->
        if (status == TextToSpeech.SUCCESS) {
          ttsReady = true
          tts?.setOnUtteranceProgressListener(
            object : UtteranceProgressListener() {
              override fun onStart(utteranceId: String?) {
                isSpeakingBrief.value = true
              }
              override fun onDone(utteranceId: String?) {
                if (utteranceId == lastUtteranceId) {
                  isSpeakingBrief.value = false
                }
              }
              @Deprecated("Deprecated in Java")
              override fun onError(utteranceId: String?) {
                isSpeakingBrief.value = false
              }
            },
          )
          tts?.let { engine ->
            applyTtsConfigAndSpeak(engine, script, voiceType, speechRate)
          }
        } else {
          isSpeakingBrief.value = false
        }
      }
  }

  private fun applyTtsConfigAndSpeak(
    engine: TextToSpeech,
    script: String,
    voiceType: CommuteVoiceType,
    speechRate: Float,
  ) {
    CommuteVoiceResolver.applyEnglishVoice(engine, voiceType, speechRate)

    val sanitizedScript = sanitizeForTtsSpeech(script)
    val chunks = splitForTts(sanitizedScript, maxChunkLen = 1200)
    if (chunks.isEmpty()) {
      isSpeakingBrief.value = false
      return
    }
    val baseId = "dim_brief_${System.currentTimeMillis()}"
    lastUtteranceId = "${baseId}_${chunks.lastIndex}"
    isSpeakingBrief.value = true
    chunks.forEachIndexed { idx, chunk ->
      val mode = if (idx == 0) TextToSpeech.QUEUE_FLUSH else TextToSpeech.QUEUE_ADD
      engine.speak(chunk, mode, null, "${baseId}_$idx")
    }
  }

  private fun sanitizeForTtsSpeech(text: String): String =
    text.replace(Regex("\\bDIM\\b"), "Dim")

  private fun splitForTts(text: String, maxChunkLen: Int): List<String> {
    val clean = text.trim()
    if (clean.isEmpty()) return emptyList()
    if (clean.length <= maxChunkLen) return listOf(clean)
    val result = mutableListOf<String>()
    var remaining = clean
    while (remaining.length > maxChunkLen) {
      val window = remaining.substring(0, maxChunkLen)
      val splitAt =
        maxOf(
          window.lastIndexOf(". "),
          window.lastIndexOf("। "),
          window.lastIndexOf("? "),
          window.lastIndexOf("! "),
        ).let { if (it > maxChunkLen / 3) it + 1 else window.lastIndexOf(' ').coerceAtLeast(maxChunkLen / 2) }
      result.add(remaining.substring(0, splitAt).trim())
      remaining = remaining.substring(splitAt).trim()
    }
    if (remaining.isNotEmpty()) result.add(remaining)
    return result
  }

  private fun buildCommuteBriefScript(
    state: NewsBriefUiState,
    depth: CommuteBriefDepth,
  ): String {
    val sb = StringBuilder()
    sb.append("Good day from Dim Dhaka Daily Brief. ")
    val usd = state.currencySnapshot.convert(1.0, "USD", "BDT")
    if (usd > 0.0) {
      sb.append("Today's exchange rate is ${String.format(Locale.US, "%.1f", usd)} taka per US dollar. ")
    }
    if (state.marketPulse.isNotEmpty()) {
      val userItems = state.marketPulse.filter { it.isFromUserList }
      if (userItems.isNotEmpty()) {
        sb.append("From your bazaar list: ")
        userItems.take(4).forEach { m ->
          val cleanPrice = m.priceLabel.replace("৳", "").replace("–", " to ")
          sb.append("${m.name} is $cleanPrice taka per ${m.unitLabel}. ")
        }
      } else {
        sb.append("Dhaka bazaar highlights: ")
        state.marketPulse.take(3).forEach { m ->
          val cleanPrice = m.priceLabel.replace("৳", "").replace("–", " to ")
          sb.append("${m.name} is $cleanPrice taka per ${m.unitLabel}. ")
        }
      }
    }
    val topStories = (state.filteredArticles.ifEmpty { state.articles }).take(5)
    if (topStories.isNotEmpty()) {
      sb.append(
        if (depth == CommuteBriefDepth.FULL_STORIES) "Here are today's full news summaries: "
        else "Top headlines: ",
      )
      topStories.forEachIndexed { idx, a ->
        sb.append("Story ${idx + 1}: ${a.title}. ")
        if (depth == CommuteBriefDepth.FULL_STORIES && a.summary.isNotBlank()) {
          sb.append("${a.summary.trim()} ")
        }
      }
    } else {
      sb.append("Tap refresh to load the latest Dhaka and world headlines. ")
    }
    sb.append("That is your Dim commute brief.")
    return sb.toString()
  }

  private fun buildMarketPulse(
    snapshot: MarketSnapshot,
    userCart: Map<String, Double>,
  ): List<MarketPulseItem> {
    if (userCart.isEmpty()) return emptyList()
    val merged = MarketCatalog.mergeWithOverrides(snapshot.items).filter { it.isAvailable }
    val byId = merged.associateBy { it.id }

    fun pctFor(item: com.dim.android.market.model.MarketItem): Int {
      val curMid = (item.minPrice + item.maxPrice) / 2.0
      val prevMid = item.weekRange?.midpoint ?: curMid
      return if (prevMid > 0.0) (((curMid - prevMid) / prevMid) * 100.0).roundToInt() else 0
    }

    return userCart.entries.mapNotNull { (itemId, qty) ->
      val item = byId[itemId] ?: return@mapNotNull null
      val qtyStr = formatQtyShort(qty, item.unit)
      val estBdt = (((item.minPrice + item.maxPrice) / 2.0) * qty).roundToInt()
      MarketPulseItem(
        id = item.id,
        name = item.englishName,
        priceLabel = item.formatPrice(),
        unitLabel = item.unit.shortLabel,
        deltaPct = pctFor(item),
        isFromUserList = true,
        qtyHint = "$qtyStr · ~৳$estBdt",
      )
    }
  }

  private fun formatQtyShort(qty: Double, unit: ProduceUnit): String {
    return when {
      unit == ProduceUnit.KG && qty < 1.0 -> "${(qty * 1000).roundToInt()} g"
      qty == qty.toLong().toDouble() -> "${qty.toLong()} ${unit.shortLabel}"
      else -> "${String.format(Locale.US, "%.2f", qty).trimEnd('0').trimEnd('.')} ${unit.shortLabel}"
    }
  }

  override fun onCleared() {
    super.onCleared()
    runCatching {
      tts?.stop()
      tts?.shutdown()
    }
    tts = null
  }
}
