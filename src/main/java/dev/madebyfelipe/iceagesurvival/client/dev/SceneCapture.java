package dev.madebyfelipe.iceagesurvival.client.dev;

import com.mojang.blaze3d.platform.InputConstants;
import com.mojang.blaze3d.platform.NativeImage;
import com.mojang.logging.LogUtils;
import java.io.File;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayDeque;
import java.util.Deque;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.Screenshot;
import net.minecraft.client.gui.screens.TitleScreen;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.Difficulty;
import net.minecraft.world.level.GameRules;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.LevelSettings;
import net.minecraft.world.level.WorldDataConfiguration;
import net.minecraft.util.Mth;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.level.levelgen.WorldOptions;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.fml.loading.FMLEnvironment;
import org.slf4j.Logger;

/**
 * Só em desenvolvimento: abre um mundo novo, roda um roteiro e grava capturas do jogo de verdade, para conferir modelo,
 * telas e paisagem sem ninguém no teclado. {@code ./gradlew runClient -Pcena=tools/scenes/raptor.txt}
 * ({@code tools/run_scene.sh} faz isso sem monitor).
 *
 * <p>Uma instrução por linha; {@code #} comenta:
 * <pre>
 * world minecraft:flat 7 12  cria o mundo com este preset, esta semente e este alcance de visão (primeira linha)
 * cmd time set noon          comando, como operador, a partir do jogador
 * biome iceagesurvival:mist_marsh 6   vai voando ao bioma mais perto, a essa altura do chão
 * wait 40                    espera ticks do cliente
 * terrain                    espera o terreno à vista chegar e ser desenhado (no máximo 60 s)
 * look 180 10                vira o jogador (yaw pitch)
 * vista 1 6                  vira para a direção mais aberta (2 = a segunda, longe da primeira), com esse pitch
 * hud off                    esconde a interface
 * fov 50                     campo de visão
 * scale 3                    escala da interface
 * key use on                 segura (on) ou solta (off) uma tecla: use, attack, sneak, forward, jump
 * key shoulder_camera on     também as teclas do mod, pelo fim do nome
 * press attack               um clique: aperta e solta
 * screen inventory           abre o inventário ({@code pause}, o menu); {@code screen close} fecha a tela aberta
 * type enter                 aperta uma tecla na tela aberta (nome do Minecraft: up, enter, tab, left.shift)
 * respawn                    renasce
 * shot nome                  grava run/cenas/nome.png
 * film nome                  grava um vídeo em run/cenas/nome.mp4 ({@link SceneFilm}), até {@code film off}
 * caption Texto              legenda do vídeo dali em diante ({@code tools/film.py} a escreve)
 * camera rex 90 6 1 20       acompanha o bicho com esse nome: lado, distância, altura e giro por segundo; {@code camera off}
 * still rex                  tira a vontade própria dele
 * walk rex 10 -60 0 1.4      anda até ali a essa velocidade em m/s (0 = para)
 * target rex presa           escolhe o alvo dos golpes dele
 * anim rex roar              toca uma animação de gesto ou golpe
 * quit                       fecha o jogo
 * </pre>
 */
public final class SceneCapture {
    public static final String PROPERTY = "iceagesurvival.scene";
    private static final Logger LOGGER = LogUtils.getLogger();

    private final Deque<String> script = new ArrayDeque<>();
    /** Quadros seguidos com o terreno parado e pronto para dar por carregado, e o teto da espera, em ticks. */
    private static final int TERRAIN_SETTLED = 30;
    private static final int TERRAIN_TIMEOUT = 1200;

    private int waiting;
    /** Ticks esperando o terreno (−1 = não espera), quantos seguidos ele está parado e quantos chunks tinha. */
    private int terrainTicks = -1;
    private int settledTicks;
    private int knownChunks;
    private boolean opened;
    private final SceneFilm film = new SceneFilm();

    private SceneCapture(Path file) throws IOException {
        for (String line : Files.readAllLines(file)) {
            String trimmed = line.strip();
            if (!trimmed.isEmpty() && !trimmed.startsWith("#")) {
                script.add(trimmed);
            }
        }
    }

    public static void init() {
        String file = System.getProperty(PROPERTY, "").trim();
        if (file.isEmpty() || FMLEnvironment.production) {
            return;
        }
        try {
            MinecraftForge.EVENT_BUS.addListener(new SceneCapture(Path.of(file))::onTick);
        } catch (IOException exception) {
            LOGGER.error("Roteiro de cena ilegível: {}", file, exception);
        }
    }

    private void onTick(TickEvent.ClientTickEvent event) {
        Minecraft minecraft = Minecraft.getInstance();
        if (event.phase != TickEvent.Phase.END || minecraft.getOverlay() != null) {
            return;
        }
        if (!opened) {
            if (minecraft.screen instanceof TitleScreen || minecraft.screen != null && minecraft.level == null) {
                opened = true;
                openWorld(minecraft, script.poll());
            }
            return;
        }
        if (minecraft.player == null || minecraft.getSingleplayerServer() == null || --waiting > 0) {
            return;
        }
        if (terrainTicks >= 0 && !terrainReady(minecraft)) {
            return;
        }
        while (waiting <= 0 && terrainTicks < 0 && !script.isEmpty()) {
            run(minecraft, script.poll());
        }
        if (script.isEmpty() && waiting <= 0 && terrainTicks < 0) {
            film.stop();
            minecraft.stop();
        }
    }

