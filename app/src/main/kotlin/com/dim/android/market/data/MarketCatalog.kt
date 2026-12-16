package com.dim.android.market.data

import com.dim.android.market.model.FreshnessBadge
import com.dim.android.market.model.MarketItem
import com.dim.android.market.model.MarketPriceOverride
import com.dim.android.market.model.PriceRange
import com.dim.android.market.model.ProduceCategory
import com.dim.android.market.model.ProduceUnit
import com.dim.android.market.model.QuizRound
import com.dim.android.market.model.SeasonId
import com.dim.android.market.model.WeightGuideEntry
import java.time.LocalDate
import java.time.ZoneId
import java.time.temporal.ChronoUnit

/**
 * Clean-room English catalog of 70 common Dhaka retail market produce items,
 * seeded with baseline retail prices and official TCB historical comparisons
 * so Market Watch works smoothly even before the first live sync.
 */
object MarketCatalog {

  const val BASELINE_UPDATED_DATE = "2026-12-06"
  val DHAKA_ZONE: ZoneId = ZoneId.of("Asia/Dhaka")

  val baselineItems: List<MarketItem> =
    listOf(
      // Vegetables (35)
      MarketItem(
        id = "potato",
        englishName = "Potato",
        searchAliases = listOf("alu", "spud"),
        category = ProduceCategory.VEGETABLES,
        unit = ProduceUnit.KG,
        minPrice = 25,
        maxPrice = 30,
        inSeason = false,
        reportDate = BASELINE_UPDATED_DATE,
        source = "TCB",
        weekRange = PriceRange(25, 30),
        monthRange = PriceRange(25, 30),
        yearRange = PriceRange(25, 30),
      ),
      MarketItem(
        id = "new_potato",
        englishName = "New Potato",
        searchAliases = listOf("notun alu", "baby potato"),
        category = ProduceCategory.VEGETABLES,
        unit = ProduceUnit.KG,
        minPrice = 140,
        maxPrice = 150,
        inSeason = true,
      ),
      MarketItem(
        id = "onion",
        englishName = "Onion (Local)",
        searchAliases = listOf("deshi peyaj", "peyaj", "local onion"),
        category = ProduceCategory.VEGETABLES,
        unit = ProduceUnit.KG,
        minPrice = 50,
        maxPrice = 65,
        inSeason = false,
        reportDate = BASELINE_UPDATED_DATE,
        source = "TCB",
        weekRange = PriceRange(45, 55),
        monthRange = PriceRange(40, 60),
        yearRange = PriceRange(130, 150),
      ),
      MarketItem(
        id = "tomato",
        englishName = "Tomato",
        searchAliases = listOf("tomatoes"),
        category = ProduceCategory.VEGETABLES,
        unit = ProduceUnit.KG,
        minPrice = 80,
        maxPrice = 150,
        inSeason = true,
      ),
      MarketItem(
        id = "cauliflower",
        englishName = "Cauliflower",
        searchAliases = listOf("fulkopi"),
        category = ProduceCategory.VEGETABLES,
        unit = ProduceUnit.PIECE,
        minPrice = 30,
        maxPrice = 40,
        inSeason = true,
      ),
      MarketItem(
        id = "cabbage",
        englishName = "Cabbage",
        searchAliases = listOf("badhakopi"),
        category = ProduceCategory.VEGETABLES,
        unit = ProduceUnit.PIECE,
        minPrice = 30,
        maxPrice = 40,
        inSeason = true,
      ),
      MarketItem(
        id = "brinjal",
        englishName = "Long Brinjal (Eggplant)",
        searchAliases = listOf("lomba begun", "begun", "eggplant", "aubergine"),
        category = ProduceCategory.VEGETABLES,
        unit = ProduceUnit.KG,
        minPrice = 80,
        maxPrice = 100,
        inSeason = false,
        reportDate = BASELINE_UPDATED_DATE,
        source = "TCB",
        weekRange = PriceRange(50, 110),
        monthRange = PriceRange(60, 100),
        yearRange = PriceRange(70, 100),
      ),
      MarketItem(
        id = "green_chilli",
        englishName = "Green Chilli",
        searchAliases = listOf("kacha morich", "morich", "chili", "pepper"),
        category = ProduceCategory.VEGETABLES,
        unit = ProduceUnit.KG,
        minPrice = 50,
        maxPrice = 120,
        inSeason = false,
        reportDate = BASELINE_UPDATED_DATE,
        source = "TCB",
        weekRange = PriceRange(80, 120),
        monthRange = PriceRange(80, 160),
        yearRange = PriceRange(160, 200),
      ),
      MarketItem(
        id = "flat_beans",
        englishName = "Flat Beans",
        searchAliases = listOf("shim", "hyacinth bean"),
        category = ProduceCategory.VEGETABLES,
        unit = ProduceUnit.KG,
        minPrice = 50,
        maxPrice = 80,
        inSeason = true,
      ),
      MarketItem(
        id = "bottle_gourd",
        englishName = "Bottle Gourd",
        searchAliases = listOf("lau", "calabash"),
        category = ProduceCategory.VEGETABLES,
        unit = ProduceUnit.KG,
        minPrice = 60,
        maxPrice = 70,
        inSeason = true,
      ),
      MarketItem(
        id = "bitter_gourd",
        englishName = "Bitter Gourd",
        searchAliases = listOf("korola", "bitter melon"),
        category = ProduceCategory.VEGETABLES,
        unit = ProduceUnit.KG,
        minPrice = 60,
        maxPrice = 80,
        inSeason = false,
      ),
      MarketItem(
        id = "pointed_gourd",
        englishName = "Pointed Gourd",
        searchAliases = listOf("potol", "parwal"),
        category = ProduceCategory.VEGETABLES,
        unit = ProduceUnit.KG,
        minPrice = 50,
        maxPrice = 60,
        inSeason = false,
      ),
      MarketItem(
        id = "okra",
        englishName = "Okra (Lady's Finger)",
        searchAliases = listOf("dherosh", "bhindi"),
        category = ProduceCategory.VEGETABLES,
        unit = ProduceUnit.KG,
        minPrice = 50,
        maxPrice = 60,
        inSeason = false,
      ),
      MarketItem(
        id = "snake_gourd",
        englishName = "Snake Gourd",
        searchAliases = listOf("chichinga"),
        category = ProduceCategory.VEGETABLES,
        unit = ProduceUnit.KG,
        minPrice = 50,
        maxPrice = 60,
        inSeason = false,
      ),
      MarketItem(
        id = "ridge_gourd",
        englishName = "Ridge Gourd",
        searchAliases = listOf("jhinga"),
        category = ProduceCategory.VEGETABLES,
        unit = ProduceUnit.KG,
        minPrice = 60,
        maxPrice = 80,
        inSeason = false,
      ),
      MarketItem(
        id = "teasel_gourd",
        englishName = "Teasel Gourd",
        searchAliases = listOf("kakrol", "spiny gourd"),
        category = ProduceCategory.VEGETABLES,
        unit = ProduceUnit.KG,
        minPrice = 80,
        maxPrice = 100,
        inSeason = false,
      ),
      MarketItem(
        id = "yardlong_beans",
        englishName = "Yardlong Beans",
        searchAliases = listOf("borboti", "long beans"),
        category = ProduceCategory.VEGETABLES,
        unit = ProduceUnit.KG,
        minPrice = 60,
        maxPrice = 80,
        inSeason = false,
      ),
      MarketItem(
        id = "green_papaya",
        englishName = "Green Papaya",
        searchAliases = listOf("kacha pepe", "raw papaya"),
        category = ProduceCategory.VEGETABLES,
        unit = ProduceUnit.KG,
        minPrice = 25,
        maxPrice = 30,
        inSeason = false,
      ),
      MarketItem(
        id = "green_banana",
        englishName = "Green Banana (Plantain)",
        searchAliases = listOf("kacha kola", "plantain"),
        category = ProduceCategory.VEGETABLES,
        unit = ProduceUnit.HALI,
        minPrice = 40,
        maxPrice = 40,
        inSeason = false,
      ),
      MarketItem(
        id = "carrot",
        englishName = "Carrot",
        searchAliases = listOf("gajor"),
        category = ProduceCategory.VEGETABLES,
        unit = ProduceUnit.KG,
        minPrice = 120,
        maxPrice = 130,
        inSeason = true,
      ),
      MarketItem(
        id = "radish",
        englishName = "Radish",
        searchAliases = listOf("mula", "daikon"),
        category = ProduceCategory.VEGETABLES,
        unit = ProduceUnit.KG,
        minPrice = 40,
        maxPrice = 60,
        inSeason = true,
      ),
      MarketItem(
        id = "pumpkin",
        englishName = "Sweet Pumpkin",
        searchAliases = listOf("misti kumra", "kumra"),
        category = ProduceCategory.VEGETABLES,
        unit = ProduceUnit.KG,
        minPrice = 40,
        maxPrice = 50,
        inSeason = false,
      ),
      MarketItem(
        id = "ash_gourd",
        englishName = "Ash Gourd",
        searchAliases = listOf("chal kumra", "wax gourd"),
        category = ProduceCategory.VEGETABLES,
        unit = ProduceUnit.PIECE,
        minPrice = 50,
        maxPrice = 60,
        inSeason = false,
      ),
      MarketItem(
        id = "cucumber",
        englishName = "Cucumber",
        searchAliases = listOf("shosha"),
        category = ProduceCategory.VEGETABLES,
        unit = ProduceUnit.KG,
        minPrice = 50,
        maxPrice = 90,
        inSeason = false,
        reportDate = BASELINE_UPDATED_DATE,
        source = "TCB",
        weekRange = PriceRange(50, 80),
        monthRange = PriceRange(60, 80),
        yearRange = PriceRange(60, 100),
      ),
      MarketItem(
        id = "taro",
        englishName = "Taro Root",
        searchAliases = listOf("kochu", "arbi"),
        category = ProduceCategory.VEGETABLES,
        unit = ProduceUnit.KG,
        minPrice = 40,
        maxPrice = 50,
        inSeason = false,
      ),
      MarketItem(
        id = "taro_stolon",
        englishName = "Taro Stolon",
        searchAliases = listOf("kochur loti", "loti"),
        category = ProduceCategory.VEGETABLES,
        unit = ProduceUnit.KG,
        minPrice = 80,
        maxPrice = 80,
        inSeason = false,
      ),
      MarketItem(
        id = "capsicum",
        englishName = "Capsicum (Bell Pepper)",
        searchAliases = listOf("bell pepper"),
        category = ProduceCategory.VEGETABLES,
        unit = ProduceUnit.KG,
        minPrice = 300,
        maxPrice = 300,
        inSeason = true,
      ),
      MarketItem(
        id = "sweet_potato",
        englishName = "Sweet Potato",
        searchAliases = listOf("misti alu"),
        category = ProduceCategory.VEGETABLES,
        unit = ProduceUnit.KG,
        minPrice = 40,
        maxPrice = 60,
        inSeason = true,
      ),
      MarketItem(
        id = "green_peas",
        englishName = "Green Peas",
        searchAliases = listOf("motorshuti"),
        category = ProduceCategory.VEGETABLES,
        unit = ProduceUnit.KG,
        minPrice = 120,
        maxPrice = 160,
        inSeason = true,
      ),
      MarketItem(
        id = "broccoli",
        englishName = "Broccoli",
        searchAliases = listOf("green cauliflower"),
        category = ProduceCategory.VEGETABLES,
        unit = ProduceUnit.PIECE,
        minPrice = 60,
        maxPrice = 80,
        inSeason = true,
      ),
      MarketItem(
        id = "beetroot",
        englishName = "Beetroot",
        searchAliases = listOf("beet"),
        category = ProduceCategory.VEGETABLES,
        unit = ProduceUnit.KG,
        minPrice = 80,
        maxPrice = 100,
        inSeason = true,
      ),
      MarketItem(
        id = "kohlrabi",
        englishName = "Kohlrabi",
        searchAliases = listOf("olkopi"),
        category = ProduceCategory.VEGETABLES,
        unit = ProduceUnit.KG,
        minPrice = 60,
        maxPrice = 80,
        inSeason = true,
      ),
      MarketItem(
        id = "banana_flower",
        englishName = "Banana Flower",
        searchAliases = listOf("mocha"),
        category = ProduceCategory.VEGETABLES,
        unit = ProduceUnit.PIECE,
        minPrice = 30,
        maxPrice = 40,
        inSeason = false,
      ),
      MarketItem(
        id = "drumstick",
        englishName = "Drumstick",
        searchAliases = listOf("sajna", "moringa"),
        category = ProduceCategory.VEGETABLES,
        unit = ProduceUnit.KG,
        minPrice = 0,
        maxPrice = 0,
        inSeason = false,
        returnsInSeason = "Spring",
      ),
      MarketItem(
        id = "raw_jackfruit",
        englishName = "Raw Jackfruit",
        searchAliases = listOf("echor", "green jackfruit"),
        category = ProduceCategory.VEGETABLES,
        unit = ProduceUnit.KG,
        minPrice = 0,
        maxPrice = 0,
        inSeason = false,
        returnsInSeason = "Summer",
      ),

      // Leafy Greens (8)
      MarketItem(
        id = "red_amaranth",
        englishName = "Red Amaranth",
        searchAliases = listOf("lal shak", "lalshak"),
        category = ProduceCategory.LEAFY_GREENS,
        unit = ProduceUnit.BUNDLE,
        minPrice = 15,
        maxPrice = 20,
        inSeason = true,
      ),
      MarketItem(
        id = "water_spinach",
        englishName = "Water Spinach",
        searchAliases = listOf("kolmi shak", "kolmi"),
        category = ProduceCategory.LEAFY_GREENS,
        unit = ProduceUnit.BUNDLE,
        minPrice = 10,
        maxPrice = 20,
        inSeason = false,
      ),
      MarketItem(
        id = "malabar_spinach",
        englishName = "Malabar Spinach",
        searchAliases = listOf("pui shak", "pui"),
        category = ProduceCategory.LEAFY_GREENS,
        unit = ProduceUnit.BUNDLE,
        minPrice = 30,
        maxPrice = 40,
        inSeason = false,
      ),
      MarketItem(
        id = "spinach",
        englishName = "Spinach",
        searchAliases = listOf("palong shak", "palong"),
        category = ProduceCategory.LEAFY_GREENS,
        unit = ProduceUnit.BUNDLE,
        minPrice = 25,
        maxPrice = 25,
        inSeason = true,
      ),
      MarketItem(
        id = "stem_amaranth",
        englishName = "Stem Amaranth",
        searchAliases = listOf("data shak", "data"),
        category = ProduceCategory.LEAFY_GREENS,
        unit = ProduceUnit.BUNDLE,
        minPrice = 20,
        maxPrice = 20,
        inSeason = false,
      ),
      MarketItem(
        id = "bottle_gourd_leaves",
        englishName = "Bottle Gourd Leaves",
        searchAliases = listOf("lau shak", "laushak"),
        category = ProduceCategory.LEAFY_GREENS,
        unit = ProduceUnit.BUNDLE,
        minPrice = 30,
        maxPrice = 40,
        inSeason = false,
      ),
      MarketItem(
        id = "radish_leaves",
        englishName = "Radish Leaves",
        searchAliases = listOf("mula shak", "mulashak"),
        category = ProduceCategory.LEAFY_GREENS,
        unit = ProduceUnit.BUNDLE,
        minPrice = 15,
        maxPrice = 20,
        inSeason = true,
      ),
      MarketItem(
        id = "taro_leaves",
        englishName = "Taro Leaves",
        searchAliases = listOf("kochu shak", "kochushak"),
        category = ProduceCategory.LEAFY_GREENS,
        unit = ProduceUnit.BUNDLE,
        minPrice = 15,
        maxPrice = 20,
        inSeason = false,
      ),

      // Spices & Herbs (4)
      MarketItem(
        id = "coriander_leaves",
        englishName = "Coriander Leaves",
        searchAliases = listOf("dhonepata", "cilantro"),
        category = ProduceCategory.SPICES,
        unit = ProduceUnit.GRAM_100,
        minPrice = 30,
        maxPrice = 40,
        inSeason = true,
      ),
      MarketItem(
        id = "ginger",
        englishName = "Ginger",
        searchAliases = listOf("ada"),
        category = ProduceCategory.SPICES,
        unit = ProduceUnit.KG,
        minPrice = 100,
        maxPrice = 150,
        inSeason = false,
        reportDate = BASELINE_UPDATED_DATE,
        source = "TCB",
        weekRange = PriceRange(100, 150),
        monthRange = PriceRange(120, 160),
        yearRange = PriceRange(140, 170),
      ),
      MarketItem(
        id = "garlic",
        englishName = "Garlic (Local)",
        searchAliases = listOf("deshi rosun", "rosun"),
        category = ProduceCategory.SPICES,
        unit = ProduceUnit.KG,
        minPrice = 110,
        maxPrice = 130,
        inSeason = false,
        reportDate = BASELINE_UPDATED_DATE,
        source = "TCB",
        weekRange = PriceRange(100, 140),
        monthRange = PriceRange(100, 120),
        yearRange = PriceRange(60, 140),
      ),
      MarketItem(
        id = "lime",
        englishName = "Lime",
        searchAliases = listOf("lebu", "lemon"),
        category = ProduceCategory.SPICES,
        unit = ProduceUnit.HALI,
        minPrice = 20,
        maxPrice = 30,
        inSeason = false,
        reportDate = BASELINE_UPDATED_DATE,
        source = "TCB",
        weekRange = PriceRange(20, 30),
        monthRange = PriceRange(20, 30),
      ),

      // Fruits (23)
      MarketItem(
        id = "guava",
        englishName = "Guava",
        searchAliases = listOf("peyara"),
        category = ProduceCategory.FRUITS,
        unit = ProduceUnit.KG,
        minPrice = 70,
        maxPrice = 100,
        inSeason = false,
      ),
      MarketItem(
        id = "malta",
        englishName = "Malta (Sweet Orange)",
        searchAliases = listOf("sweet orange"),
        category = ProduceCategory.FRUITS,
        unit = ProduceUnit.KG,
        minPrice = 350,
        maxPrice = 400,
        inSeason = true,
      ),
      MarketItem(
        id = "orange",
        englishName = "Orange (Mandarin)",
        searchAliases = listOf("komola", "tangerine"),
        category = ProduceCategory.FRUITS,
        unit = ProduceUnit.KG,
        minPrice = 350,
        maxPrice = 400,
        inSeason = true,
      ),
      MarketItem(
        id = "apple",
        englishName = "Apple",
        searchAliases = listOf("apel"),
        category = ProduceCategory.FRUITS,
        unit = ProduceUnit.KG,
        minPrice = 350,
        maxPrice = 450,
        inSeason = false,
      ),
      MarketItem(
        id = "grapes",
        englishName = "Grapes",
        searchAliases = listOf("angur"),
        category = ProduceCategory.FRUITS,
        unit = ProduceUnit.KG,
        minPrice = 450,
        maxPrice = 500,
        inSeason = false,
      ),
      MarketItem(
        id = "pomegranate",
        englishName = "Pomegranate",
        searchAliases = listOf("dalim", "anar"),
        category = ProduceCategory.FRUITS,
        unit = ProduceUnit.KG,
        minPrice = 450,
        maxPrice = 500,
        inSeason = false,
      ),
      MarketItem(
        id = "pear",
        englishName = "Pear",
        searchAliases = listOf("naspati"),
        category = ProduceCategory.FRUITS,
        unit = ProduceUnit.KG,
        minPrice = 330,
        maxPrice = 400,
        inSeason = false,
      ),
      MarketItem(
        id = "ripe_papaya",
        englishName = "Ripe Papaya",
        searchAliases = listOf("paka pepe"),
        category = ProduceCategory.FRUITS,
        unit = ProduceUnit.KG,
        minPrice = 100,
        maxPrice = 120,
        inSeason = false,
      ),
      MarketItem(
        id = "sagor_banana",
        englishName = "Banana (Sagor)",
        searchAliases = listOf("sagor kola", "kola"),
        category = ProduceCategory.FRUITS,
        unit = ProduceUnit.HALI,
        minPrice = 40,
        maxPrice = 60,
        inSeason = false,
      ),
      MarketItem(
        id = "green_coconut",
        englishName = "Green Coconut",
        searchAliases = listOf("dab", "coconut"),
        category = ProduceCategory.FRUITS,
        unit = ProduceUnit.PIECE,
        minPrice = 150,
        maxPrice = 220,
        inSeason = false,
      ),
      MarketItem(
        id = "pineapple",
        englishName = "Pineapple",
        searchAliases = listOf("anaros"),
        category = ProduceCategory.FRUITS,
        unit = ProduceUnit.PIECE,
        minPrice = 40,
        maxPrice = 70,
        inSeason = false,
      ),
      MarketItem(
        id = "olive",
        englishName = "Olive",
        searchAliases = listOf("jolpai"),
        category = ProduceCategory.FRUITS,
        unit = ProduceUnit.KG,
        minPrice = 40,
        maxPrice = 50,
        inSeason = true,
      ),
      MarketItem(
        id = "jujube",
        englishName = "Jujube",
        searchAliases = listOf("boroi", "kul"),
        category = ProduceCategory.FRUITS,
        unit = ProduceUnit.KG,
        minPrice = 100,
        maxPrice = 120,
        inSeason = true,
      ),
      MarketItem(
        id = "amla",
        englishName = "Amla (Gooseberry)",
        searchAliases = listOf("amloki", "gooseberry"),
        category = ProduceCategory.FRUITS,
        unit = ProduceUnit.KG,
        minPrice = 200,
        maxPrice = 240,
        inSeason = true,
      ),
      MarketItem(
        id = "star_fruit",
        englishName = "Star Fruit",
        searchAliases = listOf("kamranga", "carambola"),
        category = ProduceCategory.FRUITS,
        unit = ProduceUnit.KG,
        minPrice = 60,
        maxPrice = 80,
        inSeason = false,
      ),
      MarketItem(
        id = "sapodilla",
        englishName = "Sapodilla",
        searchAliases = listOf("sofeda", "chikoo"),
        category = ProduceCategory.FRUITS,
        unit = ProduceUnit.KG,
        minPrice = 120,
        maxPrice = 150,
        inSeason = false,
      ),
      MarketItem(
        id = "custard_apple",
        englishName = "Custard Apple",
        searchAliases = listOf("ata"),
        category = ProduceCategory.FRUITS,
        unit = ProduceUnit.KG,
        minPrice = 0,
        maxPrice = 0,
        inSeason = false,
        returnsInSeason = "Autumn",
      ),
      MarketItem(
        id = "dates",
        englishName = "Dates",
        searchAliases = listOf("khejur"),
        category = ProduceCategory.FRUITS,
        unit = ProduceUnit.KG,
        minPrice = 350,
        maxPrice = 550,
        inSeason = false,
        reportDate = BASELINE_UPDATED_DATE,
        source = "TCB",
        weekRange = PriceRange(350, 550),
        monthRange = PriceRange(350, 550),
      ),
      MarketItem(
        id = "mango",
        englishName = "Mango",
        searchAliases = listOf("aam"),
        category = ProduceCategory.FRUITS,
        unit = ProduceUnit.KG,
        minPrice = 0,
        maxPrice = 0,
        inSeason = false,
        returnsInSeason = "Summer",
      ),
      MarketItem(
        id = "jackfruit",
        englishName = "Jackfruit",
        searchAliases = listOf("kathal"),
        category = ProduceCategory.FRUITS,
        unit = ProduceUnit.PIECE,
        minPrice = 0,
        maxPrice = 0,
        inSeason = false,
        returnsInSeason = "Summer",
      ),
      MarketItem(
        id = "litchi",
        englishName = "Litchi",
        searchAliases = listOf("lichu", "lychee"),
        category = ProduceCategory.FRUITS,
        unit = ProduceUnit.KG,
        minPrice = 0,
        maxPrice = 0,
        inSeason = false,
        returnsInSeason = "Summer",
      ),
      MarketItem(
        id = "watermelon",
        englishName = "Watermelon",
        searchAliases = listOf("tormuj"),
        category = ProduceCategory.FRUITS,
        unit = ProduceUnit.KG,
        minPrice = 0,
        maxPrice = 0,
        inSeason = false,
        returnsInSeason = "Spring",
      ),
      MarketItem(
        id = "black_plum",
        englishName = "Black Plum (Jamun)",
        searchAliases = listOf("jam", "jamun"),
        category = ProduceCategory.FRUITS,
        unit = ProduceUnit.KG,
        minPrice = 0,
        maxPrice = 0,
        inSeason = false,
        returnsInSeason = "Summer",
      ),
      // ── Fish & Meat (Dhaka Kitchen Market & TCB Daily Sheet) ────────
      MarketItem(
        id = "rohu_fish",
        englishName = "Rohu Fish",
        searchAliases = listOf("rui", "rui mach", "rohu", "carp"),
        category = ProduceCategory.MEAT_FISH,
        unit = ProduceUnit.KG,
        minPrice = 340,
        maxPrice = 430,
        inSeason = true,
      ),
      MarketItem(
        id = "hilsa_fish",
        englishName = "Hilsa Fish",
        searchAliases = listOf("ilish", "ilish mach", "hilsa", "hilsha"),
        category = ProduceCategory.MEAT_FISH,
        unit = ProduceUnit.KG,
        minPrice = 1400,
        maxPrice = 1900,
        inSeason = true,
      ),
      MarketItem(
        id = "pangas_fish",
        englishName = "Pangas Fish",
        searchAliases = listOf("pangas", "pangash", "catfish"),
        category = ProduceCategory.MEAT_FISH,
        unit = ProduceUnit.KG,
        minPrice = 180,
        maxPrice = 230,
        inSeason = true,
      ),
      MarketItem(
        id = "tilapia_fish",
        englishName = "Tilapia Fish",
        searchAliases = listOf("telapiya", "tilapia", "telapia"),
        category = ProduceCategory.MEAT_FISH,
        unit = ProduceUnit.KG,
        minPrice = 210,
        maxPrice = 260,
        inSeason = true,
      ),
      MarketItem(
        id = "katla_fish",
        englishName = "Katla Fish",
        searchAliases = listOf("katla", "katol", "catla"),
        category = ProduceCategory.MEAT_FISH,
        unit = ProduceUnit.KG,
        minPrice = 350,
        maxPrice = 450,
        inSeason = true,
      ),
      MarketItem(
        id = "prawn",
        englishName = "Prawn / Shrimp",
        searchAliases = listOf("chingri", "golda chingri", "bagda", "shrimp"),
        category = ProduceCategory.MEAT_FISH,
        unit = ProduceUnit.KG,
        minPrice = 650,
        maxPrice = 950,
        inSeason = true,
      ),
      MarketItem(
        id = "mutton",
        englishName = "Mutton (Goat)",
        searchAliases = listOf("khashi", "khashir mangsho", "goat meat", "mutton"),
        category = ProduceCategory.MEAT_FISH,
        unit = ProduceUnit.KG,
        minPrice = 1100,
        maxPrice = 1200,
        inSeason = true,
      ),
      MarketItem(
        id = "beef",
        englishName = "Beef",
        searchAliases = listOf("gorur mangsho", "goru", "beef"),
        category = ProduceCategory.MEAT_FISH,
        unit = ProduceUnit.KG,
        minPrice = 750,
        maxPrice = 800,
        inSeason = true,
      ),
      MarketItem(
        id = "broiler_chicken",
        englishName = "Broiler Chicken",
        searchAliases = listOf("broiler murgi", "murgi", "chicken", "broiler"),
        category = ProduceCategory.MEAT_FISH,
        unit = ProduceUnit.KG,
        minPrice = 175,
        maxPrice = 210,
        inSeason = true,
      ),
      MarketItem(
        id = "sonali_chicken",
        englishName = "Sonali Chicken",
        searchAliases = listOf("sonali murgi", "deshi murgi", "sonali"),
        category = ProduceCategory.MEAT_FISH,
        unit = ProduceUnit.KG,
        minPrice = 290,
        maxPrice = 340,
        inSeason = true,
      ),
    )

