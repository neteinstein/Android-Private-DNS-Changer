package org.neteinstein.privatednschanger.data

/** Values of `Settings.Global.PRIVATE_DNS_MODE`. */
enum class PrivateDnsMode(
    val value: String,
) {
    OFF("off"),
    AUTOMATIC("opportunistic"),
    HOSTNAME("hostname"),
    ;

    companion object {
        /** Unset on a fresh device means the platform default, which is "opportunistic". */
        fun fromValue(value: String?): PrivateDnsMode = entries.firstOrNull { it.value == value } ?: AUTOMATIC
    }
}

data class PrivateDnsState(
    val mode: PrivateDnsMode,
    val specifier: String?,
)
