package dev.madebyfelipe.iceagesurvival.client.skin;

import com.mojang.blaze3d.platform.NativeImage;

/**
 * Repinta as telas do Minecraft com o equipamento de campo: o cinza claro vira aço azul-petróleo, os espaços viram
 * poços escuros de borda ciano, os botões viram placas de metal. Trabalha sobre a imagem original do jogo de quem
 * joga; nenhuma textura da Mojang acompanha o mod.
 */
final class SkinPainter {
    /** Cinza original (0 a 255) e a cor que toma o lugar dele. Entre dois pontos, mistura. */
    private static final int[][] TONES = {
            {0, 0x050A0D}, {55, 0x1B4650}, {85, 0x101A20}, {139, 0x08141A}, {160, 0x1A2A32}, {198, 0x22343D},
            {225, 0x3A515C}, {255, 0x5E7682}};
    private static final int PANEL_GRAY = 198;
    private static final int GRID = 0x284049;

    private static final int METAL_LIGHT = 0xB4C6D1;
    private static final int METAL = 0x5C6F7B;
    private static final int METAL_DARK = 0x2A3740;
    private static final int SHADOW = 0x080D11;
    private static final int AMBER = 0xFFB21E;

    private SkinPainter() {
    }

    /** O cinza vira aço; o que tem cor (frutas, setas vermelhas, poções) fica como é. */
    static void steel(NativeImage image, boolean grid) {
        int scale = Math.max(1, image.getWidth() / 256);
        for (int y = 0; y < image.getHeight(); y++) {
            for (int x = 0; x < image.getWidth(); x++) {
                int abgr = image.getPixelRGBA(x, y);
                int alpha = abgr >>> 24;
                if (alpha == 0) {
                    continue;
                }
                int r = abgr & 0xFF;
                int g = abgr >> 8 & 0xFF;
                int b = abgr >> 16 & 0xFF;
                int high = Math.max(r, Math.max(g, b));
                int low = Math.min(r, Math.min(g, b));
                if (high - low > 14) {
                    continue;
                }
                int gray = (r + g + b) / 3;
                int color = tone(gray);
                if (grid && gray == PANEL_GRAY && (x / scale % 8 == 0 || y / scale % 8 == 0)) {
                    color = GRID;
                }
                put(image, x, y, alpha, color);
            }
        }
    }

    private static int tone(int gray) {
        for (int i = 1; i < TONES.length; i++) {
            if (gray <= TONES[i][0]) {
                float t = (gray - TONES[i - 1][0]) / (float) (TONES[i][0] - TONES[i - 1][0]);
                return mix(TONES[i - 1][1], TONES[i][1], t);
            }
        }
        return TONES[TONES.length - 1][1];
    }

    /** A barra de itens, a mão secundária e os três estados do botão, desenhados do zero por cima do original. */
    static void widgets(NativeImage image) {
        int scale = Math.max(1, image.getWidth() / 256);
        Brush brush = new Brush(image, scale);
        brush.clear(0, 0, 182, 22);
        for (int slot = 0; slot < 9; slot++) {
            cell(brush, 1 + slot * 20, 1);
        }
        // A seleção: cantoneiras âmbar.
        brush.clear(0, 22, 24, 24);
        for (int corner = 0; corner < 4; corner++) {
            int x = corner % 2 == 0 ? 1 : 22;
            int y = corner < 2 ? 23 : 44;
            int dx = corner % 2 == 0 ? 1 : -1;
            int dy = corner < 2 ? 1 : -1;
            for (int i = 0; i < 7; i++) {
                brush.set(x + dx * i, y, 255, AMBER);
                brush.set(x, y + dy * i, 255, AMBER);
                brush.set(x + dx * i, y + dy, i < 6 ? 150 : 90, 0x7A4E06);
                brush.set(x + dx, y + dy * i, i < 6 ? 150 : 90, 0x7A4E06);
            }
        }
        brush.clear(24, 22, 58, 24);
        cell(brush, 25, 24);
        cell(brush, 61, 24);
        plate(brush, 46, METAL_DARK, 0x232B30, 0x1A2024, 0);
        plate(brush, 66, METAL, 0x1C2D35, 0x122027, 0x38C6D9);
        plate(brush, 86, METAL_LIGHT, 0x2F4650, 0x1C2F38, AMBER);
    }

