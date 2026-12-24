package dev.madebyfelipe.iceagesurvival.client.firearm;

import com.mojang.blaze3d.platform.InputConstants;
import dev.madebyfelipe.iceagesurvival.client.control.GunInput;
import dev.madebyfelipe.iceagesurvival.client.control.ViewKick;
import dev.madebyfelipe.iceagesurvival.core.firearms.Firearm;
import dev.madebyfelipe.iceagesurvival.firearm.FirearmItem;
import dev.madebyfelipe.iceagesurvival.firearm.Firearms;
import dev.madebyfelipe.iceagesurvival.firearm.HandGun;
import dev.madebyfelipe.iceagesurvival.item.GunKinematics;
import dev.madebyfelipe.iceagesurvival.network.FirearmReloadPayload;
import dev.madebyfelipe.iceagesurvival.network.FirearmShotPayload;
import dev.madebyfelipe.iceagesurvival.network.ModPayloads;
import dev.madebyfelipe.iceagesurvival.network.ReloadRequestPayload;
import it.unimi.dsi.fastutil.ints.Int2DoubleOpenHashMap;
import it.unimi.dsi.fastutil.ints.Int2ObjectOpenHashMap;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraftforge.client.event.ClientPlayerNetworkEvent;
import net.minecraftforge.client.event.EntityRenderersEvent;
import net.minecraftforge.client.event.RenderHandEvent;
import net.minecraftforge.client.event.RegisterKeyMappingsEvent;
import net.minecraftforge.client.settings.IKeyConflictContext;
import net.minecraftforge.client.settings.KeyConflictContext;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.eventbus.api.IEventBus;
import org.lwjgl.glfw.GLFW;
import software.bernie.geckolib.animatable.GeoItem;
import software.bernie.geckolib.core.animation.AnimationController;

/**
 * O lado do cliente das armas de fogo (D58): a tecla de recarga, o contador de munição, o coice (na mão e na câmera),
 * a animação do tiro e da recarga nos modelos, os traçantes e a esfera do canhão. Chamado por
 * {@code IceAgeSurvivalClient#init}.
 */
public final class FirearmsClient {
    /** Só vale com uma arma na mão: a mesma tecla, sem arma ou segurada, traz o Analisador (D56). */
    private static final IKeyConflictContext WITH_GUN = new IKeyConflictContext() {
        @Override
        public boolean isActive() {
            Player player = Minecraft.getInstance().player;
            return KeyConflictContext.IN_GAME.isActive() && player != null && holding(player) != null;
        }

        @Override
        public boolean conflicts(IKeyConflictContext other) {
            return other == this;
        }
    };
    private static final KeyMapping RELOAD = new KeyMapping("key.iceagesurvival.reload", WITH_GUN,
            InputConstants.Type.KEYSYM.getOrCreate(GLFW.GLFW_KEY_R), "key.categories.iceagesurvival");

    /** Coice por arma: recuo e subida (blocos), cano para cima e torção (graus), e o chute da câmera. */
    public record Recoil(float back, float up, float pitch, float roll, float camera, float thirdPerson) {
    }

    /** Disparos mais antigos que isto são esquecidos: o coice já acabou. */
    private static final double SHOT_MEMORY_TICKS = 20.0;
    /** Último tiro de cada entidade (tick do mundo do cliente), para o coice em terceira pessoa. */
    private static final Int2DoubleOpenHashMap LAST_SHOT = new Int2DoubleOpenHashMap();
    /** Último tiro do jogador local por mão. */
    private static final double[] LOCAL_SHOT = {Double.NEGATIVE_INFINITY, Double.NEGATIVE_INFINITY};
    /** Para que lado a arma torceu no último tiro de cada mão, de −1 a 1. */
    private static final float[] KICK_SIDE = {0.0F, 0.0F};
    /** Recarga em curso de cada entidade: quando começou, quanto dura e em que mão. */
    private static final Int2ObjectOpenHashMap<Reload> RELOADS = new Int2ObjectOpenHashMap<>();

    private record Reload(double start, int ticks, boolean mainHand) {
    }

    private FirearmsClient() {
    }

    public static void init(IEventBus modEventBus) {
        FirearmItem.setClientShotHook(FirearmsClient::onLocalShot);
        FirearmShotPayload.setClientHandler(FirearmsClient::onShot);
        FirearmReloadPayload.setClientHandler(FirearmsClient::onReload);
        modEventBus.addListener(FirearmsClient::registerKeys);
        modEventBus.addListener(FirearmsClient::registerRenderers);
        modEventBus.addListener(Casings::registerProviders);
        MinecraftForge.EVENT_BUS.addListener(FirearmsClient::onClientTick);
        MinecraftForge.EVENT_BUS.addListener(FirearmsClient::onRenderHand);
        MinecraftForge.EVENT_BUS.addListener(FirearmsClient::onLoggingOut);
        MinecraftForge.EVENT_BUS.addListener(Casings::onClientTick);
        MinecraftForge.EVENT_BUS.addListener(FirearmTracers::onClientTick);
        MinecraftForge.EVENT_BUS.addListener(FirearmTracers::onRenderLevel);
    }

