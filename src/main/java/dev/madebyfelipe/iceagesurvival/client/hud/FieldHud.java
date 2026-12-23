package dev.madebyfelipe.iceagesurvival.client.hud;

import com.mojang.blaze3d.platform.GlStateManager;
import com.mojang.blaze3d.systems.RenderSystem;
import dev.madebyfelipe.iceagesurvival.client.HudShapes;
import dev.madebyfelipe.iceagesurvival.client.TechStyle;
import dev.madebyfelipe.iceagesurvival.client.Thermometer;
import dev.madebyfelipe.iceagesurvival.config.ClientConfig;
import dev.madebyfelipe.iceagesurvival.core.hud.Vitals;
import dev.madebyfelipe.iceagesurvival.core.hud.Vitals.Condition;
import java.util.Locale;
import java.util.Set;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.LivingEntity;
import net.minecraftforge.client.event.RegisterGuiOverlaysEvent;
import net.minecraftforge.client.event.RenderGuiOverlayEvent;
import net.minecraftforge.client.gui.overlay.ForgeGui;
import net.minecraftforge.client.gui.overlay.VanillaGuiOverlay;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.eventbus.api.IEventBus;
import net.minecraftforge.fml.ModList;

/**
 * O equipamento de campo na tela: o monitor vital, com eletrocardiograma, no canto de baixo à esquerda. Fica no lugar
 * dos corações, da fome, da armadura e do ar; quem prefere os do vanilla desliga em {@link ClientConfig}. Com o
 * TerraFirmaCraft o monitor não entra, porque a barra dele também mostra a sede.
 */
public final class FieldHud {
    static final int WIDTH = 122;
    static final int HEIGHT = 36;
    static final int MARGIN = 3;

    private static final int FINE = 0xFF54E38E;
    private static final int CAUTION = 0xFFFFB21E;
    private static final int DANGER = 0xFFFF3B3B;
    private static final int DEAD = 0xFF8A9199;
    private static final int POISON = 0xFFB4D43A;
    private static final int WITHER = 0xFF9A8CA8;
    private static final int FOOD = 0xFFE08A3C;
    private static final int ARMOR = 0xFF8FA6B4;
    private static final int AIR = 0xFF4FC3F0;

    private static final int SCREEN_WIDTH = 60;
    private static final int SCREEN_HEIGHT = 20;
    /** Batimentos que cabem na janela do traçado. */
    private static final double BEATS_SHOWN = 2.3;
    private static final ResourceLocation VIGNETTE = ResourceLocation.withDefaultNamespace("textures/misc/vignette.png");

    private static final Set<ResourceLocation> REPLACED = Set.of(VanillaGuiOverlay.PLAYER_HEALTH.id(),
            VanillaGuiOverlay.FOOD_LEVEL.id(), VanillaGuiOverlay.ARMOR_LEVEL.id(), VanillaGuiOverlay.AIR_LEVEL.id());

    /** Batimentos desde que o traçado começou: anda com a frequência do momento, sem saltos quando ela muda. */
    private static double beats;
    private static double beatsBefore;

    private FieldHud() {
    }

    public static void init(IEventBus modEventBus) {
        modEventBus.addListener(FieldHud::registerOverlays);
        MinecraftForge.EVENT_BUS.addListener(FieldHud::onOverlay);
        MinecraftForge.EVENT_BUS.addListener(FieldHud::onClientTick);
    }

    private static void registerOverlays(RegisterGuiOverlaysEvent event) {
        event.registerBelow(VanillaGuiOverlay.HOTBAR.id(), "danger_pulse", FieldHud::renderDangerPulse);
        event.registerAbove(VanillaGuiOverlay.HOTBAR.id(), "vital_monitor", FieldHud::renderMonitor);
        event.registerAbove(VanillaGuiOverlay.HOTBAR.id(), "weapon_panel", WeaponPanel::render);
        event.registerAbove(VanillaGuiOverlay.CROSSHAIR.id(), "threats", ThreatHud::render);
        event.registerAbove(VanillaGuiOverlay.CROSSHAIR.id(), "capture_ring", ThreatHud::renderCapture);
    }

    /** Se o monitor está no lugar das barras do vanilla. */
    public static boolean active() {
        return ClientConfig.on(ClientConfig.FIELD_MONITOR) && !ModList.get().isLoaded("tfc");
    }

    private static void onOverlay(RenderGuiOverlayEvent.Pre event) {
        if (active() && REPLACED.contains(event.getOverlay().id())) {
            event.setCanceled(true);
        }
    }

    private static void onClientTick(TickEvent.ClientTickEvent event) {
        Minecraft minecraft = Minecraft.getInstance();
        if (event.phase != TickEvent.Phase.END || minecraft.isPaused()) {
            return;
        }
        ThreatHud.tick();
        beatsBefore = beats;
        LocalPlayer player = minecraft.player;
        if (player != null && player.isAlive()) {
            beats += Vitals.beatsPerMinute(health(player), ThreatHud.hunted()) / 60.0 / 20.0;
        }
    }

