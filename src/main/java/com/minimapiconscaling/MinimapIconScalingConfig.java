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

    @ConfigSection(name = "Icon scaling", description = "Grow and shrink map icons to match the minimap zoom.", position = 10)
    String iconSection = "iconSection";

    @ConfigItem(
        keyName = "scaleIconsZoomedOut",
        name = "Shrink when zoomed out",
        description = "Shrink map icons when the minimap is zoomed out beyond the stock zoom.",
        position = 11,
        section = iconSection
    )
    default boolean scaleIconsZoomedOut() {
        return true;
    }

    @ConfigItem(
        keyName = "scaleIconsZoomedIn",
        name = "Grow when zoomed in",
        description = "Grow map icons when the minimap is zoomed in beyond the stock zoom.",
        position = 12,
        section = iconSection
    )
    default boolean scaleIconsZoomedIn() {
        return false;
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

    @ConfigSection(name = "Dot scaling", description = "Grow and shrink minimap dots to match the minimap zoom.", position = 20)
    String dotSection = "dotSection";

    @ConfigItem(
        keyName = "scaleDotsZoomedOut",
        name = "Shrink when zoomed out",
        description = "Shrink minimap dots when the minimap is zoomed out beyond the stock zoom.",
        position = 21,
        section = dotSection
    )
    default boolean scaleDotsZoomedOut() {
        return false;
    }

    @ConfigItem(
        keyName = "scaleDotsZoomedIn",
        name = "Grow when zoomed in",
        description = "Grow minimap dots when the minimap is zoomed in beyond the stock zoom.",
        position = 22,
        section = dotSection
    )
    default boolean scaleDotsZoomedIn() {
        return false;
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

    // Temporary filter comparison section

    @ConfigSection(name = "Filters (testing)", description = "Temporary toggles for comparing scaling filters. They affect both icons and dots.", position = 30)
    String filterSection = "filterSection";

    @ConfigItem(
        keyName = "smoothGrowth",
        name = "Smooth growing",
        description = "Blend pixels by area when growing, instead of copying the nearest pixel. Keeps pixels evenly sized at in-between scales, with softer seams.",
        position = 31,
        section = filterSection
    )
    default boolean smoothGrowth() {
        return false;
    }

    @ConfigItem(
        keyName = "linearLight",
        name = "Blend in linear light",
        description = "Average colors in linear light when blending pixels, so thin bright details don't dim as much when shrunk.",
        position = 32,
        section = filterSection
    )
    default boolean linearLight() {
        return false;
    }
}