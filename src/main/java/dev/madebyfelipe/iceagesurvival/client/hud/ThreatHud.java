package dev.madebyfelipe.iceagesurvival.client.hud;

import dev.madebyfelipe.iceagesurvival.client.CommandInput;
import dev.madebyfelipe.iceagesurvival.client.HudShapes;
import dev.madebyfelipe.iceagesurvival.client.TechStyle;
import dev.madebyfelipe.iceagesurvival.config.ClientConfig;
import dev.madebyfelipe.iceagesurvival.core.taming.CaptureHold;
import dev.madebyfelipe.iceagesurvival.entity.CreatureAction;
import dev.madebyfelipe.iceagesurvival.entity.PrehistoricCreature;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.network.chat.Component;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.client.gui.overlay.ForgeGui;

/**
 * Quem está atrás do jogador. Cada predador em perseguição vira uma seta em volta da mira, no rumo dele; quando prepara
 * o golpe, a seta avança e acende. Quem ainda espreita não aparece: a surpresa é do bicho.
 */
final class ThreatHud {
    private static final double RANGE = 48.0;
    private static final float RADIUS = 58.0F;
    private static final int HUNTING = 0xFFE0402A;
    private static final int STRIKING = 0xFFFFC23A;

    private static List<PrehistoricCreature> hunters = List.of();

    private ThreatHud() {
    }

    static void tick() {
        Minecraft minecraft = Minecraft.getInstance();
        LocalPlayer player = minecraft.player;
        if (player == null || minecraft.level == null) {
            hunters = List.of();
            return;
        }
        List<PrehistoricCreature> found = new ArrayList<>();
        for (var entity : minecraft.level.entitiesForRendering()) {
            if (entity instanceof PrehistoricCreature creature && creature.isAlive() && !creature.isUnconscious()
                    && creature.isAggressive() && creature.quarryId() == player.getId()
                    && creature.distanceToSqr(player) < RANGE * RANGE) {
                found.add(creature);
            }
        }
        hunters = found;
    }

    static boolean hunted() {
        return !hunters.isEmpty();
    }

    static void render(ForgeGui gui, GuiGraphics graphics, float partialTick, int width, int height) {
        Minecraft minecraft = Minecraft.getInstance();
        LocalPlayer player = minecraft.player;
        if (player == null || hunters.isEmpty() || minecraft.options.hideGui
                || !ClientConfig.on(ClientConfig.THREAT_MARKERS)) {
            return;
        }
        float centerX = width / 2.0F;
        float centerY = height / 2.0F;
        Vec3 eye = player.getEyePosition(partialTick);
        float facing = player.getViewYRot(partialTick);
        for (PrehistoricCreature hunter : hunters) {
            Vec3 at = hunter.getPosition(partialTick);
            double dx = at.x - eye.x;
            double dz = at.z - eye.z;
            float bearing = Mth.wrapDegrees((float) Math.toDegrees(Math.atan2(-dx, dz)) - facing);
            CreatureAction action = hunter.currentAction();
            boolean striking = action == CreatureAction.WINDUP || action == CreatureAction.CROUCH
                    || action == CreatureAction.LUNGE;
            float near = 1.0F - (float) Mth.clamp(Math.sqrt(dx * dx + dz * dz) / RANGE, 0.0, 1.0);
            float radius = striking ? RADIUS - 10.0F : RADIUS;
            float size = (striking ? 9.0F : 5.0F) + 3.0F * near;
            int color = striking ? (System.currentTimeMillis() / 90 % 2 == 0 ? STRIKING : 0xFFFFFFFF)
                    : HudShapes.fade(HUNTING, 0.45F + 0.5F * near);
            // Sombra por baixo, para ler contra céu claro.
            HudShapes.arrowHead(graphics, HudShapes.pointX(centerX, radius + 1.5F, bearing),
                    HudShapes.pointY(centerY, radius + 1.5F, bearing), bearing, size + 2.5F, size * 0.75F + 1.5F, 0x90000000);
            HudShapes.arrowHead(graphics, HudShapes.pointX(centerX, radius, bearing),
                    HudShapes.pointY(centerY, radius, bearing), bearing, size, size * 0.75F, color);
        }
        renderBanner(graphics, minecraft, width);
    }

    /** O aviso no alto à esquerda: quantos estão no encalço. */
    private static void renderBanner(GuiGraphics graphics, Minecraft minecraft, int width) {
        if (minecraft.options.renderDebug) {
            return;
        }
        Component text = TechStyle.titleText(hunters.size() == 1
                ? Component.translatable("iceagesurvival.hud.hunted_by", hunters.get(0).getName())
                : Component.translatable("iceagesurvival.hud.hunted_by_many", hunters.size()));
        int left = FieldHud.MARGIN;
        int right = left + 16 + minecraft.font.width(text) + 6;
        TechStyle.hudFrame(graphics, left, FieldHud.MARGIN, right, FieldHud.MARGIN + 15, TechStyle.DANGER);
        float pulse = TechStyle.blink() ? 1.0F : 0.4F;
        HudShapes.diamond(graphics, left + 9.0F, FieldHud.MARGIN + 7.5F, 4.0F, HudShapes.fade(TechStyle.DANGER, pulse));
        graphics.drawString(minecraft.font, text, left + 16, FieldHud.MARGIN + 4, TechStyle.TEXT, true);
    }

    /** O cabo em volta da mira: o anel da captura e as redes já presas na criatura mirada. */
    static void renderCapture(ForgeGui gui, GuiGraphics graphics, float partialTick, int width, int height) {
        Minecraft minecraft = Minecraft.getInstance();
        if (minecraft.options.hideGui || minecraft.screen != null
                || !(CommandInput.aimedEntity() instanceof PrehistoricCreature creature)
                || creature.isTame() || !creature.isUnconscious() || creature.nets() == 0) {
            return;
        }
        float x = width / 2.0F;
        float y = height / 2.0F;
        float progress = creature.tamingProgress();
        boolean pulling = minecraft.options.keyUse.isDown();
        int color = HudShapes.lerpColor(TechStyle.AMBER, 0xFF54E38E, progress);
        HudShapes.ring(graphics, x, y, 13.0F, 18.0F, 0xA0061218);
        HudShapes.arc(graphics, x, y, 14.0F, pulling ? 17.5F : 16.5F, 0.0F, 360.0F * progress, color, color);
        for (int net = 0; net < CaptureHold.MAX_NETS; net++) {
            float at = 180.0F + (net - (CaptureHold.MAX_NETS - 1) / 2.0F) * -24.0F;
            HudShapes.diamond(graphics, HudShapes.pointX(x, 24.0F, at), HudShapes.pointY(y, 24.0F, at), 3.0F,
                    net < creature.nets() ? TechStyle.AMBER : 0xA0061218);
        }
    }
}
