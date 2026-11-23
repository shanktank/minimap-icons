package com.minimapiconscaling;

import net.runelite.api.Client;
import net.runelite.api.SpritePixels;
import java.util.Arrays;
import java.util.HashMap;
import java.util.Map;
import javax.inject.Inject;
import javax.inject.Singleton;

@Singleton
class SpriteScaler {
    private static final int MAX_OUTLINE_BRIGHTNESS = 0x40; // brightest RGB channel an icon outline can have

    private final Client client;

    @Inject
    SpriteScaler(Client client) {
        this.client = client;
    }

    // Nearest-neighbor when enlarging to stay sharp, area average when shrinking to blend detail
    SpritePixels scaleSprite(SpritePixels sprite, double scale) {
        final int width = sprite.getWidth();
        final int height = sprite.getHeight();
        final int[] pixels = sprite.getPixels();

        if (width <= 0 || height <= 0 || pixels == null || pixels.length < width * height) return sprite;

        final int scaledWidth = Math.max(1, (int) Math.round(width * scale));
        final int scaledHeight = Math.max(1, (int) Math.round(height * scale));
        final int[] scaledPixels = scale < 1d
            ? areaAverage(pixels, width, height, scaledWidth, scaledHeight)
            : nearestNeighbor(pixels, width, height, scaledWidth, scaledHeight);

        SpritePixels scaled = client.createSpritePixels(scaledPixels, scaledWidth, scaledHeight);
        setScaledBounds(sprite, scaled, scale, 0);

        return scaled;
    }

    // Scales an icon while keeping its dark outline 1px thick
    SpritePixels scaleIcon(SpritePixels sprite, double scale) {
        final int width = sprite.getWidth();
        final int height = sprite.getHeight();
        final int[] pixels = sprite.getPixels();

        if (width < 3 || height < 3 || pixels == null || pixels.length < width * height) {
            return scaleSprite(sprite, scale);
        }

        // outline = opaque pixels touching the transparent background or the sprite's edge
        final boolean[] outline = new boolean[width * height];
        for (int y = 0; y < height; ++y) {
            for (int x = 0; x < width; ++x) {
                final int i = y * width + x;
                outline[i] = pixels[i] != 0 && (x == 0 || y == 0 || x == width - 1 || y == height - 1
                    || pixels[i - 1] == 0 || pixels[i + 1] == 0 || pixels[i - width] == 0 || pixels[i + width] == 0);
            }
        }

        final int outlineColor = outlineColor(pixels, outline);
        if (outlineColor == 0) {
            return scaleSprite(sprite, scale); // no dark outline to preserve
        }

        // outline wraps corners (8-connected) if any of it touches the inside only diagonally
        boolean wrapCorners = false;
        for (int y = 0; y < height && !wrapCorners; ++y) {
            for (int x = 0; x < width && !wrapCorners; ++x) {
                if (outline[y * width + x]
                    && !touchesInside(pixels, outline, width, height, x, y, false)
                    && touchesInside(pixels, outline, width, height, x, y, true)
                ) {
                    wrapCorners = true;
                }
            }
        }

        // strip the outline, leaving the inside of the icon within its 1px border
        final int innerWidth = width - 2;
        final int innerHeight = height - 2;
        final int[] inner = new int[innerWidth * innerHeight];
        for (int y = 0; y < innerHeight; ++y) {
            for (int x = 0; x < innerWidth; ++x) {
                final int i = (y + 1) * width + x + 1;
                inner[y * innerWidth + x] = outline[i] ? 0 : pixels[i];
            }
        }

        final int scaledInnerWidth = Math.max(1, (int) Math.round(innerWidth * scale));
        final int scaledInnerHeight = Math.max(1, (int) Math.round(innerHeight * scale));
        final int[] scaledInner = scale < 1d
            ? areaAverage(inner, innerWidth, innerHeight, scaledInnerWidth, scaledInnerHeight)
            : nearestNeighbor(inner, innerWidth, innerHeight, scaledInnerWidth, scaledInnerHeight);

        if (Arrays.stream(scaledInner).allMatch(c -> c == 0)) {
            return scaleSprite(sprite, scale); // shrunk to nothing but outline
        }

        // redraw a 1px outline around the scaled inside
        final int scaledWidth = scaledInnerWidth + 2;
        final int scaledHeight = scaledInnerHeight + 2;
        final int[] scaledPixels = new int[scaledWidth * scaledHeight];
        for (int y = 0; y < scaledHeight; ++y) {
            for (int x = 0; x < scaledWidth; ++x) {
                final int c = pixelAt(scaledInner, scaledInnerWidth, scaledInnerHeight, x - 1, y - 1);
                if (c != 0) {
                    scaledPixels[y * scaledWidth + x] = c;
                    continue;
                }

                for (int dy = -1; dy <= 1; ++dy) {
                    for (int dx = -1; dx <= 1; ++dx) {
                        if ((wrapCorners || dx == 0 || dy == 0)
                            && pixelAt(scaledInner, scaledInnerWidth, scaledInnerHeight, x - 1 + dx, y - 1 + dy) != 0
                        ) {
                            scaledPixels[y * scaledWidth + x] = outlineColor;
                        }
                    }
                }
            }
        }

        SpritePixels scaled = client.createSpritePixels(scaledPixels, scaledWidth, scaledHeight);
        setScaledBounds(sprite, scaled, scale, 1);

        return scaled;
    }

