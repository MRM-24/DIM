package com.dim.android.expense

import com.dim.android.market.model.MarketItem
import java.text.Normalizer
import java.util.Locale
import java.util.UUID
import kotlin.math.roundToInt

/**
 * 100% offline parser that converts spoken or typed English, Banglish, and Bangla script
 * bazaar & expense phrases (including multi-line bulleted Smart-Mode lists) into structured
 * [ExpenseEntry] items with live TCB Market Watch fair-price verdicts.
 */
object VoiceExpenseParser {
  data class ParsedResult(
    val entries: List<ExpenseEntry>,
    val matchedCartIdsToDecrement: Map<String, Double>,
  )

  private val SPLIT_REGEX =
    Regex(
      "\\s*(?:,|;|\\r?\\n|।|\\.(?=\\s+\\p{L})|\\band\\b|\\bar\\b|\\bplus\\b|(?<![\\p{L}\\p{M}])(?:এবং|আর)(?![\\p{L}\\p{M}]))\\s*",
      RegexOption.IGNORE_CASE,
    )

  private val LEADING_BULLET_REGEX =
    Regex("^\\s*(?:[-•*–—]+|\\d+[.)])\\s*")

  private val AMOUNT_ONLY_SEGMENT =
    Regex(
      "^(?:for|at|@)?\\s*(?:৳|tk\\.?|bdt|taka|টাকা)?\\s*\\d+(?:\\.\\d+)?\\s*(?:৳|tk\\.?|bdt|taka|টাকা)?[.!?।]*$",
      RegexOption.IGNORE_CASE,
    )

  private val QTY_UNIT_REGEX =
    Regex(
      "(?<![\\p{L}\\p{M}\\d])(\\d+(?:\\.\\d+)?)\\s*(kg|kilo|kilos|kilogram|kilograms|কেজি|কিলো|g|gm|gram|grams|গ্রাম|l|ltr|liter|litre|liters|litres|লিটার|dozen|doz|ডজন|hali|হালি|pcs|pc|piece|pieces|পিস|pack|packet|প্যাকেট|bottle|বোতল|আঁটি|টা|টি)(?![\\p{L}\\p{M}])",
      RegexOption.IGNORE_CASE,
    )

  private val TAKA_AMOUNT_REGEX =
    Regex(
      "(?:(?:৳|tk\\.?|bdt|taka|টাকা)\\s*(\\d+(?:\\.\\d+)?)|(\\d+(?:\\.\\d+)?)\\s*(?:৳|tk\\.?|bdt|taka|টাকা))(?![\\p{L}\\p{M}\\d])",
      RegexOption.IGNORE_CASE,
    )

  private val TRAILING_NUMBER_REGEX =
    Regex("(?:for|at|@|:|-|–|—|=)?\\s*(\\d+(?:\\.\\d+)?)\\s*[.!?।]*\\s*$", RegexOption.IGNORE_CASE)

  private val LEADING_NUMBER_REGEX =
    Regex("^\\s*(\\d+(?:\\.\\d+)?)\\s+(?:for|on)?\\s*", RegexOption.IGNORE_CASE)

