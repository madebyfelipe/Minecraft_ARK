package dev.madebyfelipe.iceagesurvival.client.dev;

import com.mojang.blaze3d.platform.NativeImage;
import com.mojang.logging.LogUtils;
import dev.madebyfelipe.iceagesurvival.core.motion.Gait;
import dev.madebyfelipe.iceagesurvival.entity.LandCreature;
import java.io.BufferedOutputStream;
import java.io.File;
import java.io.IOException;
import java.io.OutputStream;
import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import java.nio.file.Files;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.Util;
import net.minecraft.client.Minecraft;
import net.minecraft.client.Screenshot;
import net.minecraft.server.MinecraftServer;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.event.TickEvent;
import org.jetbrains.annotations.Nullable;
import org.slf4j.Logger;

/**
 * O vídeo do {@link SceneCapture}: enquanto grava, o relógio do jogo só anda um trinta avos de segundo por quadro
 * desenhado, então o filme sai liso por mais devagar que a máquina desenhe. Cliente e servidor leem o mesmo relógio. Cada
 * quadro vai direto para o {@code ffmpeg}, que precisa estar instalado.
 *
 * <p>Também dirige a cena: câmera que acompanha um bicho e bichos sem vontade própria, que andam para onde o roteiro manda.
 */
final class SceneFilm {
    private static final Logger LOGGER = LogUtils.getLogger();
    private static final int FPS = 30;
    private static final long FRAME_NANOS = 1_000_000_000L / FPS;
    /** O máximo que um quadro espera o servidor alcançá-lo, em milissegundos de verdade. */
    private static final long SERVER_PATIENCE = 2000L;

    /** Alguém andando: até onde e a que velocidade, em metros por segundo. */
    private record Walk(Mob mob, Vec3 goal, double speed) {
    }

    private final List<Walk> walks = new ArrayList<>();
    private final List<String> captions = new ArrayList<>();
    @Nullable
    private Process encoder;
    @Nullable
    private OutputStream pipe;
    private File file;
    private long clock;
    private int frames;
    private int firstServerTick;
    private byte[] buffer = new byte[0];

    @Nullable
    private String followed;
    private double orbit;
    private double distance;
    private double height;
    private double spin;
    private long cameraStart;
    @Nullable
    private Vec3 focus;

    SceneFilm() {
        MinecraftForge.EVENT_BUS.addListener(this::onRender);
        MinecraftForge.EVENT_BUS.addListener(this::onServerTick);
    }

    // ---- Gravação ----

    void start(Minecraft minecraft, File target) {
        var screen = minecraft.getMainRenderTarget();
        file = target;
        try {
            encoder = new ProcessBuilder("ffmpeg", "-y", "-loglevel", "error", "-f", "rawvideo", "-pix_fmt", "rgba", "-s",
                    screen.width + "x" + screen.height, "-r", String.valueOf(FPS), "-i", "-", "-c:v", "libx264", "-preset",
                    "veryfast", "-crf", "16", "-pix_fmt", "yuv420p", target.getPath())
                    .redirectErrorStream(true).redirectOutput(new File(target.getPath() + ".log")).start();
            pipe = new BufferedOutputStream(encoder.getOutputStream(), 1 << 20);
        } catch (IOException exception) {
            LOGGER.error("cena: sem ffmpeg, sem vídeo", exception);
            return;
        }
        frames = 0;
        captions.clear();
        clock = Util.getNanos();
        Util.timeSource = () -> clock;
        firstServerTick = minecraft.getSingleplayerServer().getTickCount();
        cameraStart = clock;
    }

    /** Fecha o arquivo e solta o relógio, sem deixá-lo voltar no tempo. */
    void stop() {
        if (pipe == null) {
            return;
        }
        try {
            pipe.close();
            encoder.waitFor();
            Files.write(new File(file.getPath() + ".legendas").toPath(), captions);
        } catch (IOException exception) {
            LOGGER.error("cena: vídeo não fechado", exception);
        } catch (InterruptedException exception) {
            Thread.currentThread().interrupt();
        }
        pipe = null;
        long ahead = clock - System.nanoTime();
        Util.timeSource = () -> System.nanoTime() + ahead;
        LOGGER.info("cena: {} quadros em {}", frames, file);
    }

    /** Anota de que quadro em diante vale esta legenda; {@code tools/film.py} a escreve no vídeo. */
    void caption(String text) {
        captions.add(frames + "\t" + text);
    }

    private void onRender(TickEvent.RenderTickEvent event) {
        Minecraft minecraft = Minecraft.getInstance();
        if (minecraft.player == null) {
            return;
        }
        if (event.phase == TickEvent.Phase.START) {
            if (followed != null) {
                aim(minecraft, event.renderTickTime);
            }
            return;
        }
        if (pipe == null) {
            return;
        }
        try (NativeImage image = Screenshot.takeScreenshot(minecraft.getMainRenderTarget())) {
            int[] pixels = image.getPixelsRGBA();
            if (buffer.length != pixels.length * 4) {
                buffer = new byte[pixels.length * 4];
            }
            ByteBuffer.wrap(buffer).order(ByteOrder.LITTLE_ENDIAN).asIntBuffer().put(pixels);
            pipe.write(buffer);
            frames++;
        } catch (IOException exception) {
            LOGGER.error("cena: quadro perdido", exception);
            stop();
            return;
        }
        clock += FRAME_NANOS;
        awaitServer(minecraft.getSingleplayerServer());
    }

