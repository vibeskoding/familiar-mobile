package com.vibeskoding.familiar.core.update

import com.vibeskoding.familiar.core.settings.SwitchSetting

/** The person's choices about updates. */
public object UpdateSettings {
    /** Ask GitHub once a day for a new version (DEC-35: on). Off means that no request is made at all. */
    public val checkForUpdates: SwitchSetting = SwitchSetting("updates.check", default = true)

    /** Download on mobile data too; off means only on a network that is not metered. */
    public val useAnyNetwork: SwitchSetting = SwitchSetting("updates.any_network", default = false)

    /** Offer releases of [ReleaseChannel.Pre] too (DEC-66: off). */
    public val receivePreReleases: SwitchSetting = SwitchSetting("updates.pre_releases", default = false)
}
