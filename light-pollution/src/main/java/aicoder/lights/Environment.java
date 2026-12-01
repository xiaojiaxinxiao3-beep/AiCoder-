package aicoder.lights;

import meteordevelopment.meteorclient.systems.modules.Modules;
import org.joml.Vector4f;

/**
 * What Sky Aurora and Color Haze change about the world itself, as opposed to what they draw on top of it:
 * the color of the sky, the color of the game's own fog, and whether stars show. The game asks here
 * (through the mixins) every frame; null or a negative number means "leave it as it is".
 */
public final class Environment {
    private Environment() {
    }

    private static SkyAurora aurora;
    private static ColorHaze haze;

    private static boolean ready() {
        if (Modules.get() == null) return false;
        if (aurora == null) aurora = Modules.get().get(SkyAurora.class);
        if (haze == null) haze = Modules.get().get(ColorHaze.class);
        return aurora != null && haze != null;
    }

    /** The sky's color as 0xRRGGBB, or null. */
    public static Integer sky() {
        if (!ready() || !aurora.isActive()) return null;
        return aurora.skyColor();
    }

    /** The fog's color, or null. The haze decides it when it is on; otherwise the aurora keeps the horizon in step with its sky. */
    public static Vector4f fog() {
        if (!ready()) return null;
        if (haze.isActive()) {
            Vector4f color = haze.fogColor();
            if (color != null) return color;
        }
        return aurora.isActive() ? aurora.fogColor() : null;
    }

    /** How bright the stars are, 0..1, or -1 to leave them to the time of day. */
    public static float stars() {
        if (!ready() || !aurora.isActive()) return -1;
        return aurora.starBrightness();
    }
}
