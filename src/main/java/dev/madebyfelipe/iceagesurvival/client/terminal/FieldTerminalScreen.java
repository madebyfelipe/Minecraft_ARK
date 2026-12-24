package dev.madebyfelipe.iceagesurvival.client.terminal;

import com.mojang.blaze3d.platform.Lighting;
import com.mojang.blaze3d.platform.InputConstants;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.math.Axis;
import dev.madebyfelipe.iceagesurvival.IceAgeSurvival;
import dev.madebyfelipe.iceagesurvival.biotech.Biotech;
import dev.madebyfelipe.iceagesurvival.client.HudShapes;
import dev.madebyfelipe.iceagesurvival.client.TechStyle;
import dev.madebyfelipe.iceagesurvival.client.hud.Segments;
import dev.madebyfelipe.iceagesurvival.core.firearms.Firearm;
import dev.madebyfelipe.iceagesurvival.core.terminal.TerminalRules;
import dev.madebyfelipe.iceagesurvival.firearm.FirearmItem;
import dev.madebyfelipe.iceagesurvival.firearm.Firearms;
import dev.madebyfelipe.iceagesurvival.item.ImplantItem;
import dev.madebyfelipe.iceagesurvival.network.FieldTerminalOrderPayload;
import dev.madebyfelipe.iceagesurvival.network.FieldTerminalPayload;
import dev.madebyfelipe.iceagesurvival.network.ModPayloads;
import dev.madebyfelipe.iceagesurvival.registry.ModEffects;
import dev.madebyfelipe.iceagesurvival.terminal.FieldTerminals;
import dev.madebyfelipe.iceagesurvival.terminal.Offer;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import javax.annotation.Nullable;
import net.minecraft.Util;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.inventory.InventoryScreen;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.FormattedCharSequence;
import net.minecraft.util.Mth;
import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import org.joml.Quaternionf;
import org.lwjgl.glfw.GLFW;

/**
 * A tela do terminal de campo, como se a pessoa encostasse o rosto no tubo azul dele: armas, suprimentos, tratamento e a
 * recriação de um animal a partir do implante. O jogo não para enquanto ela está aberta.
 */
public class FieldTerminalScreen extends Screen {
    private enum Tab { WEAPON, SUPPLY, TREAT, REVIVE }

    /** Uma linha da lista: o que é, quanto custa e o pedido que faz. */
    private record Row(ItemStack stack, Component name, int price, FieldTerminalOrderPayload order) {
    }

    /** Uma frase da linha de baixo. */
    private record Line(Component text, int color) {
    }

    private static final ResourceLocation EMBLEM = IceAgeSurvival.id("textures/gui/terminal_emblem.png");
    private static final int DEEP = 0xFF070A3C;
    private static final int BLUE = 0xFF141C8E;
    private static final int EDGE = 0xFF3A56E0;
    private static final int TEXT = 0xFFC9D8FF;
    private static final int FAINT = 0xFF7C92E6;
    private static final int WHITE = 0xFFFFFFFF;
    private static final int YELLOW = 0xFFF2D64E;
    private static final int VIOLET = 0xFF6C2BD0;
    private static final int GREEN = 0xFF7CFFB0;
    private static final int RED = 0xFFFF5A6A;
    private static final int CASING = 8;
    private static final int ROW = 20;
    private static final int BOOT_MILLIS = 260;
    private static final int LINE_TICKS = 70;

    private final FieldTerminalPayload terminal;
    private final Deque<Line> waiting = new ArrayDeque<>();
    private final long openedAt = Util.getMillis();
    private Line line;
    private int lineAge;
    private Tab tab = Tab.WEAPON;
    private int selected;
    private int scroll;
    private int left;
    private int top;
    private int right;
    private int bottom;
    @Nullable
    private LivingEntity model;
    private String modelOf = "";

    public FieldTerminalScreen(FieldTerminalPayload terminal) {
        super(Component.translatable("iceagesurvival.field_terminal.title"));
        this.terminal = terminal;
        line = terminal.linked() ? new Line(key("linked"), GREEN) : new Line(key("known"), TEXT);
        if (terminal.credit() > 0) {
            waiting.add(new Line(key("credit", terminal.credit()), YELLOW));
        }
    }

    public static void open(FieldTerminalPayload terminal) {
        Minecraft.getInstance().setScreen(new FieldTerminalScreen(terminal));
    }

    public static void reply(FieldTerminals.Reply reply) {
        if (Minecraft.getInstance().screen instanceof FieldTerminalScreen screen) {
            screen.say(new Line(reply.text(), reply.done() ? GREEN : RED));
        }
    }

