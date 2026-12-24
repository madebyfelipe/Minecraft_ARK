package dev.madebyfelipe.iceagesurvival.gametest;

import com.mojang.authlib.GameProfile;
import dev.madebyfelipe.iceagesurvival.IceAgeSurvival;
import dev.madebyfelipe.iceagesurvival.biotech.Biotech;
import dev.madebyfelipe.iceagesurvival.core.terminal.TerminalRules;
import dev.madebyfelipe.iceagesurvival.entity.LandCreature;
import dev.madebyfelipe.iceagesurvival.entity.PrehistoricCreature;
import dev.madebyfelipe.iceagesurvival.firearm.FirearmItem;
import dev.madebyfelipe.iceagesurvival.item.ImplantItem;
import dev.madebyfelipe.iceagesurvival.item.TranqRifleItem;
import dev.madebyfelipe.iceagesurvival.registry.ModEffects;
import dev.madebyfelipe.iceagesurvival.registry.ModEntities;
import dev.madebyfelipe.iceagesurvival.registry.ModItems;
import dev.madebyfelipe.iceagesurvival.terminal.FallenSurvivor;
import dev.madebyfelipe.iceagesurvival.terminal.FieldTerminalBlock;
import dev.madebyfelipe.iceagesurvival.terminal.FieldTerminals;
import dev.madebyfelipe.iceagesurvival.terminal.FieldTerminals.Order;
import dev.madebyfelipe.iceagesurvival.terminal.FieldTerminals.Reply;
import dev.madebyfelipe.iceagesurvival.terminal.Offer;
import dev.madebyfelipe.iceagesurvival.terminal.TerminalRecords;
import io.netty.channel.embedded.EmbeddedChannel;
import java.util.List;
import java.util.UUID;
import java.util.function.Consumer;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.network.Connection;
import net.minecraft.network.protocol.PacketFlow;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.DoubleBlockHalf;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructurePlaceSettings;
import net.minecraft.world.level.storage.loot.LootParams;
import net.minecraft.world.level.storage.loot.LootTable;
import net.minecraft.world.level.storage.loot.parameters.LootContextParamSets;
import net.minecraft.world.level.storage.loot.parameters.LootContextParams;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.gametest.GameTestHolder;
import net.minecraftforge.gametest.PrefixGameTestTemplate;

/**
 * O terminal de campo (D66, D67, D75): vende, trata e refaz o animal só com amostras na mão; guarda a volta; a morte deixa
 * metade das amostras no corpo; a arma de fogo só sai dele. Escritos a partir da especificação.
 */
@GameTestHolder(IceAgeSurvival.MODID)
@PrefixGameTestTemplate(false)
public class TerminalTests {
    private static final String EMPTY = "empty";
    private static final String ARENA = "arena";
    /** O chão das arenas é y = 1; fica-se de pé em y = 2. */
    private static final BlockPos BASE = new BlockPos(2, 2, 1);

    @GameTest(template = EMPTY, batch = "terminal_buy")
    public static void theTerminalOnlySellsForSamples(GameTestHelper helper) {
        atTerminal(helper, BASE, player -> {
            BlockPos base = helper.absolutePos(BASE);
            ResourceLocation handgun = IceAgeSurvival.id("handgun");
            Offer offer = helper.getLevel().registryAccess().registryOrThrow(Offer.REGISTRY_KEY).get(handgun);
            samples(player, offer.price() - 1);
            expect(helper, Reply.TOO_EXPENSIVE, FieldTerminals.order(player, base, Order.BUY, handgun, -1), "comprou fiado");
            helper.assertTrue(FieldTerminals.samples(player) == offer.price() - 1, "a compra recusada cobrou assim mesmo");
            samples(player, 3);
            expect(helper, Reply.BOUGHT, FieldTerminals.order(player, base, Order.BUY, handgun, -1), "pistola paga");
            helper.assertTrue(FieldTerminals.samples(player) == 2, "o troco devia ser 2, é " + FieldTerminals.samples(player));
            ItemStack gun = find(player, ModStacks.HANDGUN);
            helper.assertTrue(FirearmItem.rounds(gun) == ((FirearmItem) gun.getItem()).gun().magazine(),
                    "a pistola nova veio com " + FirearmItem.rounds(gun) + " tiros no pente");

            expect(helper, Reply.FAILED, FieldTerminals.order(player, base, Order.BUY, IceAgeSurvival.id("nada"), -1), "oferta inexistente");
            player.teleportTo(base.getX() + 12.5, base.getY(), base.getZ() + 0.5);
            samples(player, 50);
            expect(helper, Reply.FAILED, FieldTerminals.order(player, base, Order.BUY, handgun, -1), "comprou de longe");
            player.moveTo(Vec3.atBottomCenterOf(base.north()));
            helper.setBlock(BASE, Blocks.AIR);
            expect(helper, Reply.FAILED, FieldTerminals.order(player, base, Order.BUY, handgun, -1), "comprou de um terminal que sumiu");
        });
    }

