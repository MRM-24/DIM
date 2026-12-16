package com.dim.android

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.Color as AndroidColor
import android.net.Uri
import android.net.VpnService
import android.os.Build
import android.os.Bundle
import android.provider.Settings
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.viewModels
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.core.content.ContextCompat
import com.dim.android.data.AppThemeMode
import com.dim.android.data.DictationSettings
import com.dim.android.firewall.service.DimGuardTileService
import com.dim.android.firewall.service.FirewallRuntimeState
import com.dim.android.firewall.ui.FirewallViewModel
import com.dim.android.firewall.util.BackgroundSettingsHelper
import com.dim.android.security.SecurityGuards
import com.dim.android.service.ServiceBridge
import com.dim.android.market.ui.MarketWatchViewModel
import androidx.compose.foundation.layout.Box
import androidx.compose.runtime.saveable.rememberSaveable
import com.dim.android.freebies.ui.FreebiesViewModel
import com.dim.android.news.ui.NewsBriefViewModel
import com.dim.android.ui.components.DimSplashOverlay
import com.dim.android.notes.ui.NotesViewModel
import com.dim.android.radar.ui.RepoRadarViewModel
import com.dim.android.studio.ui.StudioViewModel
import com.dim.android.ui.main.MainScreen
import com.dim.android.ui.main.MainScreenViewModel
import com.dim.android.ui.theme.DimTheme

class MainActivity : ComponentActivity() {
  private val mainViewModel: MainScreenViewModel by viewModels()
  private val studioViewModel: StudioViewModel by viewModels()
  private val firewallViewModel: FirewallViewModel by viewModels()
  private val marketViewModel: MarketWatchViewModel by viewModels()
  private val notesViewModel: NotesViewModel by viewModels()
  private val newsViewModel: NewsBriefViewModel by viewModels()
  private val radarViewModel: RepoRadarViewModel by viewModels()
  private val freebiesViewModel: FreebiesViewModel by viewModels()

  private var requestedTab by mutableStateOf<Int?>(null)
  private var requestedVoiceSegment by mutableStateOf<Int?>(null)
  private var pendingTileEnable by mutableStateOf(false)

  private val vpnPermissionLauncher =
    registerForActivityResult(ActivityResultContracts.StartActivityForResult()) { result ->
      if (result.resultCode == RESULT_OK) {
        firewallViewModel.enableFirewallAfterConsent()
      } else {
        firewallViewModel.disableFirewall()
      }
    }

  private val notificationPermissionLauncher =
    registerForActivityResult(ActivityResultContracts.RequestPermission()) {
      // Proceed to VPN consent regardless of notification decision;
      // foreground service notification renders automatically when permitted.
      requestVpnConsentAndStart()
    }

  override fun onCreate(savedInstanceState: Bundle?) {
    super.onCreate(savedInstanceState)
    pendingTileEnable = savedInstanceState?.getBoolean(STATE_PENDING_TILE_ENABLE, false) == true
    ServiceBridge.init(this)

    enableEdgeToEdge(
      statusBarStyle = SystemBarStyle.dark(AndroidColor.TRANSPARENT),
      navigationBarStyle = SystemBarStyle.dark(AndroidColor.TRANSPARENT),
    )
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
      window.isNavigationBarContrastEnforced = false
    }

    setContent {
      val settings by mainViewModel.settings.collectAsState()
      LaunchedEffect(settings.themeMode) {
        val isLight = settings.themeMode == AppThemeMode.LIGHT
        val barStyle =
          if (isLight) {
            SystemBarStyle.light(AndroidColor.TRANSPARENT, AndroidColor.TRANSPARENT)
          } else {
            SystemBarStyle.dark(AndroidColor.TRANSPARENT)
          }
        enableEdgeToEdge(statusBarStyle = barStyle, navigationBarStyle = barStyle)
      }
      DimTheme(themeMode = settings.themeMode) {
        LaunchedEffect(settings.acceptedTermsVersion, pendingTileEnable) {
          if (pendingTileEnable &&
            settings.acceptedTermsVersion >= DictationSettings.CURRENT_TERMS_VERSION
          ) {
            pendingTileEnable = false
            beginEnableFirewallFlow()
          }
        }

        var showSplash by rememberSaveable { mutableStateOf(true) }
        Surface(
          modifier = Modifier.fillMaxSize(),
          color = MaterialTheme.colorScheme.background,
        ) {
          Box(modifier = Modifier.fillMaxSize()) {
            MainScreen(
            vm = mainViewModel,
            studioVm = studioViewModel,
            firewallVm = firewallViewModel,
            marketVm = marketViewModel,
            notesVm = notesViewModel,
            newsVm = newsViewModel,
            radarVm = radarViewModel,
            freebiesVm = freebiesViewModel,
            requestedTab = requestedTab,
            requestedVoiceSegment = requestedVoiceSegment,
            onRequestedTabConsumed = {
              requestedTab = null
              requestedVoiceSegment = null
            },
            onEnableFirewall = ::beginEnableFirewallFlow,
            onDisableFirewall = { firewallViewModel.disableFirewall() },
            onRequestBatteryExemption = {
              runCatching {
                startActivity(BackgroundSettingsHelper.buildIgnoreBatteryOptimizationsIntent(this@MainActivity))
              }
            },
            onOpenBackgroundSettings = {
              runCatching {
                startActivity(BackgroundSettingsHelper.buildAppLaunchSettingsIntent(this@MainActivity))
              }.onFailure {
                runCatching {
                  startActivity(
                    Intent(
                      Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
                      Uri.fromParts("package", packageName, null),
                    ),
                  )
                }
              }
            },
            )
            DimSplashOverlay(
              visible = showSplash,
              onFinished = { showSplash = false },
            )
          }
        }
      }
    }

