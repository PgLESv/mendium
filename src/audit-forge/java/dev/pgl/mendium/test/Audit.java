package dev.pgl.mendium.test;

import org.spongepowered.asm.mixin.MixinEnvironment;

/** Só para teste (gradle runAudit): aplica todos os mixins e sai. */
@net.minecraftforge.fml.common.Mod("mendium_audit")
public class Audit {
    public Audit() {
        MixinEnvironment.getCurrentEnvironment().audit();
        System.out.println("AUDITORIA ok");
        System.out.flush();
        Runtime.getRuntime().halt(0);
    }
}
