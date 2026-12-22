package dev.pgl.mendium;

import it.unimi.dsi.fastutil.longs.LongOpenHashSet;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.chunk.ChunkAccess;

import java.lang.reflect.Method;
import java.util.ArrayList;
import java.util.List;

/** Remove repetições das listas em memória dos mods, achadas por reflexão para não depender deles. */
public final class LiveTickLists {
    private static final String[] GETTERS = {"ohthetreesyoullgrow$getScheduledRandomTicks", "corgilib$getScheduledRandomTicks"};

    private static final ClassValue<Method[]> METHODS = new ClassValue<>() {
        @Override
        protected Method[] computeValue(Class<?> type) {
            List<Method> found = new ArrayList<>();
            for (String name : GETTERS) {
                try {
                    found.add(type.getMethod(name));
                } catch (NoSuchMethodException ignored) {
                    // mod não instalado
                }
            }
            return found.toArray(new Method[0]);
        }
    };

    @SuppressWarnings("unchecked")
    public static void dedupe(ChunkAccess chunk) {
        for (Method m : METHODS.get(chunk.getClass())) {
            try {
                List<BlockPos> list = (List<BlockPos>) m.invoke(chunk);
                if (list == null || list.size() < 2) continue;
                int before = list.size();
                LongOpenHashSet seen = new LongOpenHashSet(before);
                // uma passada, sem copiar a lista; mantém a ordem e a primeira ocorrência
                if (!list.removeIf(p -> p != null && !seen.add(p.asLong()))) continue;
                if (Config.LOG) {
                    Config.LOGGER.info("[{}] chunk {}: {} random ticks repetidos removidos da memória ({} -> {})",
                            Config.MOD_ID, chunk.getPos(), before - list.size(), before, list.size());
                }
            } catch (ReflectiveOperationException | RuntimeException e) {
                // RuntimeException cobre ClassCast e lista imutável: nunca derrubar o save por causa disto
                if (Config.LOG) {
                    Config.LOGGER.warn("[{}] não consegui limpar {}", Config.MOD_ID, m.getName(), e);
                }
            }
        }
    }
}