    private static void openWorld(Minecraft minecraft, String line) {
        String[] words = line.split("\\s+");
        ResourceLocation preset = new ResourceLocation(words[1]);
        long seed = words.length > 2 ? Long.parseLong(words[2]) : 7L;
        minecraft.options.pauseOnLostFocus = false;
        minecraft.options.renderDistance().set(words.length > 3 ? Integer.parseInt(words[3]) : 12);
        minecraft.options.simulationDistance().set(6);
        LevelSettings settings = new LevelSettings("cena", GameType.CREATIVE, false, Difficulty.NORMAL, true,
                new GameRules(), WorldDataConfiguration.DEFAULT);
        minecraft.createWorldOpenFlows().createFreshLevel("cena-" + System.currentTimeMillis(), settings,
                new WorldOptions(seed, true, false), registries -> registries.registryOrThrow(Registries.WORLD_PRESET)
                        .getHolderOrThrow(ResourceKey.create(Registries.WORLD_PRESET, preset)).value()
                        .createWorldDimensions());
    }

    private void run(Minecraft minecraft, String line) {
        String[] words = line.split("\\s+");
        String rest = line.substring(words[0].length()).strip();
        LOGGER.info("cena: {}", line);
        switch (words[0]) {
            case "cmd" -> minecraft.getSingleplayerServer().execute(() -> {
                ServerPlayer player = minecraft.getSingleplayerServer().getPlayerList().getPlayer(minecraft.player.getUUID());
                CommandSourceStack source = player.createCommandSourceStack().withPermission(4);
                minecraft.getSingleplayerServer().getCommands().performPrefixedCommand(source, rest);
            });
            case "biome" -> minecraft.getSingleplayerServer().execute(() -> goToBiome(
                    minecraft.getSingleplayerServer().getPlayerList().getPlayer(minecraft.player.getUUID()),
                    new ResourceLocation(words[1]), Integer.parseInt(words[2])));
            case "terrain" -> {
                terrainTicks = 0;
                settledTicks = 0;
            }
            case "wait" -> waiting = Integer.parseInt(words[1]);
            case "look" -> turn(minecraft, Float.parseFloat(words[1]), Float.parseFloat(words[2]));
            case "vista" -> turn(minecraft, openYaw(minecraft, Integer.parseInt(words[1])),
                    Float.parseFloat(words[2]));
            case "hud" -> minecraft.options.hideGui = words[1].equals("off");
            case "fov" -> minecraft.options.fov().set(Integer.parseInt(words[1]));
            case "scale" -> {
                minecraft.options.guiScale().set(Integer.parseInt(words[1]));
                minecraft.resizeDisplay();
                // A janela refeita começa preta: a próxima foto espera um quadro desenhado.
                waiting = 3;
            }
            case "key" -> {
                // Como o mouse de verdade: segurar também conta um clique.
                KeyMapping mapping = key(minecraft, words[1]);
                mapping.setDown(words[2].equals("on"));
                if (words[2].equals("on")) {
                    KeyMapping.click(mapping.getKey());
                }
            }
            case "press" -> {
                KeyMapping mapping = key(minecraft, words[1]);
                KeyMapping.click(mapping.getKey());
            }
            case "slot" -> minecraft.player.getInventory().selected = Integer.parseInt(words[1]) - 1;
            case "respawn" -> minecraft.player.respawn();
            case "screen" -> minecraft.setScreen(switch (words[1]) {
                case "inventory" -> new net.minecraft.client.gui.screens.inventory.InventoryScreen(minecraft.player);
                case "pause" -> new net.minecraft.client.gui.screens.PauseScreen(true);
                default -> null;
            });
            case "type" -> {
                if (minecraft.screen != null) {
                    minecraft.screen.keyPressed(InputConstants.getKey("key.keyboard." + words[1]).getValue(), 0, 0);
                }
            }
            case "shot" -> shoot(minecraft, words[1]);
            case "film" -> {
                film.stop();
                if (!words[1].equals("off")) {
                    film.start(minecraft, new File(minecraft.gameDirectory, "../" + words[1] + ".mp4"));
                }
            }
            case "caption" -> film.caption(rest);
            case "camera" -> film.follow(words[1].equals("off") ? null : words[1], number(words, 2), number(words, 3),
                    number(words, 4), number(words, 5));
            case "still" -> onServer(minecraft, server -> film.still(server, words[1]));
            case "walk" -> onServer(minecraft, server -> film.walk(server, words[1],
                    new Vec3(number(words, 2), number(words, 3), number(words, 4)), number(words, 5)));
            case "target" -> onServer(minecraft, server -> film.target(server, words[1], words[2]));
            case "anim" -> onServer(minecraft, server -> film.animate(server, words[1], words[2]));
            case "quit" -> script.clear();
            default -> LOGGER.warn("Instrução de cena desconhecida: {}", line);
        }
    }

