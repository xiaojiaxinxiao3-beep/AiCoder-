package aicoder.assist.lights;

import aicoder.assist.Client;
import aicoder.assist.api.Module;

/** Runs the light modules' world drawing: collects what they draw during a frame and hands it to the game. */
public final class Lights {
    private Lights() {
    }

    private static final DrawEvent EVENT = new DrawEvent();
    private static final Renderer3D DEPTH = EVENT.depthRenderer, PLAIN = EVENT.renderer;
    private static long lastFrame;

    public static Module[] modules() {
        java.util.List<Module> list = new java.util.ArrayList<>(java.util.List.of(new JumpRing(), new MeteorOrbit(), new HitWave(), new HitBox(), new DragTrail()));
        // Totems and maces are newer than the oldest game this runs in
        if (Scene.TOTEMS) list.add(new TotemSoul());
        if (Scene.MACE) list.add(new MaceWave());
        list.addAll(java.util.List.of(new SkyAurora(), new ColorHaze(), new PlaceShrink(), new BreakGrow()));
        return list.toArray(new Module[0]);
    }

    static <T extends Module> T get(Class<T> type) {
        for (Module module : Client.modules) if (type.isInstance(module)) return type.cast(module);
        return null;
    }

    /** From the game's world drawing, once per frame. */
    public static void world(float tickDelta) {
        long now = System.nanoTime();
        EVENT.frameTime = lastFrame == 0 ? 0 : Math.min(0.25, (now - lastFrame) / 1e9);
        lastFrame = now;
        EVENT.tickDelta = tickDelta;
        if (!Scene.begin(tickDelta)) return;

        boolean any = false;
        for (Module module : Client.modules) any |= module.isActive() && module.category == aicoder.assist.api.Category.LIGHTS;
        if (!any) return;

        EVENT.depthRenderer = DEPTH;
        EVENT.renderer = PLAIN;
        DEPTH.triangles.clear();
        PLAIN.triangles.clear();
        Glow.frame();
        Client.post(EVENT);
        if (DEPTH.triangles.indexCount > 0) Backend3D.draw(DEPTH.triangles, true);
        if (PLAIN.triangles.indexCount > 0) Backend3D.draw(PLAIN.triangles, false);
    }
}
