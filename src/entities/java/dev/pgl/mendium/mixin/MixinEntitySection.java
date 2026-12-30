package dev.pgl.mendium.mixin;

import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import net.minecraft.world.level.entity.EntitySection;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

import java.util.stream.Stream;

/** A mod that adds or removes an entity while its chunk changes status modified the list being read, which crashed the server. */
@Mixin(EntitySection.class)
public class MixinEntitySection {
    @ModifyReturnValue(method = "getEntities()Ljava/util/stream/Stream;", at = @At("RETURN"))
    private Stream<?> mendium$readCopy(Stream<?> original) {
        return original.toList().stream();
    }
}