    private static void registerKeys(RegisterKeyMappingsEvent event) {
        event.register(RELOAD);
    }

    private static void registerRenderers(EntityRenderersEvent.RegisterRenderers event) {
        event.registerEntityRenderer(Firearms.SOLID_CANNON_SHOT.get(), SolidCannonShotRenderer::new);
    }

    public static Recoil recoil(Firearm gun) {
        return switch (gun) {
            case HANDGUN -> new Recoil(0.09F, 0.02F, 9.0F, 3.0F, 1.5F, 0.30F);
            case SHOTGUN -> new Recoil(0.20F, 0.03F, 13.0F, 4.0F, 5.0F, 0.50F);
            case SUBMACHINE_GUN -> new Recoil(0.05F, 0.006F, 2.2F, 2.0F, 0.55F, 0.12F);
            case HEAVY_MACHINE_GUN -> new Recoil(0.08F, 0.010F, 2.8F, 2.4F, 1.1F, 0.16F);
            case SOLID_CANNON -> new Recoil(0.16F, 0.03F, 8.0F, 2.0F, 2.6F, 0.40F);
            case ANTI_TANK_RIFLE -> new Recoil(0.30F, 0.04F, 15.0F, 4.0F, 8.5F, 0.70F);
        };
    }

    // ---- tiros ----

    /** O jogador local atirou: coice, chute da câmera e a animação, sem esperar o servidor. */
    private static void onLocalShot(Player player, InteractionHand hand, ItemStack stack, Firearm gun) {
        double now = now(0.0F);
        LOCAL_SHOT[hand.ordinal()] = now;
        KICK_SIDE[hand.ordinal()] = player.getRandom().nextFloat() * 2.0F - 1.0F;
        remember(player.getId(), now);
        Recoil recoil = recoil(gun);
        // Mirando, o corpo segura parte do coice.
        double kick = recoil.camera() * (HandGun.aiming(player) ? 0.7 : 1.0);
        ViewKick.add(kick, (player.getRandom().nextFloat() - 0.5F) * kick * 0.5);
        if (gun != Firearm.SUBMACHINE_GUN) {
            player.setSprinting(false);
        }
        trigger(player, stack, "fire");
    }

    /** Chegou um tiro: traçantes e, se foi outro jogador, o coice e a animação na arma dele. */
    private static void onShot(FirearmShotPayload payload) {
        Minecraft minecraft = Minecraft.getInstance();
        if (minecraft.level == null) {
            return;
        }
        boolean self = minecraft.player != null && minecraft.player.getId() == payload.shooterId();
        FirearmTracers.receive(payload, self);
        if (!self) {
            remember(payload.shooterId(), now(0.0F));
            Entity shooter = minecraft.level.getEntity(payload.shooterId());
            if (shooter instanceof LivingEntity living) {
                trigger(living, living.getItemInHand(payload.mainHand() ? InteractionHand.MAIN_HAND
                        : InteractionHand.OFF_HAND), "fire");
            }
        }
    }

    /** Alguém começou a recarregar: a animação na arma e, para o próprio jogador, a inclinação da primeira pessoa. */
    private static void onReload(FirearmReloadPayload payload) {
        Minecraft minecraft = Minecraft.getInstance();
        if (minecraft.level == null) {
            return;
        }
        if (minecraft.player != null && minecraft.player.getId() == payload.shooterId()) {
            GunInput.onReload(payload.ticks());
        }
        Entity shooter = minecraft.level.getEntity(payload.shooterId());
        if (payload.ticks() <= 0) {
            RELOADS.remove(payload.shooterId());
            // Largou no meio: o resto do som e do movimento não acontece.
            minecraft.getSoundManager().stop(Firearms.RELOAD_SOUNDS.get(payload.gun()).get().getLocation(),
                    SoundSource.PLAYERS);
            if (shooter instanceof LivingEntity living) {
                ItemStack stack = living.getItemInHand(payload.mainHand() ? InteractionHand.MAIN_HAND
                        : InteractionHand.OFF_HAND);
                if (stack.getItem() instanceof FirearmItem item) {
                    AnimationController<?> controller = item.getAnimatableInstanceCache()
                            .getManagerForId(GeoItem.getId(stack)).getAnimationControllers().get(FirearmItem.CONTROLLER);
                    if (controller != null) {
                        controller.stop();
                    }
                }
            }
            return;
        }
        RELOADS.put(payload.shooterId(), new Reload(now(0.0F), payload.ticks(), payload.mainHand()));
        if (shooter instanceof LivingEntity living) {
            trigger(living, living.getItemInHand(payload.mainHand() ? InteractionHand.MAIN_HAND
                    : InteractionHand.OFF_HAND), FirearmItem.reloadAnimation(payload.gun(), payload.need()));
        }
    }

    private static void trigger(LivingEntity holder, ItemStack stack, String animation) {
        if (stack.getItem() instanceof FirearmItem item) {
            long id = GeoItem.getId(stack);
            if (id != Long.MAX_VALUE) {
                item.triggerAnim(holder, id, FirearmItem.CONTROLLER, animation);
            }
        }
    }