    private static Component key(String name, Object... args) {
        return Component.translatable("iceagesurvival.field_terminal." + name, args);
    }

    private void say(Line next) {
        waiting.clear();
        line = next;
        lineAge = 0;
    }

    @Override
    protected void init() {
        int halfWidth = Math.min(width - 16, 424) / 2;
        int halfHeight = Math.min(height - 12, 238) / 2;
        left = width / 2 - halfWidth + CASING;
        right = width / 2 + halfWidth - CASING;
        top = height / 2 - halfHeight + CASING;
        bottom = height / 2 + halfHeight - CASING;
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }

    @Override
    public void tick() {
        lineAge++;
        if (lineAge > LINE_TICKS && (!waiting.isEmpty() || line.color() != TEXT)) {
            line = waiting.isEmpty() ? new Line(key("known"), TEXT) : waiting.poll();
            lineAge = 0;
        }
        Player player = minecraft.player;
        if (player == null || !player.isAlive()
                || player.distanceToSqr(terminal.base().getCenter()) > 49.0) {
            onClose();
            return;
        }
        selected = Mth.clamp(selected, 0, Math.max(0, rows().size() - 1));
    }

    // ---- O que há em cada aba ----

    private List<Row> rows() {
        List<Row> rows = new ArrayList<>();
        switch (tab) {
            case WEAPON -> offers(rows, Offer.Shelf.WEAPON);
            case SUPPLY -> {
                offers(rows, Offer.Shelf.AMMO);
                offers(rows, Offer.Shelf.FIELD);
            }
            case REVIVE -> {
                for (int slot = 0; slot < minecraft.player.getInventory().getContainerSize(); slot++) {
                    ItemStack implant = minecraft.player.getInventory().getItem(slot);
                    int at = slot;
                    if (implant.getItem() instanceof ImplantItem) {
                        FieldTerminals.revivalPrice(minecraft.level.registryAccess(), implant).ifPresent(price ->
                                rows.add(new Row(implant, Component.literal(ImplantItem.name(implant)), price,
                                        FieldTerminalOrderPayload.revive(terminal.base(), at))));
                    }
                }
            }
            case TREAT -> {
            }
        }
        return rows;
    }

    private void offers(List<Row> rows, Offer.Shelf shelf) {
        for (Map.Entry<ResourceLocation, Offer> entry : Offer.on(minecraft.level.registryAccess(), shelf)) {
            Offer offer = entry.getValue();
            ItemStack stack = offer.stack();
            Component name = offer.count() == 1 ? stack.getHoverName()
                    : Component.literal(offer.count() + "× ").append(stack.getHoverName());
            rows.add(new Row(stack, name, offer.price(), FieldTerminalOrderPayload.buy(terminal.base(), entry.getKey())));
        }
    }

    private int samples() {
        return FieldTerminals.samples(minecraft.player);
    }

    private boolean affords(int price) {
        return minecraft.player.getAbilities().instabuild || samples() >= price;
    }

    // ---- Comandos ----

    private void choose(Tab next) {
        if (tab != next) {
            tab = next;
            selected = 0;
            scroll = 0;
            click();
        }
    }

    private void select(int row) {
        int count = rows().size();
        if (count > 0 && row >= 0 && row < count && row != selected) {
            selected = row;
            scroll = Mth.clamp(scroll, selected - visibleRows() + 1, selected);
            click();
        }
    }

    private void confirm() {
        if (tab == Tab.TREAT) {
            ModPayloads.sendToServer(FieldTerminalOrderPayload.treat(terminal.base()));
            return;
        }
        List<Row> rows = rows();
        if (selected < rows.size()) {
            ModPayloads.sendToServer(rows.get(selected).order());
        }
    }

    private void click() {
        minecraft.getSoundManager().play(SimpleSoundInstance.forUI(FieldTerminals.SELECT.get(), 1.0F, 0.5F));
    }