    private static double health(LivingEntity entity) {
        return entity.getMaxHealth() <= 0 ? 0 : entity.getHealth() / entity.getMaxHealth();
    }

    private static double beats(float partialTick) {
        return Mth.lerp(partialTick, beatsBefore, beats);
    }

    // ---- Monitor ----

    private static void renderMonitor(ForgeGui gui, GuiGraphics graphics, float partialTick, int width, int height) {
        Minecraft minecraft = Minecraft.getInstance();
        LocalPlayer player = minecraft.player;
        if (!active() || player == null || minecraft.options.hideGui || player.isCreative() || player.isSpectator()) {
            return;
        }
        Font font = minecraft.font;
        int left = MARGIN;
        // Em tela estreita a mão secundária chega até o painel: ele sobe para cima da barra de itens.
        int top = height - MARGIN - HEIGHT - (width / 2 - 91 - 29 < left + WIDTH ? 24 : 0);
        Condition condition = Vitals.condition(health(player));
        int color = color(player, condition);

        TechStyle.hudFrame(graphics, left, top, left + WIDTH, top + HEIGHT, color);
        int x = left + 6;
        int y = top + 4;
        renderTrace(graphics, x, y, color, beats(partialTick), player.isAlive());

        int infoX = x + SCREEN_WIDTH + 5;
        int infoRight = left + WIDTH - 5;
        boolean alarm = condition == Condition.DANGER && !TechStyle.blink();
        small(graphics, font, TechStyle.titleText(Component.translatable("iceagesurvival.vitals."
                + state(player, condition))), infoX, y, infoRight - infoX, alarm ? HudShapes.fade(color, 0.45F) : color);

        // Vida em número grande, com a absorção somada ao lado.
        String now = Integer.toString(Mth.ceil(player.getHealth()));
        graphics.pose().pushPose();
        graphics.pose().translate(infoX, y + 9.0F, 0.0F);
        graphics.pose().scale(1.5F, 1.5F, 1.0F);
        graphics.drawString(font, now, 0, 0, TechStyle.TEXT, true);
        graphics.pose().popPose();
        int after = infoX + Math.round(font.width(now) * 1.5F) + 2;
        int absorption = Mth.ceil(player.getAbsorptionAmount());
        String max = absorption > 0 ? "+" + absorption : "/" + Mth.ceil(player.getMaxHealth());
        small(graphics, font, Component.literal(max), after, y + 14, infoRight - after,
                absorption > 0 ? 0xFFFFD75A : TechStyle.SUBTLE);

        int barY = y + SCREEN_HEIGHT + 4;
        int food = player.getFoodData().getFoodLevel();
        TechStyle.bar(graphics, x, barY, SCREEN_WIDTH, 3, food / 20.0F,
                food <= 6 && TechStyle.blink() ? HudShapes.fade(FOOD, 0.4F) : FOOD);
        if (player.getAirSupply() < player.getMaxAirSupply()) {
            float air = Math.max(0, player.getAirSupply()) / (float) player.getMaxAirSupply();
            TechStyle.bar(graphics, infoX, barY, infoRight - infoX, 3, air,
                    air < 0.3F && TechStyle.blink() ? HudShapes.fade(AIR, 0.4F) : AIR);
        } else {
            TechStyle.bar(graphics, infoX, barY, infoRight - infoX, 3, player.getArmorValue() / 20.0F, ARMOR);
        }
        Thermometer.renderReading(graphics, font, left + 2, top - 10);
    }