    private void awaitServer(@Nullable MinecraftServer server) {
        if (server == null) {
            return;
        }
        long due = firstServerTick + frames * 20L / FPS - 1;
        long limit = System.nanoTime() + SERVER_PATIENCE * 1_000_000L;
        while (server.getTickCount() < due && System.nanoTime() < limit) {
            try {
                Thread.sleep(1);
            } catch (InterruptedException exception) {
                Thread.currentThread().interrupt();
                return;
            }
        }
    }

    // ---- Câmera ----

    /** {@code yaw}: de que lado dele a câmera fica, no mundo; {@code spin}: quantos graus por segundo ela dá a volta. */
    void follow(@Nullable String tag, double yaw, double away, double above, double turning) {
        followed = tag;
        orbit = yaw;
        distance = away;
        height = above;
        spin = turning;
        focus = null;
        cameraStart = Util.getNanos();
    }

    private void aim(Minecraft minecraft, float partial) {
        Entity subject = null;
        for (Entity entity : minecraft.level.entitiesForRendering()) {
            // As etiquetas não chegam ao cliente: o nome dele chega.
            if (entity.getCustomName() != null && entity.getCustomName().getString().equals(followed)) {
                subject = entity;
            }
        }
        if (subject == null) {
            return;
        }
        Vec3 middle = subject.getPosition(partial).add(0.0, subject.getBbHeight() * 0.5, 0.0);
        // A câmera tem peso: não treme com o passo nem pula com o bote.
        focus = focus == null || focus.distanceTo(middle) > 12.0 ? middle : focus.lerp(middle, 0.22);
        double angle = Math.toRadians(orbit + spin * (Util.getNanos() - cameraStart) / 1.0e9);
        Vec3 eye = focus.add(-Math.sin(angle) * distance, height, Math.cos(angle) * distance);
        Vec3 look = focus.subtract(eye);
        var player = minecraft.player;
        player.moveTo(eye.x, eye.y - player.getEyeHeight(), eye.z,
                (float) Math.toDegrees(Mth.atan2(look.z, look.x)) - 90.0F,
                (float) -Math.toDegrees(Mth.atan2(look.y, look.horizontalDistance())));
        player.setYHeadRot(player.getYRot());
        player.yHeadRotO = player.getYRot();
        player.setDeltaMovement(Vec3.ZERO);
    }

    // ---- Elenco (no servidor) ----

    private static List<Mob> cast(MinecraftServer server, String name) {
        List<Mob> found = new ArrayList<>();
        for (Entity entity : server.overworld().getAllEntities()) {
            if (entity instanceof Mob mob && mob.getCustomName() != null && mob.getCustomName().getString().equals(name)) {
                found.add(mob);
            }
        }
        return found;
    }

    /** Tira a vontade própria: só faz o que o roteiro mandar. */
    void still(MinecraftServer server, String name) {
        for (Mob mob : cast(server, name)) {
            // Encerra antes de tirar: um sono interrompido no meio o deixaria deitado para sempre.
            mob.goalSelector.getRunningGoals().toList().forEach(goal -> goal.stop());
            mob.targetSelector.getRunningGoals().toList().forEach(goal -> goal.stop());
            mob.goalSelector.removeAllGoals(goal -> true);
            mob.targetSelector.removeAllGoals(goal -> true);
            mob.getNavigation().stop();
        }
    }

    /** Anda até ali: {@code speed} em metros por segundo, com o próprio pé e a própria animação. */
    void walk(MinecraftServer server, String name, Vec3 goal, double speed) {
        for (Mob mob : cast(server, name)) {
            walks.removeIf(walk -> walk.mob() == mob);
            if (speed > 0.0) {
                walks.add(new Walk(mob, goal, speed));
            } else {
                mob.getNavigation().stop();
            }
        }
    }

    void target(MinecraftServer server, String name, String prey) {
        LivingEntity target = cast(server, prey).stream().findFirst().orElse(null);
        cast(server, name).forEach(mob -> mob.setTarget(target));
    }

    void animate(MinecraftServer server, String name, String animation) {
        for (Mob mob : cast(server, name)) {
            if (mob instanceof LandCreature creature) {
                creature.triggerAnim("attack", animation);
            }
        }
    }

    private void onServerTick(TickEvent.ServerTickEvent event) {
        if (event.phase != TickEvent.Phase.START) {
            return;
        }
        walks.removeIf(walk -> !walk.mob().isAlive() || walk.mob().position().distanceTo(walk.goal()) < 1.5);
        for (Walk walk : walks) {
            double attribute = walk.mob().getAttributeValue(net.minecraft.world.entity.ai.attributes.Attributes.MOVEMENT_SPEED);
            walk.mob().getNavigation().moveTo(walk.goal().x, walk.goal().y, walk.goal().z,
                    Math.sqrt(walk.speed() / Gait.metersPerSecond(attribute)));
        }
    }
}
