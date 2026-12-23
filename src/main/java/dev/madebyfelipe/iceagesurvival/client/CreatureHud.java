package dev.madebyfelipe.iceagesurvival.client;

import dev.madebyfelipe.iceagesurvival.entity.PrehistoricCreature;
import java.util.List;
import java.util.Locale;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;
import net.minecraft.util.FormattedCharSequence;
import net.minecraft.world.entity.LivingEntity;
import net.minecraftforge.client.gui.overlay.ForgeGui;

/**
 * Painel no topo central da tela sobre a criatura sob a mira: nome, nível, vida, postura e andamento da captura; nas do jogador, também as ordens. No visual do {@link TechStyle}; a barra de cor à esquerda diz de quem ela é.
 */
public final class CreatureHud {
    /** Distância do topo da tela; abaixo da barra de vida de chefes do vanilla. */
    private static final int TOP_MARGIN = 6;
    private static final int WIDTH = 164;
    private static final int PADDING = 5;
    private static final int HEALTH_HEIGHT = 6;
    private static final int THIN_HEIGHT = 3;
    private static final int GAP = 3;
    /** Escala e altura da linha dos textos secundários. */
    private static final float SMALL = 0.75F;
    private static final int SMALL_LINE = 8;

    private static final int BORDER_OWN = TechStyle.ACCENT;
    private static final int BORDER_OTHER = 0xFFD08A3C;
    private static final int BORDER_WILD = 0xFF8A9199;
    private static final int TEXT = 0xFFFFFFFF;
    private static final int SUBTLE = 0xFFA0A8B0;
    private static final int LEVEL = 0xFFFFC857;
    private static final int HEALTH = 0xFFD04848;
    private static final int POSTURE = 0xFF9B59D0;
    private static final int TAMING = 0xFF5FB36B;
    private static final int WARNING = 0xFFFFB347;
    private static final int WARNING_DIM = 0xFFC9822E;
    private static final int MALE = 0xFF5BA8FF;
    private static final int FEMALE = 0xFFFF7BC4;
    private static final int FLIGHT = 0xFF6FC3E8;

    private CreatureHud() {
    }

    public static void render(ForgeGui gui, GuiGraphics graphics, float partialTick, int screenWidth, int screenHeight) {
        Minecraft minecraft = Minecraft.getInstance();
        if (minecraft.options.hideGui || minecraft.screen != null || minecraft.player == null
                || !(CommandInput.aimedEntity() instanceof PrehistoricCreature creature)) {
            return;
        }
        Font font = minecraft.font;
        boolean own = creature.canCommand(minecraft.player);
        boolean down = creature.isUnconscious() && !creature.isTame();
        boolean showPosture = creature.torporFraction() > 0;
        List<FormattedCharSequence> hint = down
                ? font.split(Component.translatable(creature.nets() == 0 ? "iceagesurvival.hud.throw_net"
                        : "iceagesurvival.hud.hold_cable"), Math.round((WIDTH - PADDING * 2) / SMALL))
                : List.of();

        int height = PADDING + font.lineHeight + GAP + HEALTH_HEIGHT + GAP + SMALL_LINE + PADDING - 2;
        if (showPosture) {
            height += THIN_HEIGHT + 2;
        }
        if (creature.nets() > 0) {
            height += HEALTH_HEIGHT + GAP;
        }
        height += hint.size() * SMALL_LINE;
        if (own) {
            height += SMALL_LINE;
        }

        int left = (screenWidth - WIDTH) / 2;
        int top = TOP_MARGIN;
        int accent = own ? BORDER_OWN : creature.isTame() ? BORDER_OTHER : down ? POSTURE : BORDER_WILD;
        TechStyle.hudFrame(graphics, left, top, left + WIDTH, top + height, accent);
        // Cantoneiras de mira em volta do painel da criatura selvagem: ela é um alvo.
        if (!creature.isTame()) {
            TechStyle.corners(graphics, left - 3, top - 3, left + WIDTH + 3, top + height + 3, 5);
        }

        int x = left + PADDING + 2;
        int right = left + WIDTH - PADDING;
        int y = top + PADDING;

        Component level = Component.translatable("iceagesurvival.hud.level", creature.creatureLevel());
        String sex = PrehistoricCreature.sexSymbol(creature.isFemale());
        HudShapes.diamond(graphics, x + 3.0F, y + 3.5F, 3.0F, accent);
        int nameX = x + 10;
        int room = right - nameX - font.width(level) - font.width(" " + sex) - 6;
        Component name = TechStyle.titleText(creature.getName());
        float scale = Math.min(1.0F, room / (float) Math.max(1, font.width(name)));
        graphics.pose().pushPose();
        graphics.pose().translate(nameX, y + (1.0F - scale) * 4.0F, 0.0F);
        graphics.pose().scale(scale, scale, 1.0F);
        graphics.drawString(font, name, 0, 0, TEXT);
        graphics.pose().popPose();
        graphics.drawString(font, sex, nameX + Math.round(font.width(name) * scale) + 4, y,
                creature.isFemale() ? FEMALE : MALE);
        graphics.drawString(font, level, right - font.width(level), y, LEVEL);
        y += font.lineHeight + GAP;

        TechStyle.bar(graphics, x, y, right - x, HEALTH_HEIGHT, creature.getHealth() / creature.getMaxHealth(), HEALTH);
        y += HEALTH_HEIGHT + 1;
        if (showPosture) {
            y += 1;
            TechStyle.bar(graphics, x, y, right - x, THIN_HEIGHT, creature.torporFraction(),
                    down && !TechStyle.blink() ? HudShapes.fade(POSTURE, 0.6F) : POSTURE);
            y += THIN_HEIGHT;
        }
        y += GAP;

        String health = String.format(Locale.ROOT, "%.0f / %.0f", creature.getHealth(), creature.getMaxHealth());
        small(graphics, font, relation(creature, own), x, y, SUBTLE);
        Component side = showPosture ? Component.translatable("iceagesurvival.hud.torpor", percent(creature.torporFraction()))
                : creature.isSaddled() ? Component.translatable("iceagesurvival.hud.saddled").append("  " + health)
                : Component.literal(health);
        small(graphics, font, side, right - Math.round(font.width(side) * SMALL), y, showPosture ? 0xFFC79BEA : TEXT);
        y += SMALL_LINE;

        if (creature.nets() > 0) {
            y += 1;
            labeledBar(graphics, font, x, y, right - x, creature.tamingProgress(), TAMING,
                    Component.translatable("iceagesurvival.hud.capturing", percent(creature.tamingProgress())));
            y += HEALTH_HEIGHT + GAP - 1;
        }
        // Caída sem rede, ela vai se levantar: o aviso pisca devagar, sem ficar ilegível.
        for (FormattedCharSequence line : hint) {
            graphics.pose().pushPose();
            graphics.pose().translate(x, y, 0.0F);
            graphics.pose().scale(SMALL, SMALL, 1.0F);
            graphics.drawString(font, line, 0, 0, TechStyle.blink() ? WARNING : WARNING_DIM);
            graphics.pose().popPose();
            y += SMALL_LINE;
        }
        if (own) {
            Component orders = Component.translatable("iceagesurvival.hud.orders",
                    CreatureStatusScreen.movementName(creature.movement()),
                    CreatureStatusScreen.stanceName(creature.stance()));
            small(graphics, font, orders, x, y, TEXT);
            // A dica da tecla só quando cabe ao lado das ordens.
            Component key = Component.translatable("iceagesurvival.hud.status_hint", CommandInput.statusKeyName());
            if ((font.width(orders) + 6 + font.width(key)) * SMALL <= right - x) {
                small(graphics, font, key, right - Math.round(font.width(key) * SMALL), y, SUBTLE);
            }
        }
    }

