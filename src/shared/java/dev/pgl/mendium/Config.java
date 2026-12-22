package dev.pgl.mendium;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.io.IOException;
import java.io.Reader;
import java.io.Writer;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Properties;

/** Lido antes do jogo carregar (o plugin de mixin precisa dele), por isso não usa o config do loader. */
public final class Config {
    public static final String MOD_ID = "mendium";
    public static final Logger LOGGER = LoggerFactory.getLogger(MOD_ID);

    private static final Map<String, String[]> OPTIONS = new LinkedHashMap<>();
    private static final Properties VALUES = new Properties();

    static {
        option("comparador_espera_chunk", true, "Spawners, vaults e baús não travam o tick esperando o chunk vizinho terminar de carregar");
        option("reforco_zumbi", true, "Zumbi chamando reforço não carrega chunk na marra");
        option("cache_estruturas", true, "Guarda em disco as estruturas de formato antigo já convertidas (só 1.21.1; no 1.20.1 não deu ganho)");
        option("apoli_ponto_de_spawn", true, "Apoli/Origins só confere a cama de quem tem poder que muda o spawn (1.21.1 Fabric)");
        option("ottyg_ticks_repetidos", true, "OTTYG Tick Fix: remove random ticks repetidos ao carregar e salvar chunks");
        option("log", false, "Mostra no log cada coisa corrigida");
        load(Paths.get("config", MOD_ID + ".properties"));
    }

    public static final boolean LOG = enabled("log");

    private static void option(String key, boolean value, String help) {
        OPTIONS.put(key, new String[]{String.valueOf(value), help});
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
            LOGGER.warn("[{}] não consegui ler ou criar {}, usando o padrão", MOD_ID, file, e);
        }
    }
}
