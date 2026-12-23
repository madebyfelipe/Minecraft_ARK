package dev.madebyfelipe.iceagesurvival.client.hud;

import dev.madebyfelipe.iceagesurvival.client.HudShapes;
import dev.madebyfelipe.iceagesurvival.client.TechStyle;
import dev.madebyfelipe.iceagesurvival.client.firearm.FirearmsClient;
import dev.madebyfelipe.iceagesurvival.item.CaptureNetItem;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.world.item.ItemStack;
import net.minecraftforge.client.gui.overlay.ForgeGui;

/**
 * A arma na mão, no canto de baixo à esquerda, como em Dino Crisis 2: a silhueta em verde de fósforo e o contador do
 * pente em algarismos de mostrador; a reserva, menor, ao lado. Recarregando, um fio enche por baixo.
 */
final class WeaponPanel {
    private static final int WIDTH = 82;
    private static final int HEIGHT = 25;
    private static final int MARGIN = 8;
    private static final int DIGITS = 0xFFDCE6DE;
    private static final int LOW = 0xFFF2B036;
    private static final int EMPTY = 0xFFFF3B3B;
    private static final int RESERVE = 0xFF86968A;

    private WeaponPanel() {
    }

    static void render(ForgeGui gui, GuiGraphics graphics, float partialTick, int width, int height) {
        Minecraft minecraft = Minecraft.getInstance();
        LocalPlayer player = minecraft.player;
        if (player == null || minecraft.options.hideGui || player.isSpectator()) {
            return;
        }
        FirearmsClient.Ammo ammo = FirearmsClient.ammo(player, partialTick);
        ItemStack stack = ammo != null ? ammo.stack() : player.getMainHandItem();
        if (ammo == null && !(stack.getItem() instanceof CaptureNetItem)) {
            return;
        }
        int left = MARGIN;
        // Em tela estreita a mão secundária chega até a caixa: ela sobe para cima da barra de itens.
        int top = height - MARGIN - HEIGHT - (width / 2 - 91 - 29 < left + WIDTH ? 24 : 0);
        HudShapes.quad(graphics, left, top, 0xB4101612, left, top + HEIGHT, 0xB4101612,
                left + WIDTH, top + HEIGHT, 0x5A101612, left + WIDTH, top, 0x5A101612);
        graphics.fill(left, top + HEIGHT - 1, left + WIDTH, top + HEIGHT, 0x903C5A44);

        silhouette(graphics, stack, left + 3, top + 1);

        String rounds = Integer.toString(ammo != null ? ammo.rounds() : player.getInventory().countItem(stack.getItem()));
        String reserve = ammo == null || ammo.reserve() < 0 ? "" : Integer.toString(ammo.reserve());
        int color = DIGITS;
        boolean reloading = ammo != null && ammo.reloading() >= 0.0;
        if (ammo != null && ammo.rounds() == 0) {
            color = reloading || TechStyle.blink() ? EMPTY : HudShapes.fade(EMPTY, 0.35F);
        } else if (ammo != null && ammo.rounds() * 4 <= ammo.magazine()) {
            color = LOW;
        }
        float small = 0.55F;
        float right = left + WIDTH - 5;
        float reserveWidth = Segments.width(reserve, small);
        Segments.draw(graphics, reserve, right - reserveWidth, top + 6 + Segments.HEIGHT * (1.0F - small), small, RESERVE);
        float numberRight = right - (reserve.isEmpty() ? 0.0F : Math.max(reserveWidth, 13.0F) + 4.0F);
        Segments.draw(graphics, rounds, numberRight - Segments.width(rounds, 1.0F), top + 6, 1.0F,
                reloading ? HudShapes.fade(color, 0.5F) : color);
        if (reloading) {
            float filled = (float) (WIDTH * Math.min(1.0, ammo.reloading()));
            HudShapes.quad(graphics, left, top + HEIGHT - 1.5F, TechStyle.AMBER, left, top + HEIGHT + 0.5F, TechStyle.AMBER,
                    left + filled, top + HEIGHT + 0.5F, TechStyle.AMBER, left + filled, top + HEIGHT - 1.5F,
                    TechStyle.AMBER);
        }
    }

    /** A arma em verde, um pouco maior que um item de inventário. */
    private static void silhouette(GuiGraphics graphics, ItemStack stack, int x, int y) {
        graphics.flush();
        graphics.pose().pushPose();
        graphics.pose().translate(x, y, 0);
        graphics.pose().scale(1.4F, 1.4F, 1.0F);
        // Acima de 1 clareia: as armas são de metal escuro, e a silhueta precisa ler contra a mata.
        graphics.setColor(1.5F, 3.4F, 1.9F, 0.95F);
        graphics.renderFakeItem(stack, 0, 0);
        graphics.flush();
        graphics.setColor(1.0F, 1.0F, 1.0F, 1.0F);
        graphics.pose().popPose();
    }
}