    private static void small(GuiGraphics graphics, Font font, Component text, int x, int y, int color) {
        graphics.pose().pushPose();
        graphics.pose().translate(x, y, 0.0F);
        graphics.pose().scale(SMALL, SMALL, 1.0F);
        graphics.drawString(font, text, 0, 0, color, true);
        graphics.pose().popPose();
    }

    /**
     * Fôlego de voo da montaria voadora, acima da barra de experiência, enquanto o jogador monta. Esgotada, pisca:
     * não sobe mais, só plana.
     */
    public static void renderFlightStamina(ForgeGui gui, GuiGraphics graphics, float partialTick, int screenWidth,
                                           int screenHeight) {
        Minecraft minecraft = Minecraft.getInstance();
        if (minecraft.options.hideGui || minecraft.player == null
                || !(minecraft.player.getVehicle() instanceof PrehistoricCreature mount)
                || !mount.isFlightMount() || mount.maxFlightStamina() <= 0) {
            return;
        }
        int width = 182;
        int x = (screenWidth - width) / 2;
        int y = screenHeight - 32 - 3 - 8;
        float fraction = mount.flightStaminaFraction();
        boolean blink = mount.isFlightExhausted() && (minecraft.level.getGameTime() / 6) % 2 == 0;
        TechStyle.bar(graphics, x, y, width, 4, fraction, blink ? WARNING_DIM : FLIGHT);
        Component label = Component.translatable("iceagesurvival.hud.flight_stamina", percent(fraction));
        graphics.drawString(minecraft.font, label, (screenWidth - minecraft.font.width(label)) / 2, y - 10,
                mount.isFlightExhausted() ? WARNING : TEXT);
    }

    private static Component relation(PrehistoricCreature creature, boolean own) {
        if (own) {
            return Component.translatable("iceagesurvival.hud.yours");
        }
        if (!creature.isTame()) {
            if (creature.isUnconscious()) {
                return Component.translatable("iceagesurvival.hud.unconscious");
            }
            // O humor do bicho selvagem: o termômetro de estresse dele.
            return Component.translatable("iceagesurvival.hud.wild_mood", Component.translatable(
                    "iceagesurvival.mood." + creature.mood().name().toLowerCase(java.util.Locale.ROOT)));
        }
        LivingEntity owner = creature.getOwner();
        return owner != null
                ? Component.translatable("iceagesurvival.hud.owned_by", owner.getName())
                : Component.translatable("iceagesurvival.hud.tamed");
    }

    private static void labeledBar(GuiGraphics graphics, Font font, int x, int y, int width, float fraction, int color,
                                   Component label) {
        TechStyle.bar(graphics, x, y, width, HEALTH_HEIGHT, fraction, color);
        small(graphics, font, label, x + (width - Math.round(font.width(label) * SMALL)) / 2, y, TEXT);
    }

    private static int percent(float fraction) {
        return Math.round(fraction * 100);
    }
}
