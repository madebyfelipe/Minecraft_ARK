package dev.madebyfelipe.iceagesurvival.client.hud;

import dev.madebyfelipe.iceagesurvival.client.CommandInput;
import dev.madebyfelipe.iceagesurvival.client.HudShapes;
import dev.madebyfelipe.iceagesurvival.client.TechStyle;
import dev.madebyfelipe.iceagesurvival.core.taming.CaptureHold;
import dev.madebyfelipe.iceagesurvival.entity.PrehistoricCreature;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraftforge.client.gui.overlay.ForgeGui;

/** O cabo em volta da mira: o andamento da captura e as redes já presas na criatura mirada. */
final class CaptureRing {
    private CaptureRing() {
    }

    static void render(ForgeGui gui, GuiGraphics graphics, float partialTick, int width, int height) {
        Minecraft minecraft = Minecraft.getInstance();
        if (minecraft.options.hideGui || minecraft.screen != null
                || !(CommandInput.aimedEntity() instanceof PrehistoricCreature creature)
                || creature.isTame() || !creature.isUnconscious() || creature.nets() == 0) {
            return;
        }
        float x = width / 2.0F;
        float y = height / 2.0F;
        float progress = creature.tamingProgress();
        boolean pulling = minecraft.options.keyUse.isDown();
        int color = HudShapes.lerpColor(TechStyle.AMBER, 0xFF54E38E, progress);
        HudShapes.ring(graphics, x, y, 13.0F, 18.0F, 0xA0061218);
        HudShapes.arc(graphics, x, y, 14.0F, pulling ? 17.5F : 16.5F, 0.0F, 360.0F * progress, color, color);
        for (int net = 0; net < CaptureHold.MAX_NETS; net++) {
            float at = 180.0F + (net - (CaptureHold.MAX_NETS - 1) / 2.0F) * -24.0F;
            HudShapes.diamond(graphics, HudShapes.pointX(x, 24.0F, at), HudShapes.pointY(y, 24.0F, at), 3.0F,
                    net < creature.nets() ? TechStyle.AMBER : 0xA0061218);
        }
    }
}
