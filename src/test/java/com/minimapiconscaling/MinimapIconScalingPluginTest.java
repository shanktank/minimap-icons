package com.minimapiconscaling;

import net.runelite.client.RuneLite;
import net.runelite.client.externalplugins.ExternalPluginManager;

public class MinimapIconScalingPluginTest {
    @SuppressWarnings("unchecked")
    public static void main(String[] args) throws Exception {
        ExternalPluginManager.loadBuiltin(MinimapIconScalingPlugin.class);
        RuneLite.main(args);
    }
}