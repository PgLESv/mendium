package dev.pgl.mendium.mixin;

import io.github.apace100.apoli.component.PowerHolderComponent;
import io.github.apace100.apoli.power.type.ModifyPlayerSpawnPowerType;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * Apoli checks whether the bed is obstructed (loading its chunk) before checking that the player has a power that
 * changes the spawn point. Without one the answer is unused: getRespawnDimension and isRespawnForced return the original.
 * Higher priority than Apoli's mixin, because that mixin is what adds the target method.
 */
@Mixin(value = ServerPlayer.class, priority = 1500)
public class MixinServerPlayerApoli {
    /** When respawning, Apoli uses the real answer, with or without a power. */
    @Unique
    private boolean mendium$needsRealAnswer;

    @Inject(method = "apoli$hasRealRespawnPoint", at = @At("HEAD"), remap = false)
    private void mendium$realAnswerStart(CallbackInfoReturnable<Boolean> cir) {
        this.mendium$needsRealAnswer = true;
    }

    @Inject(method = "apoli$hasRealRespawnPoint", at = @At("RETURN"), remap = false)
    private void mendium$realAnswerEnd(CallbackInfoReturnable<Boolean> cir) {
        this.mendium$needsRealAnswer = false;
    }

    @Inject(method = "apoli$hasObstructedOriginalSpawnPoint", at = @At("HEAD"), cancellable = true, remap = false)
    private void mendium$skipWithoutSpawnPower(CallbackInfoReturnable<Boolean> cir) {
        if (!this.mendium$needsRealAnswer && !PowerHolderComponent.hasPowerType((Entity) (Object) this, ModifyPlayerSpawnPowerType.class)) {
            cir.setReturnValue(false);
        }
    }
}
