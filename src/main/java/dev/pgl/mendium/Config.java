package dev.pgl.mendium;

import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;

import java.io.IOException;
import java.io.Reader;
import java.io.Writer;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Properties;

/** Read before the game loads (the mixin plugin needs it), so it cannot use the loader's own config system. */
public final class Config {
    public static final String MOD_ID = "mendium";
    public static final Logger LOGGER = LogManager.getLogger(MOD_ID);

    private static final Map<String, String[]> OPTIONS = new LinkedHashMap<>();
    private static final Map<String, String> OPTION_OF_MIXIN = new HashMap<>();
    private static final Properties VALUES = new Properties();

    static {
        fix("comparator_chunk_wait", "Spawners, vaults and containers no longer stall the tick waiting for a neighbouring chunk", "MixinLevel");
        fix("zombie_reinforcements", "Zombies calling for reinforcements no longer force chunks to load", "MixinZombie");
        fix("worldgen_missing_chunk", "Mods that read too far from the chunk being generated no longer crash the server", "MixinWorldGenRegion");
        fix("entity_list_crash", "Mods that add or remove entities while a chunk loads or unloads no longer crash the server", "MixinEntitySection", "MixinPersistentEntitySectionManager");
        fix("structure_cache", "Keeps old-format structures on disk once they have been converted", "MixinStructureTemplateManager");
        fix("apoli_spawn_check", "Apoli/Origins only checks the bed of players whose powers change their spawn point", "MixinServerPlayerApoli");
        fix("ottyg_duplicate_ticks", "Removes the duplicate random ticks that Oh The Trees You'll Grow stores in chunks", "MixinRegionFileStorage", "MixinChunkSerializer");
        OPTIONS.put("log", new String[]{"false", "Logs everything that gets fixed"});
        load(Paths.get("config", MOD_ID + ".properties"));
    }

    public static final boolean LOG = enabled("log");

    /** Only lists the fixes that exist in this version's jar. */
    private static void fix(String key, String help, String... mixins) {
        if (Config.class.getResource("mixin/" + mixins[0] + ".class") == null) return;
        OPTIONS.put(key, new String[]{"true", help});
        for (String mixin : mixins) OPTION_OF_MIXIN.put(mixin, key);
    }

    public static boolean mixinEnabled(String mixin) {
        return enabled(OPTION_OF_MIXIN.get(mixin));
    }

    public static boolean enabled(String key) {
        return Boolean.parseBoolean(VALUES.getProperty(key, OPTIONS.get(key)[0]).trim());
    }

    private static void load(Path file) {
        try {
            if (Files.exists(file)) {
                try (Reader in = Files.newBufferedReader(file)) {
                    VALUES.load(in);
                }
                if (VALUES.keySet().containsAll(OPTIONS.keySet())) return;
            }
            Files.createDirectories(file.getParent());
            try (Writer out = Files.newBufferedWriter(file)) {
                for (Map.Entry<String, String[]> e : OPTIONS.entrySet()) {
                    out.write("# " + e.getValue()[1] + "\n" + e.getKey() + "=" + enabled(e.getKey()) + "\n\n");
                }
            }
        } catch (IOException | IllegalArgumentException e) {
            LOGGER.warn("[{}] could not read or create {}, using defaults", MOD_ID, file, e);
        }
    }
}
