package dev.pgl.mendium.test;

import net.fabricmc.loader.api.entrypoint.PreLaunchEntrypoint;
import org.spongepowered.asm.mixin.MixinEnvironment;

import java.io.FileOutputStream;
import java.io.IOException;
import java.io.UncheckedIOException;

/** Test only (gradle runAudit): applies every mixin, then exits. */
public class Audit implements PreLaunchEntrypoint {
    @Override
    public void onPreLaunch() {
        MixinEnvironment.getCurrentEnvironment().audit();
        try {
            new FileOutputStream("audit-ok").close();
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
        System.out.println("AUDIT OK");
        System.out.flush();
        Runtime.getRuntime().halt(0);
    }
}
