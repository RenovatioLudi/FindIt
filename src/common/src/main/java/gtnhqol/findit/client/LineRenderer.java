package gtnhqol.findit.client;

import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.BufferBuilder;
import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.Tesselator;
import com.mojang.blaze3d.vertex.VertexFormat;
//#if >=1.21.1
import com.mojang.blaze3d.vertex.BufferUploader;
import com.mojang.blaze3d.vertex.MeshData;
//#endif
import java.util.ArrayList;
import java.util.List;
import java.util.function.Consumer;
import net.minecraft.client.renderer.GameRenderer;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.joml.Matrix4f;

/**
 * World lines for 1.20.1 and 1.21.1, which have no gizmos: a batch of coloured lines with a given width and the depth
 * test off, so they show through blocks. Coordinates are world coordinates; the camera position is taken off here.
 */
final class LineRenderer {

    private LineRenderer() {
    }

    /** What the drawing code of one batch can add. */
    static final class Lines {
        private final List<double[]> list = new ArrayList<>();

        void line(double x1, double y1, double z1, double x2, double y2, double z2, int argb) {
            list.add(new double[] {x1, y1, z1, x2, y2, z2, argb});
        }

        void line(Vec3 a, Vec3 b, int argb) {
            line(a.x, a.y, a.z, b.x, b.y, b.z, argb);
        }

        /** The 12 edges of a box. */
        void box(AABB b, int argb) {
            double[] xs = {b.minX, b.maxX};
            double[] ys = {b.minY, b.maxY};
            double[] zs = {b.minZ, b.maxZ};
            for (double y : ys) {
                for (double z : zs) line(xs[0], y, z, xs[1], y, z, argb);
            }
            for (double x : xs) {
                for (double z : zs) line(x, ys[0], z, x, ys[1], z, argb);
            }
            for (double x : xs) {
                for (double y : ys) line(x, y, zs[0], x, y, zs[1], argb);
            }
        }
    }

    /**
     * Draws what {@code body} adds. {@code pose} is the level's pose (turned by the camera, not moved), {@code camera}
     * the camera's position in the world.
     */
    static void draw(PoseStack pose, Vec3 camera, float width, Consumer<Lines> body) {
        Lines lines = new Lines();
        body.accept(lines);
        if (lines.list.isEmpty()) return;

        PoseStack.Pose last = pose.last();
        Matrix4f matrix = last.pose();
        RenderSystem.setShader(GameRenderer::getRendertypeLinesShader);
        RenderSystem.disableCull();
        RenderSystem.disableDepthTest();
        RenderSystem.depthMask(false);
        RenderSystem.enableBlend();
        RenderSystem.defaultBlendFunc();
        RenderSystem.lineWidth(width);
        //#if >=1.21.1
        BufferBuilder out = Tesselator.getInstance().begin(VertexFormat.Mode.LINES, DefaultVertexFormat.POSITION_COLOR_NORMAL);
        //#else
        Tesselator tesselator = Tesselator.getInstance();
        BufferBuilder out = tesselator.getBuilder();
        out.begin(VertexFormat.Mode.LINES, DefaultVertexFormat.POSITION_COLOR_NORMAL);
        //#endif
        for (double[] l : lines.list) {
            float x1 = (float) (l[0] - camera.x), y1 = (float) (l[1] - camera.y), z1 = (float) (l[2] - camera.z);
            float x2 = (float) (l[3] - camera.x), y2 = (float) (l[4] - camera.y), z2 = (float) (l[5] - camera.z);
            int argb = (int) l[6];
            float dx = x2 - x1, dy = y2 - y1, dz = z2 - z1;
            float len = (float) Math.sqrt(dx * dx + dy * dy + dz * dz);
            if (len == 0) continue;
            dx /= len;
            dy /= len;
            dz /= len;
            //#if >=1.21.1
            out.addVertex(matrix, x1, y1, z1).setColor(argb).setNormal(last, dx, dy, dz);
            out.addVertex(matrix, x2, y2, z2).setColor(argb).setNormal(last, dx, dy, dz);
            //#else
            int a = argb >>> 24 & 255, r = argb >> 16 & 255, g = argb >> 8 & 255, b = argb & 255;
            out.vertex(matrix, x1, y1, z1).color(r, g, b, a).normal(last.normal(), dx, dy, dz).endVertex();
            out.vertex(matrix, x2, y2, z2).color(r, g, b, a).normal(last.normal(), dx, dy, dz).endVertex();
            //#endif
        }
        //#if >=1.21.1
        MeshData mesh = out.build();
        if (mesh != null) BufferUploader.drawWithShader(mesh);
        //#else
        tesselator.end();
        //#endif
        RenderSystem.lineWidth(1.0f);
        RenderSystem.depthMask(true);
        RenderSystem.enableDepthTest();
        RenderSystem.enableCull();
    }
}
