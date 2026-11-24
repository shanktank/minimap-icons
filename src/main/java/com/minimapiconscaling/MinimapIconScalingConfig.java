package com.minimapiconscaling;

import net.runelite.client.config.Config;
import net.runelite.client.config.ConfigGroup;
import net.runelite.client.config.ConfigItem;
import net.runelite.client.config.Range;
import net.runelite.client.config.Units;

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

    @Range(max = 100)
    @Units(Units.PERCENT)
    @ConfigItem(
        keyName = "iconScaleStrength",
        name = "Icon scale strength",
        description = "How much of the zoom's size change is applied to map icons. At 50%, icons grow and shrink half as much.",
        position = 1
    )
    default int iconScaleStrength() {
        return 75;
    }

    @ConfigItem(
        keyName = "scaleDots",
        name = "Scale dots",
        description = "Grow and shrink minimap dots to match the minimap zoom.",
        position = 2
    )
    default boolean scaleDots() {
        return true;
    }

    @Range(max = 100)
    @Units(Units.PERCENT)
    @ConfigItem(
        keyName = "dotScaleStrength",
        name = "Dot scale strength",
        description = "How much of the zoom's size change is applied to minimap dots. At 50%, dots grow and shrink half as much.",
        position = 3
    )
    default int dotScaleStrength() {
        return 25;
    }
}