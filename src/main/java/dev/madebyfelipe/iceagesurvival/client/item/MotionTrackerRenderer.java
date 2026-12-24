package dev.madebyfelipe.iceagesurvival.client.item;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import dev.madebyfelipe.iceagesurvival.biotech.MotionTrackerItem;
import dev.madebyfelipe.iceagesurvival.client.GlowLayer;
import dev.madebyfelipe.iceagesurvival.client.TechStyle;
import dev.madebyfelipe.iceagesurvival.core.biotech.MotionSense;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.util.Mth;
import org.joml.Matrix4f;
import software.bernie.geckolib.cache.object.GeoBone;
import software.bernie.geckolib.renderer.GeoItemRenderer;
import software.bernie.geckolib.util.RenderUtils;

/**
 * O rastreador em 3D, com o leque desenhado na própria tela do aparelho (osso {@code screen}): quem segura está embaixo,
 * o que há à frente sobe. O modelo é de {@code tools/gen_biotech_gear.py}.
 */
final class MotionTrackerRenderer extends GeoItemRenderer<MotionTrackerItem> {
    /** Metade da largura e a altura da tela do modelo, em blocos; iguais às de {@code gen_biotech_gear.py}. */
    private static final float HALF = 2.5F / 16.0F;
    private static final float TALL = 4.0F / 16.0F;
    /** Um fio à frente do vidro, para não brigar com ele. */
    private static final float LIFT = 0.02F / 16.0F;
    private static final int ARCS = 4;
    private static final int STEPS = 18;
    /** Meia abertura do leque, em graus. */
    private static final double SPAN = 62.0;

    MotionTrackerRenderer() {
        super(new GearExtensions.Paths<>("geo/item/motion_tracker", "textures/item/motion_tracker_3d",
                "animations/item/motion_tracker"));
        addRenderLayer(new GlowLayer<>(this));
    }

    @Override
    public void renderRecursively(PoseStack pose, MotionTrackerItem animatable, GeoBone bone, RenderType renderType,
                                  MultiBufferSource buffers, VertexConsumer buffer, boolean isReRender, float partialTick,
                                  int light, int overlay, float red, float green, float blue, float alpha) {
        super.renderRecursively(pose, animatable, bone, renderType, buffers, buffer, isReRender, partialTick, light, overlay,
                red, green, blue, alpha);
        LocalPlayer player = Minecraft.getInstance().player;
        if (!isReRender && bone.getName().equals("screen") && player != null && renderPerspective != null
                && renderPerspective.firstPerson()) {
            pose.pushPose();
            RenderUtils.translateMatrixToBone(pose, bone);
            RenderUtils.translateToPivotPoint(pose, bone);
            RenderUtils.rotateMatrixAroundBone(pose, bone);
            draw(pose.last().pose(), buffers.getBuffer(RenderType.debugQuads()), player, partialTick);
            pose.popPose();
        }
    }

