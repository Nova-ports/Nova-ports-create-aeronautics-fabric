package dev.simulated_team.simulated.mixin.sable_render;

import com.zurrtum.create.content.decoration.bracket.BracketedBlockEntityBehaviour;
import com.zurrtum.create.content.kinetics.simpleRelays.BracketedKineticBlockEntity;
import dev.ryanhcode.sable.Sable;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.storage.ValueInput;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(value = BracketedBlockEntityBehaviour.class, remap = false)
public abstract class BracketedKineticRedrawMixin {
    @Shadow
    private BlockState bracket;

    @Inject(method = "read", at = @At("HEAD"))
    private void simulated$resetPlotAttachmentOnRedraw(final ValueInput data, final boolean clientPacket,
                                                       final CallbackInfo ci) {
        if (!clientPacket || this.bracket == null || !data.getBooleanOr("Redraw", false)) return;
        final var be = ((BracketedBlockEntityBehaviour) (Object) this).blockEntity;
        if (be instanceof BracketedKineticBlockEntity && be.getLevel() instanceof ClientLevel
                && Sable.HELPER.getContaining(be) != null) {
            // A redraw after remote removal omits "Bracket". Create Fly's reader restores
            // a present state but otherwise keeps the stale one on observing clients.
            this.bracket = null;
        }
    }
}
