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
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.monster.Zombie;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.WorldGenLevel;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.ComparatorBlock;
import net.minecraft.world.level.block.entity.ChestBlockEntity;
import net.minecraft.world.level.chunk.ChunkAccess;
import net.minecraft.world.level.entity.ChunkEntities;
import net.minecraft.world.level.entity.EntityPersistentStorage;
import net.minecraft.world.level.entity.LevelCallback;
import net.minecraft.world.level.entity.PersistentEntitySectionManager;
import net.minecraft.world.level.entity.Visibility;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructureTemplateManager;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.DataInputStream;
import java.io.DataOutputStream;
import java.util.ArrayList;
import java.util.ConcurrentModificationException;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.CompletableFuture;

/** Every test reads Config.enabled: with a fix turned off it requires the stall to happen, proving the test can see the bug. */
public class Tests implements FabricGameTest {
    private static void say(String s) { Config.LOGGER.info("RESULT " + s); }
    private static boolean loaded(ServerLevel l, int x, int z) { return l.getChunkSource().getChunkNow(x, z) != null; }
    private static void check(boolean ok, String what) {
        say((ok ? "ok   " : "FAIL ") + what);
        if (!ok) throw new IllegalStateException(what);
    }

    @GameTest(template = EMPTY_STRUCTURE)
    public void comparatorDoesNotWaitForChunk(GameTestHelper h) {
        ServerLevel l = h.getLevel();
        l.getChunk(2000, 2000);
        l.getChunkSource().addRegionTicket(TicketType.FORCED, new ChunkPos(2001, 2000), 0, new ChunkPos(2001, 2000));
        l.getChunk(2300, 2300, net.minecraft.core.registries.BuiltInRegistries.CHUNK_STATUS.get(ResourceLocation.tryParse("empty")), true); // flushes the ticket queue
        check(l.getChunkSource().hasChunk(2001, 2000) && !loaded(l, 2001, 2000), "neighbour chunk is queued, not ready yet");
        long t = System.nanoTime();
        l.updateNeighbourForOutputSignal(new BlockPos(2000 * 16 + 15, 0, 2000 * 16 + 8), Blocks.CHEST);
        say("comparator update: " + (System.nanoTime() - t) / 1000 + " us");
        check(loaded(l, 2001, 2000) != Config.enabled("comparator_chunk_wait"), "update did not wait for the neighbour chunk");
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
        l.getGameRules().getRule(net.minecraft.world.level.GameRules.RULE_DOMOBSPAWNING).set(true, l.getServer()); // GameTest turns it off
        l.getChunk(3000, 3000);
        Zombie z = new Zombie(EntityType.ZOMBIE, l);
        z.setPos(3000 * 16 + 8, 0, 3000 * 16 + 8);
        z.getAttribute(Attributes.SPAWN_REINFORCEMENTS_CHANCE).setBaseValue(1);
        z.getAttribute(Attributes.MAX_HEALTH).setBaseValue(1000);
        z.setHealth(1000);
        Zombie attacker = new Zombie(EntityType.ZOMBIE, l);
        long t = System.nanoTime();
        for (int i = 0; i < 5; i++) { z.invulnerableTime = 0; z.hurt(l.damageSources().mobAttack(attacker), 1); }
        say("5 hits on a zombie: " + (System.nanoTime() - t) / 1_000_000 + " ms");
        int extra = 0;
        for (int x = -4; x <= 4; x++) for (int c = -4; c <= 4; c++) if ((x != 0 || c != 0) && loaded(l, 3000 + x, 3000 + c)) extra++;
        check(z.getHealth() < 1000, "zombie took damage");
        check((extra == 0) == Config.enabled("zombie_reinforcements"), "chunks forced to load: " + extra);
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
                int saved = template.map(x -> x.save(new CompoundTag()).hashCode()).orElse(0); // keeping the NBT itself runs out of memory
                if (pass == 1) first.put(id, saved);
                else if (saved != first.get(id)) check(false, "structure differs: " + id);
            }
            say("structures, pass " + pass + ": " + ids.size() + " of " + all.size() + " in " + spent / 1_000_000 + " ms, worst " + worst / 1_000_000 + " ms");
        }
        check(true, "structures identical in both passes");
        h.succeed();
    }

    public static final ChunkPos BAD_FEATURE_CHUNK = new ChunkPos(5000, 5000);
    private static final Map<String, Object> SEEN = new java.util.concurrent.ConcurrentHashMap<>();

    /** Reads like a badly written feature. Called by the test mixin while the chunk is generating. */
    public static void badFeature(WorldGenLevel region, ChunkAccess chunk) {
        BlockPos corner = chunk.getPos().getWorldPosition();
        BlockPos twoAway = corner.offset(40, 0, 0), farAway = corner.offset(16 * 40, 0, 0);
        see("distant biome", () -> region.getBiome(twoAway).equals(region.getLevel().getBiomeManager().withDifferentSource(region.getLevel()::getUncachedNoiseBiome).getBiome(twoAway)));
        see("distant block", () -> region.getBlockState(farAway).isAir());
        see("distant fluid", () -> region.getFluidState(farAway).isEmpty());
        see("distant block entity", () -> region.getBlockEntity(farAway) == null);
        see("distant height", () -> region.getHeight(Heightmap.Types.WORLD_SURFACE_WG, farAway.getX(), farAway.getZ()) == region.getMinBuildHeight());
        see("distant write", () -> !region.setBlock(farAway, Blocks.STONE.defaultBlockState(), 2));
        see("own chunk", () -> region.getChunk(BAD_FEATURE_CHUNK.x, BAD_FEATURE_CHUNK.z) == chunk && region.getBlockState(corner) == chunk.getBlockState(corner));
        long t = System.nanoTime();
        see("10000 distant blocks", () -> {
            for (int i = 0; i < 10_000; i++) region.getBlockState(farAway);
            return true;
        });
        say("10000 distant blocks: " + (System.nanoTime() - t) / 1_000_000 + " ms");
    }

    private static void see(String what, java.util.function.BooleanSupplier read) {
        try {
            SEEN.put(what, read.getAsBoolean());
        } catch (RuntimeException e) {
            SEEN.put(what, e);
        }
    }

    @GameTest(template = EMPTY_STRUCTURE)
    public void distantReadsDoNotCrashWorldgen(GameTestHelper h) {
        h.getLevel().getChunk(BAD_FEATURE_CHUNK.x, BAD_FEATURE_CHUNK.z);
        say("bad feature: " + SEEN);
        check(Boolean.TRUE.equals(SEEN.get("own chunk")), "nearby reads are unchanged");
        boolean fixed = Config.enabled("worldgen_missing_chunk");
        for (Map.Entry<String, Object> e : SEEN.entrySet()) {
            if (fixed) check(e.getValue().equals(true), "bad feature, " + e.getKey());
        }
        if (!fixed) check(SEEN.get("distant block") instanceof RuntimeException, "without the fix a distant read crashes");
        h.succeed();
    }

    @GameTest(template = EMPTY_STRUCTURE)
    public void entitiesCanChangeWhileChunkUnloads(GameTestHelper h) {
        changeEntitiesDuring(h, Visibility.TRACKED, Visibility.HIDDEN, "[end 0, end 1, end 2]", List.of());
        h.succeed();
    }

    @GameTest(template = EMPTY_STRUCTURE)
    public void entitiesCanChangeWhileChunkLoads(GameTestHelper h) {
        changeEntitiesDuring(h, Visibility.HIDDEN, Visibility.TRACKED, "[end 2, start 3, start 0, start 1]", List.of(0, 1, 3)); // vanilla stops 2 when it is removed, and starts 3 when it is added
        h.succeed();
    }

    /** Entities 0, 1 and 2 are in the chunk. The first callback removes 2 and adds 3, like a mod reacting to an entity event. */
    private static void changeEntitiesDuring(GameTestHelper h, Visibility before, Visibility after, String expected, List<Integer> visible) {
        ServerLevel l = h.getLevel();
        List<Entity> entities = new ArrayList<>();
        for (int i = 0; i < 4; i++) entities.add(new Zombie(EntityType.ZOMBIE, l));
        List<String> calls = new ArrayList<>();
        PersistentEntitySectionManager<Entity>[] manager = new PersistentEntitySectionManager[1];
        boolean[] armed = {false};
        LevelCallback<Entity> callback = new LevelCallback<>() {
            private void changed(String what, Entity e) {
                if (armed[0]) {
                    armed[0] = false;
                    entities.get(2).discard();
                    manager[0].addNewEntity(entities.get(3));
                }
                calls.add(what + " " + entities.indexOf(e));
            }
            @Override public void onTrackingStart(Entity e) { changed("start", e); }
            @Override public void onTrackingEnd(Entity e) { changed("end", e); }
            @Override public void onTickingStart(Entity e) {}
            @Override public void onTickingEnd(Entity e) {}
            @Override public void onCreated(Entity e) {}
            @Override public void onDestroyed(Entity e) {}
            @Override public void onSectionChange(Entity e) {}
        };
        manager[0] = new PersistentEntitySectionManager<>(Entity.class, callback, new EntityPersistentStorage<>() {
            @Override public CompletableFuture<ChunkEntities<Entity>> loadEntities(ChunkPos pos) {
                return CompletableFuture.completedFuture(new ChunkEntities<>(pos, List.of()));
            }
            @Override public void storeEntities(ChunkEntities<Entity> chunk) {}
            @Override public void flush(boolean wait) {}
        });
        ChunkPos chunk = new ChunkPos(0, 0);
        manager[0].updateChunkStatus(chunk, before);
        for (int i = 0; i < 3; i++) manager[0].addNewEntity(entities.get(i));
        calls.clear();
        armed[0] = true;
        boolean crashed = false;
        try {
            manager[0].updateChunkStatus(chunk, after);
        } catch (ConcurrentModificationException e) {
            crashed = true;
        }
        say(before + " to " + after + ": " + calls + (crashed ? ", crashed" : ""));
        check(crashed != Config.enabled("entity_list_crash"), "changing the entities of a chunk does not crash");
        if (crashed) return;
        check(calls.toString().equals(expected), "entities are started and stopped as expected");
        for (int i = 0; i < 4; i++) {
            check((manager[0].getEntityGetter().get(entities.get(i).getUUID()) != null) == visible.contains(i), "entity " + i + " is visible only if it should be");
        }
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
        root.putLongArray("other", new long[]{1, 2, 3});
        ByteArrayOutputStream raw = new ByteArrayOutputStream();
        NbtIo.write(root, new DataOutputStream(raw));
        CompoundTag clean = NbtIo.read(TickListFilter.filterChunk(new DataInputStream(new ByteArrayInputStream(raw.toByteArray())), "test"));
        check(clean.getCompound("ohthetreesyoullgrow").getList("scheduled_random_ticks_v2", 10).size() == 19, "OTTYG filter: 100000 -> 19");
        clean.remove("ohthetreesyoullgrow"); root.remove("ohthetreesyoullgrow");
        check(clean.equals(root), "OTTYG filter: rest of the chunk unchanged");
        h.succeed();
    }

    @GameTest(template = EMPTY_STRUCTURE)
    public void apoliSpawnCheck(GameTestHelper h) throws Exception {
        if (!FabricLoader.getInstance().isModLoaded("apoli")) { h.succeed(); return; }
        ServerLevel l = h.getLevel();
        ServerPlayer p = h.makeMockServerPlayerInLevel();
        p.setRespawnPosition(l.dimension(), new BlockPos(4000 * 16, 0, 4000 * 16), 0, false, false);
        long t = System.nanoTime();
        check(p.getRespawnDimension() == l.dimension(), "correct spawn dimension");
        say("getRespawnDimension: " + (System.nanoTime() - t) / 1000 + " us");
        check(!p.isRespawnForced(), "correct forced spawn");
        check(loaded(l, 4000, 4000) != Config.enabled("apoli_spawn_check"), "spawn query did not load the bed");
        boolean real = (boolean) p.getClass().getMethod("apoli$hasRealRespawnPoint").invoke(p);
        check(!real && loaded(l, 4000, 4000), "respawning still detects the missing bed");
        check(p.getRespawnDimension() == l.dimension(), "correct dimension after respawning");
        l.getServer().getPlayerList().remove(p);
        h.succeed();
    }
}