    @Override
    public boolean keyPressed(int keyCode, int scanCode, int modifiers) {
        InputConstants.Key key = InputConstants.getKey(keyCode, scanCode);
        if (minecraft.options.keyInventory.isActiveAndMatches(key)) {
            onClose();
        } else if (keyCode == GLFW.GLFW_KEY_UP || minecraft.options.keyUp.isActiveAndMatches(key)) {
            select(selected - 1);
        } else if (keyCode == GLFW.GLFW_KEY_DOWN || minecraft.options.keyDown.isActiveAndMatches(key)) {
            select(selected + 1);
        } else if (keyCode == GLFW.GLFW_KEY_LEFT || minecraft.options.keyLeft.isActiveAndMatches(key)) {
            choose(Tab.values()[Math.floorMod(tab.ordinal() - 1, Tab.values().length)]);
        } else if (keyCode == GLFW.GLFW_KEY_RIGHT || keyCode == GLFW.GLFW_KEY_TAB
                || minecraft.options.keyRight.isActiveAndMatches(key)) {
            choose(Tab.values()[(tab.ordinal() + 1) % Tab.values().length]);
        } else if (keyCode == GLFW.GLFW_KEY_ENTER || keyCode == GLFW.GLFW_KEY_KP_ENTER) {
            confirm();
        } else {
            return super.keyPressed(keyCode, scanCode, modifiers);
        }
        return true;
    }

    @Override
    public boolean mouseClicked(double x, double y, int button) {
        if (button != GLFW.GLFW_MOUSE_BUTTON_LEFT) {
            return super.mouseClicked(x, y, button);
        }
        for (Tab each : Tab.values()) {
            if (inside(x, y, tabLeft(each), tabTop(), tabLeft(each) + tabWidth(), tabTop() + 14)) {
                choose(each);
                return true;
            }
        }
        if (inside(x, y, paneLeft(), buttonTop(), right - 8, buttonTop() + 17)) {
            confirm();
            return true;
        }
        int row = rowAt(x, y);
        if (row >= 0) {
            select(row);
            return true;
        }
        return super.mouseClicked(x, y, button);
    }

    @Override
    public boolean mouseScrolled(double x, double y, double amount) {
        scroll = Mth.clamp(scroll - (int) Math.signum(amount), 0, Math.max(0, rows().size() - visibleRows()));
        return true;
    }

    private static boolean inside(double x, double y, int x0, int y0, int x1, int y1) {
        return x >= x0 && x < x1 && y >= y0 && y < y1;
    }

    private int rowAt(double x, double y) {
        if (tab == Tab.TREAT || !inside(x, y, left + 6, bodyTop(), listRight(), bodyTop() + visibleRows() * ROW)) {
            return -1;
        }
        int row = scroll + (int) (y - bodyTop()) / ROW;
        return row < rows().size() ? row : -1;
    }

    // ---- Medidas ----

    private int tabTop() {
        return top + 25;
    }

    private int tabWidth() {
        return (right - left - 16) / Tab.values().length;
    }

    private int tabLeft(Tab each) {
        return left + 8 + each.ordinal() * tabWidth();
    }

    private int bodyTop() {
        return top + 45;
    }

    private int bodyBottom() {
        return bottom - 27;
    }

    private int listRight() {
        return left + (right - left) * 53 / 100;
    }

    private int paneLeft() {
        return listRight() + 8;
    }

    private int buttonTop() {
        return bodyBottom() - 17;
    }

    private int visibleRows() {
        return Math.max(1, (bodyBottom() - bodyTop()) / ROW);
    }

    // ---- Desenho ----

