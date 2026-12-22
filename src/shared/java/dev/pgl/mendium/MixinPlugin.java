package dev.pgl.mendium;

import org.objectweb.asm.tree.ClassNode;
import org.spongepowered.asm.mixin.extensibility.IMixinConfigPlugin;
import org.spongepowered.asm.mixin.extensibility.IMixinInfo;

import java.util.List;
import java.util.Map;
import java.util.Set;

/** Só aplica o mixin se a correção estiver ligada no config. */
public final class MixinPlugin implements IMixinConfigPlugin {
    private static final Map<String, String> OPTION = Map.of(
            "MixinLevel", "comparador_espera_chunk",
            "MixinZombie", "reforco_zumbi",
            "MixinStructureTemplateManager", "cache_estruturas",
            "MixinServerPlayerApoli", "apoli_ponto_de_spawn",
            "MixinChunkSerializer", "ottyg_ticks_repetidos",
            "MixinRegionFileStorage", "ottyg_ticks_repetidos");

    @Override
    public boolean shouldApplyMixin(String target, String mixin) {
        String name = mixin.substring(mixin.lastIndexOf('.') + 1);
        if (name.equals("MixinServerPlayerApoli")
                && getClass().getClassLoader().getResource("io/github/apace100/apoli/power/type/ModifyPlayerSpawnPowerType.class") == null) {
            return false;
        }
        return Config.enabled(OPTION.get(name));
    }

    @Override public void onLoad(String mixinPackage) {}
    @Override public String getRefMapperConfig() { return null; }
    @Override public void acceptTargets(Set<String> mine, Set<String> others) {}
    @Override public List<String> getMixins() { return null; }
    @Override public void preApply(String t, ClassNode n, String m, IMixinInfo i) {}
    @Override public void postApply(String t, ClassNode n, String m, IMixinInfo i) {}
}