  private val BANGLISH_MARKET_ALIASES: Map<String, List<String>> =
    mapOf(
      "new_potato" to listOf("notun alu", "new potato", "নতুন আলু"),
      "potato" to listOf("alu", "aloo", "potato", "potatoes", "আলু"),
      "onion" to listOf("peyaj", "piyaj", "piaj", "peaj", "onion", "onions", "পেঁয়াজ", "পেয়াজ", "পিঁয়াজ", "পিয়াজ"),
      "garlic" to listOf("roshun", "rosun", "garlic", "রসুন"),
      "ginger" to listOf("ada", "ginger", "আদা"),
      "tomato" to listOf("tomato", "tomatoes", "টমেটো"),
      "cauliflower" to listOf("fulkopi", "cauliflower", "ফুলকপি"),
      "cabbage" to listOf("badhakopi", "cabbage", "বাঁধাকপি", "বাধাকপি"),
      "brinjal" to listOf("begun", "brinjal", "eggplant", "বেগুন"),
      "green_chilli" to listOf("morich", "kacha morich", "chili", "chilli", "green chili", "green chilli", "মরিচ", "কাঁচা মরিচ", "কাঁচামরিচ"),
      "flat_beans" to listOf("shim", "sheem", "flat beans", "শিম", "সীম"),
      "bottle_gourd" to listOf("lau", "bottle gourd", "লাউ"),
      "bitter_gourd" to listOf("korola", "ucche", "bitter gourd", "করলা", "উচ্ছে"),
      "pointed_gourd" to listOf("potol", "patol", "pointed gourd", "পটল"),
      "okra" to listOf("dherosh", "bhendi", "okra", "ঢেঁড়স", "ঢেড়স", "ভেন্ডি"),
      "snake_gourd" to listOf("chichinga", "snake gourd", "চিচিঙ্গা"),
      "ridge_gourd" to listOf("jhinga", "ridge gourd", "ঝিঙ্গা", "ঝিঙে"),
      "teasel_gourd" to listOf("kakrol", "teasel gourd", "কাঁকরোল", "কাকরোল"),
      "yardlong_beans" to listOf("borboti", "yardlong beans", "বরবটি"),
      "green_papaya" to listOf("pepe", "papaya", "পেঁপে", "পেপে"),
      "green_banana" to listOf("kacha kola", "plantain", "কাঁচা কলা", "কাঁচকলা"),
      "carrot" to listOf("gajor", "carrot", "carrots", "গাজর"),
      "radish" to listOf("mula", "radish", "মুলা", "মূলা"),
      "pumpkin" to listOf("kumra", "misti kumra", "pumpkin", "কুমড়া", "মিষ্টি কুমড়া"),
      "ash_gourd" to listOf("chalkumra", "ash gourd", "চালকুমড়া"),
      "cucumber" to listOf("shosha", "shosa", "cucumber", "শসা"),
      "taro" to listOf("kochu", "mukhi", "taro", "কচু", "কচুর মুখী"),
      "capsicum" to listOf("capsicum", "bell pepper", "ক্যাপসিকাম"),
      "sweet_potato" to listOf("misti alu", "sweet potato", "মিষ্টি আলু"),
      "green_peas" to listOf("motorshuti", "peas", "মটরশুঁটি"),
      "broccoli" to listOf("broccoli", "ব্রকলি"),
      "spinach" to listOf("palong", "palong shak", "spinach", "পালং", "পালং শাক"),
      "red_amaranth" to listOf("lal shak", "red amaranth", "লাল শাক"),
      "water_spinach" to listOf("kolmi", "kolmi shak", "কলমি", "কলমি শাক"),
      "malabar_spinach" to listOf("pui shak", "pui", "পুঁই শাক", "পুঁইশাক"),
      "coriander_leaves" to listOf("dhonepata", "coriander", "ধনেপাতা", "ধনে পাতা"),
      "lime" to listOf("lebu", "lemon", "lime", "লেবু"),
      "guava" to listOf("peyara", "guava", "পেয়ারা"),
      "malta" to listOf("malta", "মাল্টা"),
      "orange" to listOf("komola", "orange", "কমলা"),
      "apple" to listOf("apple", "apel", "আপেল"),
      "grapes" to listOf("angur", "grapes", "আঙ্গুর", "আঙুর"),
      "pomegranate" to listOf("bedana", "dalim", "pomegranate", "বেদানা", "ডালিম"),
      "sagor_banana" to listOf("kola", "banana", "কলা"),
      "green_coconut" to listOf("dab", "daab", "coconut", "ডাব"),
      "pineapple" to listOf("anarosh", "pineapple", "আনারস"),
      "dates" to listOf("khejur", "dates", "খেজুর"),
      "mango" to listOf("aam", "mango", "আম"),
      "jackfruit" to listOf("kathal", "jackfruit", "কাঁঠাল"),
      "litchi" to listOf("lichu", "litchi", "লিচু"),
      "watermelon" to listOf("tormuj", "watermelon", "তরমুজ"),
      "rohu_fish" to listOf("rui", "rohu", "রুই", "রুই মাছ"),
      "hilsa_fish" to listOf("ilish", "hilsha", "hilsa", "ইলিশ", "ইলিশ মাছ"),
      "pangas_fish" to listOf("pangash", "pangas", "পাঙ্গাস", "পাঙ্গাশ"),
      "tilapia_fish" to listOf("tilapia", "তেলাপিয়া", "তেলাপিয়া"),
      "katla_fish" to listOf("katla", "কাতলা"),
      "prawn" to listOf("chingri", "prawn", "shrimp", "চিংড়ি"),
      "mutton" to listOf("khashi", "khasi", "mutton", "খাসি", "খাসির মাংস"),
      "beef" to listOf("goru", "gorur mangsho", "beef", "গরু", "গরুর মাংস"),
      "sonali_chicken" to listOf("sonali", "সোনালি", "সোনালী"),
      "broiler_chicken" to listOf("murgi", "broiler", "chicken", "মুরগি", "ব্রয়লার"),
    )

