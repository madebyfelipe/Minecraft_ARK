package dev.madebyfelipe.iceagesurvival.client.hud;

import com.mojang.blaze3d.platform.GlStateManager;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.BufferBuilder;
import com.mojang.blaze3d.vertex.BufferUploader;
import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.mojang.blaze3d.vertex.Tesselator;
import com.mojang.blaze3d.vertex.VertexFormat;
import dev.madebyfelipe.iceagesurvival.biotech.GearEffects;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.client.renderer.GameRenderer;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraftforge.client.gui.overlay.ForgeGui;
import org.joml.Matrix4f;

/** Pelos óculos noturnos: tudo em verde, com chiado e a borda da lente escura. Liga e desliga em meio segundo. */
final class GogglesOverlay {
    private static final ResourceLocation VIGNETTE = ResourceLocation.withDefaultNamespace("textures/misc/vignette.png");
    private static final int GRAINS = 90;
    private static float power;
    private static float powerBefore;
    private static final RandomSource RANDOM = RandomSource.create();

    private GogglesOverlay() {
    }

    static void tick(LocalPlayer player) {
        powerBefore = power;
        boolean on = player != null && GearEffects.gogglesLit(player)
                && Minecraft.getInstance().options.getCameraType().isFirstPerson();
        power = Mth.clamp(power + (on ? 0.12F : -0.2F), 0.0F, 1.0F);
    }

    static void render(ForgeGui gui, GuiGraphics graphics, float partialTick, int width, int height) {
        float on = Mth.lerp(partialTick, powerBefore, power);
        if (on <= 0.01F) {
            return;
        }
        graphics.flush();
        RenderSystem.enableBlend();
        RenderSystem.disableDepthTest();
        // Multiplica a imagem: sobra o verde. O fill do GuiGraphics traz a própria mistura e pintaria a tela inteira.
        RenderSystem.blendFunc(GlStateManager.SourceFactor.DST_COLOR, GlStateManager.DestFactor.ZERO);
        tint(graphics, width, height, 255 - (int) (195 * on), 255, 255 - (int) (180 * on));
        // Amplifica o que sobrou (imagem + imagem × ganho): pelo escuro de bicho é o que mais some no verde.
        RenderSystem.blendFunc(GlStateManager.SourceFactor.DST_COLOR, GlStateManager.DestFactor.ONE);
        tint(graphics, width, height, 0, (int) (130 * on), (int) (60 * on));
        RenderSystem.defaultBlendFunc();
        for (int y = 0; y < height; y += 3) {
            graphics.fill(0, y, width, y + 1, (int) (26 * on) << 24);
        }
        for (int i = 0; i < GRAINS * on; i++) {
            int x = RANDOM.nextInt(width);
            int y = RANDOM.nextInt(height);
            graphics.fill(x, y, x + 1, y + 1, RANDOM.nextInt(46) << 24 | 0xC8FFD0);
        }
        graphics.flush();
        // O flush desliga a mistura e devolve a profundidade: sem isto a borda cobriria a tela, preta no meio.
        RenderSystem.enableBlend();
        RenderSystem.disableDepthTest();
        RenderSystem.depthMask(false);
        RenderSystem.blendFuncSeparate(GlStateManager.SourceFactor.ZERO, GlStateManager.DestFactor.ONE_MINUS_SRC_COLOR,
                GlStateManager.SourceFactor.ONE, GlStateManager.DestFactor.ZERO);
        graphics.setColor(on, on, on, 1.0F);
        graphics.blit(VIGNETTE, 0, 0, -90, 0.0F, 0.0F, width, height, width, height);
        graphics.setColor(1.0F, 1.0F, 1.0F, 1.0F);
        RenderSystem.depthMask(true);
        RenderSystem.defaultBlendFunc();
        RenderSystem.enableDepthTest();
    }

    /** Um retângulo de tela cheia com a mistura que estiver ligada. */
    private static void tint(GuiGraphics graphics, int width, int height, int red, int green, int blue) {
        Matrix4f pose = graphics.pose().last().pose();
        RenderSystem.setShader(GameRenderer::getPositionColorShader);
        BufferBuilder quad = Tesselator.getInstance().getBuilder();
        quad.begin(VertexFormat.Mode.QUADS, DefaultVertexFormat.POSITION_COLOR);
        quad.vertex(pose, 0, height, 0).color(red, green, blue, 255).endVertex();
        quad.vertex(pose, width, height, 0).color(red, green, blue, 255).endVertex();
        quad.vertex(pose, width, 0, 0).color(red, green, blue, 255).endVertex();
        quad.vertex(pose, 0, 0, 0).color(red, green, blue, 255).endVertex();
        BufferUploader.drawWithShader(quad.end());
    }
}
