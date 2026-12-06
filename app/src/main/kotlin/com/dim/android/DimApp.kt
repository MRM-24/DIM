package com.dim.android

import android.app.Application
import com.dim.android.data.FrictionCooldownManager
import com.dim.android.firewall.data.FirewallRepository
import com.dim.android.service.ServiceBridge

class DimApp : Application() {
  val firewallRepository: FirewallRepository by lazy {
    FirewallRepository(applicationContext)
  }

  override fun onCreate() {
    super.onCreate()
    ServiceBridge.init(this)
    FrictionCooldownManager.init(this)
  }
}
