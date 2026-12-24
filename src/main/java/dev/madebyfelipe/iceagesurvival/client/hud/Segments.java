package dev.madebyfelipe.iceagesurvival.client.hud;

import dev.madebyfelipe.iceagesurvival.client.HudShapes;
import net.minecraft.client.gui.GuiGraphics;

/** Algarismos de mostrador, de sete segmentos: a munição das armas e as contas do terminal. */
public final class Segments {
    /** Largura e altura do algarismo e largura do traço, em pontos de interface na escala 1. */
    public static final int WIDTH = 7;
    public static final int HEIGHT = 12;
    private static final int GAP = 2;
    /** Bits: a (cima), b, c (direita), d (baixo), e, f (esquerda), g (meio). */
    private static final int[] SHAPES = {0x3F, 0x06, 0x5B, 0x4F, 0x66, 0x6D, 0x7D, 0x07, 0x7F, 0x6F};

    private Segments() {
    }

    public static float width(String digits, float scale) {
        return digits.isEmpty() ? 0.0F : (digits.length() * (WIDTH + GAP) - GAP) * scale;
    }

    /** Desenha a partir de (x, y), canto de cima à esquerda; os segmentos apagados ficam como um fantasma. */
    public static void draw(GuiGraphics graphics, String digits, float x, float y, float scale, int color) {
        graphics.pose().pushPose();
        graphics.pose().translate(x, y, 0.0F);
        // Metade do ponto de interface por unidade: o traço de 3 fica fino e os vãos aparecem.
        graphics.pose().scale(scale * 0.5F, scale * 0.5F, 1.0F);
        int ghost = HudShapes.fade(color, 0.10F);
        for (int i = 0; i < digits.length(); i++) {
            int digit = digits.charAt(i) - '0';
            int shape = digit >= 0 && digit <= 9 ? SHAPES[digit] : 0x40;
            int left = i * (WIDTH + GAP) * 2;
            int right = left + WIDTH * 2;
            int bottom = HEIGHT * 2;
            int middle = HEIGHT;
            segment(graphics, left + 1, 0, right - 1, 3, shape, 0, color, ghost);
            segment(graphics, right - 3, 1, right, middle - 1, shape, 1, color, ghost);
            segment(graphics, right - 3, middle + 1, right, bottom - 1, shape, 2, color, ghost);
            segment(graphics, left + 1, bottom - 3, right - 1, bottom, shape, 3, color, ghost);
            segment(graphics, left, middle + 1, left + 3, bottom - 1, shape, 4, color, ghost);
            segment(graphics, left, 1, left + 3, middle - 1, shape, 5, color, ghost);
            segment(graphics, left + 1, middle - 1, right - 1, middle + 2, shape, 6, color, ghost);
        }
        graphics.pose().popPose();
    }

    private static void segment(GuiGraphics graphics, int x0, int y0, int x1, int y1, int shape, int bit, int color,
                                int ghost) {
        graphics.fill(x0, y0, x1, y1, (shape >> bit & 1) == 1 ? color : ghost);
    }
}
