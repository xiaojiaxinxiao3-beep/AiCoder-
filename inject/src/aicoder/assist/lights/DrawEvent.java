package aicoder.assist.lights;

/** Once per frame, right after the game has drawn the world and before it draws the hand. */
public final class DrawEvent {
    /** Seconds since the previous frame. */
    public double frameTime;
    /** How far the game is between two ticks, 0..1. */
    public float tickDelta;
    /** Hidden behind blocks and entities, like anything else in the world. */
    public Renderer3D depthRenderer = new Renderer3D();
    /** Seen through everything. */
    public Renderer3D renderer = new Renderer3D();
}
