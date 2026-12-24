package dev.madebyfelipe.iceagesurvival.client.hud;

import com.mojang.blaze3d.platform.GlStateManager;
import com.mojang.blaze3d.systems.RenderSystem;
import dev.madebyfelipe.iceagesurvival.biotech.GearEffects;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraftforge.client.gui.overlay.ForgeGui;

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
        boolean on = player != null && GearEffects.seesInTheDark(player)
                && Minecraft.getInstance().options.getCameraType().isFirstPerson();
        power = Mth.clamp(power + (on ? 0.12F : -0.2F), 0.0F, 1.0F);
    }

    static void render(ForgeGui gui, GuiGraphics graphics, float partialTick, int width, int height) {
        float on = Mth.lerp(partialTick, powerBefore, power);
        if (on <= 0.01F) {
            return;
        }
        RenderSystem.enableBlend();
        RenderSystem.disableDepthTest();
        // Multiplica a imagem: sobra o verde.
        RenderSystem.blendFunc(GlStateManager.SourceFactor.DST_COLOR, GlStateManager.DestFactor.ZERO);
        int keep = 255 - (int) (165 * on);
        graphics.fill(0, 0, width, height, 0xFF000000 | keep << 16 | 0xFF00 | keep + (int) (25 * on));
        graphics.flush();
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
        RenderSystem.blendFuncSeparate(GlStateManager.SourceFactor.ZERO, GlStateManager.DestFactor.ONE_MINUS_SRC_COLOR,
                GlStateManager.SourceFactor.ONE, GlStateManager.DestFactor.ZERO);
        graphics.setColor(on, on, on, 1.0F);
        graphics.blit(VIGNETTE, 0, 0, -90, 0.0F, 0.0F, width, height, width, height);
        graphics.setColor(1.0F, 1.0F, 1.0F, 1.0F);
        RenderSystem.defaultBlendFunc();
        RenderSystem.enableDepthTest();
    }
}
