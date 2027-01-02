package net.matasar.keyboard.onboarding

/** Mark historical installs as configured without changing any keyboard preferences or permissions. */
internal object TeclaraSetupPolicy {
    fun shouldShow(completed: Boolean, existingInstall: Boolean, explicitGuide: Boolean): Boolean =
        explicitGuide || (!completed && !existingInstall)
}