    @Override
    public void render(GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {
        renderBackground(graphics);
        casing(graphics);
        float boot = Mth.clamp((Util.getMillis() - openedAt) / (float) BOOT_MILLIS, 0.0F, 1.0F);
        graphics.fill(left, top, right, bottom, 0xFF02030F);
        if (boot < 1.0F) {
            // O tubo esquentando: um risco branco que se abre.
            int middle = (top + bottom) / 2;
            int half = Math.max(1, Math.round((bottom - top) / 2.0F * boot * boot));
            graphics.fill(left, middle - half, right, middle + half, HudShapes.lerpColor(WHITE, BLUE, boot));
            return;
        }
        tube(graphics);
        header(graphics);
        tabs(graphics, mouseX, mouseY);
        if (tab == Tab.TREAT) {
            treatment(graphics, mouseX, mouseY);
        } else {
            shelf(graphics, mouseX, mouseY);
        }
        footer(graphics, partialTick);
        glass(graphics);
    }

    /** A caixa cinza do aparelho em volta do tubo. */
    private void casing(GuiGraphics graphics) {
        int x0 = left - CASING;
        int y0 = top - CASING;
        int x1 = right + CASING;
        int y1 = bottom + CASING;
        TechStyle.chamfer(graphics, x0 - 1, y0 - 1, x1 + 1, y1 + 1, 7, 0xFF0B0D0E);
        TechStyle.chamfer(graphics, x0, y0, x1, y1, 6, 0xFF6F7676);
        graphics.fill(x0 + 6, y0, x1 - 6, y0 + 1, 0xFFAEB5B4);
        graphics.fill(x0, y0 + 6, x0 + 1, y1 - 6, 0xFF959C9B);
        graphics.fill(x0 + 6, y1 - 1, x1 - 6, y1, 0xFF3D4343);
        graphics.fill(x1 - 1, y0 + 6, x1, y1 - 6, 0xFF4A5050);
        graphics.fill(left - 3, top - 3, right + 3, bottom + 3, 0xFF23282A);
        graphics.fill(left - 3, bottom + 2, right + 3, bottom + 3, 0xFF8A9190);
        for (int[] screw : new int[][] {{x0 + 7, y0 + 2}, {x1 - 10, y0 + 2}, {x0 + 7, y1 - 5}, {x1 - 10, y1 - 5}}) {
            graphics.fill(screw[0], screw[1], screw[0] + 3, screw[1] + 3, 0xFF3A4040);
            graphics.fill(screw[0], screw[1] + 1, screw[0] + 3, screw[1] + 2, 0xFF9AA1A0);
        }
    }

    private void tube(GuiGraphics graphics) {
        int middle = (top + bottom) / 2;
        graphics.fillGradient(left, top, right, middle, DEEP, BLUE);
        graphics.fillGradient(left, middle, right, bottom, BLUE, DEEP);
    }

    /** Por cima de tudo: as linhas de varredura, a faixa clara que desce e a sombra dos cantos do vidro. */
    private void glass(GuiGraphics graphics) {
        graphics.pose().pushPose();
        graphics.pose().translate(0.0F, 0.0F, 400.0F);
        for (int y = top; y < bottom; y += 2) {
            graphics.fill(left, y, right, y + 1, 0x16000010);
        }
        int height = bottom - top;
        int band = top + (int) (Util.getMillis() / 22 % (height + 40)) - 40;
        graphics.fillGradient(left, Math.max(top, band), right, Mth.clamp(band + 40, top, bottom), 0x006F8CFF, 0x0E9FB4FF);
        int shade = 26;
        HudShapes.quad(graphics, left, top, 0x70000008, left, bottom, 0x70000008, left + shade, bottom, 0x00000008,
                left + shade, top, 0x00000008);
        HudShapes.quad(graphics, right - shade, top, 0x00000008, right - shade, bottom, 0x00000008, right, bottom, 0x70000008,
                right, top, 0x70000008);
        graphics.pose().popPose();
    }

    private void header(GuiGraphics graphics) {
        String number = String.format(Locale.ROOT, " %02d", TerminalRules.number(terminal.base().getX(),
                terminal.base().getY(), terminal.base().getZ()));
        graphics.drawString(font, TechStyle.titleText(Component.literal(title.getString() + number)), left + 8, top + 8, YELLOW, true);
        String count = Integer.toString(samples());
        float digits = Segments.width(count, 1.0F);
        Segments.draw(graphics, count, right - 9 - digits, top + 6, 1.0F, GREEN);
        int icon = Math.round(right - 9 - digits) - 19;
        graphics.renderItem(new ItemStack(Biotech.BIOLOGICAL_SAMPLE.get()), icon, top + 4);
        small(graphics, key("samples"), icon - 4 - font.width(upper(key("samples"))) * 0.75F, top + 10, 0.75F, TEXT);
        graphics.fill(left + 8, top + 21, right - 8, top + 22, EDGE);
    }

    private void tabs(GuiGraphics graphics, int mouseX, int mouseY) {
        for (Tab each : Tab.values()) {
            int x0 = tabLeft(each);
            int x1 = x0 + tabWidth() - 2;
            int y0 = tabTop();
            boolean on = each == tab;
            boolean hot = inside(mouseX, mouseY, x0, y0, x1, y0 + 14);
            graphics.fill(x0, y0, x1, y0 + 14, on ? VIOLET : hot ? 0x803A56E0 : 0x401D2AB0);
            if (on) {
                graphics.fill(x0, y0, x1, y0 + 1, 0xFFB98CFF);
            }
            String text = upper(key("tab." + each.name().toLowerCase(Locale.ROOT)));
            float scale = Math.min(1.0F, (x1 - x0 - 6) / (float) font.width(text));
            text(graphics, Component.literal(text), (x0 + x1) / 2.0F - font.width(text) * scale / 2.0F, y0 + 7 - 4 * scale, scale,
                    on ? WHITE : hot ? TEXT : FAINT);
        }
    }

    private void shelf(GuiGraphics graphics, int mouseX, int mouseY) {
        List<Row> rows = rows();
        if (rows.isEmpty()) {
            nothing(graphics);
            return;
        }
        int hover = rowAt(mouseX, mouseY);
        for (int i = 0; i < visibleRows() && scroll + i < rows.size(); i++) {
            int index = scroll + i;
            Row row = rows.get(index);
            int y = bodyTop() + i * ROW;
            boolean on = index == selected;
            int x0 = left + 8;
            int x1 = listRight();
            if (on) {
                HudShapes.quad(graphics, x0, y, 0xD06C2BD0, x0, y + ROW - 2, 0xD06C2BD0, x1, y + ROW - 2, 0x406C2BD0, x1, y, 0x406C2BD0);
                graphics.fill(x0, y, x0 + 2, y + ROW - 2, TechStyle.blink() ? YELLOW : HudShapes.fade(YELLOW, 0.5F));
            } else {
                graphics.fill(x0, y, x1, y + ROW - 2, index == hover ? 0x503A56E0 : 0x281D2AB0);
            }
            graphics.renderItem(row.stack(), x0 + 4, y + 1);
            String price = Integer.toString(row.price());
            float digits = Segments.width(price, 0.75F);
            boolean can = affords(row.price());
            Segments.draw(graphics, price, x1 - 5 - digits, y + 4.5F, 0.75F, can ? GREEN : HudShapes.fade(RED, 0.9F));
            int room = Math.round(x1 - 5 - digits) - 6 - (x0 + 24);
            float scale = Mth.clamp(room / (float) font.width(row.name()), 0.7F, 1.0F);
            String name = font.plainSubstrByWidth(row.name().getString(), Math.round(room / scale));
            text(graphics, Component.literal(name), x0 + 24, y + 9 - 4 * scale, scale, on ? WHITE : can ? TEXT : FAINT);
        }
        if (rows.size() > visibleRows()) {
            int track = visibleRows() * ROW - 2;
            int x = listRight() + 2;
            graphics.fill(x, bodyTop(), x + 2, bodyTop() + track, 0x401D2AB0);
            int from = bodyTop() + track * scroll / rows.size();
            graphics.fill(x, from, x + 2, from + track * visibleRows() / rows.size(), EDGE);
        }
        detail(graphics, rows.get(Math.min(selected, rows.size() - 1)), mouseX, mouseY);
    }

    private void nothing(GuiGraphics graphics) {
        int size = Math.min(72, bodyBottom() - bodyTop() - 44);
        int x = (left + right - size) / 2;
        RenderSystem.enableBlend();
        graphics.setColor(1.0F, 1.0F, 1.0F, 0.75F);
        graphics.blit(EMBLEM, x, bodyTop() + 4, size, size, 0.0F, 0.0F, 64, 64, 64, 64);
        graphics.setColor(1.0F, 1.0F, 1.0F, 1.0F);
        int y = bodyTop() + size + 12;
        graphics.drawCenteredString(font, upper(key("no_implant")), (left + right) / 2, y, YELLOW);
        for (FormattedCharSequence part : font.split(key("no_implant.hint"), Math.round((right - left - 70) / 0.75F))) {
            y += 9;
            graphics.pose().pushPose();
            graphics.pose().translate((left + right) / 2.0F, y + 2, 0.0F);
            graphics.pose().scale(0.75F, 0.75F, 1.0F);
            graphics.drawString(font, part, -font.width(part) / 2, 0, TEXT, false);
            graphics.pose().popPose();
        }
    }

    /** O painel da direita: o objeto girando, o que ele faz e o botão. */
    private void detail(GuiGraphics graphics, Row row, int mouseX, int mouseY) {
        int x0 = paneLeft();
        int x1 = right - 8;
        Firearm gun = row.stack().getItem() instanceof FirearmItem firearm ? firearm.gun() : null;
        List<FormattedCharSequence> words = font.split(describe(row), Math.round((x1 - x0) / 0.75F));
        int info = gun != null ? 5 * 8 + 11 : words.size() * 8 + 12;
        int y1 = buttonTop() - 5 - info;
        viewport(graphics, x0, bodyTop(), x1, y1);
        if (tab == Tab.REVIVE) {
            creature(graphics, row.stack(), x0, bodyTop(), x1, y1);
        } else {
            object(graphics, row.stack(), (x0 + x1) / 2.0F, (bodyTop() + y1) / 2.0F,
                    Math.min((y1 - bodyTop()) * (gun != null ? 1.25F : 0.72F), (x1 - x0) * (gun != null ? 0.95F : 0.6F)));
        }
        int y = y1 + 5;
        if (gun != null) {
            small(graphics, key("uses", Firearms.ammo(gun.ammo()).getDescription()), x0, y, 0.75F, YELLOW);
            y += 9;
            y = stat(graphics, "damage", Math.log1p(gun.dc2Damage(0.0) / 60.0) / Math.log1p(2000.0 / 60.0), GREEN, x0, x1, y);
            y = stat(graphics, "reach", Math.sqrt(gun.range() / 128.0), GREEN, x0, x1, y);
            y = stat(graphics, "rate", Math.sqrt(2.0 / gun.interval()), GREEN, x0, x1, y);
            y = stat(graphics, "magazine", Math.sqrt(gun.magazine() / 100.0), GREEN, x0, x1, y);
            stat(graphics, "noise", gun.loudness() / 112.0, 0xFFFF9A3C, x0, x1, y);
        } else {
            for (FormattedCharSequence part : words) {
                small(graphics, part, x0, y, TEXT);
                y += 8;
            }
        }
        button(graphics, key(tab == Tab.REVIVE ? "revive" : "buy"), row.price(), mouseX, mouseY);
    }

    private Component describe(Row row) {
        if (tab == Tab.REVIVE) {
            return Component.empty().append(key("level", ImplantItem.level(row.stack()))).append(". ").append(key("revive.hint"));
        }
        List<Component> lines = row.stack().getTooltipLines(null, TooltipFlag.NORMAL);
        Component own = key("owned", minecraft.player.getInventory().countItem(row.stack().getItem()));
        return lines.size() > 1 ? Component.literal(lines.get(1).getString() + ". ").append(own) : own;
    }

    private int stat(GuiGraphics graphics, String name, double value, int color, int x0, int x1, int y) {
        small(graphics, key(name), x0, y, 0.7F, TEXT);
        int from = x0 + 44;
        int cells = 12;
        float width = (x1 - from) / (float) cells;
        int full = Mth.clamp((int) Math.round(value * cells), 1, cells);
        for (int i = 0; i < cells; i++) {
            float x = from + i * width;
            int shade = i < full ? color : 0x403A56E0;
            HudShapes.quad(graphics, x, y, shade, x, y + 4, shade, x + width - 1, y + 4, shade, x + width - 1, y, shade);
        }
        return y + 8;
    }

    private void viewport(GuiGraphics graphics, int x0, int y0, int x1, int y1) {
        graphics.fill(x0, y0, x1, y1, 0x70030522);
        // O emblema cobre o painel inteiro, cortado em cima e embaixo pela proporção dele.
        int tall = Mth.clamp(Math.round(64.0F * (y1 - y0) / (x1 - x0)), 1, 64);
        RenderSystem.enableBlend();
        graphics.setColor(1.0F, 1.0F, 1.0F, 0.30F);
        graphics.blit(EMBLEM, x0, y0, x1 - x0, y1 - y0, 0.0F, (64 - tall) * 0.8F, 64, tall, 64, 64);
        graphics.setColor(1.0F, 1.0F, 1.0F, 1.0F);
        TechStyle.border(graphics, x0, y0, x1, y1, EDGE);
    }

    /** Um item em três dimensões, girando devagar. */
    private void object(GuiGraphics graphics, ItemStack stack, float x, float y, float size) {
        graphics.flush();
        graphics.pose().pushPose();
        graphics.pose().translate(x, y, 150.0F);
        graphics.pose().scale(size, -size, size);
        graphics.pose().mulPose(Axis.XP.rotationDegrees(14.0F));
        graphics.pose().mulPose(Axis.YP.rotationDegrees(Util.getMillis() % 9000L / 9000.0F * 360.0F));
        Lighting.setupFor3DItems();
        minecraft.getItemRenderer().renderStatic(stack, ItemDisplayContext.FIXED, LightTexture.FULL_BRIGHT,
                OverlayTexture.NO_OVERLAY, graphics.pose(), graphics.bufferSource(), minecraft.level, 0);
        graphics.flush();
        graphics.pose().popPose();
    }

    private void creature(GuiGraphics graphics, ItemStack implant, int x0, int y0, int x1, int y1) {
        String type = ImplantItem.type(implant).map(t -> EntityType.getKey(t).toString()).orElse("");
        if (!type.equals(modelOf)) {
            modelOf = type;
            model = ImplantItem.type(implant).map(t -> t.create(minecraft.level)).filter(LivingEntity.class::isInstance)
                    .map(LivingEntity.class::cast).orElse(null);
        }
        if (model != null) {
            float length = Math.max(model.getBbWidth(), model.getBbHeight() * 0.5F) * 2.9F;
            float scale = Math.min((y1 - y0 - 16) / (model.getBbHeight() * 1.25F), (x1 - x0 - 8) / length);
            float angle = Util.getMillis() % 9000L / 9000.0F * 360.0F;
            body(graphics, model, (x0 + x1) / 2, y1 - 8, Math.max(3, Math.round(scale)), angle, x0, y0, x1, y1);
        }
    }

    private static void body(GuiGraphics graphics, LivingEntity entity, int x, int feet, int scale, float angle,
            int x0, int y0, int x1, int y1) {
        float body = entity.yBodyRot;
        float bodyOld = entity.yBodyRotO;
        float yaw = entity.getYRot();
        float yawOld = entity.yRotO;
        float head = entity.yHeadRot;
        float headOld = entity.yHeadRotO;
        float pitch = entity.getXRot();
        float pitchOld = entity.xRotO;
        entity.yBodyRot = entity.yBodyRotO = angle;
        entity.setYRot(angle);
        entity.yRotO = angle;
        entity.yHeadRot = entity.yHeadRotO = angle;
        entity.setXRot(0.0F);
        entity.xRotO = 0.0F;
        graphics.enableScissor(x0 + 1, y0 + 1, x1 - 1, y1 - 1);
        InventoryScreen.renderEntityInInventory(graphics, x, feet, scale,
                new Quaternionf().rotateZ((float) Math.PI).rotateX((float) Math.toRadians(-10.0)), null, entity);
        graphics.disableScissor();
        entity.yBodyRot = body;
        entity.yBodyRotO = bodyOld;
        entity.setYRot(yaw);
        entity.yRotO = yawOld;
        entity.yHeadRot = head;
        entity.yHeadRotO = headOld;
        entity.setXRot(pitch);
        entity.xRotO = pitchOld;
    }

    private void treatment(GuiGraphics graphics, int mouseX, int mouseY) {
        Player player = minecraft.player;
        int x0 = left + 8;
        int x1 = listRight();
        viewport(graphics, x0, bodyTop(), x1, bodyBottom());
        int scale = Math.round((bodyBottom() - bodyTop() - 16) / 2.05F);
        body(graphics, player, (x0 + x1) / 2, bodyBottom() - 8, scale, 180.0F + 22.0F * Mth.sin(Util.getMillis() / 1400.0F),
                x0, bodyTop(), x1, bodyBottom());
        // O feixe que varre o corpo.
        int span = bodyBottom() - bodyTop() - 4;
        int beam = bodyTop() + 2 + Math.round((Mth.sin(Util.getMillis() / 900.0F) * 0.5F + 0.5F) * span);
        graphics.pose().pushPose();
        graphics.pose().translate(0.0F, 0.0F, 300.0F);
        graphics.fillGradient(x0 + 1, beam - 8, x1 - 1, beam, 0x0060FFA0, 0x3060FFA0);
        graphics.fill(x0 + 1, beam, x1 - 1, beam + 1, 0xB07CFFB0);
        graphics.pose().popPose();

        int x = paneLeft();
        int end = right - 8;
        int y = bodyTop() + 1;
        float health = Mth.clamp(player.getHealth() / player.getMaxHealth(), 0.0F, 1.0F);
        graphics.drawString(font, TechStyle.titleText(key("vitality")), x, y, YELLOW, true);
        String percent = Math.round(health * 100.0F) + "%";
        int color = health > 0.6F ? GREEN : health > 0.3F ? YELLOW : RED;
        graphics.drawString(font, percent, end - font.width(percent), y, color, true);
        y += 13;
        graphics.fill(x, y, end, y + 7, 0x70030522);
        graphics.fill(x + 1, y + 1, x + 1 + Math.round((end - x - 2) * health), y + 6, color);
        TechStyle.border(graphics, x, y, end, y + 7, EDGE);
        y += 14;
        boolean wounded = false;
        for (Map.Entry<String, MobEffect> wound : List.of(Map.entry("bleeding", ModEffects.BLEEDING.get()),
                Map.entry("broken_leg", ModEffects.BROKEN_LEG.get()), Map.entry("poison", MobEffects.POISON),
                Map.entry("wither", MobEffects.WITHER))) {
            if (player.hasEffect(wound.getValue())) {
                HudShapes.diamond(graphics, x + 3, y + 3.5F, 3.0F, TechStyle.blink() ? RED : HudShapes.fade(RED, 0.4F));
                graphics.drawString(font, key("wound." + wound.getKey()), x + 10, y, RED, true);
                y += 12;
                wounded = true;
            }
        }
        int price = FieldTerminals.treatmentPrice(player);
        if (price == 0 && !wounded) {
            graphics.drawString(font, key("healthy"), x, y, TEXT, true);
        }
        button(graphics, key("treat"), price, mouseX, mouseY);
    }

    /** O botão de confirmar, com o preço dentro. */
    private void button(GuiGraphics graphics, Component action, int price, int mouseX, int mouseY) {
        int x0 = paneLeft();
        int x1 = right - 8;
        int y0 = buttonTop();
        boolean can = price > 0 && affords(price);
        boolean hot = can && inside(mouseX, mouseY, x0, y0, x1, y0 + 17);
        graphics.fill(x0, y0, x1, y0 + 17, can ? hot ? 0xFF8A45F0 : VIOLET : 0x801D2AB0);
        TechStyle.border(graphics, x0, y0, x1, y0 + 17, hot && TechStyle.blink() ? YELLOW : can ? 0xFFB98CFF : EDGE);
        Component label = can || price == 0 ? action : key("short", price - samples());
        String text = upper(label);
        int color = can ? WHITE : price == 0 ? FAINT : RED;
        if (price > 0) {
            String cost = Integer.toString(price);
            float digits = Segments.width(cost, 0.8F);
            Segments.draw(graphics, cost, x1 - 6 - digits, y0 + 3.8F, 0.8F, can ? GREEN : RED);
            float scale = Math.min(1.0F, (x1 - x0 - 18 - digits) / font.width(text));
            text(graphics, Component.literal(text), x0 + 6, y0 + 8.5F - 4 * scale, scale, color);
        } else {
            graphics.drawString(font, text, (x0 + x1 - font.width(text)) / 2, y0 + 5, color, false);
        }
    }

    private void footer(GuiGraphics graphics, float partialTick) {
        int y = bottom - 21;
        graphics.fill(left + 8, y - 3, right - 8, y - 2, 0x803A56E0);
        terminal.body().ifPresent(body -> {
            Component where;
            if (body.dimension() == minecraft.level.dimension()) {
                double dx = body.pos().getX() + 0.5 - terminal.base().getX();
                double dz = body.pos().getZ() + 0.5 - terminal.base().getZ();
                where = key("body", Math.round(Math.hypot(dx, dz)), key("direction." + compass(dx, dz)), body.samples());
            } else {
                where = key("body.elsewhere", body.samples());
            }
            small(graphics, where, left + 8, y + 1, 0.8F, FAINT);
        });
        String full = line.text().getString().toUpperCase(Locale.ROOT);
        String shown = "> " + full.substring(0, Math.min(full.length(), (int) ((lineAge + partialTick) * 1.6F)));
        graphics.drawString(font, shown, left + 8, bottom - 11, line.color(), true);
        if (TechStyle.blink()) {
            int x = left + 9 + font.width(shown);
            graphics.fill(x, bottom - 11, x + 5, bottom - 4, line.color());
        }
    }

    static String compass(double dx, double dz) {
        String[] names = {"n", "ne", "e", "se", "s", "sw", "w", "nw"};
        return names[Math.floorMod((int) Math.round(Math.atan2(dx, -dz) / (Math.PI / 4.0)), 8)];
    }

    private static String upper(Component text) {
        return text.getString().toUpperCase(Locale.ROOT);
    }

    private void small(GuiGraphics graphics, Component text, float x, float y, float scale, int color) {
        text(graphics, Component.literal(upper(text)), x, y, scale, color);
    }

    private void small(GuiGraphics graphics, FormattedCharSequence text, float x, float y, int color) {
        graphics.pose().pushPose();
        graphics.pose().translate(x, y, 0.0F);
        graphics.pose().scale(0.75F, 0.75F, 1.0F);
        graphics.drawString(font, text, 0, 0, color, false);
        graphics.pose().popPose();
    }

    private void text(GuiGraphics graphics, Component text, float x, float y, float scale, int color) {
        graphics.pose().pushPose();
        graphics.pose().translate(x, y, 0.0F);
        graphics.pose().scale(scale, scale, 1.0F);
        graphics.drawString(font, text, 0, 0, color, false);
        graphics.pose().popPose();
    }
}