    /** O controle deslizante: trilho e cursor, parado e apontado. */
    static void slider(NativeImage image) {
        Brush brush = new Brush(image, Math.max(1, image.getWidth() / 256));
        brush.clear(0, 0, 200, 80);
        plate(brush, 0, METAL_DARK, 0x0B171D, 0x10202A, 0);
        plate(brush, 20, METAL, 0x0B171D, 0x10202A, 0);
        plate(brush, 40, METAL, 0x3D535E, 0x263A44, 0);
        plate(brush, 60, METAL_LIGHT, 0xD8921A, 0x9A6410, 0);
    }

    /** O fundo dos menus: chapa de piso antiderrapante. O jogo escurece esta imagem a um quarto. */
    static void treadPlate(NativeImage image) {
        Brush brush = new Brush(image, Math.max(1, image.getWidth() / 16));
        for (int y = 0; y < 16; y++) {
            for (int x = 0; x < 16; x++) {
                int noise = (x * 7 + y * 13 + x * y) % 5;
                brush.set(x, y, 255, mix(0x33474F, 0x3B525C, noise / 4.0F));
            }
        }
        for (int i = 0; i < 6; i++) {
            brush.set(1 + i, 6 - i, 255, 0x5E7884);
            brush.set(2 + i, 6 - i, 255, 0x223138);
            brush.set(9 + i, 9 + i, 255, 0x5E7884);
            brush.set(9 + i, 10 + i, 255, 0x223138);
        }
    }

    /** Um espaço da barra de itens, de 20 × 20. */
    private static void cell(Brush brush, int left, int top) {
        for (int y = 0; y < 20; y++) {
            for (int x = 0; x < 20; x++) {
                boolean edge = x == 0 || y == 0 || x == 19 || y == 19;
                boolean corner = (x < 1 || x > 18) && (y < 1 || y > 18);
                if (corner) {
                    continue;
                }
                if (edge) {
                    brush.set(left + x, top + y, 190, y == 0 || x == 0 ? 0x3A5862 : 0x14242B);
                } else {
                    brush.set(left + x, top + y, 150, mix(0x0C171C, 0x14252C, y / 19.0F));
                }
            }
        }
    }

    /** Uma placa de botão de 200 × 20 com bisel e cantos cortados; {@code lamp} acende um fio nas pontas. */
    private static void plate(Brush brush, int top, int rim, int upper, int lower, int lamp) {
        for (int y = 0; y < 20; y++) {
            for (int x = 0; x < 200; x++) {
                int side = Math.min(x, 199 - x);
                int cut = Math.min(y, 19 - y);
                if (side + cut < 2) {
                    brush.set(x, top + y, 0, 0);
                } else if (side + cut == 2 || side == 0 || cut == 0) {
                    brush.set(x, top + y, 255, SHADOW);
                } else if (side + cut == 3 || side == 1 || cut == 1) {
                    boolean lit = y == 1 || x == 1;
                    brush.set(x, top + y, 255, lit ? rim : mix(rim, 0, 0.55F));
                } else if (lamp != 0 && side == 3 && y > 4 && y < 15) {
                    brush.set(x, top + y, 255, lamp);
                } else {
                    brush.set(x, top + y, 255, mix(upper, lower, y / 19.0F));
                }
            }
        }
    }

    private static int mix(int from, int to, float t) {
        int r = Math.round((from >> 16 & 0xFF) + ((to >> 16 & 0xFF) - (from >> 16 & 0xFF)) * t);
        int g = Math.round((from >> 8 & 0xFF) + ((to >> 8 & 0xFF) - (from >> 8 & 0xFF)) * t);
        int b = Math.round((from & 0xFF) + ((to & 0xFF) - (from & 0xFF)) * t);
        return r << 16 | g << 8 | b;
    }

    private static void put(NativeImage image, int x, int y, int alpha, int rgb) {
        image.setPixelRGBA(x, y, alpha << 24 | (rgb & 0xFF) << 16 | rgb & 0xFF00 | rgb >> 16 & 0xFF);
    }

    /** Pinta em coordenadas da textura de 256 pontos, também quando a original vem em resolução maior. */
    private record Brush(NativeImage image, int scale) {
        void set(int x, int y, int alpha, int rgb) {
            for (int dy = 0; dy < scale; dy++) {
                for (int dx = 0; dx < scale; dx++) {
                    put(image, x * scale + dx, y * scale + dy, alpha, rgb);
                }
            }
        }

        void clear(int x, int y, int width, int height) {
            for (int dy = 0; dy < height; dy++) {
                for (int dx = 0; dx < width; dx++) {
                    set(x + dx, y + dy, 0, 0);
                }
            }
        }
    }
}
