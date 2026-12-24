package dev.madebyfelipe.iceagesurvival.client.hud;

import dev.madebyfelipe.iceagesurvival.client.HudShapes;
import dev.madebyfelipe.iceagesurvival.client.TechStyle;
import dev.madebyfelipe.iceagesurvival.entity.PrehistoricCreature;
import dev.madebyfelipe.iceagesurvival.entity.combat.BodyHarvest;
import dev.madebyfelipe.iceagesurvival.registry.ModTags;
import java.util.Locale;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.network.chat.Component;
import net.minecraft.world.phys.EntityHitResult;
import net.minecraftforge.client.gui.overlay.ForgeGui;
import net.minecraftforge.entity.PartEntity;

/** Perto de um corpo, ou de um animal que não vai reagir: o que dá para fazer nele, e quanto já andou. */
final class HarvestPrompt {
    private static final int DONE = 0xFF54E38E;
    private static final int CUTTING = 0xFFD04848;
    private static final int QUIET = 0xFF9FB0A6;

    private HarvestPrompt() {
    }

    static void render(ForgeGui gui, GuiGraphics graphics, float partialTick, int width, int height) {
        Minecraft minecraft = Minecraft.getInstance();
        LocalPlayer player = minecraft.player;
        PrehistoricCreature creature = underCrosshair(minecraft);
        if (creature == null || player == null || player.isSpectator() || minecraft.options.hideGui
                || minecraft.screen != null) {
            return;
        }
        BodyHarvest.Stage stage = BodyHarvest.stage(creature, player, player.getMainHandItem());
        if (stage == BodyHarvest.Stage.NEEDS_BLADE && player.getOffhandItem().is(ModTags.BLADES)) {
            stage = BodyHarvest.Stage.CUT;
        }
        if (stage == BodyHarvest.Stage.NONE) {
            return;
        }
        float x = width / 2.0F;
        float y = height / 2.0F;
        float progress = creature.harvestProgress();
        boolean cutting = stage == BodyHarvest.Stage.CUT;
        if (progress > 0.0F) {
            float done = cutting ? progress - 1.0F : progress;
            int color = cutting ? CUTTING : HudShapes.lerpColor(TechStyle.AMBER, DONE, done);
            HudShapes.ring(graphics, x, y, 13.0F, 18.0F, 0xA0061218);
            HudShapes.arc(graphics, x, y, 14.0F, 17.0F, 0.0F, 360.0F * Math.min(1.0F, Math.max(0.0F, done)), color, color);
        }
        boolean blocked = stage == BodyHarvest.Stage.NEEDS_BLADE || stage == BodyHarvest.Stage.HANDS_FULL
                || stage == BodyHarvest.Stage.ON_FOOT;
        Component action = Component.translatable("iceagesurvival.harvest." + stage.name().toLowerCase(Locale.ROOT));
        Component text = blocked ? action : Component.translatable("iceagesurvival.harvest.hold",
                minecraft.options.keyUse.getTranslatedKeyMessage(), action);
        int left = (width - minecraft.font.width(text)) / 2;
        int top = (int) y + 24;
        graphics.fill(left - 4, top - 2, left + minecraft.font.width(text) + 4, top + 10, 0x90061218);
        graphics.drawString(minecraft.font, text, left, top, blocked ? QUIET : TechStyle.TEXT, false);
    }

    /** O mesmo animal que o clique pegaria; as partes do corpo contam como ele. */
    private static PrehistoricCreature underCrosshair(Minecraft minecraft) {
        if (!(minecraft.hitResult instanceof EntityHitResult hit)) {
            return null;
        }
        return hit.getEntity() instanceof PrehistoricCreature creature ? creature
                : hit.getEntity() instanceof PartEntity<?> part && part.getParent() instanceof PrehistoricCreature whole
                        ? whole : null;
    }
}
