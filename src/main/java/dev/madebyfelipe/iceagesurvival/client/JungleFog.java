package dev.madebyfelipe.iceagesurvival.client;

import com.mojang.blaze3d.shaders.FogShape;
import dev.madebyfelipe.iceagesurvival.IceAgeSurvival;
import dev.madebyfelipe.iceagesurvival.config.ClientConfig;
import java.util.Map;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.FogRenderer;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.level.material.FogType;
import net.minecraftforge.client.event.ViewportEvent;
import net.minecraftforge.event.TickEvent;

/**
 * O ar úmido do Cretáceo: cada bioma fecha a vista a uma distância, e a passagem de um para o outro é gradual. Chuva e
 * noite apertam mais. A cor vem do JSON do bioma; aqui, só a densidade.
 */
public final class JungleFog {
    /** Até onde se enxerga, em blocos, em cada bioma nosso. */
    private static final Map<ResourceLocation, Float> SIGHT = Map.ofEntries(
            Map.entry(IceAgeSurvival.id("dense_jungle"), 88.0F),
            Map.entry(IceAgeSurvival.id("titan_woods"), 96.0F),
            Map.entry(IceAgeSurvival.id("mist_marsh"), 46.0F),
            Map.entry(IceAgeSurvival.id("ash_field"), 74.0F),
            Map.entry(IceAgeSurvival.id("fern_prairie"), 168.0F),
            Map.entry(IceAgeSurvival.id("jungle_river"), 104.0F),
            Map.entry(IceAgeSurvival.id("dark_shore"), 150.0F),
            Map.entry(IceAgeSurvival.id("tropic_sea"), 176.0F),
            Map.entry(IceAgeSurvival.id("deep_sea"), 176.0F));
    /** Fora dos nossos biomas (e debaixo da terra), sem névoa. */
    private static final float CLEAR = 512.0F;
    /** Fração do caminho que a névoa anda por tick: uns 4 s para trocar de bioma. */
    private static final float EASE = 0.03F;

    private static float sight = CLEAR;
    private static float previous = CLEAR;

    private JungleFog() {
    }

    public static void onClientTick(TickEvent.ClientTickEvent event) {
        Minecraft minecraft = Minecraft.getInstance();
        if (event.phase != TickEvent.Phase.END || minecraft.isPaused()) {
            return;
        }
        previous = sight;
        if (minecraft.level == null || minecraft.player == null) {
            sight = previous = CLEAR;
            return;
        }
        float target = target(minecraft);
        // Entrar no mundo já dentro da mata não começa com o horizonte aberto se fechando.
        sight = minecraft.player.tickCount < 5 ? target : Mth.lerp(EASE, sight, target);
    }

    private static float target(Minecraft minecraft) {
        var level = minecraft.level;
        BlockPos eyes = BlockPos.containing(minecraft.gameRenderer.getMainCamera().getPosition());
        float base = level.getBiome(eyes).unwrapKey().map(key -> SIGHT.get(key.location())).orElse(null) == null
                ? CLEAR : SIGHT.get(level.getBiome(eyes).unwrapKey().orElseThrow().location());
        if (base >= CLEAR || eyes.getY() < level.getSeaLevel() - 12 && !level.canSeeSky(eyes)) {
            return CLEAR;
        }
        float rain = level.getRainLevel(1.0F);
        float night = 1.0F - Mth.clamp((level.getSkyDarken(1.0F) - 0.2F) / 0.8F, 0.0F, 1.0F);
        return base * (1.0F - 0.35F * rain) * (1.0F - 0.25F * night);
    }

    public static void onRenderFog(ViewportEvent.RenderFog event) {
        if (!ClientConfig.on(ClientConfig.JUNGLE_FOG) || event.getType() != FogType.NONE) {
            return;
        }
        float far = Mth.lerp((float) event.getPartialTick(), previous, sight);
        if (far >= event.getFarPlaneDistance()) {
            return;
        }
        boolean sky = event.getMode() == FogRenderer.FogMode.FOG_SKY;
        // O chão perto fica limpo: a névoa engole o fundo, não o raptor a cinco passos.
        event.setNearPlaneDistance(sky ? 0.0F : far * 0.12F);
        event.setFarPlaneDistance(sky ? far * 0.9F : far);
        event.setFogShape(FogShape.CYLINDER);
        event.setCanceled(true);
    }
}
