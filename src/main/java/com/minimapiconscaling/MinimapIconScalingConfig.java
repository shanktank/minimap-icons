package com.minimapiconscaling;

import net.runelite.client.config.Config;
import net.runelite.client.config.ConfigGroup;
import net.runelite.client.config.ConfigItem;

@ConfigGroup(MinimapIconScalingConfig.GROUP)
public interface MinimapIconScalingConfig extends Config {
    String GROUP = "minimapiconscaling";

    @ConfigItem(
        keyName = "scaleIcons",
        name = "Scale icons",
        description = "Grow and shrink map icons to match the minimap zoom.",
        position = 0
    )
    default boolean scaleIcons() {
        return true;
    }

    @ConfigItem(
        keyName = "scaleDots",
        name = "Scale dots",
        description = "Grow and shrink minimap dots to match the minimap zoom.",
        position = 1
    )
    default boolean scaleDots() {
        return true;
    }
}