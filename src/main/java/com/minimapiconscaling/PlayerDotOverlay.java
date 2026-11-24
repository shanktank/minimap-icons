package com.minimapiconscaling;

import net.runelite.api.BufferProvider;
import net.runelite.api.Client;
import net.runelite.api.Perspective;
import net.runelite.api.Player;
import net.runelite.api.Point;
import net.runelite.api.gameval.InterfaceID;
import net.runelite.api.widgets.Widget;
import net.runelite.client.ui.overlay.Overlay;
import net.runelite.client.ui.overlay.OverlayLayer;
import net.runelite.client.ui.overlay.OverlayPosition;
import java.awt.Dimension;
import java.awt.Graphics2D;
import javax.inject.Inject;

// Redraws the client's local player square, which it fills directly rather than drawing as a sprite
class PlayerDotOverlay extends Overlay {
    private static final int NATIVE_SIZE = 3; // The client fills a 3x3 square
    private static final int WHITE = 0xFFFFFF;
    private static final int SEARCH_RADIUS = 2; // Pixels around the estimated center to look for the native square

    // Minimap draw areas, for fixed, resizable classic, resizable modern and the Osm toplevel
    private static final int[] MINIMAPS = {
        InterfaceID.Toplevel.MINIMAP,
        InterfaceID.ToplevelOsrsStretch.MINIMAP,
        InterfaceID.ToplevelPreEoc.MINIMAP,
        InterfaceID.ToplevelOsm.MINIMAP,
    };

    private final Client client;
    private final MinimapIconScalingPlugin plugin;
    private final MinimapIconScalingConfig config;

    @Inject
    PlayerDotOverlay(Client client, MinimapIconScalingPlugin plugin, MinimapIconScalingConfig config) {
        this.client = client;
        this.plugin = plugin;
        this.config = config;

        setPosition(OverlayPosition.DYNAMIC);
        setLayer(OverlayLayer.MANUAL);
        setPriority(PRIORITY_LOW); // Before any other overlays drawn after the same layers

        // Right after the layers holding each minimap, so other plugins' minimap overlays still draw over the dot
        drawAfterLayer(InterfaceID.Toplevel.MAPCONTAINER);
        drawAfterLayer(InterfaceID.ToplevelOsrsStretch.MAP_MINIMAP);
        drawAfterLayer(InterfaceID.ToplevelPreEoc.MAP_MINIMAP);
        drawAfterLayer(InterfaceID.ToplevelOsm.MAP_MINIMAP);
    }

    @Override
    public Dimension render(Graphics2D graphics) {
        final PlayerDotSizing sizing = config.playerDotSizing();
        final double size = sizing.size(NATIVE_SIZE, plugin.getPlayerDotScale());
        if (size == NATIVE_SIZE) return null;

        final Widget minimap = findMinimap();
        if (minimap == null) return null;

        final BufferProvider buffer = client.getBufferProvider();
        final int[] pixels = buffer.getPixels();
        final int width = buffer.getWidth();

        // Stay within the minimap, which is all the client clipped the native square to
        final Point location = minimap.getCanvasLocation();
        final Bounds bounds = new Bounds(
            Math.max(0, location.getX()),
            Math.max(0, location.getY()),
            Math.min(width, location.getX() + minimap.getWidth()) - 1,
            Math.min(buffer.getHeight(), location.getY() + minimap.getHeight()) - 1
        );

        final Point center = findNativeSquare(pixels, width, estimateCenter(minimap), bounds);
        if (center == null) return null; // Not drawn this frame, e.g. the minimap is disabled or something covers it

        redraw(pixels, width, center.getX(), center.getY(), size, sizing != PlayerDotSizing.SMOOTH, bounds);
        return null;
    }

    private Widget findMinimap() {
        for (int id : MINIMAPS) {
            final Widget widget = client.getWidget(id);
            if (widget != null && !widget.isHidden()) return widget;
        }
        return null;
    }

    // The client centers the square on the local player, which is offset from the minimap's center while sailing
    private Point estimateCenter(Widget minimap) {
        final Player player = client.getLocalPlayer();
        final Point point = player == null ? null : Perspective.localToMinimap(client, player.getLocalLocation());
        if (point != null) return point;

        final Point location = minimap.getCanvasLocation();
        return new Point(location.getX() + minimap.getWidth() / 2, location.getY() + minimap.getHeight() / 2);
    }

