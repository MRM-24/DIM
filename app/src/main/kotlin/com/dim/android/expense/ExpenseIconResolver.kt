package com.dim.android.expense

import java.text.Normalizer
import java.util.Locale

/**
 * Resolves a specific, recognizable icon for individual daily expenses in English,
 * Banglish, and Bangla script (e.g. rickshaw vs. auto/CNG vs. bus vs. train vs. boat,
 * produce items, tea/coffee, utilities, health, errands) with zero extra APK bloat.
 */
object ExpenseIconResolver {
  const val DESI_RICKSHAW_TOKEN = "CUSTOM_DESI_RICKSHAW"

  private data class IconRule(
    val icon: String,
    val keywords: List<String>,
  )

  private val ITEM_ICON_RULES: List<IconRule> =
    listOf(
      // --- Transport (distinct per vehicle/mode) ---
      IconRule(DESI_RICKSHAW_TOKEN, listOf("rickshaw", "riksha", "van", "রিকশা", "রিক্সা", "ভ্যান")),
      IconRule("🛺", listOf("auto", "cng", "easybike", "leguna", "tuk", "অটো", "সিএনজি", "ইজিবাইক", "লেগুনা")),
      IconRule("🚌", listOf("bus", "বাস")),
      IconRule("🚇", listOf("metro", "mrt", "মেট্রো")),
      IconRule("🚆", listOf("train", "rail", "ট্রেন", "রেল")),
      IconRule("🚣", listOf("nauka", "nowka", "boat", "trawler", "নৌকা", "ট্রলার")),
      IconRule("⛴️", listOf("launch", "ferry", "ship", "steamer", "লঞ্চ", "ফেরি", "স্টিমার")),
      IconRule("🏍️", listOf("bike", "motorcycle", "pathao", "motorbike", "বাইক", "মোটরসাইকেল", "পাঠাও")),
      IconRule("🚕", listOf("uber", "taxi", "cab", "car", "micro", "উবার", "ট্যাক্সি", "কার", "গাড়ি")),
      IconRule("✈️", listOf("flight", "plane", "air ticket", "biman", "ফ্লাইট", "বিমান", "প্লেন")),
      IconRule("⛽", listOf("petrol", "octane", "fuel", "diesel", "পেট্রোল", "অকটেন", "ফুয়েল", "ডিজেল")),
      IconRule("🅿️", listOf("parking", "toll", "পার্কিং", "টোল")),

      // --- Bills, Utilities & Digital ---
      IconRule("📱", listOf("recharge", "flexiload", "mobile", "sim", "mb", "data pack", "রিচার্জ", "ফ্লেক্সিলোড", "মোবাইল")),
      IconRule("📶", listOf("wifi", "internet", "broadband", "net bill", "ওয়াইফাই", "ইন্টারনেট")),
      IconRule("⚡", listOf("electricity", "biddut", "desco", "dpdc", "nesco", "বিদ্যুৎ", "কারেন্ট")),
      IconRule("🔥", listOf("gas", "cylinder", "titas", "গ্যাস", "সিলিন্ডার")),
      IconRule("🚰", listOf("water bill", "wasa", "পানির বিল", "ওয়াসা")),
      IconRule("🏠", listOf("rent", "basha", "mess", "hostel", "বাসা ভাড়া", "মেস", "হোস্টেল")),
      IconRule("💸", listOf("bkash", "nagad", "rocket", "cashout", "bank fee", "বিকাশ", "নগদ", "রকেট", "ক্যাশআউট")),
      IconRule("💳", listOf("subscription", "netflix", "spotify", "youtube", "সাবস্ক্রিপশন")),

      // --- Bazaar & Produce (specific icons) ---
      IconRule("🥔", listOf("potato", "alu", "aloo", "আলু")),
      IconRule("🥚", listOf("egg", "eggs", "dim", "deem", "ডিম")),
      IconRule("🧅", listOf("onion", "peyaj", "piyaj", "পেঁয়াজ", "পেয়াজ", "পিঁয়াজ", "পিয়াজ")),
      IconRule("🧄", listOf("garlic", "roshun", "রসুন")),
      IconRule("🍅", listOf("tomato", "tomatoes", "টমেটো")),
      IconRule("🍆", listOf("brinjal", "eggplant", "begun", "বেগুন")),
      IconRule("🌶️", listOf("chilli", "chili", "morich", "মরিচ", "কাঁচামরিচ")),
      IconRule("🥕", listOf("carrot", "gajor", "গাজর")),
      IconRule("🥒", listOf("cucumber", "shosha", "pointed gourd", "potol", "bottle gourd", "lau", "bitter gourd", "korola", "okra", "ridge gourd", "snake gourd", "শসা", "পটল", "লাউ", "করলা", "ঢেঁড়স", "ঝিঙ্গা", "চিচিঙ্গা")),
      IconRule("🥬", listOf("spinach", "shak", "palong", "cabbage", "cauliflower", "broccoli", "radish", "mula", "beans", "shim", "coriander", "শাক", "পালং", "বাঁধাকপি", "ফুলকপি", "মুলা", "মূলা", "শিম", "ধনেপাতা")),
      IconRule("🎃", listOf("pumpkin", "kumra", "কুমড়া")),
      IconRule("🍗", listOf("chicken", "broiler", "sonali", "murgi", "মুরগি", "ব্রয়লার", "সোনালি")),
      IconRule("🥩", listOf("beef", "mutton", "meat", "goru", "khashi", "গরু", "খাসি", "মাংস")),
      IconRule("🦐", listOf("prawn", "shrimp", "chingri", "চিংড়ি")),
      IconRule("🐟", listOf("fish", "mach", "rohu", "rui", "hilsa", "ilish", "pangas", "tilapia", "katla", "মাছ", "রুই", "ইলিশ", "পাঙ্গাস", "তেলাপিয়া", "কাতলা")),
      IconRule("🥛", listOf("milk", "dudh", "curd", "doi", "ghee", "butter", "দুধ", "দই", "ঘি")),
      IconRule("🌾", listOf("rice", "chal", "miniket", "dal", "lentil", "flour", "ata", "moyda", "চাল", "ডাল", "আটা", "ময়দা")),
      IconRule("🫗", listOf("oil", "soybean", "soyabean", "mustard oil", "tel", "তেল", "সয়াবিন", "সরিষা")),
      IconRule("🧂", listOf("salt", "lobon", "sugar", "chini", "ginger", "ada", "spice", "masala", "লবণ", "চিনি", "আদা", "মসলা")),
      IconRule("🍌", listOf("banana", "kola", "কলা")),
      IconRule("🍎", listOf("apple", "apel", "আপেল")),
      IconRule("🥭", listOf("mango", "aam", "আম")),
      IconRule("🍊", listOf("orange", "malta", "কমলা", "মাল্টা")),
      IconRule("🍋", listOf("lime", "lemon", "lebu", "লেবু")),
      IconRule("🍇", listOf("grapes", "angur", "আঙ্গুর", "আঙুর")),
      IconRule("🍉", listOf("watermelon", "tormuj", "তরমুজ")),
      IconRule("🍍", listOf("pineapple", "anarosh", "আনারস")),
      IconRule("🥥", listOf("coconut", "dab", "daab", "ডাব")),
      IconRule("🍈", listOf("guava", "peyara", "papaya", "pepe", "jackfruit", "kathal", "litchi", "dates", "পেয়ারা", "পেঁপে", "কাঁঠাল", "লিচু", "খেজুর")),

      // --- Food, Tea & Snacks ---
      IconRule("🍵", listOf("cha", "tea", "চা")),
      IconRule("☕", listOf("coffee", "কফি")),
      IconRule("💧", listOf("water", "pani", "পানি")),
      IconRule("🧃", listOf("juice", "coke", "pepsi", "drink", "lassi", "sharbat", "জুস", "লাচ্ছি", "শরবত")),
      IconRule("🍛", listOf("biryani", "biriyani", "kacchi", "khichuri", "lunch", "dinner", "rice meal", "বিরিয়ানি", "কাচ্চি", "খিচুড়ি", "খাবার", "ভাত")),
      IconRule("🍔", listOf("burger", "বার্গার")),
      IconRule("🍕", listOf("pizza", "পিজ্জা")),
      IconRule("🥟", listOf("singara", "samosa", "fuchka", "chotpoti", "paratha", "roti", "nasta", "breakfast", "snack", "snacks", "সিঙ্গারা", "সমুচা", "ফুচকা", "চটপটি", "পরোটা", "রুটি", "নাস্তা")),
      IconRule("🥐", listOf("bread", "biscuit", "cake", "sweet", "sweets", "misti", "পাউরুটি", "বিস্কুট", "কেক", "মিষ্টি")),
      IconRule("🍦", listOf("ice cream", "icecream", "আইসক্রিম")),

      // --- Health, Personal Care, Education & Daily Errands ---
      IconRule("💊", listOf("medicine", "oshudh", "pharmacy", "tablet", "drug", "ওষুধ", "ঔষধ", "ফার্মেসি")),
      IconRule("🩺", listOf("doctor", "hospital", "clinic", "medical", "checkup", "ডাক্তার", "হাসপাতাল", "ক্লিনিক")),
      IconRule("💈", listOf("salon", "haircut", "barber", "shave", "সেলুন", "চুল কাটা", "নাপিত")),
      IconRule("🧺", listOf("laundry", "iron", "dhobi", "লন্ড্রি", "ইস্ত্রি", "ধোপা")),
      IconRule("👕", listOf("shirt", "pant", "panjabi", "saree", "cloth", "clothes", "dress", "শার্ট", "প্যান্ট", "পাঞ্জাবি", "শাড়ি", "কাপড়")),
      IconRule("👟", listOf("shoe", "shoes", "sandal", "sneaker", "জুতা", "স্যান্ডেল")),
      IconRule("🧴", listOf("soap", "shampoo", "toothpaste", "detergent", "tissue", "lotion", "সাবান", "শ্যাম্পু", "টুথপেস্ট", "ডিটারজেন্ট", "টিস্যু")),
      IconRule("🖨️", listOf("photocopy", "print", "printing", "scan", "ফটোকপি", "প্রিন্ট")),
      IconRule("📚", listOf("book", "books", "notebook", "khata", "বই", "খাতা")),
      IconRule("🖊️", listOf("pen", "pencil", "stationery", "কলম", "পেন্সিল")),
      IconRule("🎓", listOf("tuition", "exam", "admission", "coaching", "টিউশন", "পরীক্ষা", "কোচিং")),
      IconRule("🔌", listOf("charger", "cable", "earphone", "headphone", "repair", "চার্জার", "কেবল", "ইয়ারফোন", "মেরামত")),
      IconRule("🎁", listOf("gift", "present", "উপহার")),
      IconRule("🤲", listOf("donation", "charity", "sadaqah", "zakat", "tip", "baksheesh", "দান", "সদকা", "যাকাত", "বকশিশ")),
      IconRule("🏋️", listOf("gym", "fitness", "sports", "জিম")),
      IconRule("🎬", listOf("movie", "cinema", "ticket", "সিনেমা", "মুভি")),
    )

  fun resolve(entry: ExpenseEntry): String {
    val haystack =
      Normalizer.normalize(
        "${entry.title} ${entry.matchedMarketItemId.orEmpty().replace('_', ' ')}",
        Normalizer.Form.NFC,
      ).lowercase(Locale.US)

    for (rule in ITEM_ICON_RULES) {
      if (rule.keywords.any { kw -> containsWholeTerm(haystack, kw) }) {
        return rule.icon
      }
    }
    return entry.category.emoji
  }

  private fun containsWholeTerm(text: String, term: String): Boolean {
    val pattern = "(?<![\\p{L}\\p{M}])${Regex.escape(term)}(?![\\p{L}\\p{M}])"
    return Regex(pattern, RegexOption.IGNORE_CASE).containsMatchIn(text)
  }
}
