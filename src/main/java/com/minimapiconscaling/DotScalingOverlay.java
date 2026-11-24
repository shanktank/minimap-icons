package com.minimapiconscaling;

import net.runelite.client.ui.overlay.Overlay;
import java.awt.Dimension;
import java.awt.Graphics2D;
import java.util.function.DoubleSupplier;

// Stands in for another plugin's minimap overlay, drawing it with its dots scaled
class DotScalingOverlay extends Overlay {
    private final Overlay overlay;
    private final DoubleSupplier scale;

    DotScalingOverlay(Overlay overlay, DoubleSupplier scale) {
        super(overlay.getPlugin());
        this.overlay = overlay;
        this.scale = scale;

        // Drawn at the same point in the frame as the overlay it replaces
        setPosition(overlay.getPosition());
        setLayer(overlay.getLayer());
        setPriority(overlay.getPriority());
        for (int hook : overlay.getDrawHooks()) drawAfterLayer(hook);
    }

    Overlay getOverlay() {
        return overlay;
    }

    @Override
    public Dimension render(Graphics2D graphics) {
        final double s = scale.getAsDouble();
        return overlay.render(s == 1d ? graphics : new DotScalingGraphics(graphics, s));
    }
}