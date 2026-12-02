package aicoder.assist.lights;

import com.mojang.blaze3d.pipeline.BlendFunction;
import com.mojang.blaze3d.pipeline.RenderPipeline;
import com.mojang.blaze3d.platform.DepthTestFunction;
import com.mojang.blaze3d.shaders.UniformType;
import com.mojang.blaze3d.vertex.BufferBuilder;
import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.mojang.blaze3d.vertex.MeshData;
import com.mojang.blaze3d.vertex.Tesselator;
import com.mojang.blaze3d.vertex.VertexFormat;
import net.minecraft.client.renderer.rendertype.RenderSetup;
import net.minecraft.client.renderer.rendertype.RenderType;
import org.joml.Quaternionf;
import org.joml.Vector3f;

import java.lang.reflect.Method;
import java.lang.reflect.Modifier;

/**
 * The only part of the light modules that knows how this game version draws in the world (this is the one
 * for 1.21.11). The triangles go through two render types of our own: plain position-and-color, blended,
 * drawn from both sides, never written to the depth buffer, one tested against it and one not.
 *
 * <p>It is called right after the game has drawn the world, when its model-view matrix is back to
 * nothing: the camera's turn is applied to the positions here.
 */
final class Backend3D {
    private Backend3D() {
    }

    private static RenderType depthType, plainType;
    private static boolean failed;
    private static final Quaternionf turn = new Quaternionf();
    private static final Vector3f v = new Vector3f();

    static void draw(MeshBuilder mesh, boolean depth) {
        if (failed) return;
        RenderType type;
        try {
            if (depthType == null) {
                depthType = type("aicoder_glow", true);
                plainType = type("aicoder_glow_through", false);
            }
            type = depth ? depthType : plainType;
        } catch (Throwable t) {
            failed = true;
            t.printStackTrace();
            return;
        }

        Scene.rotation.conjugate(turn);
        BufferBuilder buffer = Tesselator.getInstance().begin(VertexFormat.Mode.TRIANGLES, DefaultVertexFormat.POSITION_COLOR);
        for (int i = 0; i < mesh.indexCount; i++) {
            int k = mesh.indices[i];
            v.set(mesh.xyz[k * 3], mesh.xyz[k * 3 + 1], mesh.xyz[k * 3 + 2]).rotate(turn);
            buffer.addVertex(v.x, v.y, v.z).setColor(mesh.argb[k]);
        }
        MeshData data = buffer.build();
        if (data != null) type.draw(data);
    }

    private static RenderType type(String name, boolean depth) throws ReflectiveOperationException {
        RenderPipeline pipeline = RenderPipeline.builder()
            .withLocation("pipeline/" + name)
            .withVertexShader("core/position_color")
            .withFragmentShader("core/position_color")
            .withUniform("DynamicTransforms", UniformType.UNIFORM_BUFFER)
            .withUniform("Projection", UniformType.UNIFORM_BUFFER)
            .withVertexFormat(DefaultVertexFormat.POSITION_COLOR, VertexFormat.Mode.TRIANGLES)
            .withBlend(BlendFunction.TRANSLUCENT)
            .withCull(false)
            .withDepthWrite(false)
            .withDepthTestFunction(depth ? DepthTestFunction.LEQUAL_DEPTH_TEST : DepthTestFunction.NO_DEPTH_TEST)
            .build();
        RenderSetup setup = RenderSetup.builder(pipeline).createRenderSetup();
        // The game keeps the one way to make a render type to itself; it is the only static method of this shape
        for (Method method : RenderType.class.getDeclaredMethods()) {
            Class<?>[] p = method.getParameterTypes();
            if (Modifier.isStatic(method.getModifiers()) && method.getReturnType() == RenderType.class && p.length == 2 && p[0] == String.class && p[1] == RenderSetup.class) {
                method.setAccessible(true);
                return (RenderType) method.invoke(null, name, setup);
            }
        }
        throw new NoSuchMethodException("RenderType.create");
    }
}
