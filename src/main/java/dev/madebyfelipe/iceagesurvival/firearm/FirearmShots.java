package dev.madebyfelipe.iceagesurvival.firearm;

import com.github.darkpred.morehitboxes.api.MultiPart;
import dev.madebyfelipe.iceagesurvival.biotech.Biotech;
import dev.madebyfelipe.iceagesurvival.biotech.SilencerItem;
import dev.madebyfelipe.iceagesurvival.core.firearms.AmmoFamily;
import dev.madebyfelipe.iceagesurvival.effect.BleedingEffect;
import dev.madebyfelipe.iceagesurvival.core.firearms.Ballistics;
import dev.madebyfelipe.iceagesurvival.core.firearms.Firearm;
import dev.madebyfelipe.iceagesurvival.item.TranqRifleItem;
import dev.madebyfelipe.iceagesurvival.hunted.Noise;
import dev.madebyfelipe.iceagesurvival.network.FirearmShotPayload;
import dev.madebyfelipe.iceagesurvival.network.ModPayloads;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.function.Predicate;
import javax.annotation.Nullable;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.OwnableEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.entity.PartEntity;

/**
 * O tiro no servidor (D58); o gatilho e a recarga ficam em {@link GunControls}.
 *
 * <p>As armas de bala são instantâneas (hitscan), como o rifle tranquilizante: um raio do olho na direção do olhar
 * (com o desvio da arma), parado no primeiro bloco sólido. A escopeta solta {@link Firearm#pellets()} raios, e cada bicho
 * leva na medida dos grãos que pegaram nele. Cabeça, pescoço e cauda contam diferente do corpo. O rifle antitanque
 * atravessa todas as criaturas na linha. O canhão sólido lança a esfera ({@link SolidCannonShot}).
 *
 * <p>O tiro passa pelas criaturas domesticadas do próprio atirador e pela montaria dele, sem feri-las.
 */
public final class FirearmShots {
    /** Recuo do antitanque: "tão forte que é preciso parar para atirar". */
    private static final double ANTI_TANK_RECOIL = 0.45;

    /** A bala serrilhada: até este nível de sangramento, por este tempo. */
    private static final int SERRATED_CAP = 3;
    private static final int SERRATED_TICKS = 120;

    private FirearmShots() {
    }

    /** Um trecho do tiro: até onde foi e o que atingiu no fim. */
    public record Segment(Vec3 end, FirearmShotPayload.Impact impact) {
    }

    /** Onde um raio pegou numa criatura. */
    private record Touch(LivingEntity body, double distance, Ballistics.Zone zone) {
    }

    /** O que um raio pegou, do mais perto para o mais longe, e onde ele parou. */
    private record Trace(Vec3 end, List<Touch> targets, boolean hitBlock) {
    }

    /** A soma dos raios que pegaram numa criatura no mesmo tiro. */
    private static final class Wound {
        private int hits;
        private int inHead;
        private double distance = Double.MAX_VALUE;
        private Ballistics.Zone zone = Ballistics.Zone.BODY;

        private void add(Touch touch) {
            hits++;
            distance = Math.min(distance, touch.distance());
            zone = touch.zone();
            inHead += touch.zone() == Ballistics.Zone.HEAD ? 1 : 0;
        }

        /** A bala pega num lugar só; o chumbo, na cabeça se metade dele foi lá. */
        private Ballistics.Zone zone() {
            return hits == 1 ? zone : inHead * 2 >= hits ? Ballistics.Zone.HEAD : Ballistics.Zone.BODY;
        }
    }

    /** Depois de entrar na caixa do corpo, até onde o raio ainda procura a parte certa (blocos). */
    private static final double PART_DEPTH = 1.5;

