package dev.madebyfelipe.iceagesurvival.client.hud;

import dev.madebyfelipe.iceagesurvival.client.HudShapes;
import dev.madebyfelipe.iceagesurvival.client.TechStyle;
import dev.madebyfelipe.iceagesurvival.client.firearm.FirearmsClient;
import dev.madebyfelipe.iceagesurvival.item.CaptureNetItem;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.network.chat.Component;
import net.minecraft.util.Mth;
import net.minecraft.world.item.ItemStack;
import net.minecraftforge.client.gui.overlay.ForgeGui;

/** A arma na mão, no canto de baixo à direita: nome, pente em número grande, reserva e um traço por cartucho. */
final class WeaponPanel {
    private static final int LOW = 0xFFF2B036;
    private static final int EMPTY = 0xFFFF3B3B;
    /** Acima disto um traço por cartucho não cabe: vira barra. */
    private static final int MAX_TICKS = 32;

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
        Font font = minecraft.font;
        int right = width - FieldHud.MARGIN;
        int left = right - FieldHud.WIDTH;
        int top = height - FieldHud.MARGIN - FieldHud.HEIGHT
                - (width / 2 + 91 + 29 > left ? 24 : 0);
        TechStyle.hudFrame(graphics, left, top, right, top + FieldHud.HEIGHT, TechStyle.ACCENT);
        FieldHud.small(graphics, font, TechStyle.titleText(stack.getHoverName()), left + 7, top + 4,
                FieldHud.WIDTH - 14, TechStyle.TEXT);
        graphics.pose().pushPose();
        graphics.pose().translate(left + 6, top + 12, 0);
        graphics.pose().scale(1.25F, 1.25F, 1.0F);
        graphics.renderItem(stack, 0, 0);
        graphics.pose().popPose();

        if (ammo == null) {
            number(graphics, font, Integer.toString(player.getInventory().countItem(stack.getItem())), "", right - 6,
                    top + 13, TechStyle.TEXT);
            return;
        }
        boolean reloading = ammo.reloading() >= 0.0;
        int color = ammo.rounds() == 0 ? EMPTY : ammo.rounds() * 4 <= ammo.magazine() ? LOW : TechStyle.TEXT;
        if (ammo.rounds() == 0 && !reloading && !TechStyle.blink()) {
            color = HudShapes.fade(color, 0.45F);
        }
        String reserve = ammo.reserve() < 0 ? "∞" : Integer.toString(ammo.reserve());
        if (reloading) {
            Component text = TechStyle.titleText(Component.translatable("hud.iceagesurvival.firearm.reloading"));
            FieldHud.small(graphics, font, text, left + 32, top + 17, FieldHud.WIDTH - 38, TechStyle.AMBER);
        } else {
            number(graphics, font, Integer.toString(ammo.rounds()), "/" + reserve, right - 6, top + 13, color);
        }
        magazine(graphics, left + 7, top + FieldHud.HEIGHT - 6, FieldHud.WIDTH - 14, ammo, color, reloading);
    }

    /** Número a 175%, encostado à direita, com o complemento pequeno depois dele. */
    private static void number(GuiGraphics graphics, Font font, String big, String rest, int right, int y, int color) {
        int restWidth = font.width(rest);
        if (restWidth > 0) {
            graphics.drawString(font, rest, right - restWidth, y + 6, TechStyle.SUBTLE, true);
        }
        float scale = 1.75F;
        graphics.pose().pushPose();
        graphics.pose().translate(right - restWidth - 2 - font.width(big) * scale, y, 0);
        graphics.pose().scale(scale, scale, 1.0F);
        graphics.drawString(font, big, 0, 0, color, true);
        graphics.pose().popPose();
    }

    private static void magazine(GuiGraphics graphics, int x, int y, int width, FirearmsClient.Ammo ammo, int color,
                                 boolean reloading) {
        double filled = reloading ? ammo.reloading() * ammo.magazine() : ammo.rounds();
        int tone = reloading ? TechStyle.AMBER : color;
        if (ammo.magazine() > MAX_TICKS) {
            TechStyle.bar(graphics, x, y, width, 3, (float) (filled / ammo.magazine()), tone);
            return;
        }
        for (int round = 0; round < ammo.magazine(); round++) {
            int from = x + Mth.floor((double) width * round / ammo.magazine());
            int to = x + Mth.floor((double) width * (round + 1) / ammo.magazine()) - 1;
            graphics.fill(from, y, Math.max(from + 1, to), y + 3, round < filled ? tone : TechStyle.TRACK);
        }
    }
}
