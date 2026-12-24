package dev.madebyfelipe.iceagesurvival.client.hud;

import com.mojang.blaze3d.platform.GlStateManager;
import com.mojang.blaze3d.systems.RenderSystem;
import dev.madebyfelipe.iceagesurvival.client.control.MoveInput;
import dev.madebyfelipe.iceagesurvival.config.ClientConfig;
import dev.madebyfelipe.iceagesurvival.core.hud.Vitals;
import dev.madebyfelipe.iceagesurvival.core.motion.DodgeBreath;
import java.util.Set;
import net.minecraft.advancements.Advancement;
import net.minecraft.advancements.DisplayInfo;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.toasts.AdvancementToast;
import net.minecraft.client.gui.components.toasts.RecipeToast;
import net.minecraft.client.gui.components.toasts.TutorialToast;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.LivingEntity;
import net.minecraftforge.client.event.RegisterGuiOverlaysEvent;
import net.minecraftforge.client.event.RenderGuiOverlayEvent;
import net.minecraftforge.client.event.ToastAddEvent;
import net.minecraftforge.client.gui.overlay.ForgeGui;
import net.minecraftforge.client.gui.overlay.VanillaGuiOverlay;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.eventbus.api.EventPriority;
import net.minecraftforge.eventbus.api.IEventBus;
import net.minecraftforge.fml.util.ObfuscationReflectionHelper;

/**
 * A tela do sobrevivente, nos cantos e só quando diz alguma coisa: a linha de vida ({@link Vitality}) no lugar dos
 * corações, da fome, da armadura e do ar, a arma ({@link WeaponPanel}) e o nome do lugar ({@link AreaName}). Nada
 * avisa de predador: quem avisa é a mata. Quem prefere as barras do Minecraft desliga em {@link ClientConfig}.
 */
public final class FieldHud {
    private static final ResourceLocation VIGNETTE = ResourceLocation.withDefaultNamespace("textures/misc/vignette.png");
    private static final Set<ResourceLocation> REPLACED = Set.of(VanillaGuiOverlay.PLAYER_HEALTH.id(),
            VanillaGuiOverlay.FOOD_LEVEL.id(), VanillaGuiOverlay.ARMOR_LEVEL.id(), VanillaGuiOverlay.AIR_LEVEL.id());

    /** Batimentos desde o começo: anda com a frequência do momento, sem saltos quando ela muda. */
    private static double beats;
    private static double beatsBefore;
    private static boolean effectsMoved;

    private FieldHud() {
    }

    public static void init(IEventBus modEventBus) {
        modEventBus.addListener(FieldHud::registerOverlays);
        MinecraftForge.EVENT_BUS.addListener(FieldHud::onOverlay);
        MinecraftForge.EVENT_BUS.addListener(EventPriority.LOWEST, FieldHud::beforeEffects);
        MinecraftForge.EVENT_BUS.addListener(FieldHud::afterEffects);
        MinecraftForge.EVENT_BUS.addListener(FieldHud::onClientTick);
        MinecraftForge.EVENT_BUS.addListener(FieldHud::onToast);
    }

    private static void registerOverlays(RegisterGuiOverlaysEvent event) {
        event.registerBelow(VanillaGuiOverlay.HOTBAR.id(), "danger_pulse", FieldHud::renderDangerPulse);
        event.registerBelow(VanillaGuiOverlay.HOTBAR.id(), "night_goggles", GogglesOverlay::render);
        event.registerAbove(VanillaGuiOverlay.HOTBAR.id(), "vitality", FieldHud::renderVitality);
        event.registerAbove(VanillaGuiOverlay.HOTBAR.id(), "weapon_panel", WeaponPanel::render);
        event.registerAbove(VanillaGuiOverlay.HOTBAR.id(), "area_name", FieldHud::renderArea);
        event.registerAbove(VanillaGuiOverlay.CROSSHAIR.id(), "breath", FieldHud::renderBreath);
        event.registerAbove(VanillaGuiOverlay.CROSSHAIR.id(), "capture_ring", CaptureRing::render);
        event.registerAbove(VanillaGuiOverlay.CROSSHAIR.id(), "harvest", HarvestPrompt::render);
    }

    /** Se a linha de vida está no lugar das barras do vanilla. */
    public static boolean active() {
        return ClientConfig.on(ClientConfig.FIELD_MONITOR);
    }

    private static void onOverlay(RenderGuiOverlayEvent.Pre event) {
        if (active() && REPLACED.contains(event.getOverlay().id())) {
            event.setCanceled(true);
        }
    }

    /** Os ícones de efeito moram no mesmo canto: descem enquanto a linha de vida aparece. */
    private static void beforeEffects(RenderGuiOverlayEvent.Pre event) {
        effectsMoved = false;
        LocalPlayer player = Minecraft.getInstance().player;
        if (event.getOverlay() == VanillaGuiOverlay.POTION_ICONS.type() && playing(player)) {
            effectsMoved = true;
            event.getGuiGraphics().pose().pushPose();
            event.getGuiGraphics().pose().translate(0.0F, Vitality.HEIGHT * Vitality.shown(event.getPartialTick()), 0.0F);
        }
    }