    @GameTest(template = EMPTY, batch = "terminal_treat")
    public static void treatmentClosesWoundsForAPrice(GameTestHelper helper) {
        atTerminal(helper, BASE, player -> {
            BlockPos base = helper.absolutePos(BASE);
            samples(player, 20);
            expect(helper, Reply.HEALTHY, FieldTerminals.order(player, base, Order.TREAT, null, -1), "tratou quem está inteiro");
            player.setHealth(8.0F);
            player.addEffect(new MobEffectInstance(ModEffects.BLEEDING.get(), 400));
            player.addEffect(new MobEffectInstance(ModEffects.BROKEN_LEG.get(), 400));
            int price = TerminalRules.treatment(12.0, 2);
            expect(helper, Reply.TREATED, FieldTerminals.order(player, base, Order.TREAT, null, -1), "tratamento pago");
            helper.assertTrue(player.getHealth() == player.getMaxHealth(), "a vida ficou em " + player.getHealth());
            helper.assertFalse(player.hasEffect(ModEffects.BLEEDING.get()) || player.hasEffect(ModEffects.BROKEN_LEG.get()),
                    "a ferida ficou aberta");
            helper.assertTrue(FieldTerminals.samples(player) == 20 - price, "cobrou " + (20 - FieldTerminals.samples(player)));
        });
    }

    @GameTest(template = ARENA, batch = "terminal_revive")
    public static void theImplantBringsTheAnimalBack(GameTestHelper helper) {
        BlockPos spot = new BlockPos(12, 2, 12);
        atTerminal(helper, spot, player -> {
            LandCreature utahraptor = helper.spawnWithNoFreeWill(ModEntities.UTAHRAPTOR.get(), 6, 2, 6);
            utahraptor.tame(player);
            utahraptor.setCustomName(net.minecraft.network.chat.Component.literal("Navalha"));
            ItemStack implant = ImplantItem.of(utahraptor, ModItems.IMPLANT.get());
            utahraptor.discard();
            int price = FieldTerminals.revivalPrice(helper.getLevel().registryAccess(), implant).orElseThrow();
            player.getInventory().setItem(5, implant);
            BlockPos base = helper.absolutePos(spot);

            expect(helper, Reply.TOO_EXPENSIVE, FieldTerminals.order(player, base, Order.REVIVE, null, 5), "refez de graça");
            helper.assertTrue(ImplantItem.holdsCreature(player.getInventory().getItem(5)), "o pedido recusado gastou o implante");
            samples(player, price + 1);
            expect(helper, Reply.FAILED, FieldTerminals.order(player, base, Order.REVIVE, null, 6), "refez de um espaço vazio");
            expect(helper, Reply.REVIVED, FieldTerminals.order(player, base, Order.REVIVE, null, 5), "recriação paga");
            helper.assertTrue(player.getInventory().getItem(5).isEmpty(), "o implante ficou: dava para fazer dois");
            helper.assertTrue(FieldTerminals.samples(player) == 1, "o troco devia ser 1, é " + FieldTerminals.samples(player));
            List<PrehistoricCreature> back = helper.getLevel().getEntitiesOfClass(PrehistoricCreature.class,
                    player.getBoundingBox().inflate(14.0), creature -> creature.getName().getString().equals("Navalha"));
            helper.assertTrue(back.size() == 1, "voltaram " + back.size());
            PrehistoricCreature creature = back.get(0);
            helper.assertTrue(creature.getType() == ModEntities.UTAHRAPTOR.get(), "voltou outro bicho: " + creature.getType());
            helper.assertTrue(creature.isOwner(player), "voltou sem dono");
            helper.assertTrue(Math.abs(creature.getHealth() - creature.getMaxHealth() * ImplantItem.REVIVE_HEALTH) < 0.1F,
                    "voltou com " + creature.getHealth() + " de " + creature.getMaxHealth());
            helper.assertTrue(helper.getLevel().noCollision(creature), "voltou dentro de um bloco");
            creature.discard();
        });
    }