    private static void remember(int entityId, double now) {
        LAST_SHOT.int2DoubleEntrySet().removeIf(entry -> now - entry.getDoubleValue() > SHOT_MEMORY_TICKS);
        LAST_SHOT.put(entityId, now);
    }

    private static double now(float partialTick) {
        Minecraft minecraft = Minecraft.getInstance();
        return minecraft.level == null ? 0.0 : minecraft.level.getGameTime() + partialTick;
    }

    /** O coice dos braços em terceira pessoa, em radianos. */
    static float thirdPersonKick(LivingEntity entity) {
        double shot = LAST_SHOT.getOrDefault(entity.getId(), Double.NEGATIVE_INFINITY);
        double kick = GunKinematics.kick(now(Minecraft.getInstance().getPartialTick()) - shot);
        if (kick <= 0.0) {
            return 0.0F;
        }
        Firearm gun = entity.getMainHandItem().getItem() instanceof FirearmItem item ? item.gun()
                : entity.getOffhandItem().getItem() instanceof FirearmItem item ? item.gun() : Firearm.HANDGUN;
        return (float) kick * recoil(gun).thirdPerson();
    }

    static float kickSide(InteractionHand hand) {
        return KICK_SIDE[hand.ordinal()];
    }

    /** O coice da primeira pessoa nesta mão, de 0 a 1. */
    static double firstPersonKick(InteractionHand hand, float partialTick) {
        return GunKinematics.kick(now(partialTick) - LOCAL_SHOT[hand.ordinal()]);
    }

    /** Fração da recarga do jogador nesta mão (0 a 1), ou −1 se não está recarregando. */
    static double reloadProgress(Player player, InteractionHand hand, float partialTick) {
        Reload reload = RELOADS.get(player.getId());
        if (reload == null || reload.mainHand() != (hand == InteractionHand.MAIN_HAND)) {
            return -1.0;
        }
        double progress = (now(partialTick) - reload.start()) / reload.ticks();
        return progress >= 1.0 || progress < 0.0 ? -1.0 : progress;
    }

    // ---- tecla, movimento e HUD ----

    /** A arma ocupa as duas mãos: o que está na outra não se desenha. Com o olho na luneta, nem ela. */
    private static void onRenderHand(RenderHandEvent event) {
        Player player = Minecraft.getInstance().player;
        if (player == null || !(player.getMainHandItem().getItem() instanceof FirearmItem)) {
            return;
        }
        if (event.getHand() == InteractionHand.OFF_HAND || ScopeOverlay.active(player, event.getPartialTick())) {
            event.setCanceled(true);
        }
    }

    private static void onClientTick(TickEvent.ClientTickEvent event) {
        if (event.phase != TickEvent.Phase.END) {
            return;
        }
        Minecraft minecraft = Minecraft.getInstance();
        double now = now(0.0F);
        RELOADS.int2ObjectEntrySet().removeIf(entry -> now - entry.getValue().start() > entry.getValue().ticks());
        while (RELOAD.consumeClick()) {
            LocalPlayer player = minecraft.player;
            if (player != null && minecraft.screen == null && holding(player) != null) {
                ModPayloads.sendToServer(new ReloadRequestPayload());
            }
        }
    }

    /** A arma de fogo na mão (a principal primeiro), ou {@code null}. */
    private static ItemStack holding(Player player) {
        if (player.getMainHandItem().getItem() instanceof FirearmItem) {
            return player.getMainHandItem();
        }
        return player.getOffhandItem().getItem() instanceof FirearmItem ? player.getOffhandItem() : null;
    }

    /**
     * O que o painel da arma mostra.
     *
     * @param reserve   munição na mochila; −1 no criativo, sem fim
     * @param reloading andamento da recarga de 0 a 1, ou −1 fora dela
     */
    public record Ammo(ItemStack stack, int rounds, int magazine, int reserve, double reloading) {
    }

    /** A leitura da arma de fogo na mão, ou {@code null} sem nenhuma. */
    @javax.annotation.Nullable
    public static Ammo ammo(Player player, float partialTick) {
        ItemStack stack = holding(player);
        if (stack == null || !(stack.getItem() instanceof FirearmItem item)) {
            return null;
        }
        Firearm gun = item.gun();
        int reserve = player.getAbilities().instabuild ? -1
                : dev.madebyfelipe.iceagesurvival.firearm.FirearmShots.reserve(player, gun);
        return new Ammo(stack, FirearmItem.rounds(stack), gun.magazine(), reserve,
                reloadProgress(player, player.getMainHandItem() == stack ? InteractionHand.MAIN_HAND
                        : InteractionHand.OFF_HAND, partialTick));
    }

    private static void onLoggingOut(ClientPlayerNetworkEvent.LoggingOut event) {
        LAST_SHOT.clear();
        RELOADS.clear();
        LOCAL_SHOT[0] = Double.NEGATIVE_INFINITY;
        LOCAL_SHOT[1] = Double.NEGATIVE_INFINITY;
        FirearmTracers.clear();
        Casings.clear();
    }
}
