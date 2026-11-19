package org.neteinstein.privatednschanger.data

import androidx.annotation.StringRes
import org.neteinstein.privatednschanger.R

/**
 * Who runs a DNS service and how it treats your data. Facts come from each provider's own
 * documentation and privacy policy (checked November 2026); keep [website] and [privacyPolicy]
 * pointing at those pages so people can read the source.
 */
enum class DnsProvider(
    val operator: String,
    @param:StringRes val basedIn: Int,
    @param:StringRes val about: Int,
    @param:StringRes val privacy: Int,
    val website: String,
    val privacyPolicy: String,
) {
    CLOUDFLARE(
        "Cloudflare, Inc.",
        R.string.country_us,
        R.string.provider_about_cloudflare,
        R.string.provider_privacy_cloudflare,
        "https://one.one.one.one/",
        "https://developers.cloudflare.com/1.1.1.1/privacy/public-dns-resolver/",
    ),
    GOOGLE(
        "Google LLC",
        R.string.country_us,
        R.string.provider_about_google,
        R.string.provider_privacy_google,
        "https://developers.google.com/speed/public-dns",
        "https://developers.google.com/speed/public-dns/privacy",
    ),
    QUAD9(
        "Quad9 Foundation",
        R.string.country_ch,
        R.string.provider_about_quad9,
        R.string.provider_privacy_quad9,
        "https://quad9.net/",
        "https://quad9.net/privacy/policy/",
    ),
    MULLVAD(
        "Mullvad VPN AB",
        R.string.country_se,
        R.string.provider_about_mullvad,
        R.string.provider_privacy_mullvad,
        "https://mullvad.net/en/help/dns-over-https-and-dns-over-tls",
        "https://mullvad.net/en/help/privacy-policy",
    ),
    CONTROL_D(
        "Control D, Inc.",
        R.string.country_ca,
        R.string.provider_about_controld,
        R.string.provider_privacy_controld,
        "https://controld.com/free-dns",
        "https://controld.com/privacy",
    ),
    ADGUARD(
        "AdGuard Software Limited",
        R.string.country_cy,
        R.string.provider_about_adguard,
        R.string.provider_privacy_adguard,
        "https://adguard-dns.io/en/public-dns.html",
        "https://adguard-dns.io/en/privacy.html",
    ),
    CLEANBROWSING(
        "CleanBrowsing, Inc.",
        R.string.country_us,
        R.string.provider_about_cleanbrowsing,
        R.string.provider_privacy_cleanbrowsing,
        "https://cleanbrowsing.org/filters/",
        "https://cleanbrowsing.org/privacy",
    ),
    DNS4EU(
        "Whalebone, s.r.o. (DNS4EU)",
        R.string.country_cz,
        R.string.provider_about_dns4eu,
        R.string.provider_privacy_dns4eu,
        "https://www.joindns4.eu/for-public",
        "https://www.joindns4.eu/privacy-policy",
    ),
    DNS_SB(
        "xTom GmbH",
        R.string.country_de,
        R.string.provider_about_dnssb,
        R.string.provider_privacy_dnssb,
        "https://dns.sb/",
        "https://dns.sb/privacy/",
    ),
}

/** What one built-in hostname does, on top of who runs it. */
data class PresetInfo(
    val provider: DnsProvider,
    @param:StringRes val filtering: Int,
)

object ProviderInfo {
    private val BY_HOST: Map<String, PresetInfo> =
        mapOf(
            "one.one.one.one" to PresetInfo(DnsProvider.CLOUDFLARE, R.string.filter_none),
            "security.cloudflare-dns.com" to PresetInfo(DnsProvider.CLOUDFLARE, R.string.filter_cloudflare_security),
            "family.cloudflare-dns.com" to PresetInfo(DnsProvider.CLOUDFLARE, R.string.filter_cloudflare_family),
            "dns.google" to PresetInfo(DnsProvider.GOOGLE, R.string.filter_none),
            "dns.quad9.net" to PresetInfo(DnsProvider.QUAD9, R.string.filter_quad9),
            "dns11.quad9.net" to PresetInfo(DnsProvider.QUAD9, R.string.filter_quad9_ecs),
            "dns.mullvad.net" to PresetInfo(DnsProvider.MULLVAD, R.string.filter_none),
            "adblock.dns.mullvad.net" to PresetInfo(DnsProvider.MULLVAD, R.string.filter_ads_trackers),
            "family.dns.mullvad.net" to PresetInfo(DnsProvider.MULLVAD, R.string.filter_mullvad_family),
            "p0.freedns.controld.com" to PresetInfo(DnsProvider.CONTROL_D, R.string.filter_none),
            "p2.freedns.controld.com" to PresetInfo(DnsProvider.CONTROL_D, R.string.filter_controld_ads),
            "family.freedns.controld.com" to PresetInfo(DnsProvider.CONTROL_D, R.string.filter_controld_family),
            "unfiltered.adguard-dns.com" to PresetInfo(DnsProvider.ADGUARD, R.string.filter_none),
            "dns.adguard-dns.com" to PresetInfo(DnsProvider.ADGUARD, R.string.filter_ads_trackers),
            "family.adguard-dns.com" to PresetInfo(DnsProvider.ADGUARD, R.string.filter_adguard_family),
            "security-filter-dns.cleanbrowsing.org" to PresetInfo(DnsProvider.CLEANBROWSING, R.string.filter_cleanbrowsing_security),
            "adult-filter-dns.cleanbrowsing.org" to PresetInfo(DnsProvider.CLEANBROWSING, R.string.filter_cleanbrowsing_adult),
            "family-filter-dns.cleanbrowsing.org" to PresetInfo(DnsProvider.CLEANBROWSING, R.string.filter_cleanbrowsing_family),
            "unfiltered.joindns4.eu" to PresetInfo(DnsProvider.DNS4EU, R.string.filter_none),
            "protective.joindns4.eu" to PresetInfo(DnsProvider.DNS4EU, R.string.filter_dns4eu_protective),
            "noads.joindns4.eu" to PresetInfo(DnsProvider.DNS4EU, R.string.filter_dns4eu_noads),
            "child.joindns4.eu" to PresetInfo(DnsProvider.DNS4EU, R.string.filter_dns4eu_child),
            "child-noads.joindns4.eu" to PresetInfo(DnsProvider.DNS4EU, R.string.filter_dns4eu_child_noads),
            "dot.sb" to PresetInfo(DnsProvider.DNS_SB, R.string.filter_none),
        )

    /** Details for a built-in hostname, or null for one the user added. */
    fun forHost(host: String): PresetInfo? = BY_HOST[host]
}