  val seasonItems: Map<SeasonId, List<String>> =
    mapOf(
      SeasonId.SUMMER to
        listOf(
          "mango", "jackfruit", "litchi", "black_plum", "watermelon", "pineapple",
          "ridge_gourd", "snake_gourd", "pointed_gourd", "okra", "yardlong_beans",
          "cucumber", "malabar_spinach", "stem_amaranth", "water_spinach",
          "raw_jackfruit", "bitter_gourd",
        ),
      SeasonId.MONSOON to
        listOf(
          "mango", "jackfruit", "pineapple", "guava", "teasel_gourd", "snake_gourd",
          "ridge_gourd", "okra", "taro_stolon", "taro", "malabar_spinach",
          "water_spinach", "ash_gourd", "star_fruit", "green_coconut",
        ),
      SeasonId.AUTUMN to
        listOf(
          "custard_apple", "guava", "malta", "olive", "star_fruit", "ash_gourd",
          "pumpkin", "taro", "banana_flower", "teasel_gourd", "bottle_gourd_leaves",
        ),
      SeasonId.LATE_AUTUMN to
        listOf(
          "new_potato", "cauliflower", "cabbage", "flat_beans", "radish", "radish_leaves",
          "red_amaranth", "spinach", "bottle_gourd", "olive", "amla", "malta",
          "orange", "carrot", "tomato", "coriander_leaves",
        ),
      SeasonId.WINTER to
        listOf(
          "cauliflower", "cabbage", "flat_beans", "tomato", "carrot", "radish",
          "beetroot", "kohlrabi", "broccoli", "capsicum", "green_peas", "spinach",
          "red_amaranth", "coriander_leaves", "sweet_potato", "new_potato",
          "jujube", "orange", "bottle_gourd",
        ),
      SeasonId.SPRING to
        listOf(
          "drumstick", "watermelon", "raw_jackfruit", "bitter_gourd", "stem_amaranth",
          "pumpkin", "jujube", "cucumber", "tomato", "bottle_gourd",
        ),
    )

