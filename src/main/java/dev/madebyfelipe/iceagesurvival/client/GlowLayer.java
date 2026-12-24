package dev.madebyfelipe.iceagesurvival.client;

import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.blaze3d.vertex.VertexFormat;
import java.util.HashMap;
import java.util.Map;
import java.util.function.Function;
import javax.annotation.Nullable;
import net.minecraft.Util;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.resources.ResourceLocation;
import software.bernie.geckolib.cache.object.BakedGeoModel;
import software.bernie.geckolib.cache.texture.AutoGlowingTexture;
import software.bernie.geckolib.core.animatable.GeoAnimatable;
import software.bernie.geckolib.renderer.GeoRenderer;
import software.bernie.geckolib.renderer.layer.AutoGlowingGeoLayer;

/**
 * As partes acesas no escuro (a textura {@code _glowmask}). A camada do GeckoLib não prepara a textura de sobreposição que
 * o shader mistura na cor: o que ela devolve depende da placa de vídeo, e em algumas a luz sai preta. Esta prepara, vale
 * pelos dois lados da face e grava a profundidade, para o que vier depois não aparecer por cima.
 *
 * <p>Sem máscara, não faz nada: o GeckoLib derruba o jogo quando a máscara existe e não tem nenhum pixel.
 */
public final class GlowLayer<T extends GeoAnimatable> extends AutoGlowingGeoLayer<T> {
    private final Map<ResourceLocation, Boolean> lit = new HashMap<>();

    public GlowLayer(GeoRenderer<T> renderer) {
        super(renderer);
    }

    @Override
    public void render(PoseStack poseStack, T animatable, BakedGeoModel bakedModel, @Nullable RenderType renderType,
                       MultiBufferSource bufferSource, @Nullable VertexConsumer buffer, float partialTick,
                       int packedLight, int packedOverlay) {
        if (lit(getTextureResource(animatable))) {
            super.render(poseStack, animatable, bakedModel, renderType, bufferSource, buffer, partialTick, packedLight,
                    packedOverlay);
        }
    }

    /** Se a textura tem máscara. A resposta fica guardada: perguntar a cada quadro abriria a lista de pacotes de recursos. */
    private boolean lit(ResourceLocation texture) {
        return lit.computeIfAbsent(texture, key -> Minecraft.getInstance().getResourceManager()
                .getResource(AutoGlowingTexture.appendToPath(key, "_glowmask")).isPresent());
    }

    @Override
    protected RenderType getRenderType(T animatable) {
        ResourceLocation texture = getTextureResource(animatable);
        AutoGlowingTexture.getRenderType(texture); // separa os pixels acesos da textura e registra a máscara
        return Type.GLOW.apply(AutoGlowingTexture.appendToPath(texture, "_glowmask"));
    }

    /** Estende {@link RenderType} só para alcançar os estados protegidos. */
    private static final class Type extends RenderType {
        private static final Function<ResourceLocation, RenderType> GLOW = Util.memoize(texture -> RenderType.create(
                "iceagesurvival_glow", DefaultVertexFormat.NEW_ENTITY, VertexFormat.Mode.QUADS, 256, false, true,
                CompositeState.builder()
                        .setShaderState(RENDERTYPE_ENTITY_TRANSLUCENT_EMISSIVE_SHADER)
                        .setTextureState(new TextureStateShard(texture, false, false))
                        .setTransparencyState(TRANSLUCENT_TRANSPARENCY)
                        .setCullState(NO_CULL)
                        .setOverlayState(OVERLAY)
                        .setWriteMaskState(COLOR_DEPTH_WRITE)
                        .createCompositeState(false)));

        private Type(String name, VertexFormat format, VertexFormat.Mode mode, int bufferSize, boolean affectsCrumbling,
                     boolean sortOnUpload, Runnable setup, Runnable clear) {
            super(name, format, mode, bufferSize, affectsCrumbling, sortOnUpload, setup, clear);
        }
    }
}