    // Scales max size and offsets, which the minimap centers sprites by; border pixels per side are kept unscaled
    private static void setScaledBounds(SpritePixels original, SpritePixels scaled, double scale, int border) {
        final int offsetX = (int) Math.round(original.getOffsetX() * scale);
        final int offsetY = (int) Math.round(original.getOffsetY() * scale);
        scaled.setOffsetX(offsetX);
        scaled.setOffsetY(offsetY);
        scaled.setMaxWidth(Math.max(scaled.getWidth() + offsetX,
            (int) Math.round((original.getMaxWidth() - 2 * border) * scale) + 2 * border));
        scaled.setMaxHeight(Math.max(scaled.getHeight() + offsetY,
            (int) Math.round((original.getMaxHeight() - 2 * border) * scale) + 2 * border));
    }

    // Color of at least half the outline if it's dark, otherwise 0
    private static int outlineColor(int[] pixels, boolean[] outline) {
        final Map<Integer, Integer> counts = new HashMap<>();
        int total = 0;
        for (int i = 0; i < pixels.length; ++i) {
            if (outline[i]) {
                counts.merge(pixels[i], 1, Integer::sum);
                ++total;
            }
        }

        for (Map.Entry<Integer, Integer> entry : counts.entrySet()) {
            final int c = entry.getKey();
            if (entry.getValue() * 2 >= total
                && ((c >> 16) & 0xff) <= MAX_OUTLINE_BRIGHTNESS
                && ((c >> 8) & 0xff) <= MAX_OUTLINE_BRIGHTNESS
                && (c & 0xff) <= MAX_OUTLINE_BRIGHTNESS
            ) {
                return c;
            }
        }

        return 0;
    }

    // Whether (x, y) neighbors an opaque non-outline pixel, diagonally or orthogonally
    private static boolean touchesInside(int[] pixels, boolean[] outline, int width, int height, int x, int y, boolean diagonal) {
        for (int dy = -1; dy <= 1; ++dy) {
            for (int dx = -1; dx <= 1; ++dx) {
                final int nx = x + dx;
                final int ny = y + dy;
                if ((dx != 0 && dy != 0) == diagonal && (dx != 0 || dy != 0)
                    && nx >= 0 && ny >= 0 && nx < width && ny < height
                    && pixels[ny * width + nx] != 0 && !outline[ny * width + nx]
                ) {
                    return true;
                }
            }
        }
        return false;
    }

    private static int pixelAt(int[] pixels, int width, int height, int x, int y) {
        return x < 0 || y < 0 || x >= width || y >= height ? 0 : pixels[y * width + x];
    }

    private static int[] nearestNeighbor(int[] pixels, int width, int height, int scaledWidth, int scaledHeight) {
        final int[] scaledPixels = new int[scaledWidth * scaledHeight];

        for (int y = 0; y < scaledHeight; ++y) {
            final int srcRow = ((2 * y + 1) * height / (2 * scaledHeight)) * width; // sample from pixel centers
            for (int x = 0; x < scaledWidth; ++x) {
                scaledPixels[y * scaledWidth + x] = pixels[srcRow + (2 * x + 1) * width / (2 * scaledWidth)];
            }
        }

        return scaledPixels;
    }

    // Box filter: opaque if at least half covered, colored by the average of only the opaque pixels
    private static int[] areaAverage(int[] pixels, int width, int height, int scaledWidth, int scaledHeight) {
        final int[] scaledPixels = new int[scaledWidth * scaledHeight];
        final double ratioX = (double) width / scaledWidth;
        final double ratioY = (double) height / scaledHeight;

        for (int y = 0; y < scaledHeight; ++y) {
            final double y0 = y * ratioY;
            final double y1 = Math.min(height, (y + 1) * ratioY);

            for (int x = 0; x < scaledWidth; ++x) {
                final double x0 = x * ratioX;
                final double x1 = Math.min(width, (x + 1) * ratioX);

                double total = 0, opaque = 0, r = 0, g = 0, b = 0;
                for (int sy = (int) y0; sy < y1; ++sy) {
                    final double wy = Math.min(sy + 1, y1) - Math.max(sy, y0);
                    for (int sx = (int) x0; sx < x1; ++sx) {
                        final double w = wy * (Math.min(sx + 1, x1) - Math.max(sx, x0));
                        final int c = pixels[sy * width + sx];
                        total += w;
                        if (c != 0) {
                            opaque += w;
                            r += w * ((c >> 16) & 0xff);
                            g += w * ((c >> 8) & 0xff);
                            b += w * (c & 0xff);
                        }
                    }
                }

                if (opaque > 0 && opaque * 2 >= total) {
                    final int rgb = (int) Math.round(r / opaque) << 16 | (int) Math.round(g / opaque) << 8 | (int) Math.round(b / opaque);
                    scaledPixels[y * scaledWidth + x] = rgb == 0 ? 1 : rgb; // 0 is transparent, so nudge black
                }
            }
        }

        return scaledPixels;
    }
}