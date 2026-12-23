package dev.madebyfelipe.iceagesurvival.client.hud;

import dev.madebyfelipe.iceagesurvival.client.HudShapes;
import dev.madebyfelipe.iceagesurvival.client.TechStyle;
import dev.madebyfelipe.iceagesurvival.client.control.GunInput;
import dev.madebyfelipe.iceagesurvival.core.hud.Vitals;
import dev.madebyfelipe.iceagesurvival.core.hud.Vitals.Condition;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.network.chat.Component;
import net.minecraft.util.Mth;
import net.minecraft.world.effect.MobEffects;

/**
 * A linha de vida no alto à direita, com o degrau no meio, como a de Dino Crisis 2: verde, âmbar e vermelha conforme
 * esvazia. A parte que acabou de se perder fica um instante em vermelho. Por baixo, fina, a fome; e o ar, dentro
 * d'água. Inteiro e calmo, some da tela.
 */
final class Vitality {
    private static final int WIDTH = 124;
    /** Onde a linha sobe: dos 40% aos 54% da largura. */
    private static final float RAMP_FROM = 0.40F;
    private static final float RAMP_TO = 0.54F;
    private static final float RISE = 7.0F;
    private static final float THICKNESS = 5.0F;
    private static final int TOP = 8;
    private static final int RIGHT = 10;
    /** Altura que ocupa no canto: os ícones de efeito do Minecraft descem isto enquanto ela aparece. */
    static final int HEIGHT = 34;

    private static final int FINE = 0xFF35C24A;
    private static final int CAUTION = 0xFFE8A81E;
    private static final int DANGER = 0xFFE0231C;
    private static final int POISON = 0xFFA8C030;
    private static final int WITHER = 0xFF8A7C98;
    private static final int LOST = 0xFFB01810;
    private static final int EXTRA = 0xFFE8D27A;
    private static final int FOOD = 0xFFC98A4A;
    private static final int AIR = 0xFF6FC4E4;
    private static final int EDGE = 0xFFC8D0CC;

    /** Depois de mudar, fica na tela este tempo; em ticks. */
    private static final int LINGER = 80;
    private static final int LOST_DELAY = 12;

    private static float shown;
    private static float shownBefore;
    private static int linger;
    private static float lastHealth = -1.0F;
    private static float trail = 1.0F;
    private static float trailBefore = 1.0F;
    private static int trailDelay;

    private Vitality() {
    }

    static void tick(LocalPlayer player) {
        shownBefore = shown;
        trailBefore = trail;
        if (player == null) {
            shown = 0.0F;
            lastHealth = -1.0F;
            return;
        }
        float health = fraction(player);
        if (player.getHealth() != lastHealth) {
            if (lastHealth >= 0.0F) {
                linger = LINGER;
                if (player.getHealth() < lastHealth) {
                    trailDelay = LOST_DELAY;
                }
            }
            lastHealth = player.getHealth();
        }
        if (trailDelay > 0) {
            trailDelay--;
        } else {
            trail = trail > health ? Math.max(health, trail - 0.025F) : health;
        }
        if (linger > 0) {
            linger--;
        }
        boolean wanted = linger > 0 || health < 0.999F || player.getFoodData().getFoodLevel() <= 12
                || player.getAirSupply() < player.getMaxAirSupply() || player.hasEffect(MobEffects.POISON)
                || player.hasEffect(MobEffects.WITHER) || GunInput.aim(1.0F) > 0.0F;
        shown = Mth.approach(shown, wanted ? 1.0F : 0.0F, wanted ? 0.2F : 0.05F);
    }

    static float shown(float partialTick) {
        return Mth.lerp(partialTick, shownBefore, shown);
    }

    private static float fraction(LocalPlayer player) {
        return player.getMaxHealth() <= 0.0F ? 0.0F : Mth.clamp(player.getHealth() / player.getMaxHealth(), 0.0F, 1.0F);
    }

