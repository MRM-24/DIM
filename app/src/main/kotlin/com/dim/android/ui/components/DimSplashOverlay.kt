package com.dim.android.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.dim.android.R
import com.dim.android.ui.theme.dimColors
import kotlinx.coroutines.delay

@Composable
fun DimSplashOverlay(
  visible: Boolean,
  onFinished: () -> Unit,
) {
  val scale = remember { Animatable(0.84f) }
  val contentAlpha = remember { Animatable(0f) }

  LaunchedEffect(visible) {
    if (visible) {
      contentAlpha.animateTo(1f, animationSpec = tween(260, easing = FastOutSlowInEasing))
      scale.animateTo(1f, animationSpec = tween(340, easing = FastOutSlowInEasing))
      delay(340L)
      onFinished()
    }
  }

  AnimatedVisibility(
    visible = visible,
    exit = fadeOut(animationSpec = tween(260)),
  ) {
    val dim = MaterialTheme.dimColors
    val bgColor = MaterialTheme.colorScheme.background
    val glowColor = MaterialTheme.colorScheme.primary.copy(alpha = if (dim.isLight) 0.14f else 0.18f)

    Box(
      modifier = Modifier.fillMaxSize().background(bgColor),
      contentAlignment = Alignment.Center,
    ) {
      // Subtle ambient radial halo behind logo
      Box(
        modifier =
          Modifier
            .size(220.dp)
            .clip(CircleShape)
            .background(
              Brush.radialGradient(
                colors = listOf(glowColor, Color.Transparent),
              ),
            ),
      )

      Column(
        modifier = Modifier.scale(scale.value).alpha(contentAlpha.value),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
      ) {
        Image(
          painter = painterResource(id = R.drawable.brand_logo),
          contentDescription = "DIM",
          contentScale = ContentScale.Fit,
          modifier = Modifier.size(84.dp),
        )
        Spacer(Modifier.height(16.dp))
        Text(
          text = "DIM",
          style = MaterialTheme.typography.headlineLarge,
          fontWeight = FontWeight.Bold,
          letterSpacing = (-0.6).sp,
          color = MaterialTheme.colorScheme.onBackground,
        )
        Spacer(Modifier.height(4.dp))
        Text(
          text = "Voice · Guard · Market · Brief · Radar",
          style = MaterialTheme.typography.labelMedium,
          letterSpacing = 0.4.sp,
          color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
      }
    }
  }
}