    private static double number(String[] words, int index) {
        return words.length > index ? Double.parseDouble(words[index]) : 0.0;
    }

    private static void onServer(Minecraft minecraft, java.util.function.Consumer<net.minecraft.server.MinecraftServer> action) {
        var server = minecraft.getSingleplayerServer();
        server.execute(() -> action.accept(server));
    }

    private static KeyMapping key(Minecraft minecraft, String name) {
        return switch (name) {
            case "attack" -> minecraft.options.keyAttack;
            case "use" -> minecraft.options.keyUse;
            case "sneak" -> minecraft.options.keyShift;
            case "forward" -> minecraft.options.keyUp;
            case "jump" -> minecraft.options.keyJump;
            default -> java.util.Arrays.stream(minecraft.options.keyMappings)
                    .filter(mapping -> mapping.getName().endsWith("." + name)).findFirst().orElseThrow();
        };
    }

    private boolean terrainReady(Minecraft minecraft) {
        int chunks = minecraft.level.getChunkSource().getLoadedChunksCount();
        settledTicks = surrounded(minecraft) && chunks == knownChunks && minecraft.levelRenderer.hasRenderedAllChunks() ? settledTicks + 1 : 0;
        knownChunks = chunks;
        if (settledTicks < TERRAIN_SETTLED && ++terrainTicks < TERRAIN_TIMEOUT) {
            return false;
        }
        LOGGER.info("cena: terreno com {} chunks em {} ticks", chunks, terrainTicks);
        terrainTicks = -1;
        return true;
    }

    /** Se os chunks em volta de onde o jogador está agora já chegaram: depois de uma viagem, os de lá não contam. */
    private static boolean surrounded(Minecraft minecraft) {
        int radius = minecraft.options.renderDistance().get() - 2;
        var center = minecraft.player.chunkPosition();
        for (int x = -radius; x <= radius; x++) {
            for (int z = -radius; z <= radius; z++) {
                if (!minecraft.level.getChunkSource().hasChunk(center.x + x, center.z + z)) {
                    return false;
                }
            }
        }
        return true;
    }

    /** O rumo com mais espaço à frente: média de alguns raios em volta dele. */
    private static float openYaw(Minecraft minecraft, int choice) {
        var eye = minecraft.player.getEyePosition();
        float best = 0.0F;
        float taken = Float.NaN;
        for (int pick = 0; pick < choice; pick++) {
            double most = -1.0;
            for (int yaw = 0; yaw < 360; yaw += 15) {
                if (!Float.isNaN(taken) && Mth.degreesDifferenceAbs(yaw, taken) < 75.0F) {
                    continue;
                }
                double free = 0.0;
                for (int side = -30; side <= 30; side += 10) {
                    var end = eye.add(Vec3.directionFromRotation(4.0F, yaw + side).scale(64.0));
                    free += Math.min(40.0, minecraft.level.clip(new ClipContext(eye, end, ClipContext.Block.VISUAL,
                            ClipContext.Fluid.NONE, minecraft.player)).getLocation().distanceTo(eye));
                }
                if (free > most) {
                    most = free;
                    best = yaw;
                }
            }
            taken = best;
        }
        return best;
    }

    private static void turn(Minecraft minecraft, float yaw, float pitch) {
        minecraft.player.setYRot(yaw);
        minecraft.player.setXRot(pitch);
        minecraft.player.yRotO = yaw;
        minecraft.player.xRotO = pitch;
        minecraft.player.yHeadRot = yaw;
        minecraft.player.yHeadRotO = yaw;
    }

    private static void goToBiome(ServerPlayer player, ResourceLocation id, int height) {
        ServerLevel level = player.serverLevel();
        var key = ResourceKey.create(Registries.BIOME, id);
        var found = level.findClosestBiome3d(biome -> biome.is(key), player.blockPosition(), 6400, 64, 64);
        if (found == null) {
            LOGGER.error("cena: bioma {} não encontrado", id);
            return;
        }
        BlockPos pos = found.getFirst();
        level.getChunk(pos);
        int ground = level.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, pos.getX(), pos.getZ());
        player.getAbilities().flying = true;
        player.onUpdateAbilities();
        player.teleportTo(level, pos.getX() + 0.5, ground + height, pos.getZ() + 0.5, 0.0F, 0.0F);
        LOGGER.info("cena: {} em {}", id, player.blockPosition());
    }

    private static void shoot(Minecraft minecraft, String name) {
        File folder = new File(minecraft.gameDirectory, "..");
        folder.mkdirs();
        try (NativeImage image = Screenshot.takeScreenshot(minecraft.getMainRenderTarget())) {
            image.writeToFile(new File(folder, name + ".png"));
        } catch (IOException exception) {
            LOGGER.error("Captura não gravada: {}", name, exception);
        }
    }
}
