package dev.madebyfelipe.iceagesurvival.gametest;

import com.mojang.authlib.GameProfile;
import dev.madebyfelipe.iceagesurvival.IceAgeSurvival;
import dev.madebyfelipe.iceagesurvival.core.wiki.Manual;
import dev.madebyfelipe.iceagesurvival.item.AnalyzerItem;
import dev.madebyfelipe.iceagesurvival.outpost.MilitaryTerminalBlockEntity;
import dev.madebyfelipe.iceagesurvival.outpost.OutpostPiece;
import dev.madebyfelipe.iceagesurvival.outpost.Outposts;
import dev.madebyfelipe.iceagesurvival.world.DinoFileData;
import io.netty.channel.embedded.EmbeddedChannel;
import java.util.UUID;
import net.minecraft.commands.arguments.EntityAnchorArgument;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.network.Connection;
import net.minecraft.network.protocol.PacketFlow;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.HorizontalDirectionalBlock;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructurePlaceSettings;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructureTemplate;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructureTemplateManager;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.gametest.GameTestHolder;
import net.minecraftforge.gametest.PrefixGameTestTemplate;

/**
 * Os postos militares (D52): o terminal destrava o próximo registro uma vez por pessoa e por terminal, o Analisador
 * mira o terminal, o template da torre traz terminal, baú com saque, muro e portão grande, o terminal fica de frente
 * para o portão em qualquer rotação, o baú às vezes tem rifle e dardos, e o posto está no worldgen espalhado pelo
 * mundo. Escritos a partir da especificação.
 */
@GameTestHolder(IceAgeSurvival.MODID)
@PrefixGameTestTemplate(false)
public class OutpostTests {
    private static final String EMPTY = "empty";
    private static final String ARENA = "arena";

    @GameTest(template = EMPTY)
    public static void eachTerminalGivesOneRecordPerPerson(GameTestHelper helper) {
        ServerPlayer first = serverPlayer(helper, "sentinela-a");
        ServerPlayer second = serverPlayer(helper, "sentinela-b");
        BlockPos one = new BlockPos(0, 1, 0);
        BlockPos two = new BlockPos(2, 1, 0);
        try {
            helper.setBlock(one, Outposts.MILITARY_TERMINAL.get());
            helper.setBlock(two, Outposts.MILITARY_TERMINAL.get());
            helper.assertTrue(helper.getBlockEntity(one) instanceof MilitaryTerminalBlockEntity,
                    "o terminal não tem o bloco-entidade de leitura");
            helper.assertTrue(DinoFileData.records(first, Manual.POSTS) == 0, "pessoa nova já tem registros: "
                    + DinoFileData.records(first, Manual.POSTS));

            helper.assertTrue(AnalyzerItem.completeTerminal(first, helper.absolutePos(one)),
                    "a primeira leitura do terminal não destravou registro");
            helper.assertTrue(DinoFileData.records(first, Manual.POSTS) == 1, "depois de um terminal devia ter 1 registro, tem "
                    + DinoFileData.records(first, Manual.POSTS));
            helper.assertFalse(AnalyzerItem.completeTerminal(first, helper.absolutePos(one)),
                    "ler de novo o mesmo terminal destravou outro registro");
            helper.assertTrue(DinoFileData.records(first, Manual.POSTS) == 1, "a releitura mudou a contagem: "
                    + DinoFileData.records(first, Manual.POSTS));

            helper.assertTrue(AnalyzerItem.completeTerminal(first, helper.absolutePos(two)),
                    "um terminal novo não destravou o próximo registro");
            helper.assertTrue(DinoFileData.records(first, Manual.POSTS) == 2, "depois de dois terminais devia ter 2, tem "
                    + DinoFileData.records(first, Manual.POSTS));

            helper.assertTrue(AnalyzerItem.completeTerminal(second, helper.absolutePos(one)),
                    "o terminal já lido por outra pessoa não deu registro à segunda");
            helper.assertTrue(DinoFileData.records(second, Manual.POSTS) == 1, "a segunda pessoa devia ter 1 registro, tem "
                    + DinoFileData.records(second, Manual.POSTS));
            helper.assertTrue(DinoFileData.records(first, Manual.POSTS) == 2, "a leitura de outra pessoa mexeu na contagem da primeira");

            helper.assertFalse(AnalyzerItem.completeTerminal(first, helper.absolutePos(new BlockPos(4, 1, 0))),
                    "um bloco que não é terminal destravou registro");
        } finally {
            logOut(helper, first);
            logOut(helper, second);
        }
        helper.succeed();
    }

