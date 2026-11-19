package org.neteinstein.privatednschanger.di

import dagger.Binds
import dagger.Module
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent
import org.neteinstein.privatednschanger.data.DnsVerifier
import org.neteinstein.privatednschanger.data.NetworkStatusMonitor

@Module
@InstallIn(SingletonComponent::class)
interface AppModule {
    @Binds
    fun dnsVerifier(impl: NetworkStatusMonitor): DnsVerifier
}
