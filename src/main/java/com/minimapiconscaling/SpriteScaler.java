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
    private static final int MAX_OUTLINE_BRIGHTNESS = 0x40; // Brightest RGB channel an icon outline can have
    private static final double[] LINEAR = new double[256]; // sRGB channel value -> linear light, on the same 0-255 scale

    static {
        for (int i = 0; i < 256; ++i) {
            final double c = i / 255d;
            LINEAR[i] = 255d * (c <= 0.04045 ? c / 12.92 : Math.pow((c + 0.055) / 1.055, 2.4));
        }
    }

    private final Client client;

    // Temporary filter toggles, set from config by the plugin
    private boolean smoothGrowth; // Area average when enlarging too
    private boolean linearLight; // Area average in linear light

    @Inject
    SpriteScaler(Client client) {
        this.client = client;
    }

    // Returns whether either toggle changed, which makes already scaled sprites stale
    boolean setFilters(boolean smoothGrowth, boolean linearLight) {
        if (smoothGrowth == this.smoothGrowth && linearLight == this.linearLight) return false;
        this.smoothGrowth = smoothGrowth;
        this.linearLight = linearLight;
        return true;
    }

    // Nearest-neighbor when enlarging to stay sharp (unless smoothGrowth), area average when shrinking to blend detail
    SpritePixels scaleSprite(SpritePixels sprite, double scale) {
        final int w = sprite.getWidth(), h = sprite.getHeight(), px[] = sprite.getPixels();

        if (w <= 0 || h <= 0 || px == null || px.length < w * h) return sprite;

        final int scaledWidth = Math.max(1, (int) Math.round(w * scale)), scaledHeight = Math.max(1, (int) Math.round(h * scale));
        final int[] scaledPixels = scale < 1d || smoothGrowth
                ? areaAverage(px, w, h, scaledWidth, scaledHeight, linearLight)
                : nearestNeighbor(px, w, h, scaledWidth, scaledHeight);

        SpritePixels scaled = client.createSpritePixels(scaledPixels, scaledWidth, scaledHeight);
        setScaledBounds(sprite, scaled, scale, 0);

        return scaled;
    }

    // Scales an icon while keeping its dark outline 1px thick
    SpritePixels scaleIcon(SpritePixels sprite, double scale) {
        final int w = sprite.getWidth(), h = sprite.getHeight(), px[] = sprite.getPixels();

        if (w < 3 || h < 3 || px == null || px.length < w * h) return scaleSprite(sprite, scale);

        // Outline = opaque pixels touching the transparent background or the sprite's edge
        final boolean[] outln = new boolean[w * h];
        for (int y = 0; y < h; ++y) {
            for (int x = 0; x < w; ++x) {
                final int i = y * w + x;
                outln[i] = px[i] != 0 && (x == 0 || y == 0 || x == w - 1 || y == h - 1 || px[i - 1] == 0 || px[i + 1] == 0 || px[i - w] == 0 || px[i + w] == 0);
            }
        }

        final int outlineColor = outlineColor(px, outln);
        if (outlineColor == 0) return scaleSprite(sprite, scale); // No dark outline to preserve

        // Outline wraps corners (8-connected) if any of it touches the inside only diagonally
        boolean wrapCorners = false;
        for (int y = 0; y < h && !wrapCorners; ++y) {
            for (int x = 0; x < w && !wrapCorners; ++x) {
                if (outln[y * w + x] && !touchesInside(px, outln, w, h, x, y, false) && touchesInside(px, outln, w, h, x, y, true)) {
                    wrapCorners = true;
                }
            }
        }

        // Strip the outline, leaving the inside of the icon within its 1px border
        final int iw = w - 2, ih = h - 2, inner[] = new int[iw * ih]; // Inner width and height
        for (int y = 0; y < ih; ++y) {
            for (int x = 0; x < iw; ++x) {
                final int i = (y + 1) * w + x + 1;
                inner[y * iw + x] = outln[i] ? 0 : px[i];
            }
        }

        final int siw = Math.max(1, (int) Math.round(iw * scale)), sih = Math.max(1, (int) Math.round(ih * scale)); // Scaled inner width and height
        final int[] scaledInner = scale < 1d || smoothGrowth ? areaAverage(inner, iw, ih, siw, sih, linearLight) : nearestNeighbor(inner, iw, ih, siw, sih);

        if (Arrays.stream(scaledInner).allMatch(c -> c == 0)) return scaleSprite(sprite, scale); // Shrunk to nothing but outline

        // Redraw a 1px outline around the scaled inside
        final int scaledWidth = siw + 2, scaledHeight = sih + 2, scaledPixels[] = new int[scaledWidth * scaledHeight];
        for (int y = 0; y < scaledHeight; ++y) {
            for (int x = 0; x < scaledWidth; ++x) {
                final int c = pixelAt(scaledInner, siw, sih, x - 1, y - 1);
                if (c != 0) {
                    scaledPixels[y * scaledWidth + x] = c;
                    continue;
                }

                for (int dy = -1; dy <= 1; ++dy) {
                    for (int dx = -1; dx <= 1; ++dx) {
                        if ((wrapCorners || dx == 0 || dy == 0) && pixelAt(scaledInner, siw, sih, x - 1 + dx, y - 1 + dy) != 0) {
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
        final int oX = (int) Math.round(original.getOffsetX() * scale), oY = (int) Math.round(original.getOffsetY() * scale); // Offsets
        scaled.setOffsetX(oX);
        scaled.setOffsetY(oY);
        scaled.setMaxWidth(Math.max(scaled.getWidth() + oX, (int) Math.round((original.getMaxWidth() - 2 * border) * scale) + 2 * border));
        scaled.setMaxHeight(Math.max(scaled.getHeight() + oY, (int) Math.round((original.getMaxHeight() - 2 * border) * scale) + 2 * border));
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
            final int c = entry.getKey(), mol = MAX_OUTLINE_BRIGHTNESS;
            if (entry.getValue() * 2 >= total && ((c >> 16) & 0xff) <= mol && ((c >> 8) & 0xff) <= mol && (c & 0xff) <= mol) return c;
        }

        return 0;
    }

    // Whether (x, y) neighbors an opaque non-outline pixel, diagonally or orthogonally
    private static boolean touchesInside(int[] pixels, boolean[] outline, int width, int height, int x, int y, boolean diagonal) {
        final int w = width, h = height, px[] = pixels;
        final boolean dg = diagonal, ol[] = outline;
        for (int dy = -1; dy <= 1; ++dy) {
            for (int dx = -1; dx <= 1; ++dx) {
                final int nx = x + dx, ny = y + dy;
                if ((dx != 0 && dy != 0) == dg && (dx != 0 || dy != 0) && nx >= 0 && ny >= 0 && nx < w && ny < h && px[ny * w + nx] != 0 && !ol[ny * w + nx]) {
                    return true;
                }
            }
        }

        return false;
    }

    private static int[] nearestNeighbor(int[] pixels, int width, int height, int scaledWidth, int scaledHeight) {
        final int[] scaledPixels = new int[scaledWidth * scaledHeight];

        for (int y = 0; y < scaledHeight; ++y) {
            final int srcRow = ((2 * y + 1) * height / (2 * scaledHeight)) * width; // Sample from pixel centers
            for (int x = 0; x < scaledWidth; ++x) scaledPixels[y * scaledWidth + x] = pixels[srcRow + (2 * x + 1) * width / (2 * scaledWidth)];
        }

        return scaledPixels;
    }

    private static int pixelAt(int[] pixels, int width, int height, int x, int y) {
        return x < 0 || y < 0 || x >= width || y >= height ? 0 : pixels[y * width + x];
    }

    // Channel value to average: as-is, or converted to linear light
    private static double linearize(int value, boolean linear) {
        return linear ? LINEAR[value] : value;
    }

    // Averaged channel value back to an sRGB channel value
    private static int delinearize(double value, boolean linear) {
        if (!linear) return (int) Math.round(value);
        final double l = value / 255d;
        return (int) Math.round(255d * (l <= 0.0031308 ? 12.92 * l : 1.055 * Math.pow(l, 1 / 2.4) - 0.055));
    }

    // Box filter: opaque if at least half covered, colored by the average of only the opaque pixels (in linear light if linear)
    private static int[] areaAverage(int[] pixels, int width, int height, int scaledWidth, int scaledHeight, boolean linear) {
        final int[] scaledPixels = new int[scaledWidth * scaledHeight];
        final double ratioX = (double) width / scaledWidth, ratioY = (double) height / scaledHeight;

        for (int y = 0; y < scaledHeight; ++y) {
            final double y0 = y * ratioY, y1 = Math.min(height, (y + 1) * ratioY);
            for (int x = 0; x < scaledWidth; ++x) {
                double total = 0, opaque = 0, r = 0, g = 0, b = 0;

                final double x0 = x * ratioX, x1 = Math.min(width, (x + 1) * ratioX);
                for (int sy = (int) y0; sy < y1; ++sy) {
                    final double wy = Math.min(sy + 1, y1) - Math.max(sy, y0);
                    for (int sx = (int) x0; sx < x1; ++sx) {
                        final double w = wy * (Math.min(sx + 1, x1) - Math.max(sx, x0));
                        final int c = pixels[sy * width + sx];
                        total += w;
                        if (c != 0) {
                            opaque += w;
                            r += w * linearize((c >> 16) & 0xff, linear);
                            g += w * linearize((c >> 8) & 0xff, linear);
                            b += w * linearize(c & 0xff, linear);
                        }
                    }
                }

                if (opaque > 0 && opaque * 2 >= total) {
                    final int rgb = delinearize(r / opaque, linear) << 16 | delinearize(g / opaque, linear) << 8 | delinearize(b / opaque, linear);
                    scaledPixels[y * scaledWidth + x] = rgb == 0 ? 1 : rgb; // Zero is transparent, so nudge black
                }
            }
        }

        return scaledPixels;
    }
}