    /** No espaço da tela: a origem no pé dela, x para a direita, y para cima, z para quem olha. */
    private static void draw(Matrix4f pose, VertexConsumer out, LocalPlayer player, float partialTick) {
        long now = player.level().getGameTime();
        for (int arc = 1; arc <= ARCS; arc++) {
            arc(pose, out, TALL * arc / ARCS, 0.10F / 16.0F, arc == ARCS ? 0xB0 : 0x58, 0x2FA84A);
        }
        for (int spoke = -1; spoke <= 1; spoke++) {
            ray(pose, out, spoke * SPAN * 0.5, 0.07F / 16.0F, 0x48, 0x2FA84A);
        }
        float sweep = MotionTracker.sweep(now, partialTick);
        arc(pose, out, TALL * sweep, 0.34F / 16.0F, (int) (0xC0 * (1.0F - sweep * 0.6F)), 0x7CFF9A);
        float yaw = Mth.lerp(partialTick, player.yRotO, player.getYRot());
        for (MotionTracker.Blip blip : MotionTracker.blips()) {
            double[] at = MotionSense.onScreen(blip.at().x - player.getX(), blip.at().z - player.getZ(), yaw);
            float x = (float) at[0] * TALL;
            float y = (float) at[1] * TALL;
            if (y < 0.0F || Math.abs(Math.toDegrees(Math.atan2(x, y))) > SPAN) {
                continue; // só o que está à frente cabe no leque
            }
            float age = (now - blip.seen() + partialTick) / MotionSense.FADE_TICKS;
            float size = (float) Mth.clamp(0.16 + blip.size() * 0.09, 0.18, 0.5) / 16.0F;
            int alpha = (int) (255 * Mth.clamp(1.15F - age, 0.0F, 1.0F));
            x = Mth.clamp(x, -HALF + size, HALF - size);
            y = Math.min(y, TALL - size);
            dot(pose, out, x, y, size * 1.9F, alpha / 4, 0x6BFF8A, 2);
            dot(pose, out, x, y, size, alpha, 0xE8FFE8, 3);
        }
        if (MotionTracker.nearest() < Double.MAX_VALUE) {
            // A régua da distância do mais próximo, na lateral.
            float level = TALL * (float) (1.0 - Math.min(1.0, MotionTracker.nearest() / MotionSense.RANGE));
            quad(pose, out, HALF - 0.32F / 16.0F, 0.0F, HALF - 0.08F / 16.0F, level, 0xD0, TechStyle.AMBER & 0xFFFFFF, 1);
        }
    }

    private static void arc(Matrix4f pose, VertexConsumer out, float radius, float width, int alpha, int color) {
        for (int i = 0; i < STEPS; i++) {
            double a = Math.toRadians(-SPAN + 2.0 * SPAN * i / STEPS);
            double b = Math.toRadians(-SPAN + 2.0 * SPAN * (i + 1) / STEPS);
            float inner = Math.max(0.0F, radius - width);
            // O leque passa da largura da tela: corta na moldura.
            corner(pose, out, sin(a) * inner, cos(a) * inner, alpha, color, 1);
            corner(pose, out, sin(b) * inner, cos(b) * inner, alpha, color, 1);
            corner(pose, out, sin(b) * radius, cos(b) * radius, alpha, color, 1);
            corner(pose, out, sin(a) * radius, cos(a) * radius, alpha, color, 1);
        }
    }

    private static void ray(Matrix4f pose, VertexConsumer out, double degrees, float width, int alpha, int color) {
        double angle = Math.toRadians(degrees);
        float reach = Math.min(TALL, HALF / Math.max(0.01F, Math.abs(sin(angle))));
        float px = cos(angle) * width;
        float py = -sin(angle) * width;
        corner(pose, out, -px, -py, alpha, color, 0);
        corner(pose, out, px, py, alpha, color, 0);
        corner(pose, out, sin(angle) * reach + px, cos(angle) * reach + py, alpha, color, 0);
        corner(pose, out, sin(angle) * reach - px, cos(angle) * reach - py, alpha, color, 0);
    }

    private static void dot(Matrix4f pose, VertexConsumer out, float x, float y, float size, int alpha, int color, int layer) {
        quad(pose, out, x - size, y - size * 0.6F, x + size, y + size * 0.6F, alpha, color, layer);
        quad(pose, out, x - size * 0.6F, y - size, x + size * 0.6F, y + size, alpha, color, layer);
    }

    private static void quad(Matrix4f pose, VertexConsumer out, float x0, float y0, float x1, float y1, int alpha, int color,
                             int layer) {
        corner(pose, out, x0, y0, alpha, color, layer);
        corner(pose, out, x1, y0, alpha, color, layer);
        corner(pose, out, x1, y1, alpha, color, layer);
        corner(pose, out, x0, y1, alpha, color, layer);
    }

    private static void corner(Matrix4f pose, VertexConsumer out, float x, float y, int alpha, int color, int layer) {
        out.vertex(pose, Mth.clamp(x, -HALF, HALF), Mth.clamp(y, 0.0F, TALL), LIFT * (1 + layer))
                .color(color >> 16 & 0xFF, color >> 8 & 0xFF, color & 0xFF, alpha).endVertex();
    }

    private static float sin(double angle) {
        return (float) Math.sin(angle);
    }

    private static float cos(double angle) {
        return (float) Math.cos(angle);
    }
}
