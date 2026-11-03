package org.neteinstein.privatednschanger.data

/**
 * True when the device is connected but Android could not validate the network while a private
 * DNS hostname is in use. With strict hostname mode the system marks the network unvalidated when
 * the provider does not answer, so this is the signal that DNS (rather than the link) is the
 * likely culprit. Captive portals are excluded because they fail validation for a different reason.
 *
 * This needs no network permission: it only reads the capabilities Android already computed.
 */
fun isPrivateDnsFailing(
    mode: PrivateDnsMode,
    hasInternet: Boolean,
    validated: Boolean,
    captivePortal: Boolean,
): Boolean = mode == PrivateDnsMode.HOSTNAME && hasInternet && !validated && !captivePortal
