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

enum class RevertVerdict {
    /** Automatic fixed the connection: DNS was the problem. Keep it and tell the user. */
    KEEP_AUTOMATIC,

    /** Still not working on Automatic: the problem was never DNS. Put the provider back. */
    RESTORE_HOSTNAME,

    /** The user changed the mode in the meantime. Do not touch it. */
    LEAVE_ALONE,
}

/** Decides what to do a few seconds after reverting to Automatic. */
fun verifyRevert(
    currentMode: PrivateDnsMode,
    validated: Boolean,
): RevertVerdict =
    when {
        currentMode != PrivateDnsMode.AUTOMATIC -> RevertVerdict.LEAVE_ALONE
        validated -> RevertVerdict.KEEP_AUTOMATIC
        else -> RevertVerdict.RESTORE_HOSTNAME
    }
