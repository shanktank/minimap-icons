package com.minimapiconscaling;

public enum PlayerDotSizing {
    WHOLE_PIXELS("Whole pixels"),
    ODD_PIXELS("Odd pixels"),
    SMOOTH("Smooth");

    private final String name;

    PlayerDotSizing(String name) {
        this.name = name;
    }

    @Override
    public String toString() {
        return name;
    }

    // Side length, in pixels, of a dot natively nativeSize pixels wide drawn at scale
    double size(int nativeSize, double scale) {
        final double size = nativeSize * scale;
        switch (this) {
            case WHOLE_PIXELS: return Math.max(1, Math.round(size));
            case ODD_PIXELS: return Math.max(1, 2 * Math.round((size - 1) / 2) + 1); // Nearest odd size
            default: return size;
        }
    }
}