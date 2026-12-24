package dev.madebyfelipe.iceagesurvival.client.terminal;

import dev.madebyfelipe.iceagesurvival.biotech.Biotech;
import dev.madebyfelipe.iceagesurvival.client.HudShapes;
import dev.madebyfelipe.iceagesurvival.client.TechButton;
import dev.madebyfelipe.iceagesurvival.client.TechStyle;
import dev.madebyfelipe.iceagesurvival.terminal.FallenSurvivor;
import java.util.Locale;
import javax.annotation.Nullable;
import net.minecraft.Util;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.GenericDirtMessageScreen;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.TitleScreen;
import net.minecraft.network.chat.Component;
import net.minecraft.util.Mth;
import net.minecraft.world.item.ItemStack;

/** A tela de quem morreu, no lugar da do Minecraft: a mata escurece, e se lê o que ficou no corpo e para onde se volta. */
public class DownScreen extends Screen {
    private static final int DARKEN_MILLIS = 1400;
    /** Os botões só aparecem depois da queda, para o clique que já vinha não apagar a cena. */
    private static final int BUTTONS_AFTER = 24;

    @Nullable
    private final Component cause;
    private final boolean hardcore;
    private final long openedAt = Util.getMillis();
    private int ticks;
    private TechButton back;
    private TechButton quit;

    public DownScreen(@Nullable Component cause, boolean hardcore) {
        super(Component.translatable("iceagesurvival.fallen.title"));
        this.cause = cause;
        this.hardcore = hardcore;
    }

    @Override
    protected void init() {
        int buttonWidth = Math.min(200, width - 40);
        int x = (width - buttonWidth) / 2;
        int y = height / 2 + 34;
        back = addRenderableWidget(new TechButton(x, y, buttonWidth, 18,
                Component.translatable(hardcore ? "deathScreen.spectate" : "iceagesurvival.fallen.return"), TechStyle.ACCENT, button -> {
                    minecraft.player.respawn();
                    button.active = false;
                }));
        quit = addRenderableWidget(new TechButton(x, y + 23, buttonWidth, 18,
                Component.translatable("deathScreen.titleScreen"), TechStyle.AMBER, button -> leave()));
        updateButtons();
    }

    private void updateButtons() {
        back.visible = quit.visible = ticks >= BUTTONS_AFTER;
    }

    private void leave() {
        if (minecraft.level != null) {
            minecraft.level.disconnect();
        }
        minecraft.clearLevel(new GenericDirtMessageScreen(Component.translatable("menu.savingLevel")));
        minecraft.setScreen(new TitleScreen());
    }

    @Override
    public void tick() {
        ticks++;
        updateButtons();
        if (minecraft.player == null || minecraft.player.isAlive()) {
            minecraft.setScreen(null);
        }
    }

    @Override
    public boolean shouldCloseOnEsc() {
        return false;
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }

    /** O corpo que acabou de cair, para dizer quanto ficou nele. */
    private int left() {
        for (FallenSurvivor body : minecraft.level.getEntitiesOfClass(FallenSurvivor.class,
                minecraft.player.getBoundingBox().inflate(8.0))) {
            if (minecraft.player.getUUID().equals(body.owner())) {
                return body.samples();
            }
        }
        return 0;
    }

    @Override
    public void render(GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {
        float dark = Mth.clamp((Util.getMillis() - openedAt) / (float) DARKEN_MILLIS, 0.0F, 1.0F);
        graphics.fill(0, 0, width, height, HudShapes.fade(0xFF020405, 0.62F * dark));
        graphics.fillGradient(0, 0, width, height / 3, HudShapes.fade(0xFF020405, dark), 0x00020405);
        graphics.fillGradient(0, height * 2 / 3, width, height, 0x00020405, HudShapes.fade(0xFF020405, dark));
        int middle = height / 2 - 34;
        int reach = Math.round((width / 2.0F - 24) * dark);
        HudShapes.quad(graphics, width / 2.0F - reach, middle + 17, 0x00FF3B3B, width / 2.0F - reach, middle + 18, 0x00FF3B3B,
                width / 2.0F, middle + 18, TechStyle.DANGER, width / 2.0F, middle + 17, TechStyle.DANGER);
        HudShapes.quad(graphics, width / 2.0F, middle + 17, TechStyle.DANGER, width / 2.0F, middle + 18, TechStyle.DANGER,
                width / 2.0F + reach, middle + 18, 0x00FF3B3B, width / 2.0F + reach, middle + 17, 0x00FF3B3B);
        if (dark > 0.3F) {
            Component big = TechStyle.titleText(Component.literal(title.getString().toUpperCase(Locale.ROOT)));
            float scale = Math.min(3.0F, (width - 40) / (float) font.width(big));
            graphics.pose().pushPose();
            graphics.pose().translate(width / 2.0F, middle - 8 * scale + 10, 0.0F);
            graphics.pose().scale(scale, scale, 1.0F);
            graphics.drawString(font, big, -font.width(big) / 2, 0, HudShapes.fade(0xFFF4EDE2, Math.min(1.0F, dark * 1.4F - 0.4F)), true);
            graphics.pose().popPose();
        }
        if (dark >= 1.0F) {
            int y = middle + 26;
            if (cause != null) {
                graphics.drawCenteredString(font, cause, width / 2, y, TechStyle.SUBTLE);
            }
            int samples = left();
            if (samples > 0) {
                Component text = Component.translatable("iceagesurvival.fallen.left", samples);
                int x = (width - font.width(text) - 20) / 2;
                graphics.renderItem(new ItemStack(Biotech.BIOLOGICAL_SAMPLE.get()), x, y + 13);
                graphics.drawString(font, text, x + 20, y + 17, 0xFF7CFFB0, true);
            }
        }
        super.render(graphics, mouseX, mouseY, partialTick);
    }
}
