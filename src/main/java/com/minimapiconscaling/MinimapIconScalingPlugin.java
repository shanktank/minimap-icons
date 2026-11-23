package com.minimapiconscaling;

import net.runelite.api.Client;
import net.runelite.api.GameState;
import net.runelite.api.SpritePixels;
import net.runelite.api.events.BeforeRender;
import net.runelite.api.events.GameStateChanged;
import net.runelite.client.callback.ClientThread;
import net.runelite.client.config.ConfigManager;
import net.runelite.client.eventbus.Subscribe;
import net.runelite.client.plugins.Plugin;
import net.runelite.client.plugins.PluginDescriptor;
import com.google.inject.Provides;
import java.util.IdentityHashMap;
import java.util.Map;
import java.util.WeakHashMap;
import javax.inject.Inject;

@PluginDescriptor(
    name = "Minimap Icon Scaling",
    description = "Scale minimap icons and dots with the minimap zoom",
    tags = {"minimap", "zoom", "icons", "dots", "scale", "size"}
)
public class MinimapIconScalingPlugin extends Plugin {
    private static final double DEFAULT_ZOOM = 4d; // pixels per tile at which sprites are drawn at native size

    @Inject private Client client;
    @Inject private ClientThread clientThread;
    @Inject private MinimapIconScalingConfig config;
    @Inject private SpriteScaler spriteScaler;

    private double iconScale = 1d;
    private double dotScale = 1d;

    private final Map<SpritePixels, SpritePixels> scaledIcons = new IdentityHashMap<>(); // original -> scaled by iconScale
    private final Map<SpritePixels, SpritePixels> scaledDots = new IdentityHashMap<>(); // original -> scaled by dotScale
    private final Map<SpritePixels, SpritePixels> originals = new WeakHashMap<>(); // scaled -> original, kept across scale changes

    @Provides
    MinimapIconScalingConfig provideConfig(ConfigManager configManager) {
        return configManager.getConfig(MinimapIconScalingConfig.class);
    }

    @Override
    protected void shutDown() {
        // put the original sprites back
        clientThread.invoke(() -> {
            iconScale = 1d;
            dotScale = 1d;
            scaledIcons.clear();
            scaledDots.clear();
            applyScale(client.getMapIcons(), iconScale, scaledIcons, false);
            applyScale(client.getMapDots(), dotScale, scaledDots, false);
            originals.clear();
        });
    }

    @Subscribe
    public void onGameStateChanged(GameStateChanged event) {
        // the client is reloading its sprites, so drop copies of the old ones
        if (event.getGameState() == GameState.STARTING) {
            scaledIcons.clear();
            scaledDots.clear();
        }
    }

    @Subscribe
    public void onBeforeRender(BeforeRender event) {
        // no event for zoom changes, so check every frame
        final double zoomScale = client.getMinimapZoom() / DEFAULT_ZOOM;

        double scale = config.scaleIcons() ? zoomScale : 1d;
        if (scale != iconScale) {
            scaledIcons.clear();
            iconScale = scale;
        }

        scale = config.scaleDots() ? zoomScale : 1d;
        if (scale != dotScale) {
            scaledDots.clear();
            dotScale = scale;
        }

        // reapplied every frame since the client and Minimap plugin keep refilling these arrays with unscaled sprites
        applyScale(client.getMapIcons(), iconScale, scaledIcons, true);
        applyScale(client.getMapDots(), dotScale, scaledDots, false);
    }

    // Replaces each sprite in the array with its original scaled by scale
    private void applyScale(SpritePixels[] sprites, double scale, Map<SpritePixels, SpritePixels> scaled, boolean icon) {
        if (sprites == null || (scale == 1d && originals.isEmpty())) return;

        for (int i = 0; i < sprites.length; ++i) {
            final SpritePixels sprite = sprites[i];
            if (sprite == null) continue;

            final SpritePixels original = originals.getOrDefault(sprite, sprite); // unwrap sprites we scaled earlier
            SpritePixels replacement = original;
            if (scale != 1d) {
                replacement = scaled.get(original);
                if (replacement == null) {
                    replacement = icon ? spriteScaler.scaleIcon(original, scale) : spriteScaler.scaleSprite(original, scale);
                    scaled.put(original, replacement);
                    if (replacement != original) originals.put(replacement, original);
                }
            }

            if (replacement != sprite) sprites[i] = replacement;
        }
    }
}