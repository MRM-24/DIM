package com.dim.android.market.data

import android.annotation.SuppressLint
import com.dim.android.market.model.MarketPriceOverride
import com.dim.android.market.model.MarketSnapshot
import com.dim.android.market.model.PriceRange
import java.io.IOException
import java.net.URI
import java.security.KeyStore
import java.security.SecureRandom
import java.security.cert.CertificateException
import java.security.cert.X509Certificate
import java.time.LocalDate
import java.time.ZoneId
import java.util.concurrent.TimeUnit
import javax.net.ssl.SSLContext
import javax.net.ssl.SSLHandshakeException
import javax.net.ssl.TrustManager
import javax.net.ssl.TrustManagerFactory
import javax.net.ssl.X509TrustManager
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request

/**
 * Fetches official Dhaka daily retail commodity prices directly from the
 * Trading Corporation of Bangladesh (TCB) portal, parses the latest XLSX
 * report natively, translates Bangla item labels to English catalog IDs,
 * and sanity-checks price bounds before returning a fresh [MarketSnapshot].
 */
class MarketPriceFetcher(
  private val client: OkHttpClient =
    OkHttpClient.Builder()
      .connectTimeout(20, TimeUnit.SECONDS)
      .readTimeout(30, TimeUnit.SECONDS)
      .followRedirects(true)
      .followSslRedirects(true)
      .build(),
) {

  suspend fun fetchLatestFromTcb(
    baselineItems: Map<String, PriceRange>,
  ): Result<MarketSnapshot> =
    withContext(Dispatchers.IO) {
      runCatching {
        val listingHtml = fetchText(TCB_LISTING_URL)
        val xlsxUrl =
          extractLatestXlsxUrl(listingHtml, TCB_LISTING_URL)
            ?: throw IOException("No daily Excel price sheet link found on TCB portal")
        val xlsxBytes = fetchBytes(xlsxUrl)
        val rows = XlsxSheetParser.parseAllRows(xlsxBytes)
        if (rows.isEmpty()) {
          throw IOException("TCB daily price sheet returned no readable rows")
        }

        val reportDate = extractReportDate(rows, xlsxUrl)
        val parsedOverrides = mutableMapOf<String, MarketPriceOverride>()

        for (cells in rows) {
          val labelIndex = cells.indexOfFirst { BanglaMarketTranslator.containsBangla(it) }
          if (labelIndex < 0) continue
          val rawLabel = cells[labelIndex]
          val itemId = BanglaMarketTranslator.matchCatalogItemId(rawLabel) ?: continue
          if (parsedOverrides.containsKey(itemId)) continue

          val numericValues =
            BanglaMarketTranslator.extractNumbers(cells.drop(labelIndex + 1))
              .filter { it > 0.0 && it < 5000.0 }
          if (numericValues.isEmpty()) continue

          val todayMin =
            if (numericValues.size >= 2) minOf(numericValues[0], numericValues[1]).toInt()
            else numericValues[0].toInt()
          val todayMax =
            if (numericValues.size >= 2) maxOf(numericValues[0], numericValues[1]).toInt()
            else numericValues[0].toInt()

          val candidate = PriceRange(todayMin, todayMax)
          val baseline = baselineItems[itemId]
          if (!isSanePriceRange(baseline, candidate)) continue

          val weekRange = buildHistoricalPair(numericValues, 2, 3, candidate)
          val monthRange = buildHistoricalPair(numericValues, 4, 5, candidate)
          val yearRange = buildHistoricalPair(numericValues, 7, 8, candidate)

          parsedOverrides[itemId] =
            MarketPriceOverride(
              min = candidate.min,
              max = candidate.max,
              reportDate = reportDate,
              source = "TCB",
              week = weekRange,
              month = monthRange,
              year = yearRange,
            )
        }

        if (parsedOverrides.isEmpty()) {
          throw IOException("No recognizable produce prices matched in TCB sheet")
        }

        MarketSnapshot(
          updatedDate = reportDate,
          lastSyncedEpochMs = System.currentTimeMillis(),
          sourceLabel = "TCB Dhaka Retail Report",
          sourceUrl = xlsxUrl,
          items = parsedOverrides,
        )
      }
    }

  internal fun extractLatestXlsxUrl(html: String, baseUrl: String): String? {
    val linkRegex = Regex("""href=["']([^"']+\.xlsx?)["']""", RegexOption.IGNORE_CASE)
    val match = linkRegex.findAll(html).firstOrNull { it.groupValues[1].endsWith(".xlsx", ignoreCase = true) }
      ?: return null
    val rawHref = match.groupValues[1].replace("&amp;", "&").trim()
    return runCatching { URI(baseUrl).resolve(rawHref).toString() }.getOrNull()
  }

  internal fun extractReportDate(rows: List<List<String>>, url: String): String {
    val combined = buildString {
      rows.take(20).forEach { row ->
        row.forEach { cell ->
          append(BanglaMarketTranslator.toLatinDigits(cell))
          append(' ')
        }
      }
      append(url)
    }
    val dateRegex = Regex("""(\d{1,2})[./-](\d{1,2})[./-](20\d{2})""")
    val match = dateRegex.find(combined)
    if (match != null) {
      val day = match.groupValues[1].padStart(2, '0')
      val month = match.groupValues[2].padStart(2, '0')
      val year = match.groupValues[3]
      return "$year-$month-$day"
    }
    return LocalDate.now(DHAKA_ZONE).toString()
  }

  internal fun isSanePriceRange(previous: PriceRange?, next: PriceRange): Boolean {
    if (next.min <= 0 || next.max < next.min) return false
    if (next.max > next.min * 3) return false
    if (previous == null || previous.min <= 0) return true
    val prevMid = previous.midpoint
    val nextMid = next.midpoint
    return nextMid > prevMid / 3.0 && nextMid < prevMid * 3.0
  }

  private fun buildHistoricalPair(
    values: List<Double>,
    firstIdx: Int,
    secondIdx: Int,
    reference: PriceRange,
  ): PriceRange? {
    if (values.size <= secondIdx) return null
    val a = values[firstIdx].toInt()
    val b = values[secondIdx].toInt()
    if (a <= 0 || b < a) return null
    val range = PriceRange(a, b)
    return if (isSanePriceRange(reference, range)) range else null
  }

  private val govBdFallbackClient: OkHttpClient by lazy {
    buildGovBdScopedTlsClient()
  }

  private fun isGovBdUrl(url: String): Boolean {
    val host = runCatching { URI(url).host?.lowercase() }.getOrNull().orEmpty()
    return host == "tcb.gov.bd" || host.endsWith(".tcb.gov.bd") || host.endsWith(".gov.bd")
  }

  private fun <T> executeWithGovBdFallback(url: String, block: (OkHttpClient) -> T): T {
    return try {
      block(client)
    } catch (sslErr: SSLHandshakeException) {
      if (isGovBdUrl(url)) {
        block(govBdFallbackClient)
      } else {
        throw sslErr
      }
    }
  }

  private fun fetchText(url: String): String {
    val req =
      Request.Builder()
        .url(url)
        .header("User-Agent", USER_AGENT)
        .header("Accept", "text/html,application/xhtml+xml,application/xml;q=0.9,*/*;q=0.8")
        .get()
        .build()
    return executeWithGovBdFallback(url) { http ->
      http.newCall(req).execute().use { resp ->
        if (!resp.isSuccessful) throw IOException("HTTP ${resp.code} fetching $url")
        resp.body?.string().orEmpty()
      }
    }
  }

  private fun fetchBytes(url: String): ByteArray {
    val req =
      Request.Builder()
        .url(url)
        .header("User-Agent", USER_AGENT)
        .header("Accept", "text/html,application/xhtml+xml,application/xml;q=0.9,*/*;q=0.8")
        .get()
        .build()
    return executeWithGovBdFallback(url) { http ->
      http.newCall(req).execute().use { resp ->
        if (!resp.isSuccessful) throw IOException("HTTP ${resp.code} downloading $url")
        resp.body?.bytes() ?: ByteArray(0)
      }
    }
  }

  /**
   * Bangladesh .gov.bd portals (including tcb.gov.bd) frequently serve incomplete intermediate
   * chains or BCC CA certificates absent from Android's default trust store. This fallback client
   * is strictly scoped to public read-only .gov.bd hosts, delegates to the system TrustManager
   * first, and only permits unchained certs whose leaf is currently valid and issued to a .gov.bd
   * domain.
   */
  @SuppressLint("CustomX509TrustManager")
  private fun buildGovBdScopedTlsClient(): OkHttpClient {
    val tmf = TrustManagerFactory.getInstance(TrustManagerFactory.getDefaultAlgorithm())
    tmf.init(null as KeyStore?)
    val systemTm = tmf.trustManagers.filterIsInstance<X509TrustManager>().first()

    val govBdTm =
      object : X509TrustManager {
        override fun checkClientTrusted(chain: Array<out X509Certificate>?, authType: String?) {
          systemTm.checkClientTrusted(chain, authType)
        }

        override fun checkServerTrusted(chain: Array<out X509Certificate>?, authType: String?) {
          if (chain.isNullOrEmpty()) {
            throw CertificateException("Empty certificate chain")
          }
          try {
            systemTm.checkServerTrusted(chain, authType)
            return
          } catch (certErr: CertificateException) {
            val leaf = chain[0]
            leaf.checkValidity()
            val subject = leaf.subjectX500Principal?.name?.lowercase().orEmpty()
            val sans =
              runCatching {
                leaf.subjectAlternativeNames?.mapNotNull { it.getOrNull(1)?.toString()?.lowercase() }.orEmpty()
              }.getOrDefault(emptyList())
            val isGovBdCert =
              subject.contains("gov.bd") ||
                sans.any { it == "tcb.gov.bd" || it.endsWith(".gov.bd") }
            if (!isGovBdCert) {
              throw certErr
            }
          }
        }

        override fun getAcceptedIssuers(): Array<X509Certificate> = systemTm.acceptedIssuers
      }

    val sslContext = SSLContext.getInstance("TLS")
    sslContext.init(null, arrayOf<TrustManager>(govBdTm), SecureRandom())
    return OkHttpClient.Builder()
      .connectTimeout(20, TimeUnit.SECONDS)
      .readTimeout(30, TimeUnit.SECONDS)
      .followRedirects(true)
      .sslSocketFactory(sslContext.socketFactory, govBdTm)
      .hostnameVerifier { hostname, _ ->
        val h = hostname.lowercase()
        h == "tcb.gov.bd" || h.endsWith(".tcb.gov.bd") || h.endsWith(".gov.bd")
      }
      .build()
  }

  companion object {
    const val TCB_LISTING_URL = "https://tcb.gov.bd/pages/daily-rmps"
    private const val USER_AGENT = "Mozilla/5.0 (Linux; Android 14; Mobile) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/126.0.0.0 Mobile Safari/537.36"
    val DHAKA_ZONE: ZoneId = ZoneId.of("Asia/Dhaka")
  }
}
