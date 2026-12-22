package dev.pgl.mendium.test;

import org.spongepowered.asm.mixin.MixinEnvironment;

import java.io.FileOutputStream;
import java.io.IOException;

/** Test only (gradle runAudit): applies every mixin, then exits. */
@net.minecraftforge.fml.common.Mod("mendium_audit")
public class Audit {
    public Audit() throws IOException {
        MixinEnvironment.getCurrentEnvironment().audit();
        new FileOutputStream("audit-ok").close();
        System.out.println("AUDIT OK");
        System.out.flush();
        Runtime.getRuntime().halt(0);
    }
}
