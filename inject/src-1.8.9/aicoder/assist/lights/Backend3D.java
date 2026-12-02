package aicoder.assist.lights;

import net.minecraft.client.renderer.GlStateManager;
import net.minecraft.client.renderer.OpenGlHelper;
import net.minecraft.client.renderer.Tessellator;
import net.minecraft.client.renderer.WorldRenderer;
import net.minecraft.client.renderer.vertex.DefaultVertexFormats;
import org.lwjgl.opengl.GL11;

/**
 * The only part of the light modules that knows how this game version draws in the world (this is the one
 * for 1.8.9). It is called from inside the game's world drawing, just before the particles: the camera is
 * set up, and positions are measured from the feet of whoever the view follows. Plain blended triangles,
 * from both sides, never written to the depth buffer; everything changed is put back for the particles.
 */
final class Backend3D {
    private Backend3D() {
    }

    static void draw(MeshBuilder mesh, boolean depth) {
        // The second texture unit carries the game's light map at this point; it must not darken the colors
        // (switched through GlStateManager, which keeps its own note of which unit is active)
        GlStateManager.setActiveTexture(OpenGlHelper.lightmapTexUnit);
        GlStateManager.disableTexture2D();
        GlStateManager.setActiveTexture(OpenGlHelper.defaultTexUnit);
        GlStateManager.disableTexture2D();
        GlStateManager.disableLighting();
        GlStateManager.disableFog();
        GlStateManager.disableCull();
        GlStateManager.disableAlpha();
        GlStateManager.enableBlend();
        GlStateManager.tryBlendFuncSeparate(770, 771, 1, 0);
        GlStateManager.shadeModel(GL11.GL_SMOOTH);
        GlStateManager.depthMask(false);
        if (!depth) GlStateManager.disableDepth();

        Tessellator tessellator = Tessellator.getInstance();
        WorldRenderer buffer = tessellator.getWorldRenderer();
        buffer.begin(GL11.GL_TRIANGLES, DefaultVertexFormats.POSITION_COLOR);
        for (int i = 0; i < mesh.indexCount; i++) {
            int k = mesh.indices[i], c = mesh.argb[k];
            buffer.pos(mesh.xyz[k * 3], mesh.xyz[k * 3 + 1], mesh.xyz[k * 3 + 2]).color(c >> 16 & 255, c >> 8 & 255, c & 255, c >>> 24).endVertex();
        }
        tessellator.draw();

        if (!depth) GlStateManager.enableDepth();
        GlStateManager.depthMask(true);
        GlStateManager.shadeModel(GL11.GL_FLAT);
        GlStateManager.disableBlend();
        GlStateManager.enableAlpha();
        GlStateManager.enableCull();
        GlStateManager.enableFog();
        GlStateManager.enableTexture2D();
        GlStateManager.setActiveTexture(OpenGlHelper.lightmapTexUnit);
        GlStateManager.enableTexture2D();
        GlStateManager.setActiveTexture(OpenGlHelper.defaultTexUnit);
        GlStateManager.color(1, 1, 1, 1);
    }
}
