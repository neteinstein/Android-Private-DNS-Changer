package org.neteinstein.privatednschanger.data

import androidx.annotation.StringRes
import org.neteinstein.privatednschanger.R
import org.neteinstein.privatednschanger.data.BlockTopic.ADS
import org.neteinstein.privatednschanger.data.BlockTopic.ADULT
import org.neteinstein.privatednschanger.data.BlockTopic.MALWARE

/**
 * Who runs a DNS service and how it treats your data. Facts come from each provider's own
 * documentation and privacy policy (checked November and December 2026); keep [website] and [privacyPolicy]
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
    OPENDNS(
        "Cisco Systems, Inc.",
        R.string.country_us,
        R.string.provider_about_opendns,
        R.string.provider_privacy_opendns,
        "https://www.opendns.com/home-internet-security/",
        "https://www.opendns.com/privacy-policy/",
    ),
}

/** Kinds of content a provider can block, used to filter the provider list. */
enum class BlockTopic {
    /** Ads and trackers. */
    ADS,

    /** Malware, phishing and other security threats. */
    MALWARE,

    /** Adult content. */
    ADULT,
}

/**
 * What one built-in hostname does, on top of who runs it. [blocks] must agree with the
 * [filtering] text shown in the provider's info sheet.
 */
data class PresetInfo(
    val provider: DnsProvider,
    @param:StringRes val filtering: Int,
    val blocks: Set<BlockTopic> = emptySet(),
)

object ProviderInfo {
    private val BY_HOST: Map<String, PresetInfo> =
        mapOf(
            "one.one.one.one" to info(DnsProvider.CLOUDFLARE, R.string.filter_none),
            "security.cloudflare-dns.com" to info(DnsProvider.CLOUDFLARE, R.string.filter_cloudflare_security, MALWARE),
            "family.cloudflare-dns.com" to info(DnsProvider.CLOUDFLARE, R.string.filter_cloudflare_family, MALWARE, ADULT),
            "dns.google" to info(DnsProvider.GOOGLE, R.string.filter_none),
            "dns.quad9.net" to info(DnsProvider.QUAD9, R.string.filter_quad9, MALWARE),
            "dns11.quad9.net" to info(DnsProvider.QUAD9, R.string.filter_quad9_ecs, MALWARE),
            "dns.mullvad.net" to info(DnsProvider.MULLVAD, R.string.filter_none),
            "adblock.dns.mullvad.net" to info(DnsProvider.MULLVAD, R.string.filter_ads_trackers, ADS),
            "family.dns.mullvad.net" to info(DnsProvider.MULLVAD, R.string.filter_mullvad_family, ADS, MALWARE, ADULT),
            "p0.freedns.controld.com" to info(DnsProvider.CONTROL_D, R.string.filter_none),
            "p1.freedns.controld.com" to info(DnsProvider.CONTROL_D, R.string.filter_controld_malware, MALWARE),
            "p2.freedns.controld.com" to info(DnsProvider.CONTROL_D, R.string.filter_controld_ads, ADS, MALWARE),
            "family.freedns.controld.com" to info(DnsProvider.CONTROL_D, R.string.filter_controld_family, ADS, MALWARE, ADULT),
            "unfiltered.adguard-dns.com" to info(DnsProvider.ADGUARD, R.string.filter_none),
            "dns.adguard-dns.com" to info(DnsProvider.ADGUARD, R.string.filter_ads_trackers, ADS),
            "family.adguard-dns.com" to info(DnsProvider.ADGUARD, R.string.filter_adguard_family, ADS, ADULT),
            "security-filter-dns.cleanbrowsing.org" to
                info(DnsProvider.CLEANBROWSING, R.string.filter_cleanbrowsing_security, MALWARE),
            "adult-filter-dns.cleanbrowsing.org" to
                info(DnsProvider.CLEANBROWSING, R.string.filter_cleanbrowsing_adult, MALWARE, ADULT),
            "family-filter-dns.cleanbrowsing.org" to
                info(DnsProvider.CLEANBROWSING, R.string.filter_cleanbrowsing_family, MALWARE, ADULT),
            "unfiltered.joindns4.eu" to info(DnsProvider.DNS4EU, R.string.filter_none),
            "protective.joindns4.eu" to info(DnsProvider.DNS4EU, R.string.filter_dns4eu_protective, MALWARE),
            "noads.joindns4.eu" to info(DnsProvider.DNS4EU, R.string.filter_dns4eu_noads, ADS, MALWARE),
            "child.joindns4.eu" to info(DnsProvider.DNS4EU, R.string.filter_dns4eu_child, MALWARE, ADULT),
            "child-noads.joindns4.eu" to info(DnsProvider.DNS4EU, R.string.filter_dns4eu_child_noads, ADS, MALWARE, ADULT),
            "dot.sb" to info(DnsProvider.DNS_SB, R.string.filter_none),
            "dns.opendns.com" to info(DnsProvider.OPENDNS, R.string.filter_opendns, MALWARE),
            "familyshield.opendns.com" to info(DnsProvider.OPENDNS, R.string.filter_opendns_familyshield, MALWARE, ADULT),
        )

    /** Details for a built-in hostname, or null for one the user added. */
    fun forHost(host: String): PresetInfo? = BY_HOST[host]

    /**
     * Whether [host] is known to block every one of [topics]. With no topics every provider
     * matches; otherwise a provider the user added never does, as the app can't tell what it blocks.
     */
    fun blocksAll(
        host: String,
        topics: Set<BlockTopic>,
    ): Boolean = topics.isEmpty() || BY_HOST[host]?.blocks?.containsAll(topics) == true

    private fun info(
        provider: DnsProvider,
        @StringRes filtering: Int,
        vararg blocks: BlockTopic,
    ) = PresetInfo(provider, filtering, blocks.toSet())
}
