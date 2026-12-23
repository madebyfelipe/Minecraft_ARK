package dev.madebyfelipe.iceagesurvival.client.hud;

import dev.madebyfelipe.iceagesurvival.IceAgeSurvival;
import dev.madebyfelipe.iceagesurvival.client.HudShapes;
import dev.madebyfelipe.iceagesurvival.client.TechStyle;
import java.util.ArrayDeque;
import java.util.Deque;
import java.util.HashMap;
import java.util.Locale;
import java.util.Map;
import javax.annotation.Nullable;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;

/**
 * As linhas do alto à esquerda, letra por letra, como num terminal: o nome do lugar ao entrar nele e o que se conseguiu
 * agora. O mesmo lugar não volta antes de alguns minutos, e só conta para quem ficou: atravessar um canto do bioma não.
 */
public final class AreaName {
    private static final int SETTLE_TICKS = 50;
    private static final int REPEAT_TICKS = 20 * 60 * 8;
    private static final int SHOW_TICKS = 100;
    private static final int FADE_TICKS = 20;
    private static final int METAL = 0xC8D0CC;

    /** @param heading o que é, em letra miúda por cima; nulo no nome de lugar */
    private record Line(@Nullable Component heading, Component text) {
    }

    private static final Map<String, Long> SEEN = new HashMap<>();
    private static final Deque<Line> WAITING = new ArrayDeque<>();
    @Nullable
    private static ResourceLocation here;
    private static int settled;
    @Nullable
    private static Line line;
    private static int age;

    private AreaName() {
    }

    static void tick(@Nullable LocalPlayer player) {
        if (player == null) {
            here = null;
            line = null;
            SEEN.clear();
            WAITING.clear();
            return;
        }
        if (line != null && ++age > SHOW_TICKS + FADE_TICKS) {
            line = null;
        }
        if (line == null && !WAITING.isEmpty()) {
            line = WAITING.poll();
            age = 0;
        }
        if (player.tickCount % 5 != 0) {
            return;
        }
        ResourceLocation biome = player.level().getBiome(player.blockPosition()).unwrapKey().map(ResourceKey::location)
                .orElse(null);
        if (biome == null || !biome.equals(here)) {
            here = biome;
            settled = 0;
            return;
        }
        settled += 5;
        if (settled == SETTLE_TICKS && biome.getNamespace().equals(IceAgeSurvival.MODID)) {
            show(player, biome.toString(), Component.translatable(biome.toLanguageKey("biome")));
        }
    }

    /** O nome de um lugar (bioma, ruína, território); {@code id} evita repetir. */
    public static void show(LocalPlayer player, String id, Component title) {
        long now = player.level().getGameTime();
        Long last = SEEN.get(id);
        if (last != null && now - last < REPEAT_TICKS) {
            return;
        }
        SEEN.put(id, now);
        WAITING.add(new Line(null, title));
    }

    /** Algo que se conseguiu, com o que é por cima, em letra miúda. */
    public static void notice(Component heading, Component text) {
        WAITING.add(new Line(heading, text));
    }

    static void render(GuiGraphics graphics, Font font, float partialTick) {
        if (line == null || Minecraft.getInstance().options.renderDebug) {
            return;
        }
        float time = age + partialTick;
        float alpha = Mth.clamp((SHOW_TICKS + FADE_TICKS - time) / FADE_TICKS, 0.0F, 1.0F);
        if (alpha < 0.03F) {
            return;
        }
        String full = line.text().getString().toUpperCase(Locale.ROOT);
        int letters = Math.min(full.length(), (int) time);
        Component text = TechStyle.titleText(Component.literal(full.substring(0, letters)));
        int x = 12;
        int y = line.heading() == null ? 11 : 17;
        int top = y - (line.heading() == null ? 3 : 10);
        int length = Math.round((font.width(TechStyle.titleText(Component.literal(full))) + 14)
                * Mth.clamp(time / 10.0F, 0.0F, 1.0F));
        graphics.fill(x, top, x + 2, y + 11, HudShapes.fade(TechStyle.AMBER, alpha));
        int metal = HudShapes.fade(0xFF000000 | METAL, alpha * 0.8F);
        HudShapes.quad(graphics, x + 2, y + 10, metal, x + 2, y + 11, metal, x + 2 + length, y + 11, METAL,
                x + 2 + length, y + 10, METAL);
        // Abaixo de 4 de opacidade o Minecraft desenha o texto opaco.
        int opacity = Math.max(4, Math.round(255 * alpha)) << 24;
        if (line.heading() != null) {
            graphics.pose().pushPose();
            graphics.pose().translate(x + 7, y - 8, 0.0F);
            graphics.pose().scale(0.65F, 0.65F, 1.0F);
            graphics.drawString(font, TechStyle.titleText(line.heading()), 0, 0, opacity | TechStyle.AMBER & 0xFFFFFF, true);
            graphics.pose().popPose();
        }
        graphics.drawString(font, text, x + 7, y, opacity | 0xF0F2EE, true);
        if (letters < full.length()) {
            int cursor = x + 8 + font.width(text);
            graphics.fill(cursor, y, cursor + 4, y + 7, HudShapes.fade(TechStyle.AMBER, alpha));
        }
    }
}
