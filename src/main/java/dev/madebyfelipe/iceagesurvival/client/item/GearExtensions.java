package dev.madebyfelipe.iceagesurvival.client.item;

import dev.madebyfelipe.iceagesurvival.IceAgeSurvival;
import dev.madebyfelipe.iceagesurvival.biotech.GearItem;
import dev.madebyfelipe.iceagesurvival.client.GlowLayer;
import net.minecraft.client.model.HumanoidModel;
import net.minecraft.client.renderer.BlockEntityWithoutLevelRenderer;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraftforge.client.extensions.common.IClientItemExtensions;
import software.bernie.geckolib.animatable.GeoItem;
import software.bernie.geckolib.constant.DataTickets;
import software.bernie.geckolib.core.animation.AnimationState;
import software.bernie.geckolib.model.GeoModel;
import software.bernie.geckolib.renderer.GeoArmorRenderer;
import software.bernie.geckolib.renderer.GeoItemRenderer;

/** O que o cliente faz com os itens 3D da biotecnologia: vestidos no corpo ou na mão. */
public final class GearExtensions {
    private GearExtensions() {
    }

    /** Se quem veste o planador está voando com ele. */
    public static boolean flying(AnimationState<?> state) {
        return state.getData(DataTickets.ENTITY) instanceof LivingEntity wearer && wearer.isFallFlying();
    }

    /** Vestido no corpo. Chamado no construtor do item: o modelo só é lido na hora de desenhar. */
    public static IClientItemExtensions worn(GearItem item) {
        return new IClientItemExtensions() {
            private Worn renderer;

            @Override
            public HumanoidModel<?> getHumanoidArmorModel(LivingEntity entity, ItemStack stack, EquipmentSlot slot,
                                                          HumanoidModel<?> original) {
                if (renderer == null) {
                    renderer = new Worn(item);
                }
                renderer.prepForRender(entity, stack, slot, original);
                return renderer;
            }
        };
    }

    /** Na mão, sem animação. */
    public static IClientItemExtensions held(String name) {
        return new IClientItemExtensions() {
            private BlockEntityWithoutLevelRenderer renderer;

            @Override
            public BlockEntityWithoutLevelRenderer getCustomRenderer() {
                if (renderer == null) {
                    renderer = held(new Paths<>("geo/item/" + name, "textures/item/" + name + "_3d", "animations/item/" + name));
                }
                return renderer;
            }

            private <T extends Item & GeoItem> BlockEntityWithoutLevelRenderer held(GeoModel<T> model) {
                GeoItemRenderer<T> made = new GeoItemRenderer<>(model);
                made.addRenderLayer(new GlowLayer<>(made));
                return made;
            }
        };
    }

    public static IClientItemExtensions tracker() {
        return new IClientItemExtensions() {
            private MotionTrackerRenderer renderer;

            @Override
            public BlockEntityWithoutLevelRenderer getCustomRenderer() {
                if (renderer == null) {
                    renderer = new MotionTrackerRenderer();
                }
                return renderer;
            }
        };
    }

    /** O modelo de cada traje, preso aos ossos do corpo ({@code tools/gen_biotech_gear.py}). */
    private static final class Worn extends GeoArmorRenderer<GearItem> {
        private final boolean wholeBody;

        Worn(GearItem item) {
            super(new Paths<>("geo/gear/" + item.model(), "textures/gear/" + item.model(), "animations/gear/" + item.model()));
            wholeBody = item.model().equals("foliage_suit");
            addRenderLayer(new GlowLayer<>(this));
        }

        /** A roupa de folhagem cobre dos ombros aos pés, e a cabeça de quem não tem capacete. */
        @Override
        protected void applyBoneVisibilityBySlot(EquipmentSlot slot) {
            super.applyBoneVisibilityBySlot(slot);
            if (wholeBody) {
                setBoneVisible(rightLeg, true);
                setBoneVisible(leftLeg, true);
                setBoneVisible(head, !(currentEntity instanceof LivingEntity wearer)
                        || wearer.getItemBySlot(EquipmentSlot.HEAD).isEmpty());
            }
        }
    }

    /** Caminhos fixos, sem o que o GeckoLib deduz do nome. */
    static final class Paths<T extends software.bernie.geckolib.core.animatable.GeoAnimatable> extends GeoModel<T> {
        private final ResourceLocation geo;
        private final ResourceLocation texture;
        private final ResourceLocation animation;

        Paths(String geo, String texture, String animation) {
            this.geo = IceAgeSurvival.id(geo + ".geo.json");
            this.texture = IceAgeSurvival.id(texture + ".png");
            this.animation = IceAgeSurvival.id(animation + ".animation.json");
        }

        @Override
        public ResourceLocation getModelResource(T animatable) {
            return geo;
        }

        @Override
        public ResourceLocation getTextureResource(T animatable) {
            return texture;
        }

        @Override
        public ResourceLocation getAnimationResource(T animatable) {
            return animation;
        }
    }
}
