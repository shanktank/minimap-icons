package com.minimapiconscaling;

import net.runelite.api.Client;
import net.runelite.api.GameState;
import net.runelite.api.SpritePixels;
import net.runelite.api.events.BeforeRender;
import net.runelite.api.events.GameStateChanged;
import net.runelite.client.callback.ClientThread;
import net.runelite.client.config.ConfigManager;
import net.runelite.client.eventbus.Subscribe;
import net.runelite.client.game.npcoverlay.NpcOverlayService;
import net.runelite.client.plugins.Plugin;
import net.runelite.client.plugins.PluginDescriptor;
import net.runelite.client.ui.overlay.Overlay;
import net.runelite.client.ui.overlay.OverlayManager;
import com.google.inject.Provides;
import java.util.ArrayList;
import java.util.IdentityHashMap;
import java.util.List;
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
    private static final String NPC_MINIMAP_OVERLAY = "net.runelite.client.game.npcoverlay.NpcMinimapOverlay"; // Draws NPC Indicators', Slayer's and others' dots

    @Inject private Client client;
    @Inject private ClientThread clientThread;
    @Inject private MinimapIconScalingConfig config;
    @Inject private SpriteScaler spriteScaler;
    @Inject private OverlayManager overlayManager;
    @SuppressWarnings("unused") @Inject private NpcOverlayService npcOverlayService; // Injected so it has added NPC_MINIMAP_OVERLAY

    private final Map<SpritePixels, SpritePixels> scaledIcons = new IdentityHashMap<>(); // Original -> scaled by iconScale
    private final Map<SpritePixels, SpritePixels> scaledDots = new IdentityHashMap<>(); // Original -> scaled by dotScale
    private final Map<SpritePixels, SpritePixels> originals = new WeakHashMap<>(); // Scaled -> original, kept across scale changes
    private final List<DotScalingOverlay> dotScalingOverlays = new ArrayList<>(); // Standing in for other plugins' minimap overlays

    private double iconScale = 1d;
    private double dotScale = 1d;
    private double pluginDotScale = 1d;

    @Provides
    MinimapIconScalingConfig provideConfig(ConfigManager configManager) {
        return configManager.getConfig(MinimapIconScalingConfig.class);
    }

    @Override
    protected void startUp() {
        // Swap other plugins' minimap overlays for ones that draw them with scaled dots
        final List<Overlay> overlays = new ArrayList<>();
        overlayManager.removeIf(o -> NPC_MINIMAP_OVERLAY.equals(o.getClass().getName()) && overlays.add(o)); // Collects what it removes
        for (Overlay overlay : overlays) {
            final DotScalingOverlay dotScalingOverlay = new DotScalingOverlay(overlay, () -> pluginDotScale);
            dotScalingOverlays.add(dotScalingOverlay);
            overlayManager.add(dotScalingOverlay);
        }
    }

    @Override
    protected void shutDown() {
        for (DotScalingOverlay dotScalingOverlay : dotScalingOverlays) {
            overlayManager.remove(dotScalingOverlay);
            overlayManager.add(dotScalingOverlay.getOverlay());
        }
        dotScalingOverlays.clear();

        // Put the original sprites back
        clientThread.invoke(() -> {
            iconScale = 1d;
            dotScale = 1d;
            pluginDotScale = 1d;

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

        pluginDotScale = config.scalePluginDots() ? dotScale : 1d; // Applied by DotScalingOverlay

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