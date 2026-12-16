package com.dim.android.market.data

import java.text.Normalizer

/**
 * Clean-room Bangla-to-English normalization and commodity matching layer.
 * Translates Bangla numerals, normalizes Unicode spelling variants, and maps
 * Bangla commodity labels from official Dhaka market reports (e.g. TCB) to
 * canonical English catalog IDs so all user-facing text stays 100% English.
 */
object BanglaMarketTranslator {

  private data class MatchRule(
    val itemId: String,
    val patterns: List<String>,
    val excludePatterns: List<String> = emptyList(),
  )

  private val banglaDigits = charArrayOf('০', '১', '২', '৩', '৪', '৫', '৬', '৭', '৮', '৯')
  private val numericRegex = Regex("""\d+(?:\.\d+)?""")
  private val htmlEntityDecRegex = Regex("""&#(\d+);""")
  private val htmlEntityHexRegex = Regex("""&#x([0-9a-fA-F]+);""")
  private val whitespaceRegex = Regex("""\s+""")

  private val rules: List<MatchRule> =
    listOf(
      MatchRule("potato", listOf("আলু"), excludePatterns = listOf("মিষ্টি", "নতুন আলু")),
      MatchRule("new_potato", listOf("নতুন আলু")),
      MatchRule(
        "onion",
        listOf("পেঁয়াজ (দেশি)", "পেঁয়াজ দেশি", "পেঁয়াজ - দেশি", "পেয়াজ (দেশি)", "পেঁয়াজ"),
        excludePatterns = listOf("আমদানি", "পাতা"),
      ),
      MatchRule(
        "garlic",
        listOf("রসুন (দেশি)", "রসুন দেশি", "রসুন - দেশি", "রসুন"),
        excludePatterns = listOf("আমদানি"),
      ),
      MatchRule(
        "ginger",
        listOf("আদা (দেশি)", "আদা দেশি", "আদা - দেশি", "আদা"),
        excludePatterns = listOf("আমদানি"),
      ),
      MatchRule("green_chilli", listOf("কাঁচা মরিচ", "কাচা মরিচ"), excludePatterns = listOf("শুকনা")),
      MatchRule("tomato", listOf("টমেটো")),
      MatchRule("brinjal", listOf("লম্বা বেগুন", "বেগুন")),
      MatchRule("cauliflower", listOf("ফুলকপি")),
      MatchRule("cabbage", listOf("বাঁধাকপি", "বাধাকপি")),
      MatchRule("flat_beans", listOf("শিম", "সীম")),
      MatchRule("bottle_gourd", listOf("লাউ"), excludePatterns = listOf("শাক")),
      MatchRule("bitter_gourd", listOf("করলা")),
      MatchRule("pointed_gourd", listOf("পটল")),
      MatchRule("okra", listOf("ঢেঁড়স", "ঢেড়স", "ভেন্ডি")),
      MatchRule("snake_gourd", listOf("চিচিঙ্গা")),
      MatchRule("ridge_gourd", listOf("ঝিঙ্গা", "ঝিঙা")),
      MatchRule("teasel_gourd", listOf("কাঁকরোল", "কাকরোল")),
      MatchRule("yardlong_beans", listOf("বরবটি")),
      MatchRule("green_papaya", listOf("কাঁচা পেঁপে", "পেঁপে (কাঁচা)", "পেপে"), excludePatterns = listOf("পাকা")),
      MatchRule("green_banana", listOf("কাঁচা কলা")),
      MatchRule("carrot", listOf("গাজর")),
      MatchRule("radish", listOf("মুলা"), excludePatterns = listOf("শাক")),
      MatchRule("pumpkin", listOf("মিষ্টি কুমড়া", "মিষ্টিকুমড়া")),
      MatchRule("ash_gourd", listOf("চাল কুমড়া", "চালকুমড়া")),
      MatchRule("cucumber", listOf("শসা")),
      MatchRule("taro", listOf("কচু"), excludePatterns = listOf("লতি", "শাক")),
      MatchRule("taro_stolon", listOf("কচুর লতি")),
      MatchRule("capsicum", listOf("ক্যাপসিকাম")),
      MatchRule("sweet_potato", listOf("মিষ্টি আলু")),
      MatchRule("green_peas", listOf("মটরশুঁটি", "মটরশুটি")),
      MatchRule("red_amaranth", listOf("লাল শাক")),
      MatchRule("spinach", listOf("পালং শাক", "পালংশাক")),
      MatchRule("malabar_spinach", listOf("পুঁই শাক", "পুইশাক")),
      MatchRule("water_spinach", listOf("কলমি শাক")),
      MatchRule("lime", listOf("লেবু")),
      MatchRule("guava", listOf("পেয়ারা")),
      MatchRule("malta", listOf("মাল্টা")),
      MatchRule("orange", listOf("কমলা")),
      MatchRule("apple", listOf("আপেল")),
      MatchRule("grapes", listOf("আঙ্গুর", "আঙুর")),
      MatchRule("pomegranate", listOf("ডালিম", "আনার")),
      MatchRule("ripe_papaya", listOf("পাকা পেঁপে")),
      MatchRule("sagor_banana", listOf("সাগর কলা", "কলা (সাগর)")),
      MatchRule("green_coconut", listOf("ডাব")),
      MatchRule("pineapple", listOf("আনারস")),
      MatchRule("jujube", listOf("বরই", "কুল")),
      MatchRule("dates", listOf("খেজুর")),
      // Fish & Meat (TCB daily sheet)
      MatchRule("rohu_fish", listOf("রুই মাছ", "রুই")),
      MatchRule("hilsa_fish", listOf("ইলিশ মাছ", "ইলিশ")),
      MatchRule("pangas_fish", listOf("পাঙ্গাস", "পাঙাশ", "পাংগাস")),
      MatchRule("tilapia_fish", listOf("তেলাপিয়া", "তেলাপিয়া")),
      MatchRule("katla_fish", listOf("কাতলা", "কাতল")),
      MatchRule("prawn", listOf("চিংড়ি", "চিংড়ি")),
      MatchRule("mutton", listOf("খাসির মাংস", "খাসি")),
      MatchRule("beef", listOf("গরুর মাংস", "গরু")),
      MatchRule("broiler_chicken", listOf("ব্রয়লার মুরগি", "ব্রয়লার", "মুরগি (ব্রয়লার)")),
      MatchRule("sonali_chicken", listOf("সোনালী মুরগি", "সোনালি মুরগি", "দেশি মুরগি")),
    )

