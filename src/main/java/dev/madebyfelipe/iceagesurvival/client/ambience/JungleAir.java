package dev.madebyfelipe.iceagesurvival.client.ambience;

import dev.madebyfelipe.iceagesurvival.network.HushPayload;
import dev.madebyfelipe.iceagesurvival.registry.ModParticles;
import dev.madebyfelipe.iceagesurvival.world.CaveMonsters;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.client.resources.sounds.BiomeAmbientSoundsHandler;
import net.minecraft.client.resources.sounds.Sound;
import net.minecraft.client.resources.sounds.SoundInstance;
import net.minecraft.client.resources.sounds.TickableSoundInstance;
import net.minecraft.client.sounds.SoundManager;
import net.minecraft.client.sounds.WeighedSoundEvents;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.LightLayer;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraftforge.client.event.ClientPlayerNetworkEvent;
import net.minecraftforge.client.event.RegisterParticleProvidersEvent;
import net.minecraftforge.client.event.sound.PlaySoundEvent;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.eventbus.api.IEventBus;

/**
 * O ar da mata: as folhas que mostram para onde sopra o vento, e o silêncio. Quando um predador espreita, os insetos e as
 * aves se calam antes de ele aparecer: não há aviso na tela, só isto.
 */
public final class JungleAir {
    /** Em um segundo o som some; para voltar leva bem mais. */
    private static final float FALL = 0.035F;
    private static final float RISE = 0.006F;
    /** No silêncio fica este fio de som. */
    private static final float LEFT = 0.04F;
    private static final int REACH = 14;

    private static float target;
    private static float hush;

    private JungleAir() {
    }

    public static void register(IEventBus modBus, IEventBus events) {
        modBus.addListener(JungleAir::onProviders);
        events.addListener(JungleAir::onTick);
        events.addListener(JungleAir::onSound);
        events.addListener(JungleAir::onLeave);
        HushPayload.setClientHandler(payload -> target = Mth.clamp(payload.amount(), 0.0F, 1.0F));
    }

    private static void onProviders(RegisterParticleProvidersEvent event) {
        event.registerSpriteSet(ModParticles.DRIFT.get(), DriftParticle.Provider::new);
    }

    private static void onLeave(ClientPlayerNetworkEvent.LoggingOut event) {
        target = 0.0F;
        hush = 0.0F;
    }

    /** Volume que sobra para os sons da mata. */
    static float loudness() {
        return 1.0F - hush * (1.0F - LEFT);
    }

    private static void onTick(TickEvent.ClientTickEvent event) {
        Minecraft minecraft = Minecraft.getInstance();
        if (event.phase != TickEvent.Phase.END || minecraft.level == null || minecraft.player == null
                || minecraft.isPaused()) {
            return;
        }
        hush = target > hush ? Math.min(target, hush + FALL) : Math.max(target, hush - RISE);
        leaves(minecraft, minecraft.player);
    }

    private static void leaves(Minecraft minecraft, LocalPlayer player) {
        RandomSource random = minecraft.level.random;
        if (random.nextInt(3) != 0 || !minecraft.level.getBiome(player.blockPosition()).is(CaveMonsters.CRETACEOUS)) {
            return;
        }
        BlockPos at = player.blockPosition().offset(random.nextInt(REACH * 2 + 1) - REACH, random.nextInt(7) - 1,
                random.nextInt(REACH * 2 + 1) - REACH);
        // Só ao ar livre ou debaixo de copa, nunca dentro de casa ou caverna.
        if (minecraft.level.getBlockState(at).isAir() && (minecraft.level.getBrightness(LightLayer.SKY, at) > 9
                || at.getY() >= minecraft.level.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, at.getX(), at.getZ()))) {
            minecraft.level.addParticle(ModParticles.DRIFT.get(), at.getX() + random.nextDouble(),
                    at.getY() + random.nextDouble(), at.getZ() + random.nextDouble(), 0.0, 0.0, 0.0);
        }
    }

    private static void onSound(PlaySoundEvent event) {
        SoundInstance sound = event.getSound();
        if (sound instanceof BiomeAmbientSoundsHandler.LoopSoundInstance loop) {
            event.setSound(new Hushed(loop));
        } else if (sound != null && sound.getSource() == SoundSource.AMBIENT && hush > 0.3F
                && sound.getLocation().getPath().startsWith("ambient.") && Math.random() < hush) {
            // O chamado distante também não vem.
            event.setSound(null);
        }
    }

    /** O som contínuo do bioma, com o volume que a mata deixa. */
    private record Hushed(TickableSoundInstance loop) implements TickableSoundInstance {
        @Override
        public boolean isStopped() {
            return loop.isStopped();
        }

        @Override
        public void tick() {
            loop.tick();
        }

        @Override
        public float getVolume() {
            return loop.getVolume() * loudness();
        }

        @Override
        public ResourceLocation getLocation() {
            return loop.getLocation();
        }

        @Override
        public WeighedSoundEvents resolve(SoundManager manager) {
            return loop.resolve(manager);
        }

        @Override
        public Sound getSound() {
            return loop.getSound();
        }

        @Override
        public SoundSource getSource() {
            return loop.getSource();
        }

        @Override
        public boolean isLooping() {
            return loop.isLooping();
        }

        @Override
        public boolean isRelative() {
            return loop.isRelative();
        }

        @Override
        public int getDelay() {
            return loop.getDelay();
        }

        @Override
        public float getPitch() {
            return loop.getPitch();
        }

        @Override
        public double getX() {
            return loop.getX();
        }

        @Override
        public double getY() {
            return loop.getY();
        }

        @Override
        public double getZ() {
            return loop.getZ();
        }

        @Override
        public Attenuation getAttenuation() {
            return loop.getAttenuation();
        }

        @Override
        public boolean canStartSilent() {
            return true;
        }

        @Override
        public boolean canPlaySound() {
            return loop.canPlaySound();
        }
    }
}
