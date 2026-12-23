package dev.madebyfelipe.iceagesurvival.client.firearm;

import com.mojang.blaze3d.systems.RenderSystem;
import dev.madebyfelipe.iceagesurvival.IceAgeSurvival;
import dev.madebyfelipe.iceagesurvival.client.control.GunInput;
import dev.madebyfelipe.iceagesurvival.client.control.Reticle;
import dev.madebyfelipe.iceagesurvival.core.firearms.Firearm;
import dev.madebyfelipe.iceagesurvival.firearm.FirearmItem;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.player.Player;
import net.minecraftforge.client.gui.overlay.ForgeGui;

/**
 * A luneta do antitanque com o olho nela: o círculo de vidro com o retículo e, embaixo, a distância até onde ela aponta. A
 * imagem é de {@code tools/gen_dc2_weapons.py}.
 */
public final class ScopeOverlay {
    private static final ResourceLocation GLASS = IceAgeSurvival.id("textures/gui/scope.png");
    private static final int TEXTURE = 512;
    /** A arma some e o vidro aparece neste ponto do movimento até o olho. */
    private static final float REACHED = 0.92F;
    private static final int BLACK = 0xFF000000;
    private static final int FIGURES = 0xFFE05A2C;

    private ScopeOverlay() {
    }

    /** Se o jogador está com o olho na luneta. */
    public static boolean active(Player player, float partialTick) {
        return Minecraft.getInstance().options.getCameraType().isFirstPerson()
                && player.isUsingItem() && player.getUseItem().getItem() instanceof FirearmItem item
                && item.gun() == Firearm.ANTI_TANK_RIFLE && GunInput.aim(partialTick) >= REACHED;
    }

    /** Por baixo de todo o resto da tela: a vida e o pente continuam à vista. */
    public static void render(ForgeGui gui, GuiGraphics graphics, float partialTick, int width, int height) {
        LocalPlayer player = Minecraft.getInstance().player;
        if (player == null || !active(player, partialTick)) {
            return;
        }
        double range = Firearm.ANTI_TANK_RIFLE.range();
        double distance = Reticle.aimedDistance(player, range, partialTick);
        int size = height;
        int left = (width - size) / 2;
        graphics.fill(0, 0, left, height, BLACK);
        graphics.fill(left + size, 0, width, height, BLACK);
        RenderSystem.enableBlend();
        graphics.blit(GLASS, left, 0, size, size, 0.0F, 0.0F, TEXTURE, TEXTURE, TEXTURE, TEXTURE);
        Font font = Minecraft.getInstance().font;
        String reading = distance >= range - 0.5 ? "---" : Mth.floor(distance) + " m";
        graphics.drawString(font, reading, width / 2 + size / 9, height / 2 + size / 9, FIGURES, false);
        RenderSystem.disableBlend();
    }
}