  private val BAZAAR_STAPLE_KEYWORDS =
    listOf(
      "dim", "deem", "egg", "eggs", "ডিম",
      "chal", "chaal", "miniket", "nazirshail", "rice", "চাল", "মিনিকেট",
      "dal", "daal", "moshur", "mosur", "lentil", "lentils", "ডাল", "মসুর",
      "tel", "soybean", "soyabean", "oil", "mustard oil", "sorisha", "তেল", "সয়াবিন", "সরিষা",
      "chini", "sugar", "চিনি",
      "lobon", "salt", "লবণ",
      "dudh", "doodh", "milk", "দুধ",
      "ata", "atta", "moyda", "maida", "flour", "আটা", "ময়দা",
      "mach", "maach", "fish", "মাছ",
      "shak", "shobji", "sobji", "bazaar", "bazar", "শাক", "সবজি", "বাজার",
    )

  private val TRANSPORT_KEYWORDS =
    listOf(
      "rickshaw", "riksha", "cng", "bus", "uber", "pathao", "metro", "train", "auto", "fare", "vara", "bhara", "fuel", "petrol", "octane", "parking",
      "nauka", "nowka", "boat", "launch", "ferry", "trawler", "van", "leguna", "easybike", "bike", "motorcycle", "taxi", "cab", "car", "flight", "plane", "toll", "diesel",
      "রিকশা", "রিক্সা", "ভ্যান", "অটো", "ইজিবাইক", "লেগুনা", "বাস", "সিএনজি", "ভাড়া", "উবার", "ট্যাক্সি", "কার", "গাড়ি", "বাইক", "মোটরসাইকেল", "পাঠাও", "মেট্রো", "ট্রেন", "রেল", "নৌকা", "লঞ্চ", "ফেরি", "ট্রলার", "ফ্লাইট", "বিমান", "পেট্রোল", "অকটেন", "ডিজেল", "পার্কিং", "টোল",
    )

  private val FOOD_KEYWORDS =
    listOf(
      "cha", "tea", "coffee", "lunch", "dinner", "breakfast", "nasta", "biryani", "biriyani", "kacchi", "khichuri", "burger", "pizza", "snack", "snacks", "restaurant", "hotel", "water", "pani", "juice", "singara", "samosa", "paratha", "roti", "bread",
      "fuchka", "chotpoti", "cake", "sweet", "sweets", "misti", "ice cream", "lassi", "sharbat", "coke", "pepsi",
      "চা", "কফি", "নাস্তা", "খাবার", "ভাত", "বিরিয়ানি", "কাচ্চি", "খিচুড়ি", "বার্গার", "পিজ্জা", "হোটেল", "রেস্টুরেন্ট", "পানি", "জুস", "লাচ্ছি", "শরবত", "সিঙ্গারা", "সমুচা", "ফুচকা", "চটপটি", "পরোটা", "রুটি", "পাউরুটি", "বিস্কুট", "কেক", "মিষ্টি", "আইসক্রিম",
    )

  private val BILLS_KEYWORDS =
    listOf(
      "recharge", "flexiload", "mobile", "wifi", "internet", "net bill", "electricity", "biddut", "gas", "water bill", "rent", "basha", "utility", "subscription",
      "desco", "dpdc", "wasa", "cylinder", "mess", "hostel", "bkash", "nagad", "rocket", "cashout", "tuition", "exam",
      "রিচার্জ", "ফ্লেক্সিলোড", "মোবাইল", "ওয়াইফাই", "ইন্টারনেট", "বিদ্যুৎ", "কারেন্ট", "গ্যাস", "সিলিন্ডার", "পানির বিল", "বাসা ভাড়া", "মেস", "হোস্টেল", "বিকাশ", "নগদ", "রকেট", "ক্যাশআউট", "টিউশন", "বিল",
    )

