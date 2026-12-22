package dev.pgl.mendium.test;

import dev.pgl.mendium.Config;
import dev.pgl.mendium.TickListFilter;
import net.fabricmc.fabric.api.gametest.v1.FabricGameTest;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.NbtIo;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.level.TicketType;
import net.minecraft.world.Difficulty;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.monster.Zombie;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.ComparatorBlock;
import net.minecraft.world.level.block.entity.ChestBlockEntity;

import net.minecraft.world.level.levelgen.structure.templatesystem.StructureTemplateManager;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.DataInputStream;
import java.io.DataOutputStream;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/** Cada teste usa Config.enabled: com a correção desligada, exige o comportamento travado (prova que o teste enxerga o bug). */
public class Tests implements FabricGameTest {
    private static void say(String s) { Config.LOGGER.info("RESULTADO " + s); }
    private static boolean loaded(ServerLevel l, int x, int z) { return l.getChunkSource().getChunkNow(x, z) != null; }
    private static void check(boolean ok, String what) {
        say((ok ? "ok    " : "FALHA ") + what);
        if (!ok) throw new IllegalStateException(what);
    }

    @GameTest(template = EMPTY_STRUCTURE)
    public void comparatorDoesNotWaitForChunk(GameTestHelper h) {
        ServerLevel l = h.getLevel();
        l.getChunk(2000, 2000);
        l.getChunkSource().addRegionTicket(TicketType.FORCED, new ChunkPos(2001, 2000), 0, new ChunkPos(2001, 2000));
        l.getChunk(2300, 2300, net.minecraft.core.registries.BuiltInRegistries.CHUNK_STATUS.get(ResourceLocation.tryParse("empty")), true); // processa a fila de tickets
        check(l.getChunkSource().hasChunk(2001, 2000) && !loaded(l, 2001, 2000), "chunk vizinho está na fila, ainda não pronto");
        long t = System.nanoTime();
        l.updateNeighbourForOutputSignal(new BlockPos(2000 * 16 + 15, 0, 2000 * 16 + 8), Blocks.CHEST);
        say("aviso a comparador: " + (System.nanoTime() - t) / 1000 + " us");
        check(loaded(l, 2001, 2000) != Config.enabled("comparador_espera_chunk"), "aviso não esperou o chunk vizinho");
        h.succeed();
    }

    @GameTest(template = EMPTY_STRUCTURE)
    public void comparatorStillWorks(GameTestHelper h) {
        BlockPos chest = new BlockPos(1, 2, 1), comp = new BlockPos(2, 2, 1);
        h.setBlock(comp.below(), Blocks.STONE);
        h.setBlock(chest, Blocks.CHEST);
        h.setBlock(comp, Blocks.COMPARATOR.defaultBlockState().setValue(ComparatorBlock.FACING, Direction.WEST));
        ((ChestBlockEntity) h.getLevel().getBlockEntity(h.absolutePos(chest))).setItem(0, new ItemStack(Items.STONE, 64));
        h.succeedWhen(() -> h.assertBlockProperty(comp, ComparatorBlock.POWERED, true));
    }

    @GameTest(template = EMPTY_STRUCTURE)
    public void zombieReinforcementDoesNotLoadChunks(GameTestHelper h) {
        ServerLevel l = h.getLevel();
        l.getServer().setDifficulty(Difficulty.HARD, true);
        l.getGameRules().getRule(net.minecraft.world.level.GameRules.RULE_DOMOBSPAWNING).set(true, l.getServer()); // o GameTest desliga
        l.getChunk(3000, 3000);
        Zombie z = new Zombie(EntityType.ZOMBIE, l);
        z.setPos(3000 * 16 + 8, 0, 3000 * 16 + 8);
        z.getAttribute(Attributes.SPAWN_REINFORCEMENTS_CHANCE).setBaseValue(1);
        z.getAttribute(Attributes.MAX_HEALTH).setBaseValue(1000);
        z.setHealth(1000);
        Zombie attacker = new Zombie(EntityType.ZOMBIE, l);
        long t = System.nanoTime();
        for (int i = 0; i < 5; i++) { z.invulnerableTime = 0; z.hurt(l.damageSources().mobAttack(attacker), 1); }
        say("5 golpes em zumbi: " + (System.nanoTime() - t) / 1_000_000 + " ms");
        int extra = 0;
        for (int x = -4; x <= 4; x++) for (int c = -4; c <= 4; c++) if ((x != 0 || c != 0) && loaded(l, 3000 + x, 3000 + c)) extra++;
        check(z.getHealth() < 1000, "zumbi levou dano");
        check((extra == 0) == Config.enabled("reforco_zumbi"), "chunks carregados à força: " + extra);
        h.succeed();
    }

