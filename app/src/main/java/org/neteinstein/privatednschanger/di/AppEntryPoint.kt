package org.neteinstein.privatednschanger.di

import android.content.Context
import dagger.hilt.EntryPoint
import dagger.hilt.InstallIn
import dagger.hilt.android.EntryPointAccessors
import dagger.hilt.components.SingletonComponent
import org.neteinstein.privatednschanger.automation.ControlSettings
import org.neteinstein.privatednschanger.automation.DnsCommands
import org.neteinstein.privatednschanger.data.DnsPresetsRepository
import org.neteinstein.privatednschanger.data.PrivateDnsManager
import org.neteinstein.privatednschanger.data.PrivateDnsToggle
import org.neteinstein.privatednschanger.pause.PauseController
import org.neteinstein.privatednschanger.rules.NetworkRulesMonitor

/** For the receivers and workers Android creates outside Hilt. */
@EntryPoint
@InstallIn(SingletonComponent::class)
interface AppEntryPoint {
    fun dnsManager(): PrivateDnsManager

    fun presets(): DnsPresetsRepository

    fun toggle(): PrivateDnsToggle

    fun pauseController(): PauseController

    fun networkRulesMonitor(): NetworkRulesMonitor

    fun commands(): DnsCommands

    fun controlSettings(): ControlSettings
}

fun Context.appEntryPoint(): AppEntryPoint = EntryPointAccessors.fromApplication(applicationContext, AppEntryPoint::class.java)