  private val SHOPPING_KEYWORDS =
    listOf(
      "shirt", "pant", "shoe", "shoes", "medicine", "oshudh", "pharmacy", "book", "pen", "charger", "cable", "soap", "shampoo", "toothpaste", "detergent", "cloth",
      "doctor", "hospital", "clinic", "salon", "haircut", "barber", "laundry", "iron", "dhobi", "photocopy", "print", "stationery", "earphone", "headphone", "repair", "gift", "tissue", "sandal", "panjabi", "saree",
      "ওষুধ", "ঔষধ", "ফার্মেসি", "ডাক্তার", "হাসপাতাল", "ক্লিনিক", "সেলুন", "চুল কাটা", "লন্ড্রি", "ইস্ত্রি", "ফটোকপি", "প্রিন্ট", "শার্ট", "প্যান্ট", "পাঞ্জাবি", "শাড়ি", "জুতা", "স্যান্ডেল", "বই", "খাতা", "কলম", "চার্জার", "কেবল", "ইয়ারফোন", "মেরামত", "সাবান", "শ্যাম্পু", "টুথপেস্ট", "ডিটারজেন্ট", "টিস্যু", "কাপড়", "উপহার",
    )

  private val NUMBER_WORDS: Map<String, Int> =
    mapOf(
      "zero" to 0, "one" to 1, "two" to 2, "three" to 3, "four" to 4, "five" to 5,
      "six" to 6, "seven" to 7, "eight" to 8, "nine" to 9, "ten" to 10,
      "eleven" to 11, "twelve" to 12, "thirteen" to 13, "fourteen" to 14, "fifteen" to 15,
      "sixteen" to 16, "seventeen" to 17, "eighteen" to 18, "nineteen" to 19,
      "twenty" to 20, "thirty" to 30, "forty" to 40, "fifty" to 50,
      "sixty" to 60, "seventy" to 70, "eighty" to 80, "ninety" to 90,
      "ek" to 1, "dui" to 2, "tin" to 3, "char" to 4, "pach" to 5,
      "choy" to 6, "sat" to 7, "at" to 8, "noy" to 9, "dosh" to 10,
      "এক" to 1, "দুই" to 2, "তিন" to 3, "চার" to 4, "পাঁচ" to 5,
      "ছয়" to 6, "সাত" to 7, "আট" to 8, "নয়" to 9, "দশ" to 10,
    )

  fun parse(
    rawInput: String,
    marketItems: List<MarketItem>,
    nowMs: Long = System.currentTimeMillis(),
  ): ParsedResult {
    val normalized = normalizeSpokenInput(rawInput)
    if (normalized.isEmpty()) return ParsedResult(emptyList(), emptyMap())

    val rawSegments =
      SPLIT_REGEX
        .split(normalized)
        .map { it.trim().replace(LEADING_BULLET_REGEX, "").trimEnd('.', '!', '?', '।') }
        .filter { it.isNotEmpty() }

    // Merge cases where STT inserts a comma between item and price: "2 kg potato, 110 taka"
    val mergedSegments = mutableListOf<String>()
    for (seg in rawSegments) {
      if (mergedSegments.isNotEmpty() && AMOUNT_ONLY_SEGMENT.matches(seg)) {
        mergedSegments[mergedSegments.lastIndex] = "${mergedSegments.last()} $seg"
      } else {
        mergedSegments.add(seg)
      }
    }

    val entries = mutableListOf<ExpenseEntry>()
    val cartDecrements = linkedMapOf<String, Double>()

    for (seg in mergedSegments) {
      val parsed = parseSegment(seg, marketItems, nowMs) ?: continue
      entries.add(parsed.first)
      parsed.second?.let { (itemId, qty) ->
        cartDecrements[itemId] = (cartDecrements[itemId] ?: 0.0) + qty
      }
    }
    return ParsedResult(entries = entries, matchedCartIdsToDecrement = cartDecrements)
  }