    @GameTest(template = EMPTY_STRUCTURE, timeoutTicks = 200000)
    public void convertedStructuresAreIdentical(GameTestHelper h) {
        StructureTemplateManager m = h.getLevel().getStructureManager();
        List<ResourceLocation> all = m.listTemplates().sorted().toList();
        List<ResourceLocation> ids = java.util.stream.IntStream.range(0, all.size()).filter(i -> i % (all.size() / 400 + 1) == 0).mapToObj(all::get).toList();
        Map<ResourceLocation, Integer> first = new HashMap<>();
        for (int pass = 1; pass <= 2; pass++) {
            m.onResourceManagerReload(h.getLevel().getServer().getResourceManager());
            long spent = 0, worst = 0;
            for (ResourceLocation id : ids) {
                long t = System.nanoTime();
                var template = m.get(id);
                t = System.nanoTime() - t;
                spent += t;
                worst = Math.max(worst, t);
                int saved = template.map(x -> x.save(new CompoundTag()).hashCode()).orElse(0); // guardar o NBT estoura a RAM
                if (pass == 1) first.put(id, saved);
                else if (saved != first.get(id)) check(false, "estrutura diferente: " + id);
            }
            say("estruturas, passada " + pass + ": " + ids.size() + " de " + all.size() + " em " + spent / 1_000_000 + " ms, pior " + worst / 1_000_000 + " ms");
        }
        check(true, "estruturas idênticas nas duas passadas");
        h.succeed();
    }

    @GameTest(template = EMPTY_STRUCTURE)
    public void ottygFilter(GameTestHelper h) throws Exception {
        CompoundTag root = new CompoundTag(), owner = new CompoundTag();
        ListTag list = new ListTag();
        for (int i = 0; i < 100_000; i++) {
            CompoundTag p = new CompoundTag();
            p.putInt("X", i % 19); p.putInt("Y", 64); p.putInt("Z", -i % 19);
            list.add(p);
        }
        owner.put("scheduled_random_ticks_v2", list);
        root.put("ohthetreesyoullgrow", owner);
        root.putLongArray("outro", new long[]{1, 2, 3});
        ByteArrayOutputStream raw = new ByteArrayOutputStream();
        NbtIo.write(root, new DataOutputStream(raw));
        CompoundTag clean = NbtIo.read(TickListFilter.filterChunk(new DataInputStream(new ByteArrayInputStream(raw.toByteArray())), "teste"));
        check(clean.getCompound("ohthetreesyoullgrow").getList("scheduled_random_ticks_v2", 10).size() == 19, "filtro OTTYG: 100000 -> 19");
        clean.remove("ohthetreesyoullgrow"); root.remove("ohthetreesyoullgrow");
        check(clean.equals(root), "filtro OTTYG: resto do chunk igual");
        h.succeed();
    }

    @GameTest(template = EMPTY_STRUCTURE)
    public void apoliSpawnCheck(GameTestHelper h) throws Exception {
        if (!FabricLoader.getInstance().isModLoaded("apoli")) { h.succeed(); return; }
        ServerLevel l = h.getLevel();
        ServerPlayer p = h.makeMockServerPlayerInLevel();
        p.setRespawnPosition(l.dimension(), new BlockPos(4000 * 16, 0, 4000 * 16), 0, false, false);
        long t = System.nanoTime();
        check(p.getRespawnDimension() == l.dimension(), "dimensão do spawn certa");
        say("getRespawnDimension: " + (System.nanoTime() - t) / 1000 + " us");
        check(!p.isRespawnForced(), "spawn forçado certo");
        check(loaded(l, 4000, 4000) != Config.enabled("apoli_ponto_de_spawn"), "consulta de spawn não carregou a cama");
        boolean real = (boolean) p.getClass().getMethod("apoli$hasRealRespawnPoint").invoke(p);
        check(!real && loaded(l, 4000, 4000), "no renascimento a cama inexistente ainda é detectada");
        check(p.getRespawnDimension() == l.dimension(), "dimensão certa depois do renascimento");
        l.getServer().getPlayerList().remove(p);
        h.succeed();
    }
}
