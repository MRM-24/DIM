package com.dim.android.freebies.data

import com.dim.android.freebies.model.FreebieOffer
import com.dim.android.security.SecurityGuard
import java.util.concurrent.TimeUnit
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONArray
import org.json.JSONObject

class FreebiesFetcher(
  private val client: OkHttpClient =
    OkHttpClient.Builder()
      .connectTimeout(10, TimeUnit.SECONDS)
      .readTimeout(12, TimeUnit.SECONDS)
      .followRedirects(true)
      .followSslRedirects(true)
      .build(),
) {
  suspend fun fetchLiveFreeGames(): List<FreebieOffer> =
    withContext(Dispatchers.IO) {
      val combinedRaw =
        coroutineScope {
          val epicJob = async { runCatching { fetchEpicFreeGames() }.getOrDefault(emptyList()) }
          val gpGamesJob = async { runCatching { fetchGamerPower("https://www.gamerpower.com/api/giveaways?type=game&sort-by=popularity", "games") }.getOrDefault(emptyList()) }
          val gpLatestJob = async { runCatching { fetchGamerPower("https://www.gamerpower.com/api/giveaways?type=game&sort-by=date", "games") }.getOrDefault(emptyList()) }
          val gpPerksJob = async { runCatching { fetchGamerPower("https://www.gamerpower.com/api/giveaways?type=loot&sort-by=popularity", "software") }.getOrDefault(emptyList()) }
          val csJob = async { runCatching { fetchCheapSharkFreeDeals() }.getOrDefault(emptyList()) }
          epicJob.await() + gpGamesJob.await() + gpLatestJob.await() + csJob.await() + gpPerksJob.await().take(15)
        }

      // Deduplicate by normalized title, preserving multi-store diversity (Steam, Epic, GOG, Ubisoft, Itch.io, Perks, etc.)
      val seen = HashSet<String>()
      val merged = mutableListOf<FreebieOffer>()
      for (offer in combinedRaw) {
        if (!SecurityGuard.isSafeHttpsUrl(offer.claimUrl)) continue
        val key =
          offer.title
            .lowercase()
            .replace(Regex("\\((steam|epic|gog|ubisoft|pc|itch\\.io)\\)"), "")
            .replace("giveaway", "")
            .replace(Regex("[^a-z0-9]"), "")
        if (key.isNotBlank() && seen.add(key)) {
          merged.add(offer)
        }
      }
      merged.take(75)
    }


  private fun fetchEpicFreeGames(): List<FreebieOffer> {
    val req =
      Request.Builder()
        .url("https://store-site-backend-static.ak.epicgames.com/freeGamesPromotions?locale=en-US&country=US&allowCountries=US")
        .header("User-Agent", "Mozilla/5.0 (Linux; Android 14) DIM/2.0")
        .build()
    client.newCall(req).execute().use { resp ->
      if (!resp.isSuccessful) return emptyList()
      val body = resp.body?.string().orEmpty()
      return parseEpicJson(body)
    }
  }

  private fun fetchGamerPower(url: String, categoryKey: String = "games"): List<FreebieOffer> {
    val req =
      Request.Builder()
        .url(url)
        .header("User-Agent", "Mozilla/5.0 (Linux; Android 14) DIM/2.0")
        .build()
    client.newCall(req).execute().use { resp ->
      if (!resp.isSuccessful) return emptyList()
      val body = resp.body?.string().orEmpty()
      return parseGamerPowerJson(body, categoryKey)
    }
  }

  private fun fetchCheapSharkFreeDeals(): List<FreebieOffer> {
    val req =
      Request.Builder()
        .url("https://www.cheapshark.com/api/1.0/deals?upperPrice=0&pageSize=30")
        .header("User-Agent", "Mozilla/5.0 (Linux; Android 14) DIM/2.0")
        .build()
    client.newCall(req).execute().use { resp ->
      if (!resp.isSuccessful) return emptyList()
      val body = resp.body?.string().orEmpty()
      return parseCheapSharkJson(body)
    }
  }

  companion object {
    private val CHEAPSHARK_STORES =
      mapOf(
        "1" to "Steam",
        "2" to "GamersGate",
        "3" to "GreenManGaming",
        "7" to "GOG",
        "8" to "EA App",
        "11" to "Humble Store",
        "13" to "Ubisoft Connect",
        "15" to "Fanatical",
        "21" to "WinGameStore",
        "25" to "Epic Games Store",
        "27" to "Gamesplanet",
        "29" to "2Game",
        "30" to "IndieGala",
        "31" to "Blizzard",
        "35" to "DreamGame",
      )

    fun parseEpicJson(jsonText: String): List<FreebieOffer> {
      val out = mutableListOf<FreebieOffer>()
      runCatching {
        val root = JSONObject(jsonText)
        val elements =
          root
            .optJSONObject("data")
            ?.optJSONObject("Catalog")
            ?.optJSONObject("searchStore")
            ?.optJSONArray("elements") ?: return emptyList()

        for (i in 0 until elements.length()) {
          val item = elements.optJSONObject(i) ?: continue
          val title = item.optString("title").trim()
          if (title.isBlank()) continue
          val promos = item.optJSONObject("promotions") ?: continue
          val currentPromos = promos.optJSONArray("promotionalOffers")
          val activePromo =
            currentPromos
              ?.optJSONObject(0)
              ?.optJSONArray("promotionalOffers")
              ?.optJSONObject(0)

          val discountPct =
            activePromo?.optJSONObject("discountSetting")?.optInt("discountPercentage", -1) ?: -1
          val totalPrice = item.optJSONObject("price")?.optJSONObject("totalPrice")
          val discountPrice = totalPrice?.optInt("discountPrice", -1) ?: -1
          if (discountPct != 0 && discountPrice != 0) continue

          val origPriceFmt =
            totalPrice?.optJSONObject("fmtPrice")?.optString("originalPrice")
              ?.takeIf { it.isNotBlank() && it != "0" } ?: "Free"
          val endDate = activePromo?.optString("endDate").orEmpty().take(10)
          val desc =
            item.optString("description").trim().ifBlank { "Free to keep forever on Epic Games Store." }

          var imgUrl: String? = null
          val keyImages = item.optJSONArray("keyImages")
          if (keyImages != null) {
            for (k in 0 until keyImages.length()) {
              val ki = keyImages.optJSONObject(k) ?: continue
              val type = ki.optString("type")
              val url = ki.optString("url")
              if (SecurityGuard.isSafeHttpsUrl(url) && (type == "OfferImageWide" || type == "DieselStoreFrontWide" || imgUrl == null)) {
                imgUrl = url
                if (type == "OfferImageWide") break
              }
            }
          }

          val slug =
            item
              .optJSONObject("catalogNs")
              ?.optJSONArray("mappings")
              ?.optJSONObject(0)
              ?.optString("pageSlug")
              ?.takeIf { it.isNotBlank() }
              ?: item.optString("productSlug").takeIf { it.isNotBlank() }
          val claimUrl =
            if (!slug.isNullOrBlank()) "https://store.epicgames.com/en-US/p/$slug"
            else "https://store.epicgames.com/en-US/free-games"

          out.add(
            FreebieOffer(
              id = "epic_${item.optString("id", title.hashCode().toString())}",
              title = title,
              categoryKey = "games",
              platform = "Epic Games Store",
              originalPriceUsd = origPriceFmt,
              endsLabel = if (endDate.isNotBlank()) "Ends $endDate" else "Free This Week",
              imageUrl = imgUrl,
              summary = desc,
              conditions = "Claim with a free Epic Games account before the deadline to keep permanently in your PC library.",
              claimUrl = claimUrl,
              isLiveFetched = true,
            ),
          )
        }
      }
      return out
    }

    fun parseGamerPowerJson(jsonText: String, categoryKey: String = "games"): List<FreebieOffer> {
      val out = mutableListOf<FreebieOffer>()
      runCatching {
        val arr = JSONArray(jsonText)
        for (i in 0 until minOf(arr.length(), 40)) {
          val obj = arr.optJSONObject(i) ?: continue
          val title = obj.optString("title").trim()
          if (title.isBlank()) continue
          val status = obj.optString("status", "Active")
          if (!status.equals("Active", ignoreCase = true)) continue

          val worth = obj.optString("worth", "N/A").trim()
          val priceLabel = if (worth.equals("N/A", ignoreCase = true) || worth.isBlank()) "Free" else worth
          val platforms = obj.optString("platforms", "PC").trim()
          val endRaw = obj.optString("end_date", "N/A").trim()
          val endsLabel =
            if (endRaw.equals("N/A", ignoreCase = true) || endRaw.isBlank()) "Limited Time"
            else "Ends ${endRaw.take(10)}"
          val img =
            obj.optString("image").takeIf { SecurityGuard.isSafeHttpsUrl(it) }
              ?: obj.optString("thumbnail").takeIf { SecurityGuard.isSafeHttpsUrl(it) }
          val desc = obj.optString("description").trim()
          val instructions =
            obj.optString("instructions").trim()
              .ifBlank { "Open the store page and claim while the giveaway is active." }
          val claimUrl = obj.optString("open_giveaway_url").ifBlank { obj.optString("gamerpower_url") }
          if (!SecurityGuard.isSafeHttpsUrl(claimUrl)) continue

          out.add(
            FreebieOffer(
              id = "gp_${obj.optInt("id", title.hashCode())}",
              title = title,
              categoryKey = categoryKey,
              platform = platforms,
              originalPriceUsd = priceLabel,
              endsLabel = endsLabel,
              imageUrl = img,
              summary = desc.ifBlank { "Free game giveaway on $platforms." },
              conditions = instructions,
              claimUrl = claimUrl,
              isLiveFetched = true,
            ),
          )
        }
      }
      return out
    }

    fun parseCheapSharkJson(jsonText: String): List<FreebieOffer> {
      val out = mutableListOf<FreebieOffer>()
      runCatching {
        val arr = JSONArray(jsonText)
        for (i in 0 until minOf(arr.length(), 30)) {
          val obj = arr.optJSONObject(i) ?: continue
          val title = obj.optString("title").trim()
          if (title.isBlank()) continue
          val salePrice = obj.optString("salePrice", "1").toDoubleOrNull() ?: 1.0
          if (salePrice > 0.001) continue
          val normalPrice = obj.optString("normalPrice", "0.00").trim()
          val priceLabel =
            if (normalPrice.toDoubleOrNull()?.let { it > 0.0 } == true) "$$normalPrice"
            else "Free"
          val storeId = obj.optString("storeID")
          val storeName = CHEAPSHARK_STORES[storeId] ?: "PC Store"
          val dealId = obj.optString("dealID").trim()
          val steamAppId = obj.optString("steamAppID").trim()
          val claimUrl =
            if (storeId == "1" && steamAppId.isNotBlank() && steamAppId != "null") {
              "https://store.steampowered.com/app/$steamAppId/"
            } else if (dealId.isNotBlank()) {
              "https://www.cheapshark.com/redirect?dealID=$dealId"
            } else {
              continue
            }
          val thumb = obj.optString("thumb").takeIf { SecurityGuard.isSafeHttpsUrl(it) }
          val steamRating = obj.optString("steamRatingText").takeIf { it.isNotBlank() && it != "null" }
          val summary =
            buildString {
              append("100% off right now on $storeName")
              if (priceLabel != "Free") append(" (regularly $priceLabel)")
              if (!steamRating.isNullOrBlank()) append(" · Rated $steamRating")
              append(".")
            }
          out.add(
            FreebieOffer(
              id = "cs_${obj.optString("gameID", title.hashCode().toString())}_$storeId",
              title = title,
              categoryKey = "games",
              platform = storeName,
              originalPriceUsd = priceLabel,
              endsLabel = "Limited-Time Free",
              imageUrl = thumb,
              summary = summary,
              conditions = "Available free for a limited time on $storeName. Sign in to your $storeName account and claim before the promotion expires.",
              claimUrl = claimUrl,
              isLiveFetched = true,
            ),
          )
        }
      }
      return out
    }
  }
}