  private fun normalizeSpokenInput(raw: String): String {
    // 1. Unicode NFC normalization so decomposed Bengali nukta forms (ভাড়া vs ভাড়া) match identically
    val nfc = Normalizer.normalize(raw, Normalizer.Form.NFC)

    // 2. Convert Bengali digits ০-৯ to ASCII 0-9 while preserving newlines
    val asciiDigits = buildString(nfc.length) {
      for (ch in nfc) {
        if (ch in '\u09E6'..'\u09EF') {
          append(('0'.code + (ch.code - 0x09E6)).toChar())
        } else {
          append(ch)
        }
      }
    }

    // 3. Process line-by-line so multi-line bulleted transcripts never lose line breaks
    return asciiDigits
      .split(Regex("\\r?\\n"))
      .map { line ->
        var text =
          line
            .trim()
            .replace(LEADING_BULLET_REGEX, "")
            .replace(Regex("\\bhalf\\s+a?\\s*(kg|kilo|liter|litre|dozen)\\b", RegexOption.IGNORE_CASE), "0.5 $1")
            .replace(Regex("(?<![\\p{L}\\p{M}])আধা\\s*(কেজি|কিলো|লিটার|ডজন)(?![\\p{L}\\p{M}])"), "0.5 $1")
            .replace(Regex("(?<![\\p{L}\\p{M}])দেড়\\s*(কেজি|কিলো|লিটার|ডজন)(?![\\p{L}\\p{M}])"), "1.5 $1")
            .replace(Regex("(?<![\\p{L}\\p{M}])আড়াই\\s*(কেজি|কিলো|লিটার|ডজন)(?![\\p{L}\\p{M}])"), "2.5 $1")
            .replace(Regex("\\ba\\s+(dozen|kg|kilo|liter|litre|hali)\\b", RegexOption.IGNORE_CASE), "1 $1")
            .replace(Regex("\\b(?:i\\s+)?(?:bought|spent|paid|logged|added|got)\\s+", RegexOption.IGNORE_CASE), "")
            .replace(Regex("^(?:today\\s+|log\\s+|add\\s+|expense\\s+|expenses\\s+|bazaar\\s+)+", RegexOption.IGNORE_CASE), "")
            .trim()
        text = convertSpokenNumbersToDigits(text)
        text.trim()
      }
      .filter { it.isNotEmpty() }
      .joinToString("\n")
  }

  private fun convertSpokenNumbersToDigits(input: String): String {
    if (input.isEmpty()) return ""
    val tokens = input.split(Regex("[ \\t]+"))
    val out = mutableListOf<String>()
    var i = 0
    while (i < tokens.size) {
      val stripped = tokens[i].lowercase(Locale.US).trim(',', '.', '!', '?', ':', ';', '।')
      val isNumberStart =
        (NUMBER_WORDS.containsKey(stripped) && stripped != "at") ||
          stripped == "hundred" ||
          stripped == "thousand"
      if (!isNumberStart) {
        out.add(tokens[i])
        i++
        continue
      }

      var total = 0
      var current = 0
      var consumed = 0
      var trailingPunct = ""
      var j = i
      while (j < tokens.size) {
        val rawTok = tokens[j]
        val cleanTok = rawTok.lowercase(Locale.US).trim(',', '.', '!', '?', ':', ';', '।')
        val punct = rawTok.substring(rawTok.indexOfFirst { it.isLetterOrDigit() }.coerceAtLeast(0))
          .dropWhile { it.isLetterOrDigit() || Character.getType(it) == Character.NON_SPACING_MARK.toInt() || Character.getType(it) == Character.COMBINING_SPACING_MARK.toInt() }

        when {
          cleanTok == "hundred" -> {
            current = (if (current == 0) 1 else current) * 100
            consumed++
            trailingPunct = punct
            j++
          }
          cleanTok == "thousand" -> {
            total += (if (current == 0) 1 else current) * 1000
            current = 0
            consumed++
            trailingPunct = punct
            j++
          }
          NUMBER_WORDS.containsKey(cleanTok) && cleanTok != "at" -> {
            current += NUMBER_WORDS[cleanTok]!!
            consumed++
            trailingPunct = punct
            j++
          }
          cleanTok == "and" && j + 1 < tokens.size && consumed > 0 &&
            NUMBER_WORDS.containsKey(tokens[j + 1].lowercase(Locale.US).trim(',', '.', '!', '?', '।')) -> {
            j++
          }
          else -> break
        }
        if (punct.isNotEmpty()) break
      }

      if (consumed > 0) {
        out.add("${total + current}$trailingPunct")
        i = j
      } else {
        out.add(tokens[i])
        i++
      }
    }
    return out.joinToString(" ")
  }