  val yearRoundStaples: List<String> =
    listOf(
      "potato", "onion", "garlic", "ginger", "green_chilli", "brinjal", "lime",
      "green_papaya", "green_banana", "sagor_banana", "green_coconut", "dates",
      "apple", "grapes", "pomegranate", "pear",
    )

  val quizRounds: List<QuizRound> =
    listOf(
      QuizRound("potato", 0.5, "500 g of Potatoes"),
      QuizRound("cauliflower", 1.0, "1 Cauliflower"),
      QuizRound("green_chilli", 0.25, "250 g of Green Chillies"),
      QuizRound("tomato", 0.5, "500 g of Tomatoes"),
      QuizRound("red_amaranth", 1.0, "1 Bundle of Red Amaranth"),
    )

  fun generateRandomQuizRounds(
    items: List<MarketItem>,
    count: Int = 5,
    excludeIds: Set<String> = emptySet(),
  ): List<QuizRound> {
    val available = items.filter { it.isAvailable && it.minPrice > 0 && it.maxPrice > 0 }
    if (available.isEmpty()) return quizRounds

    val preferred = available.filter { it.id !in excludeIds }.shuffled()
    val fallback = available.filter { it.id in excludeIds }.shuffled()
    val picked = (preferred + fallback).take(count)

    return picked.map { item ->
      val qty =
        when (item.unit) {
          ProduceUnit.KG -> {
            if (item.maxPrice >= 600) listOf(0.5, 1.0).random()
            else if (item.maxPrice >= 200) listOf(0.25, 0.5, 1.0).random()
            else listOf(0.5, 1.0, 2.0).random()
          }
          ProduceUnit.PIECE -> listOf(1.0, 2.0).random()
          ProduceUnit.BUNDLE -> listOf(1.0, 2.0).random()
          ProduceUnit.HALI -> listOf(1.0, 2.0).random()
          ProduceUnit.GRAM_100 -> listOf(1.0, 2.0, 2.5).random()
        }
      val qtyLabel = com.dim.android.market.model.MarketFormatting.formatQuantity(item.unit, qty)
      val prompt =
        when (item.unit) {
          ProduceUnit.PIECE -> "$qtyLabel ${item.englishName}"
          else -> "$qtyLabel of ${item.englishName}"
        }
      QuizRound(itemId = item.id, quantity = qty, prompt = prompt)
    }
  }

