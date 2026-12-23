package dev.madebyfelipe.iceagesurvival.client.dev;

import com.mojang.blaze3d.platform.NativeImage;
import com.mojang.logging.LogUtils;
import java.io.File;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayDeque;
import java.util.Deque;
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
import net.minecraft.world.level.levelgen.Heightmap;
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
 * look 180 10                vira o jogador (yaw pitch)
 * hud off                    esconde a interface
 * fov 50                     campo de visão
 * scale 3                    escala da interface
 * key use on                 segura (on) ou solta (off) uma tecla: use, attack, sneak, forward, jump
 * screen inventory           abre o inventário; {@code screen close} fecha a tela aberta
 * shot nome                  grava run/cenas/nome.png
 * quit                       fecha o jogo
 * </pre>
 */
public final class SceneCapture {
    public static final String PROPERTY = "iceagesurvival.scene";
    private static final Logger LOGGER = LogUtils.getLogger();

    private final Deque<String> script = new ArrayDeque<>();
    private int waiting;
    private boolean opened;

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
        while (waiting <= 0 && !script.isEmpty()) {
            run(minecraft, script.poll());
        }
        if (script.isEmpty() && waiting <= 0) {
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
            case "wait" -> waiting = Integer.parseInt(words[1]);
            case "look" -> {
                minecraft.player.setYRot(Float.parseFloat(words[1]));
                minecraft.player.setXRot(Float.parseFloat(words[2]));
                minecraft.player.yRotO = minecraft.player.getYRot();
                minecraft.player.xRotO = minecraft.player.getXRot();
                minecraft.player.yHeadRot = minecraft.player.getYRot();
                minecraft.player.yHeadRotO = minecraft.player.getYRot();
            }
            case "hud" -> minecraft.options.hideGui = words[1].equals("off");
            case "fov" -> minecraft.options.fov().set(Integer.parseInt(words[1]));
            case "scale" -> {
                minecraft.options.guiScale().set(Integer.parseInt(words[1]));
                minecraft.resizeDisplay();
            }
            case "key" -> (switch (words[1]) {
                case "attack" -> minecraft.options.keyAttack;
                case "sneak" -> minecraft.options.keyShift;
                case "forward" -> minecraft.options.keyUp;
                case "jump" -> minecraft.options.keyJump;
                default -> minecraft.options.keyUse;
            }).setDown(words[2].equals("on"));
            case "slot" -> minecraft.player.getInventory().selected = Integer.parseInt(words[1]) - 1;
            case "screen" -> minecraft.setScreen(words[1].equals("inventory")
                    ? new net.minecraft.client.gui.screens.inventory.InventoryScreen(minecraft.player) : null);
            case "shot" -> shoot(minecraft, words[1]);
            case "quit" -> script.clear();
            default -> LOGGER.warn("Instrução de cena desconhecida: {}", line);
        }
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
