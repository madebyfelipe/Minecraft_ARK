package dev.madebyfelipe.iceagesurvival.client;

import dev.madebyfelipe.iceagesurvival.core.temperature.Coldness;
import dev.madebyfelipe.iceagesurvival.network.ColdStatusPayload;
import java.util.Locale;
import javax.annotation.Nullable;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;
import net.minecraft.util.Mth;

/**
 * A temperatura do corpo em °C (37 aquecido, 30 congelado) e uma seta dizendo se está caindo, subindo ou estável. Os
 * dados chegam do servidor uma vez por segundo.
 */
public final class Thermometer {
    /** Queda, em graus, que ainda não vale um aviso na tela. */
    private static final double SILENT_DROP = 0.4;
    private static final int FALLING = 0xFF7FC8FF;
    private static final int RISING = 0xFFFFB066;
    private static final int STABLE = 0xFFA0A8B0;

    @Nullable
    private static ColdStatusPayload status;
    /** Temperatura mostrada, suavizada entre as leituras de segundo em segundo. */
    private static float shown = (float) Coldness.NORMAL_BODY_TEMPERATURE;

    private Thermometer() {
    }

    public static void receive(ColdStatusPayload payload) {
        status = payload;
    }

    /** Ao sair do mundo: a leitura era daquele mundo, e num mundo normal nenhuma outra chega. */
    public static void onLoggingOut(net.minecraftforge.client.event.ClientPlayerNetworkEvent.LoggingOut event) {
        status = null;
    }

    /**
     * Uma linha com a temperatura do corpo e o rumo dela, sobre o monitor vital ({@code client/hud/FieldHud}). Só
     * aparece quando o corpo sai do normal ou está molhado.
     */
    public static void renderReading(GuiGraphics graphics, Font font, int x, int y) {
        if (status == null) {
            return;
        }
        float target = (float) Coldness.bodyTemperature(status.exposure());
        shown = Mth.lerp(0.05F, shown, target);
        if (shown > Coldness.NORMAL_BODY_TEMPERATURE - SILENT_DROP && !status.wet()) {
            return;
        }
        Coldness.Trend trend = Coldness.trend(status.exposure(), status.severity());
        String arrow = switch (trend) {
            case FALLING_FAST -> "▼▼";
            case FALLING -> "▼";
            case RISING -> "▲";
            case RISING_FAST -> "▲▲";
            case STABLE -> "=";
        };
        int color = switch (trend) {
            case FALLING_FAST, FALLING -> FALLING;
            case RISING, RISING_FAST -> RISING;
            case STABLE -> STABLE;
        };
        String line = String.format(Locale.ROOT, "%.1f° %s", shown, arrow);
        graphics.drawString(font, line, x, y, color, true);
        if (status.wet()) {
            graphics.drawString(font, Component.translatable("iceagesurvival.thermometer.wet"),
                    x + font.width(line) + 6, y, FALLING, true);
        }
    }
}