    handleLaunchIntent(intent)
  }

  override fun onNewIntent(intent: Intent) {
    super.onNewIntent(intent)
    setIntent(intent)
    handleLaunchIntent(intent)
  }

  override fun onResume() {
    super.onResume()
    mainViewModel.refreshPermissions()
    firewallViewModel.refreshBatteryStatus()
  }

  override fun onSaveInstanceState(outState: Bundle) {
    super.onSaveInstanceState(outState)
    outState.putBoolean(STATE_PENDING_TILE_ENABLE, pendingTileEnable)
  }

  private fun handleLaunchIntent(intent: Intent?) {
    if (intent == null) return

    if (intent.hasExtra(EXTRA_VOICE_SEGMENT)) {
      val seg = intent.getIntExtra(EXTRA_VOICE_SEGMENT, VOICE_SEG_DICTATE)
      intent.removeExtra(EXTRA_VOICE_SEGMENT)
      requestedVoiceSegment = seg.coerceIn(VOICE_SEG_DICTATE, VOICE_SEG_LIBRARY)
    }
    if (intent.hasExtra(EXTRA_OPEN_TAB)) {
      val tab = intent.getIntExtra(EXTRA_OPEN_TAB, TAB_DICTATE)
      intent.removeExtra(EXTRA_OPEN_TAB)
      requestedTab = tab.coerceIn(TAB_DICTATE, TAB_RECORD)
    }

    val tileToken = intent.getStringExtra(DimGuardTileService.EXTRA_TILE_ENABLE_TOKEN)
    if (tileToken != null) {
      intent.removeExtra(DimGuardTileService.EXTRA_TILE_ENABLE_TOKEN)
      if (FirewallRuntimeState.consumeTileEnableToken(tileToken)) {
        requestedTab = TAB_GUARD
        if (mainViewModel.settings.value.acceptedTermsVersion >= DictationSettings.CURRENT_TERMS_VERSION) {
          pendingTileEnable = false
          beginEnableFirewallFlow()
        } else {
          pendingTileEnable = true
        }
      }
    }
  }

  private fun beginEnableFirewallFlow() {
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
      val granted =
        ContextCompat.checkSelfPermission(
          this,
          Manifest.permission.POST_NOTIFICATIONS,
        ) == PackageManager.PERMISSION_GRANTED
      if (!granted) {
        notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
        return
      }
    }
    requestVpnConsentAndStart()
  }

  private fun requestVpnConsentAndStart() {
    val consentIntent = VpnService.prepare(this)
    if (consentIntent != null) {
      runCatching { vpnPermissionLauncher.launch(consentIntent) }
        .onFailure { firewallViewModel.disableFirewall() }
    } else {
      firewallViewModel.enableFirewallAfterConsent()
    }
  }

  companion object {
    const val EXTRA_OPEN_TAB = "com.dim.android.extra.OPEN_TAB"
    const val EXTRA_VOICE_SEGMENT = "com.dim.android.extra.VOICE_SEGMENT"
    const val VOICE_SEG_DICTATE = 0
    const val VOICE_SEG_NOTES = 1
    const val VOICE_SEG_RECORD = 2
    const val VOICE_SEG_LIBRARY = 3
    const val TAB_VOICE = 0
    const val TAB_DICTATE = 0
    const val TAB_GUARD = 1
    const val TAB_MARKET = 2
    const val TAB_NEWS = 3
    const val TAB_RADAR = 4
    const val TAB_SETTINGS = 5
    const val TAB_RECORD = 6
    private const val STATE_PENDING_TILE_ENABLE = "state_pending_tile_enable"
  }
}