    static void render(GuiGraphics graphics, Font font, LocalPlayer player, float partialTick, int width) {
        float alpha = shown(partialTick);
        if (alpha < 0.03F) {
            return;
        }
        float left = width - RIGHT - WIDTH;
        float top = TOP;
        float health = fraction(player);
        Condition condition = Vitals.condition(health);
        int color = color(player, condition);
        if (condition == Condition.DANGER && !TechStyle.blink()) {
            color = HudShapes.lerpColor(color, 0xFF3A0806, 0.45F);
        }

        band(graphics, left, top, -0.012F, 1.012F, -2.0F, THICKNESS + 2.0F, fade(0xFF000000, alpha * 0.55F),
                fade(0xFF000000, alpha * 0.55F));
        band(graphics, left, top, 0.0F, 1.0F, 0.0F, THICKNESS, fade(0xFF10140F, alpha * 0.8F),
                fade(0xFF1E241D, alpha * 0.8F));
        float lost = Mth.lerp(partialTick, trailBefore, trail);
        if (lost > health) {
            band(graphics, left, top, health, lost, 0.0F, THICKNESS, fade(LOST, alpha), fade(LOST, alpha * 0.7F));
        }
        if (health > 0.0F) {
            // Cilindro: claro em cima, cheio no meio, escuro embaixo.
            int light = fade(HudShapes.lerpColor(color, 0xFFFFFFFF, 0.45F), alpha);
            int full = fade(color, alpha);
            int dark = fade(HudShapes.lerpColor(color, 0xFF000000, 0.55F), alpha);
            band(graphics, left, top, 0.0F, health, 0.0F, THICKNESS * 0.4F, light, full);
            band(graphics, left, top, 0.0F, health, THICKNESS * 0.4F, THICKNESS, full, dark);
        }
        float extra = Mth.clamp(player.getAbsorptionAmount() / player.getMaxHealth(), 0.0F, 1.0F);
        if (extra > 0.0F) {
            band(graphics, left, top, 0.0F, extra, -2.0F, -0.5F, fade(EXTRA, alpha), fade(EXTRA, alpha));
        }
        // O fio de metal de baixo segue até o fim: é ele que desenha o degrau quando a linha está vazia.
        band(graphics, left, top, 0.0F, 1.0F, THICKNESS + 0.5F, THICKNESS + 1.25F, fade(EDGE, alpha * 0.9F),
                fade(EDGE, alpha * 0.9F));

        label(graphics, font, Component.translatable("iceagesurvival.hud.vitality"), left + WIDTH, top + THICKNESS + 3.0F,
                0.85F, fade(state(player, condition) == null ? 0xFFF0F2EE : color, alpha));

        int food = player.getFoodData().getFoodLevel();
        float lowLine = top + RISE + THICKNESS + 4.0F;
        float lowWidth = WIDTH * RAMP_FROM;
        if (food < 20) {
            boolean starving = food <= 6;
            int tone = starving && !TechStyle.blink() ? HudShapes.fade(FOOD, 0.4F) : FOOD;
            thin(graphics, left, lowLine, lowWidth, food / 20.0F, fade(tone, alpha), alpha);
            if (starving) {
                small(graphics, font, Component.translatable("iceagesurvival.hud.hunger"), left, lowLine + 3.0F,
                        fade(FOOD, alpha));
            }
        }
        if (player.getAirSupply() < player.getMaxAirSupply()) {
            float air = Math.max(0, player.getAirSupply()) / (float) player.getMaxAirSupply();
            int tone = air < 0.3F && !TechStyle.blink() ? HudShapes.fade(AIR, 0.4F) : AIR;
            thin(graphics, left, lowLine + (food < 20 ? 3.0F : 0.0F), lowWidth, air, fade(tone, alpha), alpha);
        }
    }

    /** A faixa entre duas frações da largura, acompanhando o degrau, com as bordas inclinadas nas pontas. */
    private static void band(GuiGraphics graphics, float left, float top, float from, float to, float upper, float lower,
                             int upperColor, int lowerColor) {
        float[] stops = {from, RAMP_FROM, RAMP_TO, to};
        float previous = from;
        for (int i = 1; i < stops.length; i++) {
            float next = Mth.clamp(stops[i], from, to);
            if (next <= previous) {
                continue;
            }
            float x0 = left + previous * WIDTH;
            float x1 = left + next * WIDTH;
            float y0 = top + level(previous);
            float y1 = top + level(next);
            HudShapes.quad(graphics, x0, y0 + upper, upperColor, x0, y0 + lower, lowerColor,
                    x1, y1 + lower, lowerColor, x1, y1 + upper, upperColor);
            previous = next;
        }
    }

    private static float level(float at) {
        return RISE * (1.0F - Mth.clamp((at - RAMP_FROM) / (RAMP_TO - RAMP_FROM), 0.0F, 1.0F));
    }

    private static void thin(GuiGraphics graphics, float x, float y, float width, float fraction, int color,
                             float alpha) {
        int back = fade(0xFF000000, alpha * 0.6F);
        HudShapes.quad(graphics, x - 0.5F, y - 0.5F, back, x - 0.5F, y + 2.0F, back, x + width + 0.5F, y + 2.0F, back,
                x + width + 0.5F, y - 0.5F, back);
        float end = x + width * Mth.clamp(fraction, 0.0F, 1.0F);
        HudShapes.quad(graphics, x, y, color, x, y + 1.5F, color, end, y + 1.5F, color, end, y, color);
    }

    /** Título em itálico encostado à direita em {@code right}. */
    private static void label(GuiGraphics graphics, Font font, Component text, float right, float y, float scale,
                              int color) {
        Component title = TechStyle.titleText(text);
        graphics.pose().pushPose();
        graphics.pose().translate(right - font.width(title) * scale, y, 0.0F);
        graphics.pose().scale(scale, scale, 1.0F);
        graphics.drawString(font, title, 0, 0, color, true);
        graphics.pose().popPose();
    }

    private static void small(GuiGraphics graphics, Font font, Component text, float x, float y, int color) {
        graphics.pose().pushPose();
        graphics.pose().translate(x, y, 0.0F);
        graphics.pose().scale(0.6F, 0.6F, 1.0F);
        graphics.drawString(font, TechStyle.titleText(text), 0, 0, color, true);
        graphics.pose().popPose();
    }

    private static Condition state(LocalPlayer player, Condition condition) {
        return condition == Condition.DANGER || player.hasEffect(MobEffects.POISON) || player.hasEffect(MobEffects.WITHER)
                ? condition : null;
    }

    private static int color(LocalPlayer player, Condition condition) {
        if (player.hasEffect(MobEffects.WITHER)) {
            return WITHER;
        }
        if (player.hasEffect(MobEffects.POISON)) {
            return POISON;
        }
        return switch (condition) {
            case FINE -> FINE;
            case CAUTION -> CAUTION;
            case DANGER, DEAD -> DANGER;
        };
    }

    private static int fade(int color, float alpha) {
        // Abaixo de 4 o Minecraft trata a cor do texto como opaca.
        return Math.max(4, Math.round((color >>> 24) * Mth.clamp(alpha, 0.0F, 1.0F))) << 24 | color & 0xFFFFFF;
    }
}