    /** Implante sem dono: quem pagou fica com o animal, que não pode sumir como um selvagem fora da zona. */
    @GameTest(template = ARENA, batch = "terminal_revive_stray")
    public static void whoPaysForAnOwnerlessImplantKeepsTheAnimal(GameTestHelper helper) {
        BlockPos spot = new BlockPos(12, 2, 12);
        atTerminal(helper, spot, player -> {
            LandCreature wild = helper.spawnWithNoFreeWill(ModEntities.UTAHRAPTOR.get(), 6, 2, 6);
            wild.setCustomName(net.minecraft.network.chat.Component.literal("Sem Dono"));
            ItemStack implant = ImplantItem.of(wild, ModItems.IMPLANT.get());
            implant.getTag().getCompound("Creature").remove("ZoneChecked");
            wild.discard();
            player.getInventory().setItem(5, implant);
            samples(player, FieldTerminals.revivalPrice(helper.getLevel().registryAccess(), implant).orElseThrow());
            expect(helper, Reply.REVIVED, FieldTerminals.order(player, helper.absolutePos(spot), Order.REVIVE, null, 5), "recriação paga");
            PrehistoricCreature creature = helper.getLevel().getEntitiesOfClass(PrehistoricCreature.class,
                    player.getBoundingBox().inflate(14.0), c -> c.getName().getString().equals("Sem Dono")).get(0);
            helper.assertTrue(creature.isOwner(player), "quem pagou não ficou com o animal");
            for (int i = 0; i < 5; i++) {
                creature.tick();
            }
            helper.assertFalse(creature.isRemoved(), "o animal pago sumiu");
            creature.discard();
        });
    }

    @GameTest(template = ARENA, batch = "terminal_death")
    public static void halfTheSamplesStayWithTheBody(GameTestHelper helper) {
        BlockPos spot = new BlockPos(12, 2, 12);
        atTerminal(helper, spot, player -> {
            samples(player, 21);
            player.hurt(player.damageSources().genericKill(), Float.MAX_VALUE);
            helper.assertTrue(player.isDeadOrDying(), "não morreu");
            List<FallenSurvivor> bodies = helper.getLevel().getEntitiesOfClass(FallenSurvivor.class,
                    player.getBoundingBox().inflate(3.0), fallen -> player.getUUID().equals(fallen.owner()));
            helper.assertTrue(bodies.size() == 1, "corpos no lugar da morte: " + bodies.size());
            FallenSurvivor body = bodies.get(0);
            TerminalRecords records = TerminalRecords.get(player.server);
            helper.assertTrue(body.samples() == 10, "no corpo ficaram " + body.samples());
            helper.assertTrue(FieldTerminals.samples(player) == 11, "na mão ficaram " + FieldTerminals.samples(player));
            helper.assertTrue(records.of(player.getUUID()).filter(known -> known.samples() == 10
                    && known.entity().equals(body.getUUID())).isPresent(), "o terminal não sabe do corpo");

            body.playerTouch(player);
            body.playerTouch(helper.makeMockSurvivalPlayer());
            helper.assertTrue(body.samples() == 10, "um morto ou um estranho levou as amostras só de encostar");
            player.setHealth(player.getMaxHealth());
            body.playerTouch(player);
            helper.assertTrue(FieldTerminals.samples(player) == 21, "recuperou " + FieldTerminals.samples(player));
            helper.assertTrue(records.of(player.getUUID()).isEmpty(), "o terminal ainda procura o corpo revistado");
            body.interact(player, InteractionHand.MAIN_HAND);
            helper.assertTrue(FieldTerminals.samples(player) == 21, "o corpo vazio deu amostra de novo");
            body.discard();
        });
    }