  /** Converts Bangla digits (০-৯) and HTML numeric entities into Latin ASCII digits. */
  fun toLatinDigits(input: String): String {
    var text =
      htmlEntityDecRegex.replace(input) { match ->
        match.groupValues[1].toIntOrNull()?.let { String(Character.toChars(it)) } ?: match.value
      }
    text =
      htmlEntityHexRegex.replace(text) { match ->
        match.groupValues[1].toIntOrNull(16)?.let { String(Character.toChars(it)) } ?: match.value
      }
    val sb = StringBuilder(text.length)
    for (ch in text) {
      val idx = banglaDigits.indexOf(ch)
      sb.append(if (idx >= 0) ('0' + idx) else ch)
    }
    return sb.toString()
  }

  /** Normalizes Bangla text so minor vowel/spelling variants compare equal. */
  fun normalizeBangla(input: String): String {
    val latin = toLatinDigits(input)
    val nfc = Normalizer.normalize(latin, Normalizer.Form.NFC)
    return nfc
      .replace("\u09DF", "\u09AF\u09BC") // য় -> য + ়
      .replace("ী", "ি")
      .replace("িঁ", "েঁ")
      .replace(whitespaceRegex, "")
      .trim()
  }

  /** Returns true if the string contains any Bangla Unicode characters. */
  fun containsBangla(text: String): Boolean = text.any { it in '\u0980'..'\u09FF' }

  /** Extracts all positive numeric values from a sequence of table cells. */
  fun extractNumbers(cells: List<String>): List<Double> {
    val result = mutableListOf<Double>()
    for (cell in cells) {
      val normalized = toLatinDigits(cell).replace(",", "")
      for (match in numericRegex.findAll(normalized)) {
        match.value.toDoubleOrNull()?.let { result.add(it) }
      }
    }
    return result
  }

  /**
   * Matches a normalized Bangla commodity label from a market table to a canonical
   * English catalog item ID, respecting exclusion patterns.
   */
  fun matchCatalogItemId(rawBanglaLabel: String): String? {
    val normalized = normalizeBangla(rawBanglaLabel)
    if (normalized.isEmpty() || normalized.length >= 40) return null
    for (rule in rules) {
      val excluded = rule.excludePatterns.any { normalized.contains(normalizeBangla(it)) }
      if (excluded) continue
      if (rule.patterns.any { normalized.contains(normalizeBangla(it)) }) {
        return rule.itemId
      }
    }
    return null
  }
}