    @GameTest(template = ARENA)
    public static void analyzerAimsAtATerminalButNotThroughAWall(GameTestHelper helper) {
        ServerPlayer player = serverPlayer(helper, "sentinela");
        BlockPos terminal = new BlockPos(12, 1, 12);
        BlockPos wall = new BlockPos(8, 1, 12);
        try {
            helper.setBlock(terminal, Outposts.MILITARY_TERMINAL.get());
            player.moveTo(helper.absoluteVec(new Vec3(3.5, 0, 12.5)));
            player.lookAt(EntityAnchorArgument.Anchor.EYES, Vec3.atCenterOf(helper.absolutePos(terminal)));
            helper.assertTrue(helper.absolutePos(terminal).equals(AnalyzerItem.aimedTerminal(player)),
                    "o terminal na mira não foi achado: " + AnalyzerItem.aimedTerminal(player));
            helper.assertTrue(AnalyzerItem.aimed(player) == null, "o terminal foi lido como criatura");

            helper.setBlock(wall, Blocks.STONE);
            helper.setBlock(wall.above(), Blocks.STONE);
            helper.assertTrue(AnalyzerItem.aimedTerminal(player) == null,
                    "achou o terminal através de uma parede de pedra");

            helper.setBlock(wall, Blocks.AIR);
            helper.setBlock(wall.above(), Blocks.AIR);
            helper.setBlock(terminal, Blocks.STONE);
            helper.assertTrue(AnalyzerItem.aimedTerminal(player) == null, "pedra comum foi lida como terminal");
        } finally {
            logOut(helper, player);
        }
        helper.succeed();
    }

    @GameTest(template = EMPTY)
    public static void towerTerminalFacesTheGateInEveryRotation(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        StructureTemplateManager templates = level.getStructureManager();
        BlockPos origin = helper.absolutePos(BlockPos.ZERO);
        for (Rotation rotation : Rotation.values()) {
            OutpostPiece piece = new OutpostPiece(templates, OutpostPiece.TOWER, origin, rotation);
            StructureTemplate template = templates.getOrCreate(OutpostPiece.TOWER);
            StructurePlaceSettings settings = new StructurePlaceSettings().setRotation(rotation)
                    .setRotationPivot(new BlockPos(OutpostPiece.TOWER_SIZE / 2, 0, OutpostPiece.TOWER_SIZE / 2));
            StructureTemplate.StructureBlockInfo terminal = template.filterBlocks(origin, settings,
                    Outposts.MILITARY_TERMINAL.get()).get(0);
            BlockPos expected = piece.worldPos(new BlockPos(9, 1, 10));
            helper.assertTrue(terminal.pos().equals(expected),
                    rotation + ": o terminal está em " + terminal.pos() + ", a peça diz " + expected);
            Direction facing = terminal.state().getValue(HorizontalDirectionalBlock.FACING);
            BlockPos gate = piece.worldPos(new BlockPos(7, 1, 0));
            int along = (gate.getX() - terminal.pos().getX()) * facing.getStepX()
                    + (gate.getZ() - terminal.pos().getZ()) * facing.getStepZ();
            helper.assertTrue(along > 0, rotation + ": a tela do terminal aponta para " + facing
                    + ", de costas para o portão em " + gate);
            helper.assertTrue(piece.getBoundingBox().isInside(gate) && piece.getBoundingBox().isInside(terminal.pos()),
                    rotation + ": terminal ou portão fora da caixa da peça " + piece.getBoundingBox());
        }
        helper.succeed();
    }

    private static ServerPlayer serverPlayer(GameTestHelper helper, String name) {
        ServerPlayer player = new ServerPlayer(helper.getLevel().getServer(), helper.getLevel(),
                new GameProfile(UUID.randomUUID(), name)) {
            @Override
            public boolean isSpectator() {
                return false;
            }

            @Override
            public boolean isCreative() {
                return false;
            }
        };
        Connection connection = new Connection(PacketFlow.SERVERBOUND);
        new EmbeddedChannel(connection);
        helper.getLevel().getServer().getPlayerList().placeNewPlayer(connection, player);
        player.setGameMode(GameType.SURVIVAL);
        return player;
    }

    private static void logOut(GameTestHelper helper, ServerPlayer player) {
        helper.getLevel().getServer().getPlayerList().remove(player);
    }
}