    @GameTest(template = EMPTY, batch = "terminal_link")
    public static void theLastTerminalIsWhereDeathLeads(GameTestHelper helper) {
        atTerminal(helper, BASE, player -> {
            BlockPos base = helper.absolutePos(BASE);
            FieldTerminals.open(player, base);
            BlockPos front = base.north();
            helper.assertTrue(front.equals(player.getRespawnPosition()), "volta em " + player.getRespawnPosition() + ", e não em " + front);
            helper.assertTrue(player.getRespawnAngle() == Direction.NORTH.toYRot(), "volta de costas para a saída");
            int credit = FieldTerminals.samples(player);
            helper.assertTrue(credit > 0, "o primeiro terminal não creditou nada");
            FieldTerminals.open(player, base);
            helper.assertTrue(FieldTerminals.samples(player) == credit, "creditou duas vezes");

            // A cama passa a noite, mas não muda a volta.
            player.setRespawnPosition(player.level().dimension(), base.north(2), 0.0F, false, true);
            helper.assertTrue(front.equals(player.getRespawnPosition()), "a cama mudou a volta para " + player.getRespawnPosition());

            helper.assertTrue(FieldTerminals.near(helper.getLevel(), base.north(4), TerminalRules.REPEL_RADIUS), "não se acha o terminal ao lado");
            helper.setBlock(BASE, Blocks.AIR);
            helper.assertTrue(player.getRespawnPosition() == null, "ainda volta num terminal que não existe");
            helper.assertBlockPresent(Blocks.AIR, BASE.above());
        });
    }