    /**
     * @param serrated bala de ponta serrilhada: o ferimento sangra
     * @param silenced com silenciador: o estampido só se ouve de perto
     */
    public static void fire(ServerLevel level, Player player, InteractionHand hand, Firearm gun, boolean serrated,
                            boolean silenced) {
        Vec3 eye = player.getEyePosition();
        Vec3 look = player.getViewVector(1.0F);
        Vec3 muzzle = TranqRifleItem.muzzle(player, hand);
        level.playSound(null, player.getX(), player.getY(), player.getZ(), silenced
                        ? Biotech.SILENCED_SHOT.get() : Firearms.SHOT_SOUNDS.get(gun).get(), SoundSource.PLAYERS,
                silenced ? 0.7F : volume(gun), 0.95F + level.getRandom().nextFloat() * 0.1F);
        Noise.make(level, muzzle, gun.loudness() * (silenced ? SilencerItem.LOUDNESS : 1.0), player);

        if (gun == Firearm.SOLID_CANNON) {
            SolidCannonShot shot = new SolidCannonShot(level, player, muzzle, look);
            level.addFreshEntity(shot);
            ModPayloads.sendToTrackingAndSelf(player, new FirearmShotPayload(player.getId(), gun,
                    hand == InteractionHand.MAIN_HAND, muzzle, List.of()));
            return;
        }

        Map<LivingEntity, Wound> struck = new LinkedHashMap<>();
        List<Segment> segments = new ArrayList<>();
        RandomSource random = level.getRandom();
        double spread = gun.spread(HandGun.aiming(player));
        for (int pellet = 0; pellet < gun.pellets(); pellet++) {
            Vec3 direction = deviate(look, spread, random);
            Trace trace = trace(level, player, eye, direction, gun.range(), gun.piercing());
            for (Touch touch : trace.targets()) {
                struck.computeIfAbsent(touch.body(), body -> new Wound()).add(touch);
            }
            FirearmShotPayload.Impact impact = !trace.targets().isEmpty() && !gun.piercing()
                    ? FirearmShotPayload.Impact.ENTITY
                    : trace.hitBlock() ? FirearmShotPayload.Impact.BLOCK : FirearmShotPayload.Impact.NONE;
            segments.add(new Segment(trace.end(), impact));
        }
        struck.forEach((body, wound) -> {
            if (FirearmHits.hit(level, player, body, gun, wound.distance, eye, wound.hits, wound.zone()) && serrated) {
                BleedingEffect.cut(body, player, 1, SERRATED_CAP, SERRATED_TICKS);
            }
        });
        if (gun == Firearm.ANTI_TANK_RIFLE) {
            player.push(-look.x * ANTI_TANK_RECOIL, Math.max(0.0, -look.y * ANTI_TANK_RECOIL) * 0.5,
                    -look.z * ANTI_TANK_RECOIL);
            player.hurtMarked = true;
        }
        ModPayloads.sendToTrackingAndSelf(player, new FirearmShotPayload(player.getId(), gun,
                hand == InteractionHand.MAIN_HAND, muzzle, segments));
    }

    private static float volume(Firearm gun) {
        return switch (gun) {
            case SUBMACHINE_GUN -> 1.2F;
            case HANDGUN -> 1.6F;
            case SHOTGUN, SOLID_CANNON -> 2.4F;
            case HEAVY_MACHINE_GUN -> 2.8F;
            case ANTI_TANK_RIFLE -> 4.0F;
        };
    }

    /** A direção do olhar com um desvio aleatório de até {@code degrees} (o cone da arma). */
    public static Vec3 deviate(Vec3 look, double degrees, RandomSource random) {
        if (degrees <= 0.0) {
            return look;
        }
        // Um ponto no disco da base do cone, uniforme na área: raio pela raiz.
        double radius = Math.tan(Math.toRadians(degrees)) * Math.sqrt(random.nextDouble());
        double angle = random.nextDouble() * Mth.TWO_PI;
        Vec3 side = Math.abs(look.y) > 0.99 ? new Vec3(1, 0, 0) : look.cross(new Vec3(0, 1, 0)).normalize();
        Vec3 up = side.cross(look).normalize();
        return look.add(side.scale(Math.cos(angle) * radius)).add(up.scale(Math.sin(angle) * radius)).normalize();
    }

