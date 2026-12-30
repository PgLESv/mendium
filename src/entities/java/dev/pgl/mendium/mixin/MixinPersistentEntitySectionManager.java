package dev.pgl.mendium.mixin;

import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.entity.EntityAccess;
import net.minecraft.world.level.entity.PersistentEntitySectionManager;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** The copy made by MixinEntitySection may still hold an entity removed meanwhile. Starting it would leave a ghost; stopping it is still needed. */
@Mixin(PersistentEntitySectionManager.class)
public class MixinPersistentEntitySectionManager {
    @Inject(method = {"startTracking", "startTicking"}, at = @At("HEAD"), cancellable = true)
    private void mendium$skipRemoved(EntityAccess entity, CallbackInfo ci) {
        if (entity instanceof Entity && ((Entity) entity).isRemoved()) ci.cancel();
    }
}
