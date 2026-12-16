package com.dim.android.market.ui

import androidx.annotation.DrawableRes
import com.dim.android.R

/**
 * O(1) static registry mapping every Market Watch item ID to its custom
 * illustrated WebP drawable resource (R8 resource-shrinking safe).
 */
object ProduceIconRegistry {

  @DrawableRes
  fun drawableFor(itemId: String): Int =
    when (itemId) {
      "potato" -> R.drawable.ic_prod_potato
      "new_potato" -> R.drawable.ic_prod_new_potato
      "onion" -> R.drawable.ic_prod_onion
      "tomato" -> R.drawable.ic_prod_tomato
      "cauliflower" -> R.drawable.ic_prod_cauliflower
      "cabbage" -> R.drawable.ic_prod_cabbage
      "brinjal" -> R.drawable.ic_prod_brinjal
      "green_chilli" -> R.drawable.ic_prod_green_chilli
      "flat_beans" -> R.drawable.ic_prod_flat_beans
      "bottle_gourd" -> R.drawable.ic_prod_bottle_gourd
      "bitter_gourd" -> R.drawable.ic_prod_bitter_gourd
      "pointed_gourd" -> R.drawable.ic_prod_pointed_gourd
      "okra" -> R.drawable.ic_prod_okra
      "snake_gourd" -> R.drawable.ic_prod_snake_gourd
      "ridge_gourd" -> R.drawable.ic_prod_ridge_gourd
      "teasel_gourd" -> R.drawable.ic_prod_teasel_gourd
      "yardlong_beans" -> R.drawable.ic_prod_yardlong_beans
      "green_papaya" -> R.drawable.ic_prod_green_papaya
      "green_banana" -> R.drawable.ic_prod_green_banana
      "carrot" -> R.drawable.ic_prod_carrot
      "radish" -> R.drawable.ic_prod_radish
      "pumpkin" -> R.drawable.ic_prod_pumpkin
      "ash_gourd" -> R.drawable.ic_prod_ash_gourd
      "cucumber" -> R.drawable.ic_prod_cucumber
      "taro" -> R.drawable.ic_prod_taro
      "taro_stolon" -> R.drawable.ic_prod_taro_stolon
      "capsicum" -> R.drawable.ic_prod_capsicum
      "sweet_potato" -> R.drawable.ic_prod_sweet_potato
      "green_peas" -> R.drawable.ic_prod_green_peas
      "broccoli" -> R.drawable.ic_prod_broccoli
      "beetroot" -> R.drawable.ic_prod_beetroot
      "kohlrabi" -> R.drawable.ic_prod_kohlrabi
      "banana_flower" -> R.drawable.ic_prod_banana_flower
      "drumstick" -> R.drawable.ic_prod_drumstick
      "raw_jackfruit" -> R.drawable.ic_prod_raw_jackfruit
      "red_amaranth" -> R.drawable.ic_prod_red_amaranth
      "water_spinach" -> R.drawable.ic_prod_water_spinach
      "malabar_spinach" -> R.drawable.ic_prod_malabar_spinach
      "spinach" -> R.drawable.ic_prod_spinach
      "stem_amaranth" -> R.drawable.ic_prod_stem_amaranth
      "bottle_gourd_leaves" -> R.drawable.ic_prod_bottle_gourd_leaves
      "radish_leaves" -> R.drawable.ic_prod_radish_leaves
      "taro_leaves" -> R.drawable.ic_prod_taro_leaves
      "coriander_leaves" -> R.drawable.ic_prod_coriander_leaves
      "ginger" -> R.drawable.ic_prod_ginger
      "garlic" -> R.drawable.ic_prod_garlic
      "lime" -> R.drawable.ic_prod_lime
      "guava" -> R.drawable.ic_prod_guava
      "malta" -> R.drawable.ic_prod_malta
      "orange" -> R.drawable.ic_prod_orange
      "apple" -> R.drawable.ic_prod_apple
      "grapes" -> R.drawable.ic_prod_grapes
      "pomegranate" -> R.drawable.ic_prod_pomegranate
      "pear" -> R.drawable.ic_prod_pear
      "ripe_papaya" -> R.drawable.ic_prod_ripe_papaya
      "sagor_banana" -> R.drawable.ic_prod_sagor_banana
      "green_coconut" -> R.drawable.ic_prod_green_coconut
      "pineapple" -> R.drawable.ic_prod_pineapple
      "olive" -> R.drawable.ic_prod_olive
      "jujube" -> R.drawable.ic_prod_jujube
      "amla" -> R.drawable.ic_prod_amla
      "star_fruit" -> R.drawable.ic_prod_star_fruit
      "sapodilla" -> R.drawable.ic_prod_sapodilla
      "custard_apple" -> R.drawable.ic_prod_custard_apple
      "dates" -> R.drawable.ic_prod_dates
      "mango" -> R.drawable.ic_prod_mango
      "jackfruit" -> R.drawable.ic_prod_jackfruit
      "litchi" -> R.drawable.ic_prod_litchi
      "watermelon" -> R.drawable.ic_prod_watermelon
      "black_plum" -> R.drawable.ic_prod_black_plum
      "rohu_fish" -> R.drawable.ic_prod_rohu_fish
      "hilsa_fish" -> R.drawable.ic_prod_hilsa_fish
      "pangas_fish" -> R.drawable.ic_prod_pangas_fish
      "tilapia_fish" -> R.drawable.ic_prod_tilapia_fish
      "katla_fish" -> R.drawable.ic_prod_katla_fish
      "prawn" -> R.drawable.ic_prod_prawn
      "mutton" -> R.drawable.ic_prod_mutton
      "beef" -> R.drawable.ic_prod_beef
      "broiler_chicken" -> R.drawable.ic_prod_broiler_chicken
      "sonali_chicken" -> R.drawable.ic_prod_sonali_chicken
      else -> R.drawable.ic_prod_market_basket
    }

  @DrawableRes
  val marketBasketRes: Int = R.drawable.ic_prod_market_basket

  @DrawableRes
  val marketToteRes: Int = R.drawable.ic_prod_market_tote
}
