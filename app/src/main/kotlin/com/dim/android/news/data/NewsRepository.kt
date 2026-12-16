package com.dim.android.news.data

import android.content.Context
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.core.stringSetPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.dim.android.news.model.CurrencySnapshot
import com.dim.android.news.model.NewsArticle
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json

private val Context.newsDataStore by preferencesDataStore(name = "dim_news_brief_store")

data class CachedNewsBundle(
  val articles: List<NewsArticle> = emptyList(),
  val lastUpdatedMs: Long = 0L,
  val savedIds: Set<String> = emptySet(),
  val currencySnapshot: CurrencySnapshot = CurrencySnapshot(),
)

class NewsRepository(private val context: Context) {
  private val json = Json {
    ignoreUnknownKeys = true
    encodeDefaults = true
  }

  val cacheFlow: Flow<CachedNewsBundle> =
    context.newsDataStore.data.map { prefs ->
      val articles =
        prefs[KEY_ARTICLES_JSON]?.let { raw ->
          runCatching { json.decodeFromString<List<NewsArticle>>(raw) }.getOrNull()
        }.orEmpty()
      val currency =
        prefs[KEY_CURRENCY_JSON]?.let { raw ->
          runCatching { json.decodeFromString<CurrencySnapshot>(raw) }.getOrNull()
        } ?: CurrencySnapshot()
      CachedNewsBundle(
        articles = articles,
        lastUpdatedMs = prefs[KEY_LAST_UPDATED_MS] ?: 0L,
        savedIds = prefs[KEY_SAVED_IDS].orEmpty(),
        currencySnapshot = currency,
      )
    }

  suspend fun saveArticles(articles: List<NewsArticle>, updatedAtMs: Long) {
    context.newsDataStore.edit { prefs ->
      prefs[KEY_ARTICLES_JSON] = json.encodeToString(articles)
      prefs[KEY_LAST_UPDATED_MS] = updatedAtMs
    }
  }

  suspend fun saveCurrency(snapshot: CurrencySnapshot) {
    context.newsDataStore.edit { prefs ->
      prefs[KEY_CURRENCY_JSON] = json.encodeToString(snapshot)
    }
  }

  suspend fun toggleSaved(articleId: String) {
    context.newsDataStore.edit { prefs ->
      val current = prefs[KEY_SAVED_IDS].orEmpty().toMutableSet()
      if (!current.add(articleId)) {
        current.remove(articleId)
      }
      prefs[KEY_SAVED_IDS] = current
    }
  }

  companion object {
    private val KEY_ARTICLES_JSON = stringPreferencesKey("news_articles_v1")
    private val KEY_LAST_UPDATED_MS = longPreferencesKey("news_last_updated_ms_v1")
    private val KEY_SAVED_IDS = stringSetPreferencesKey("news_saved_ids_v1")
    private val KEY_CURRENCY_JSON = stringPreferencesKey("news_currency_v1")
  }
}