    /**
     * O raio de um tiro: para no primeiro bloco sólido e pega as criaturas vivas antes dele (só a mais próxima, se a
     * arma não atravessa). Partes do More Hitboxes contam como o corpo. Fica de fora quem atira, a pilha de montaria
     * dele e as criaturas domesticadas dele.
     */
    private static Trace trace(Level level, Player shooter, Vec3 eye, Vec3 direction, double range, boolean piercing) {
        Vec3 far = eye.add(direction.scale(range));
        BlockHitResult block = level.clip(new ClipContext(eye, far, ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE,
                shooter));
        boolean hitBlock = block.getType() != HitResult.Type.MISS;
        Vec3 end = hitBlock ? block.getLocation() : far;

        Entity ownStack = shooter.getRootVehicle();
        UUID owner = shooter.getUUID();
        Map<LivingEntity, Double> found = new LinkedHashMap<>();
        Map<LivingEntity, Touch> parts = new LinkedHashMap<>();
        Predicate<Entity> candidates = entity -> !entity.isSpectator()
                && (entity instanceof LivingEntity || entity instanceof PartEntity<?>);
        for (Entity candidate : level.getEntities(shooter, new AABB(eye, end).inflate(1.0), candidates)) {
            LivingEntity body = body(candidate);
            if (body == null || body == shooter || !body.isAlive() || !candidate.isPickable()
                    || body.getRootVehicle() == ownStack
                    || body instanceof OwnableEntity pet && owner.equals(pet.getOwnerUUID())) {
                continue;
            }
            AABB box = candidate.getBoundingBox().inflate(candidate.getPickRadius());
            Optional<Vec3> crossing = box.contains(eye) ? Optional.of(eye) : box.clip(eye, end);
            if (crossing.isPresent()) {
                double distance = eye.distanceTo(crossing.get());
                found.merge(body, distance, Math::min);
                if (candidate instanceof MultiPart<?> part) {
                    Touch touch = new Touch(body, distance, Ballistics.Zone.of(part.getPartName()));
                    parts.merge(body, touch, (old, now) -> now.distance() < old.distance() ? now : old);
                }
            }
        }
        List<Touch> targets = new ArrayList<>();
        found.forEach((body, distance) -> {
            Touch part = parts.get(body);
            targets.add(part != null && part.distance() <= distance + PART_DEPTH
                    ? new Touch(body, distance, part.zone())
                    : new Touch(body, distance, zone(body, eye, direction)));
        });
        targets.sort(Comparator.comparingDouble(Touch::distance));
        if (!piercing && !targets.isEmpty()) {
            targets.subList(1, targets.size()).clear();
            end = eye.add(direction.scale(targets.get(0).distance()));
        }
        return new Trace(end, targets, hitBlock);
    }

    /** Quem não tem o corpo dividido em partes: é cabeça se o raio passa rente aos olhos. */
    private static Ballistics.Zone zone(LivingEntity body, Vec3 eye, Vec3 direction) {
        Vec3 toHead = body.getEyePosition().subtract(eye);
        double along = Math.max(0.0, toHead.dot(direction));
        double miss = toHead.subtract(direction.scale(along)).length();
        return miss <= 0.1 + body.getBbHeight() * 0.13 ? Ballistics.Zone.HEAD : Ballistics.Zone.BODY;
    }

    @Nullable
    private static LivingEntity body(Entity entity) {
        Entity root = entity instanceof PartEntity<?> part ? part.getParent() : entity;
        return root instanceof LivingEntity living ? living : null;
    }

    /** Puxou o gatilho sem munição para recarregar: o clique seco e o aviso. */
    static void dryClick(Player player, Firearm gun) {
        player.level().playSound(null, player.getX(), player.getY(), player.getZ(), Firearms.EMPTY.get(),
                SoundSource.PLAYERS, 0.8F, 1.0F);
        player.displayClientMessage(Component.translatable("item.iceagesurvival.firearm.no_ammo",
                Firearms.ammo(gun.ammo()).getDescription()), true);
    }

    /** Tudo o que há na mochila para esta arma, com as balas serrilhadas. */
    public static int reserve(Player player, Firearm gun) {
        int plain = player.getInventory().countItem(Firearms.ammo(gun.ammo()));
        return gun.ammo() == AmmoFamily.LIGHT_ROUNDS
                ? plain + player.getInventory().countItem(Biotech.SERRATED_ROUNDS.get()) : plain;
    }

    /** Põe no pente até {@code count} tiros da mochila: primeiro as balas serrilhadas, se a arma as aceita. */
    static void load(Player player, ItemStack stack, Firearm gun, int count) {
        if (player.getAbilities().instabuild) {
            FirearmItem.load(stack, 0, count);
            return;
        }
        int serrated = gun.ammo() == AmmoFamily.LIGHT_ROUNDS ? take(player, Biotech.SERRATED_ROUNDS.get(), count) : 0;
        FirearmItem.load(stack, serrated, take(player, Firearms.ammo(gun.ammo()), count - serrated));
    }

    /** Tira até {@code count} da munição do inventário; devolve quanto tirou. */
    static int take(Player player, Item ammo, int count) {
        int taken = 0;
        for (int slot = 0; slot < player.getInventory().getContainerSize() && taken < count; slot++) {
            ItemStack stack = player.getInventory().getItem(slot);
            if (stack.is(ammo)) {
                int used = Math.min(count - taken, stack.getCount());
                stack.shrink(used);
                taken += used;
            }
        }
        return taken;
    }
}