    private static void afterEffects(RenderGuiOverlayEvent.Post event) {
        if (effectsMoved && event.getOverlay() == VanillaGuiOverlay.POTION_ICONS.type()) {
            effectsMoved = false;
            event.getGuiGraphics().pose().popPose();
        }
    }

    /**
     * Os avisos do Minecraft tapariam o canto da linha de vida: os de receita e de tutorial somem, e a conquista sai no
     * alto à esquerda, na mesma escrita do nome dos lugares.
     */
    private static void onToast(ToastAddEvent event) {
        if (!active()) {
            return;
        }
        if (event.getToast() instanceof RecipeToast || event.getToast() instanceof TutorialToast) {
            event.setCanceled(true);
        } else if (event.getToast() instanceof AdvancementToast toast) {
            event.setCanceled(true);
            Advancement advancement = ObfuscationReflectionHelper.getPrivateValue(AdvancementToast.class, toast,
                    "f_94795_");
            DisplayInfo display = advancement == null ? null : advancement.getDisplay();
            if (display != null) {
                AreaName.notice(display.getFrame().getDisplayName(), display.getTitle());
            }
        }
    }

    private static void onClientTick(TickEvent.ClientTickEvent event) {
        Minecraft minecraft = Minecraft.getInstance();
        if (event.phase != TickEvent.Phase.END || minecraft.isPaused()) {
            return;
        }
        LocalPlayer player = minecraft.player;
        Vitality.tick(player);
        AreaName.tick(player);
        GogglesOverlay.tick(player);
        beatsBefore = beats;
        if (player == null || !player.isAlive()) {
            return;
        }
        double health = health(player);
        beats += Vitals.beatsPerMinute(health) / 60.0 / 20.0;
        // Com pouca vida ouve-se o próprio coração.
        if (health < Vitals.DANGER_BELOW && Math.floor(beats) > Math.floor(beatsBefore) && playing(player)) {
            minecraft.level.playLocalSound(player.getX(), player.getEyeY(), player.getZ(), SoundEvents.WARDEN_HEARTBEAT,
                    net.minecraft.sounds.SoundSource.PLAYERS, 0.35F + 0.5F * (float) (1.0 - health / Vitals.DANGER_BELOW),
                    1.15F, false);
        }
    }

    private static boolean playing(LocalPlayer player) {
        return active() && player != null && !Minecraft.getInstance().options.hideGui && !player.isCreative()
                && !player.isSpectator();
    }

    private static double health(LivingEntity entity) {
        return entity.getMaxHealth() <= 0 ? 0 : entity.getHealth() / entity.getMaxHealth();
    }

    private static void renderVitality(ForgeGui gui, GuiGraphics graphics, float partialTick, int width, int height) {
        Minecraft minecraft = Minecraft.getInstance();
        if (playing(minecraft.player)) {
            Vitality.render(graphics, minecraft.font, minecraft.player, partialTick, width);
        }
    }

    private static void renderArea(ForgeGui gui, GuiGraphics graphics, float partialTick, int width, int height) {
        Minecraft minecraft = Minecraft.getInstance();
        if (minecraft.player != null && !minecraft.options.hideGui) {
            AreaName.render(graphics, minecraft.font, partialTick);
        }
    }

    /** O fôlego da esquiva: três riscos sob a mira, só enquanto falta algum. */
    private static void renderBreath(ForgeGui gui, GuiGraphics graphics, float partialTick, int width, int height) {
        Minecraft minecraft = Minecraft.getInstance();
        float breath = (float) MoveInput.breath();
        if (!playing(minecraft.player) || breath >= DodgeBreath.MAX - 0.001F) {
            return;
        }
        int step = 9;
        float left = width / 2.0F - DodgeBreath.MAX * step / 2.0F + 1.0F;
        float y = height / 2.0F + 16.0F;
        for (int i = 0; i < DodgeBreath.MAX; i++) {
            float x = left + i * step;
            float filled = Mth.clamp(breath - i, 0.0F, 1.0F) * (step - 2);
            bar(graphics, x, y, step - 2, 0x80000000);
            bar(graphics, x, y, filled, filled >= step - 2 ? 0xD8E6E1D2 : 0x80E6E1D2);
        }
    }

    private static void bar(GuiGraphics graphics, float x, float y, float width, int color) {
        if (width > 0.0F) {
            dev.madebyfelipe.iceagesurvival.client.HudShapes.quad(graphics, x + 1.0F, y, color, x, y + 2.0F, color,
                    x + width, y + 2.0F, color, x + width + 1.0F, y, color);
        }
    }

    // ---- Pouca vida ----

    private static void renderDangerPulse(ForgeGui gui, GuiGraphics graphics, float partialTick, int width, int height) {
        LocalPlayer player = Minecraft.getInstance().player;
        if (player == null || !player.isAlive() || player.isCreative() || player.isSpectator()
                || !ClientConfig.on(ClientConfig.DANGER_PULSE)) {
            return;
        }
        double health = health(player);
        if (health >= Vitals.DANGER_BELOW) {
            return;
        }
        float depth = (float) (1.0 - health / Vitals.DANGER_BELOW);
        float beat = (float) Vitals.beat(Mth.lerp(partialTick, beatsBefore, beats));
        float strength = Mth.clamp((0.30F + 0.35F * depth) * (0.55F + 0.45F * beat), 0.0F, 1.0F);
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
