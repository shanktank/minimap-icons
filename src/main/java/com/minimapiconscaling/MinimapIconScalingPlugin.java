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
    private static final double DEFAULT_ZOOM = 4d; // Pixels per tile at which sprites are drawn at native size

    @Inject private Client client;
    @Inject private ClientThread clientThread;
    @Inject private MinimapIconScalingConfig config;
    @Inject private SpriteScaler spriteScaler;

    private final Map<SpritePixels, SpritePixels> scaledIcons = new IdentityHashMap<>(); // Original -> scaled by iconScale
    private final Map<SpritePixels, SpritePixels> scaledDots = new IdentityHashMap<>(); // Original -> scaled by dotScale
    private final Map<SpritePixels, SpritePixels> originals = new WeakHashMap<>(); // Scaled -> original, kept across scale changes

    private double iconScale = 1d;
    private double dotScale = 1d;

    @Provides
    MinimapIconScalingConfig provideConfig(ConfigManager configManager) {
        return configManager.getConfig(MinimapIconScalingConfig.class);
    }

    @Override
    protected void shutDown() {
        // Put the original sprites back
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
        // The client is reloading its sprites, so drop copies of the old ones
        if (event.getGameState() == GameState.STARTING) {
            scaledIcons.clear();
            scaledDots.clear();
        }
    }

    @Subscribe
    public void onBeforeRender(BeforeRender event) {
        // Temporary filter toggles: sprites scaled with the old filters are dropped, so they're rescaled below
        if (spriteScaler.setFilters(config.smoothGrowth(), config.linearLight())) {
            scaledIcons.clear();
            scaledDots.clear();
        }

        final double zoomScale = client.getMinimapZoom() / DEFAULT_ZOOM; // No event for zoom changes, so check every frame

        final boolean scaleIcons = zoomScale > 1d ? config.scaleIconsZoomedIn() : config.scaleIconsZoomedOut();
        final double iScale = scaleIcons ? 1d + (zoomScale - 1d) * config.iconScaleStrength() / 100d : 1d;
        if (iScale != iconScale) {
            scaledIcons.clear();
            iconScale = iScale;
        }

        final boolean scaleDots = zoomScale > 1d ? config.scaleDotsZoomedIn() : config.scaleDotsZoomedOut();
        final double dScale = scaleDots ? 1d + (zoomScale - 1d) * config.dotScaleStrength() / 100d : 1d;
        if (dScale != dotScale) {
            scaledDots.clear();
            dotScale = dScale;
        }

        // Reapplied every frame since the client and Minimap plugin keep refilling these arrays with unscaled sprites
        applyScale(client.getMapIcons(), iconScale, scaledIcons, true);
        applyScale(client.getMapDots(), dotScale, scaledDots, false);
    }

    // Replaces each sprite in the array with its original scaled by scale
    private void applyScale(SpritePixels[] sprites, double scale, Map<SpritePixels, SpritePixels> scaled, boolean icon) {
        if (sprites == null || (scale == 1d && originals.isEmpty())) return;

        for (int i = 0; i < sprites.length; ++i) {
            if (sprites[i] == null) continue;

            final SpritePixels original = originals.getOrDefault(sprites[i], sprites[i]);
            SpritePixels replacement = original;

            if (scale != 1d) {
                replacement = scaled.get(original);
                if (replacement == null) {
                    replacement = icon ? spriteScaler.scaleIcon(original, scale) : spriteScaler.scaleSprite(original, scale);
                    scaled.put(original, replacement);
                    if (replacement != original) originals.put(replacement, original);
                }
            }

            if (replacement != sprites[i]) sprites[i] = replacement;
        }
    }
}