    @GameTest(template = EMPTY, batch = "terminal_block")
    public static void ruinTerminalsStayAndBuiltOnesComeOff(GameTestHelper helper) {
        atTerminal(helper, BASE, player -> {
            BlockPos base = helper.absolutePos(BASE);
            player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(net.minecraft.world.item.Items.DIAMOND_PICKAXE));
            BlockState ruin = helper.getLevel().getBlockState(base);
            helper.assertTrue(ruin.getDestroyProgress(player, helper.getLevel(), base) == 0.0F, "dá para arrancar o terminal da ruína");
            BlockState built = ruin.setValue(FieldTerminalBlock.BUILT, true);
            helper.assertTrue(built.getDestroyProgress(player, helper.getLevel(), base) > 0.0F, "não dá para tirar o que se fabricou");
            helper.assertTrue(drops(helper, base, ruin, player).isEmpty(), "o terminal da ruína cai como item");
            helper.assertTrue(drops(helper, base, built, player).size() == 1, "o terminal fabricado não volta para a mão");
            helper.assertTrue(drops(helper, base.above(), built.setValue(FieldTerminalBlock.HALF, DoubleBlockHalf.UPPER), player).isEmpty(),
                    "a metade de cima cai também: um terminal vira dois");
        });
    }

    /** Nenhuma bancada e nenhum baú do mod dá arma de fogo. */
    @GameTest(template = EMPTY, batch = "terminal_guns", timeoutTicks = 200)
    public static void gunsOnlyComeFromTheTerminal(GameTestHelper helper) {
        helper.getLevel().getRecipeManager().getRecipes().forEach(recipe -> {
            ItemStack result = recipe.getResultItem(helper.getLevel().registryAccess());
            helper.assertFalse(gun(result), "a receita " + recipe.getId() + " faz " + result.getItem());
        });
        for (String name : List.of("field_post", "military_outpost", "military_outpost_command", "military_base")) {
            LootTable table = helper.getLevel().getServer().getLootData().getLootTable(IceAgeSurvival.id("chests/" + name));
            helper.assertTrue(table != LootTable.EMPTY, "sem saque: " + name);
            LootParams params = new LootParams.Builder(helper.getLevel()).withParameter(LootContextParams.ORIGIN, Vec3.ZERO)
                    .create(LootContextParamSets.CHEST);
            int samples = 0;
            for (long seed = 1; seed <= 200; seed++) {
                for (ItemStack stack : table.getRandomItems(params, seed)) {
                    helper.assertFalse(gun(stack), "o saque " + name + " deu " + stack);
                    samples += stack.is(Biotech.BIOLOGICAL_SAMPLE.get()) ? stack.getCount() : 0;
                }
            }
            helper.assertTrue(samples > 0, "o saque " + name + " não dá amostra");
        }
        long sold = helper.getLevel().registryAccess().registryOrThrow(Offer.REGISTRY_KEY).stream().filter(offer -> gun(offer.stack())).count();
        helper.assertTrue(sold == 7, "o terminal vende " + sold + " armas, e são 7");
        helper.succeed();
    }

    /** Todo lugar militar tem um terminal de campo inteiro, com a frente livre. */
    @GameTest(template = EMPTY)
    public static void everyMilitaryPlaceHasATerminal(GameTestHelper helper) {
        for (String name : List.of("field_post", "field_post_ruined", "military_outpost", "military_outpost_complex", "military_base")) {
            var template = helper.getLevel().getStructureManager().get(IceAgeSurvival.id(name)).orElseThrow();
            var halves = template.filterBlocks(BlockPos.ZERO, new StructurePlaceSettings(), FieldTerminals.BLOCK.get());
            helper.assertTrue(halves.size() == 2, name + " tem " + halves.size() + " metades de terminal");
            var lower = halves.stream().filter(half -> half.state().getValue(FieldTerminalBlock.HALF) == DoubleBlockHalf.LOWER)
                    .findFirst().orElseThrow();
            helper.assertFalse(lower.state().getValue(FieldTerminalBlock.BUILT), name + ": dá para levar o terminal embora");
            BlockPos front = lower.pos().relative(lower.state().getValue(FieldTerminalBlock.FACING));
            for (var air : List.of(front, front.above())) {
                helper.assertTrue(template.filterBlocks(BlockPos.ZERO, new StructurePlaceSettings(), Blocks.AIR).stream()
                        .anyMatch(info -> info.pos().equals(air)), name + ": a frente do terminal está tapada em " + air);
            }
        }
        helper.succeed();
    }

    // ---- ajudas

    private static final class ModStacks {
        private static final ResourceLocation HANDGUN = IceAgeSurvival.id("handgun");
    }

    private static boolean gun(ItemStack stack) {
        Item item = stack.getItem();
        return item instanceof FirearmItem || item instanceof TranqRifleItem;
    }

    private static ItemStack find(ServerPlayer player, ResourceLocation item) {
        return player.getInventory().items.stream()
                .filter(stack -> net.minecraft.core.registries.BuiltInRegistries.ITEM.getKey(stack.getItem()).equals(item))
                .findFirst().orElse(ItemStack.EMPTY);
    }

    private static List<ItemStack> drops(GameTestHelper helper, BlockPos pos, BlockState state, ServerPlayer player) {
        return net.minecraft.world.level.block.Block.getDrops(state, helper.getLevel(), pos, null, player, player.getMainHandItem());
    }

    private static void samples(ServerPlayer player, int count) {
        player.getInventory().add(new ItemStack(Biotech.BIOLOGICAL_SAMPLE.get(), count));
    }

    private static void expect(GameTestHelper helper, Reply expected, Reply got, String what) {
        helper.assertTrue(expected == got, what + ": o terminal respondeu " + got + ", e não " + expected);
    }

    /** Uma pessoa de verdade diante de um terminal da ruína virado para o norte; sai do servidor no fim. */
    private static void atTerminal(GameTestHelper helper, BlockPos at, Consumer<ServerPlayer> test) {
        BlockState lower = FieldTerminals.BLOCK.get().defaultBlockState();
        helper.setBlock(at.below(), Blocks.STONE);
        helper.setBlock(at.north().below(), Blocks.STONE);
        helper.setBlock(at, lower);
        helper.setBlock(at.above(), lower.setValue(FieldTerminalBlock.HALF, DoubleBlockHalf.UPPER));
        ServerPlayer player = new ServerPlayer(helper.getLevel().getServer(), helper.getLevel(),
                new GameProfile(UUID.randomUUID(), "campo"));
        Connection connection = new Connection(PacketFlow.SERVERBOUND);
        new EmbeddedChannel(connection);
        helper.getLevel().getServer().getPlayerList().placeNewPlayer(connection, player);
        player.setGameMode(GameType.SURVIVAL);
        player.moveTo(Vec3.atBottomCenterOf(helper.absolutePos(at.north())));
        try {
            test.accept(player);
        } finally {
            helper.getLevel().getServer().getPlayerList().remove(player);
        }
        helper.succeed();
    }
}