  private fun parseSegment(
    segment: String,
    marketItems: List<MarketItem>,
    nowMs: Long,
  ): Pair<ExpenseEntry, Pair<String, Double>?>? {
    var working =
      segment
        .trim()
        .replace(LEADING_BULLET_REGEX, "")
        .replace(Regex("^(?:i\\s+)?(?:bought|spent|paid|for|on)\\s+", RegexOption.IGNORE_CASE), "")
        .trim()
    if (working.isEmpty()) return null

    // 1. Extract quantity + unit if present (e.g. "2 kg", "২ কেজি", "500 গ্রাম", "1 dozen")
    var qtyInBaseUnit = 1.0
    var qtyLabel = ""
    val qtyMatch = QTY_UNIT_REGEX.find(working)
    if (qtyMatch != null) {
      val rawQty = qtyMatch.groupValues[1].toDoubleOrNull() ?: 1.0
      val rawUnit = qtyMatch.groupValues[2].lowercase(Locale.US)
      val displayUnit = canonicalUnitLabel(rawUnit)
      qtyLabel = "${formatQty(rawQty)} $displayUnit"
      qtyInBaseUnit =
        when (displayUnit) {
          "g" -> rawQty / 1000.0
          "hali" -> rawQty / 3.0 // 1 hali = 4 pcs = 1/3 dozen
          else -> rawQty
        }.coerceAtLeast(0.05)
      working = working.removeRange(qtyMatch.range).trim()
    }

    // 2. Extract BDT amount (explicit taka/টাকা/tk/৳ first, else trailing number, else leading number)
    var amountBdt: Double? = null
    val takaMatch = TAKA_AMOUNT_REGEX.find(working)
    if (takaMatch != null) {
      amountBdt =
        (takaMatch.groupValues[1].ifBlank { takaMatch.groupValues[2] }).toDoubleOrNull()
      working = working.removeRange(takaMatch.range).trim()
    } else {
      val trailMatch = TRAILING_NUMBER_REGEX.find(working)
      if (trailMatch != null) {
        amountBdt = trailMatch.groupValues[1].toDoubleOrNull()
        working = working.removeRange(trailMatch.range).trim()
      } else {
        val leadMatch = LEADING_NUMBER_REGEX.find(working)
        if (leadMatch != null) {
          amountBdt = leadMatch.groupValues[1].toDoubleOrNull()
          working = working.removeRange(leadMatch.range).trim()
        }
      }
    }

    val amount = amountBdt?.takeIf { it > 0.0 && it <= 10_000_000.0 } ?: return null

    // 3. Clean title text
    val cleanedTitle =
      working
        .replace(Regex("^(?:for|on|of|at|bought|paid|spent|:|-|–|—|•|\\*)+\\s*", RegexOption.IGNORE_CASE), "")
        .replace(Regex("\\s*(?:for|at|taka|tk|bdt|টাকা|৳|:|-|–|—|[.!?।])+$", RegexOption.IGNORE_CASE), "")
        .replace(Regex("\\s+"), " ")
        .trim()
        .ifBlank { "Expense" }

    // 4. Match against TCB Market Watch catalog
    val matchedItem = findMarketMatch(cleanedTitle, marketItems)
    val category =
      if (matchedItem != null) {
        ExpenseCategory.BAZAAR
      } else {
        classifyCategory(cleanedTitle)
      }

    var verdict = ExpensePriceVerdict.NONE
    var marketRange = ""
    if (matchedItem != null && matchedItem.isAvailable && matchedItem.minPrice > 0 && matchedItem.maxPrice > 0) {
      val effectiveUnitPrice = amount / qtyInBaseUnit
      marketRange = "৳${matchedItem.minPrice}–৳${matchedItem.maxPrice}/${matchedItem.unit.shortLabel}"
      verdict =
        when {
          effectiveUnitPrice < matchedItem.minPrice * 0.98 -> ExpensePriceVerdict.BELOW_MARKET
          effectiveUnitPrice <= matchedItem.maxPrice * 1.05 -> ExpensePriceVerdict.FAIR
          else -> ExpensePriceVerdict.ABOVE_MARKET
        }
    }

    val displayTitle =
      matchedItem?.englishName ?: cleanedTitle.replaceFirstChar {
        if (it.isLowerCase()) it.titlecase(Locale.US) else it.toString()
      }

    val entry =
      ExpenseEntry(
        id = UUID.randomUUID().toString(),
        title = displayTitle,
        amountBdt = amount.roundToInt().toDouble(),
        quantityLabel = qtyLabel,
        category = category,
        matchedMarketItemId = matchedItem?.id,
        marketRangeLabel = marketRange,
        priceVerdict = verdict,
        timestampMs = nowMs,
      )
    val cartHit = matchedItem?.let { it.id to qtyInBaseUnit }
    return entry to cartHit
  }