  val weightGuide: List<WeightGuideEntry> =
    listOf(
      WeightGuideEntry("potato", "500 g Potatoes", "About 4 to 5 medium potatoes", 5),
      WeightGuideEntry("onion", "500 g Local Onions", "About 6 to 8 small local onions", 7),
      WeightGuideEntry("tomato", "500 g Tomatoes", "About 4 to 5 medium tomatoes", 5),
      WeightGuideEntry("bitter_gourd", "500 g Bitter Gourd", "About 3 to 4 medium gourds", 4),
    )

  fun mergeWithOverrides(overrides: Map<String, MarketPriceOverride>): List<MarketItem> {
    if (overrides.isEmpty()) return baselineItems
    return baselineItems.map { item ->
      val live = overrides[item.id]
      if (live == null || !item.isAvailable) {
        item
      } else {
        item.copy(
          minPrice = live.min,
          maxPrice = live.max,
          reportDate = live.reportDate ?: item.reportDate,
          source = live.source.ifBlank { item.source },
          weekRange = live.week ?: item.weekRange,
          monthRange = live.month ?: item.monthRange,
          yearRange = live.year ?: item.yearRange,
        )
      }
    }
  }

  fun currentDhakaSeason(today: LocalDate = LocalDate.now(DHAKA_ZONE)): SeasonId {
    val md = today.monthValue * 100 + today.dayOfMonth
    if (md >= 1216 || md < 213) return SeasonId.WINTER
    var active = SeasonId.SPRING
    val ordered =
      SeasonId.entries
        .filter { it != SeasonId.WINTER }
        .sortedBy { it.startMonth * 100 + it.startDay }
    for (season in ordered) {
      if (md >= season.startMonth * 100 + season.startDay) {
        active = season
      }
    }
    return active
  }

  fun freshnessBadge(
    reportDate: String?,
    today: LocalDate = LocalDate.now(DHAKA_ZONE),
  ): FreshnessBadge {
    if (reportDate.isNullOrBlank()) {
      return FreshnessBadge(label = "Estimate", isStale = false, isEstimate = true)
    }
    val parsed = runCatching { LocalDate.parse(reportDate) }.getOrNull()
      ?: return FreshnessBadge(label = "Estimate", isStale = false, isEstimate = true)
    val days = ChronoUnit.DAYS.between(parsed, today)
    return when {
      days > 7 -> FreshnessBadge(label = "Update pending", isStale = true, isEstimate = false)
      days <= 0 -> FreshnessBadge(label = "Updated today", isStale = false, isEstimate = false)
      days == 1L -> FreshnessBadge(label = "Updated yesterday", isStale = false, isEstimate = false)
      else -> FreshnessBadge(label = "$days days ago", isStale = false, isEstimate = false)
    }
  }
}
