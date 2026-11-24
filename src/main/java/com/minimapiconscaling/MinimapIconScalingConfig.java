package com.minimapiconscaling;

import net.runelite.client.config.Config;
import net.runelite.client.config.ConfigGroup;
import net.runelite.client.config.ConfigItem;
import net.runelite.client.config.ConfigSection;
import net.runelite.client.config.Range;
import net.runelite.client.config.Units;

@ConfigGroup(MinimapIconScalingConfig.GROUP)
public interface MinimapIconScalingConfig extends Config {
    String GROUP = "minimapiconscaling";

    // Icons scaling section

    @ConfigSection(name = "Scale icons", description = "Grow and shrink map icons to match the minimap zoom.", position = 10)
    String iconSection = "iconSection";

    @ConfigItem(
        keyName = "scaleIconsZoomedIn",
        name = "When zoomed in",
        description = "Grow map icons when the minimap is zoomed in beyond the stock zoom.",
        position = 11,
        section = iconSection
    )
    default boolean scaleIconsZoomedIn() {
        return false;
    }

    @ConfigItem(
        keyName = "scaleIconsZoomedOut",
        name = "When zoomed out",
        description = "Shrink map icons when the minimap is zoomed out beyond the stock zoom.",
        position = 12,
        section = iconSection
    )
    default boolean scaleIconsZoomedOut() {
        return true;
    }

    @Units(Units.PERCENT)
    @Range(max = 100)
    @ConfigItem(
        keyName = "iconScaleStrength",
        name = "Scaling strength",
        description = "How much of the zoom's size change is applied to map icons. A higher value means greater growth/shrinkage.",
        position = 13,
        section = iconSection
    )
    default int iconScaleStrength() {
        return 75;
    }

    // Dots scaling section

    @ConfigSection(name = "Scale dots", description = "Grow and shrink minimap dots to match the minimap zoom.", position = 20)
    String dotSection = "dotSection";

    @ConfigItem(
        keyName = "scaleDotsZoomedIn",
        name = "When zoomed in",
        description = "Grow minimap dots when the minimap is zoomed in beyond the stock zoom.",
        position = 21,
        section = dotSection
    )
    default boolean scaleDotsZoomedIn() {
        return false;
    }

    @ConfigItem(
        keyName = "scaleDotsZoomedOut",
        name = "When zoomed out",
        description = "Shrink minimap dots when the minimap is zoomed out beyond the stock zoom.",
        position = 22,
        section = dotSection
    )
    default boolean scaleDotsZoomedOut() {
        return true;
    }

    @Units(Units.PERCENT)
    @Range(max = 100)
    @ConfigItem(
        keyName = "dotScaleStrength",
        name = "Scaling strength",
        description = "How much of the zoom's size change is applied to minimap dots. A higher value means greater growth/shrinkage.",
        position = 23,
        section = dotSection
    )
    default int dotScaleStrength() {
        return 25;
    }

    // Player dot scaling section

    @ConfigSection(name = "Scale player dot", description = "Grow and shrink your own dot at the center of the minimap to match the minimap zoom.", position = 30)
    String playerDotSection = "playerDotSection";

    @ConfigItem(
        keyName = "scalePlayerDotZoomedIn",
        name = "When zoomed in",
        description = "Grow your dot when the minimap is zoomed in beyond the stock zoom.",
        position = 31,
        section = playerDotSection
    )
    default boolean scalePlayerDotZoomedIn() {
        return false;
    }

    @ConfigItem(
        keyName = "scalePlayerDotZoomedOut",
        name = "When zoomed out",
        description = "Shrink your dot when the minimap is zoomed out beyond the stock zoom.",
        position = 32,
        section = playerDotSection
    )
    default boolean scalePlayerDotZoomedOut() {
        return false;
    }

    @Units(Units.PERCENT)
    @Range(max = 100)
    @ConfigItem(
        keyName = "playerDotScaleStrength",
        name = "Scaling strength",
        description = "How much of the zoom's size change is applied to your dot. A higher value means greater growth/shrinkage.",
        position = 33,
        section = playerDotSection
    )
    default int playerDotScaleStrength() {
        return 100;
    }

    @ConfigItem(
        keyName = "playerDotSizing",
        name = "Sizing",
        description = "Whole pixels: crisp, but 2px and 4px dots sit half a pixel up and left of center.<br>"
            + "Odd pixels: crisp and always centered, but changes size in bigger steps.<br>"
            + "Smooth: changes size gradually, with soft edges.",
        position = 34,
        section = playerDotSection
    )
    default PlayerDotSizing playerDotSizing() {
        return PlayerDotSizing.WHOLE_PIXELS;
    }
}