    /** A janela do eletrocardiograma: grade, traço que varre da esquerda para a direita e se apaga atrás da ponta. */
    private static void renderTrace(GuiGraphics graphics, int x, int y, int color, double beats, boolean alive) {
        graphics.fill(x - 1, y - 1, x + SCREEN_WIDTH + 1, y + SCREEN_HEIGHT + 1, TechStyle.SLOT_EDGE);
        graphics.fill(x, y, x + SCREEN_WIDTH, y + SCREEN_HEIGHT, TechStyle.SLOT);
        for (int gx = 10; gx < SCREEN_WIDTH; gx += 10) {
            graphics.fill(x + gx, y, x + gx + 1, y + SCREEN_HEIGHT, HudShapes.fade(color, 0.10F));
        }
        for (int gy = 5; gy < SCREEN_HEIGHT; gy += 5) {
            graphics.fill(x, y + gy, x + SCREEN_WIDTH, y + gy + 1, HudShapes.fade(color, 0.10F));
        }
        double sweep = beats / BEATS_SHOWN;
        double head = (sweep - Math.floor(sweep)) * SCREEN_WIDTH;
        // Duas colunas por pixel de interface: na escala usual ela tem mais de um pixel de tela.
        graphics.pose().pushPose();
        graphics.pose().translate(x, y, 0);
        graphics.pose().scale(0.5F, 0.5F, 1.0F);
        int columns = SCREEN_WIDTH * 2;
        int previous = Integer.MIN_VALUE;
        for (int column = 0; column < columns; column++) {
            double age = head - column / 2.0;
            if (age < 0) {
                age += SCREEN_WIDTH;
            }
            double value = alive ? Vitals.trace(beats - age / SCREEN_WIDTH * BEATS_SHOWN) : 0.0;
            int level = (int) Math.round((SCREEN_HEIGHT - 6.5 - value * (SCREEN_HEIGHT - 9.0)) * 2.0);
            float fade = (float) Math.pow(1.0 - age / SCREEN_WIDTH, 1.4);
            // O vão logo à frente da ponta separa a varredura nova da antiga.
            if (age < SCREEN_WIDTH - 4 && fade > 0.02F) {
                int from = previous == Integer.MIN_VALUE ? level : Math.min(previous, level);
                int to = previous == Integer.MIN_VALUE ? level : Math.max(previous, level);
                graphics.fill(column, from - 1, column + 1, to + 2, HudShapes.fade(color, fade * 0.35F));
                graphics.fill(column, from, column + 1, to + 1, HudShapes.fade(color, 0.15F + 0.85F * fade));
                if (age < 1.5) {
                    graphics.fill(column - 1, level - 1, column + 2, level + 2, 0xFFFFFFFF);
                }
                previous = level;
            } else {
                previous = Integer.MIN_VALUE;
            }
        }
        graphics.pose().popPose();
    }

    private static String state(LocalPlayer player, Condition condition) {
        if (condition != Condition.DEAD) {
            if (player.hasEffect(MobEffects.WITHER)) {
                return "wither";
            }
            if (player.hasEffect(MobEffects.POISON)) {
                return "poison";
            }
        }
        return condition.name().toLowerCase(Locale.ROOT);
    }

    private static int color(LocalPlayer player, Condition condition) {
        if (condition != Condition.DEAD) {
            if (player.hasEffect(MobEffects.WITHER)) {
                return WITHER;
            }
            if (player.hasEffect(MobEffects.POISON)) {
                return POISON;
            }
        }
        return switch (condition) {
            case FINE -> FINE;
            case CAUTION -> CAUTION;
            case DANGER -> DANGER;
            case DEAD -> DEAD;
        };
    }

    /** Texto a 75%, encolhido ainda mais se não couber em {@code room}. */
    static void small(GuiGraphics graphics, Font font, Component text, int x, int y, int room, int color) {
        float scale = Math.min(0.75F, room / (float) Math.max(1, font.width(text)));
        graphics.pose().pushPose();
        graphics.pose().translate(x, y + (1.0F - scale) * 4.0F, 0.0F);
        graphics.pose().scale(scale, scale, 1.0F);
        graphics.drawString(font, text, 0, 0, color, true);
        graphics.pose().popPose();
    }

    // ---- Pouca vida ----

    private static void renderDangerPulse(ForgeGui gui, GuiGraphics graphics, float partialTick, int width, int height) {
        Minecraft minecraft = Minecraft.getInstance();
        LocalPlayer player = minecraft.player;
        if (player == null || !player.isAlive() || player.isCreative() || player.isSpectator()
                || !ClientConfig.on(ClientConfig.DANGER_PULSE)) {
            return;
        }
        double health = health(player);
        if (health >= Vitals.DANGER_BELOW) {
            return;
        }
        float depth = (float) (1.0 - health / Vitals.DANGER_BELOW);
        float strength = Mth.clamp((0.30F + 0.35F * depth) * (0.55F + 0.45F * (float) Vitals.beat(beats(partialTick))),
                0.0F, 1.0F);
        RenderSystem.disableDepthTest();
        RenderSystem.depthMask(false);
        RenderSystem.enableBlend();
        // Como a vinheta do vanilla, a textura subtrai cor; tirando só verde e azul, sobra vermelho nas bordas.
        RenderSystem.blendFuncSeparate(GlStateManager.SourceFactor.ZERO, GlStateManager.DestFactor.ONE_MINUS_SRC_COLOR,
                GlStateManager.SourceFactor.ONE, GlStateManager.DestFactor.ZERO);
        graphics.setColor(strength * 0.25F, strength, strength, 1.0F);
        graphics.blit(VIGNETTE, 0, 0, -90, 0.0F, 0.0F, width, height, width, height);
        graphics.setColor(1.0F, 1.0F, 1.0F, 1.0F);
        RenderSystem.defaultBlendFunc();
        RenderSystem.depthMask(true);
        RenderSystem.enableDepthTest();
    }
}
