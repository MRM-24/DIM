package com.dim.android.gemini

/**
 * Deterministic post-processor for Romanized Bangladeshi Banglish.
 * Repairs common LLM character-by-character transliteration artifacts (such as
 * inserting a spurious inherent 'o' before Bengali '-te' verb suffixes or
 * producing awkward Chalito/Dhaka hybrid verb endings like 'bolteshi', 'hoiteche',
 * 'ashtiche', 'bujhote', 'partecho') while preserving casing and English words.
 */
object BanglishNormalizer {
  private data class ReplacementRule(val regex: Regex, val replacement: String)

  private val RULES: List<ReplacementRule> =
    listOf(
      // Spurious inherent 'o' before '-te' / '-tesi' / '-teso' / '-tese' / '-techo' in Bengali verb stems
      rule("bujhotecho", "bujhteso"),
      rule("bujhoteche", "bujhtese"),
      rule("bujhotechi", "bujhtesi"),
      rule("bujhoteci", "bujhtesi"),
      rule("bujhoteso", "bujhteso"),
      rule("bujhotese", "bujhtese"),
      rule("bujhote", "bujhte"),
      rule("korote", "korte"),
      rule("bolote", "bolte"),
      rule("dekhote", "dekhte"),
      rule("shunote", "shunte"),
      rule("janote", "jante"),
      rule("thakote", "thakte"),
      rule("rakhote", "rakhte"),
      rule("likhote", "likhte"),
      rule("parote", "parte"),
      rule("choltese", "choltese"),
      rule("cholote", "cholte"),
      rule("bosote", "boshte"),
      rule("ashote", "ashte"),
      // Awkward hybrid Dhaka/Chalito verb endings -> natural everyday Dhaka Banglish
      rule("bolteshi", "boltesi"),
      rule("boltesho", "bolteso"),
      rule("bolteshe", "boltese"),
      rule("boltechi", "boltesi"),
      rule("boltecho", "bolteso"),
      rule("bolteche", "boltese"),
      rule("partecho", "parteso"),
      rule("partechi", "partesi"),
      rule("parteche", "partese"),
      rule("parteshi", "partesi"),
      rule("partesho", "parteso"),
      rule("hoiteche", "hoitese"),
      rule("hoitechi", "hoitesi"),
      rule("hoitecho", "hoiteso"),
      rule("hoiteshe", "hoitese"),
      rule("ashtiche", "ashtese"),
      rule("ashtichi", "ashtesi"),
      rule("ashticho", "ashteso"),
      rule("ashteche", "ashtese"),
      rule("ashtechi", "ashtesi"),
      rule("ashtecho", "ashteso"),
      rule("jaitiche", "jaitese"),
      rule("jaitichi", "jaitesi"),
      rule("jaiteche", "jaitese"),
      rule("khaitiche", "khaitese"),
      rule("khaiteche", "khaitese"),
      rule("kortiche", "kortese"),
      rule("kortechi", "kortesi"),
      rule("kortecho", "korteso"),
      rule("korteche", "kortese"),
      rule("dekhtechi", "dekhtesi"),
      rule("dekhtecho", "dekhteso"),
      rule("dekhteche", "dekhtese"),
      rule("shuntechi", "shuntesi"),
      rule("shuntecho", "shunteso"),
      rule("shunteche", "shuntese"),
      rule("bujhtechi", "bujhtesi"),
      rule("bujhtecho", "bujhteso"),
      rule("bujhteche", "bujhtese"),
      rule("likhtechi", "likhtesi"),
      rule("likhtecho", "likhteso"),
      rule("likhteche", "likhtese"),
    )

  private fun rule(pattern: String, replacement: String): ReplacementRule =
    ReplacementRule(Regex("\\b$pattern\\b", RegexOption.IGNORE_CASE), replacement)

  fun normalize(
    input: String,
    customOverrides: Map<String, String> = emptyMap(),
  ): String {
    if (input.isBlank()) return input
    var out = input.replace("।", ".")
    for (r in RULES) {
      out =
        r.regex.replace(out) { match ->
          matchCase(match.value, r.replacement)
        }
    }
    if (customOverrides.isNotEmpty()) {
      for ((rawWrong, rawRight) in customOverrides) {
        val wrong = rawWrong.trim()
        val right = rawRight.trim()
        if (wrong.isEmpty() || right.isEmpty()) continue
        val pattern = Regex("\\b" + Regex.escape(wrong) + "\\b", RegexOption.IGNORE_CASE)
        out = pattern.replace(out) { match -> matchCase(match.value, right) }
      }
    }
    return out
  }

  private fun matchCase(original: String, target: String): String {
    if (original.isEmpty()) return target
    if (original.all { !it.isLetter() || it.isUpperCase() }) return target.uppercase()
    if (original.first().isUpperCase()) {
      return target.replaceFirstChar { it.uppercaseChar() }
    }
    return target
  }
}