  private fun canonicalUnitLabel(rawUnit: String): String =
    when (rawUnit) {
      "kg", "kilo", "kilos", "kilogram", "kilograms", "কেজি", "কিলো" -> "kg"
      "g", "gm", "gram", "grams", "গ্রাম" -> "g"
      "l", "ltr", "liter", "litre", "liters", "litres", "লিটার" -> "l"
      "dozen", "doz", "ডজন" -> "dozen"
      "hali", "হালি" -> "hali"
      "pcs", "pc", "piece", "pieces", "পিস", "টা", "টি" -> "pcs"
      "pack", "packet", "প্যাকেট" -> "pack"
      "bottle", "বোতল" -> "bottle"
      "আঁটি" -> "bunch"
      else -> rawUnit
    }

  fun findMarketMatch(query: String, marketItems: List<MarketItem>): MarketItem? {
    val q = Normalizer.normalize(query, Normalizer.Form.NFC).lowercase(Locale.US).trim()
    if (q.isEmpty()) return null

    // Direct name / id match using Unicode-safe boundaries
    marketItems.firstOrNull { item ->
      val en = item.englishName.lowercase(Locale.US)
      val id = item.id.lowercase(Locale.US).replace('_', ' ')
      en == q ||
        id == q ||
        (q.length >= 3 && containsWholeTerm(en, q)) ||
        (id.length >= 3 && containsWholeTerm(q, id))
    }?.let { return it }

    // Banglish & Bangla alias match
    for ((canonicalKey, aliases) in BANGLISH_MARKET_ALIASES) {
      if (aliases.any { alias -> containsWholeTerm(q, alias) }) {
        marketItems.firstOrNull { item ->
          item.id.equals(canonicalKey, ignoreCase = true)
        }?.let { return it }
        marketItems.firstOrNull { item ->
          item.id.lowercase(Locale.US).contains(canonicalKey) ||
            item.englishName.lowercase(Locale.US).contains(canonicalKey)
        }?.let { return it }
      }
    }
    return null
  }

  private fun containsWholeTerm(text: String, term: String): Boolean {
    val pattern = "(?<![\\p{L}\\p{M}])${Regex.escape(term)}(?![\\p{L}\\p{M}])"
    return Regex(pattern, RegexOption.IGNORE_CASE).containsMatchIn(text)
  }

  private fun matchesAnyKeyword(text: String, keywords: List<String>): Boolean =
    keywords.any { kw -> containsWholeTerm(text, kw) }

  private fun classifyCategory(title: String): ExpenseCategory {
    val low = Normalizer.normalize(title, Normalizer.Form.NFC).lowercase(Locale.US)
    if (matchesAnyKeyword(low, BILLS_KEYWORDS)) return ExpenseCategory.BILLS
    if (matchesAnyKeyword(low, TRANSPORT_KEYWORDS)) return ExpenseCategory.TRANSPORT
    if (matchesAnyKeyword(low, FOOD_KEYWORDS)) return ExpenseCategory.FOOD
    if (matchesAnyKeyword(low, BAZAAR_STAPLE_KEYWORDS)) return ExpenseCategory.BAZAAR
    if (matchesAnyKeyword(low, SHOPPING_KEYWORDS)) return ExpenseCategory.SHOPPING
    return ExpenseCategory.OTHER
  }

  private fun formatQty(q: Double): String =
    if (q == q.toLong().toDouble()) q.toLong().toString() else String.format(Locale.US, "%.1f", q)
}