    // Center of the fully white 3x3 square closest to the estimate, or null if there is none nearby
    private static Point findNativeSquare(int[] pixels, int width, Point estimate, Bounds bounds) {
        Point best = null;
        int bestDistance = Integer.MAX_VALUE;

        for (int dy = -SEARCH_RADIUS; dy <= SEARCH_RADIUS; ++dy) {
            for (int dx = -SEARCH_RADIUS; dx <= SEARCH_RADIUS; ++dx) {
                final int x = estimate.getX() + dx;
                final int y = estimate.getY() + dy;
                final int distance = dx * dx + dy * dy;

                if (distance < bestDistance && isNativeSquare(pixels, width, x, y, bounds)) {
                    best = new Point(x, y);
                    bestDistance = distance;
                }
            }
        }

        return best;
    }

    private static boolean isNativeSquare(int[] pixels, int width, int cx, int cy, Bounds bounds) {
        if (cx - 1 < bounds.minX || cy - 1 < bounds.minY || cx + 1 > bounds.maxX || cy + 1 > bounds.maxY) return false;

        for (int y = cy - 1; y <= cy + 1; ++y) {
            for (int x = cx - 1; x <= cx + 1; ++x) {
                if ((pixels[y * width + x] & WHITE) != WHITE) {
                    return false; // Ignore the alpha byte GPU mode uses
                }
            }
        }

        return true;
    }

    // Replaces the native square centered on (cx, cy) with one size pixels wide, snapped to whole pixels if snap
    private static void redraw(int[] pixels, int width, int cx, int cy, double size, boolean snap, Bounds bounds) {
        final int white = pixels[cy * width + cx]; // Reused as-is to keep the client's alpha byte

        // What's under the native square is unknown, so take each of its pixels from the nearest one just outside it
        final int[] under = new int[NATIVE_SIZE * NATIVE_SIZE];
        for (int j = -1; j <= 1; ++j) {
            for (int i = -1; i <= 1; ++i) {
                final int x = clamp(cx + 2 * i, bounds.minX, bounds.maxX);
                final int y = clamp(cy + 2 * j, bounds.minY, bounds.maxY);
                under[(j + 1) * NATIVE_SIZE + i + 1] = pixels[y * width + x];
            }
        }

        // Edges of the new square, where pixel x spans [x, x + 1); centered on the center pixel unless snapped
        double offset = 0.5 - size / 2;
        if (snap) offset = Math.floor(offset); // Even sizes sit up and left, like the client's other dots
        final double left = cx + offset;
        final double top = cy + offset;
        final double right = left + size;
        final double bottom = top + size;

        // Everything either square touches
        final int x0 = Math.max(bounds.minX, Math.min(cx - 1, (int) Math.floor(left)));
        final int y0 = Math.max(bounds.minY, Math.min(cy - 1, (int) Math.floor(top)));
        final int x1 = Math.min(bounds.maxX, Math.max(cx + 1, (int) Math.ceil(right) - 1));
        final int y1 = Math.min(bounds.maxY, Math.max(cy + 1, (int) Math.ceil(bottom) - 1));

        for (int y = y0; y <= y1; ++y) {
            final double coverY = overlap(y, top, bottom);
            for (int x = x0; x <= x1; ++x) {
                final int i = y * width + x;
                final boolean inNative = Math.abs(x - cx) <= 1 && Math.abs(y - cy) <= 1;
                final int background = inNative ? under[(y - cy + 1) * NATIVE_SIZE + x - cx + 1] : pixels[i];
                pixels[i] = blend(background, white, overlap(x, left, right) * coverY);
            }
        }
    }

    // How much of pixel p, spanning [p, p + 1), lies within [start, end)
    private static double overlap(int p, double start, double end) {
        return Math.max(0, Math.min(p + 1, end) - Math.max(p, start));
    }

    private static int blend(int background, int color, double alpha) {
        if (alpha <= 0) return background;
        if (alpha >= 1) return color;

        return background & 0xFF000000
            | mix(background >> 16, color >> 16, alpha) << 16
            | mix(background >> 8, color >> 8, alpha) << 8
            | mix(background, color, alpha);
    }

    private static int mix(int from, int to, double t) {
        from &= 0xFF;
        to &= 0xFF;
        return (int) Math.round(from + (to - from) * t);
    }

    private static int clamp(int value, int min, int max) {
        return Math.max(min, Math.min(max, value));
    }

    // Inclusive pixel bounds of the minimap within the buffer
    private static final class Bounds {
        final int minX, minY, maxX, maxY;

        Bounds(int minX, int minY, int maxX, int maxY) {
            this.minX = minX;
            this.minY = minY;
            this.maxX = maxX;
            this.maxY = maxY;
        }
    }
}