package dev.anarchia;

import com.mojang.blaze3d.systems.RenderSystem;
import net.fabricmc.fabric.api.client.rendering.v1.WorldRenderContext;
import net.fabricmc.fabric.api.client.rendering.v1.WorldRenderEvents;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.render.BufferBuilder;
import net.minecraft.client.render.BufferRenderer;
import net.minecraft.client.render.BuiltBuffer;
import net.minecraft.client.render.GameRenderer;
import net.minecraft.client.render.Tessellator;
import net.minecraft.client.render.VertexFormat;
import net.minecraft.client.render.VertexFormats;
import net.minecraft.util.math.Box;
import net.minecraft.util.math.Vec3d;
import org.joml.Matrix4f;
import java.util.ArrayList;
import java.util.List;

/** Linhas visiveis atraves de paredes, desenhadas sem teste de profundidade. */
final class Draw {
    static final String[] COLOR_NAMES = {"Vermelho", "Verde", "Azul", "Amarelo", "Roxo", "Branco"};
    static final int[] COLORS = {0xFFFF4444, 0xFF44FF66, 0xFF4488FF, 0xFFFFDD33, 0xFFCC55FF, 0xFFFFFFFF};

    private record Line(Vec3d a, Vec3d b, int color) {}

    private final List<Line> lines = new ArrayList<>();

    static void register(java.util.function.BiConsumer<WorldRenderContext, Draw> painter) {
        WorldRenderEvents.AFTER_ENTITIES.register(context -> {
            if (context.matrixStack() == null || MinecraftClient.getInstance().player == null) return;
            Draw draw = new Draw();
            painter.accept(context, draw);
            draw.flush(context);
        });
    }

    void box(Box box, int color) {
        double[] x = {box.minX, box.maxX}, y = {box.minY, box.maxY}, z = {box.minZ, box.maxZ};
        for (int i = 0; i < 2; i++)
            for (int j = 0; j < 2; j++) {
                line(new Vec3d(x[0], y[i], z[j]), new Vec3d(x[1], y[i], z[j]), color);
                line(new Vec3d(x[i], y[0], z[j]), new Vec3d(x[i], y[1], z[j]), color);
                line(new Vec3d(x[i], y[j], z[0]), new Vec3d(x[i], y[j], z[1]), color);
            }
    }

    void line(Vec3d a, Vec3d b, int color) {
        lines.add(new Line(a, b, color));
    }

    // sai de um ponto logo a frente da camera
    void tracer(WorldRenderContext context, Vec3d to, int color) {
        var camera = context.camera();
        line(camera.getPos().add(Vec3d.fromPolar(camera.getPitch(), camera.getYaw())), to, color);
    }

    private void flush(WorldRenderContext context) {
        if (lines.isEmpty()) return;
        Vec3d cam = context.camera().getPos();
        Matrix4f matrix = context.matrixStack().peek().getPositionMatrix();
        BufferBuilder buffer = Tessellator.getInstance().begin(VertexFormat.DrawMode.DEBUG_LINES, VertexFormats.POSITION_COLOR);
        for (Line l : lines) {
            buffer.vertex(matrix, (float) (l.a().x - cam.x), (float) (l.a().y - cam.y), (float) (l.a().z - cam.z)).color(l.color());
            buffer.vertex(matrix, (float) (l.b().x - cam.x), (float) (l.b().y - cam.y), (float) (l.b().z - cam.z)).color(l.color());
        }
        BuiltBuffer built = buffer.endNullable();
        if (built == null) return;
        RenderSystem.disableDepthTest();
        RenderSystem.setShader(GameRenderer::getPositionColorProgram);
        RenderSystem.setShaderColor(1, 1, 1, 1);
        BufferRenderer.drawWithGlobalProgram(built);
        RenderSystem.enableDepthTest();
    }

    // texto virado para a camera; de longe e aproximado para continuar visivel
    static void label(WorldRenderContext context, Vec3d pos, String text, int color) {
        var matrices = context.matrixStack();
        var consumers = context.consumers();
        if (matrices == null || consumers == null) return;
        var textRenderer = MinecraftClient.getInstance().textRenderer;
        Vec3d rel = pos.subtract(context.camera().getPos());
        double distance = rel.length();
        if (distance > 32) {
            rel = rel.multiply(32 / distance);
            distance = 32;
        }
        float scale = 0.025f * (float) Math.max(1, distance / 8);
        matrices.push();
        matrices.translate(rel.x, rel.y, rel.z);
        matrices.multiply(context.camera().getRotation());
        matrices.scale(scale, -scale, scale);
        textRenderer.draw(text, -textRenderer.getWidth(text) / 2f, 0, color, false, matrices.peek().getPositionMatrix(),
            consumers, net.minecraft.client.font.TextRenderer.TextLayerType.SEE_THROUGH, 0x60000000, 0xF000F0);
        matrices.pop();
    }
}
