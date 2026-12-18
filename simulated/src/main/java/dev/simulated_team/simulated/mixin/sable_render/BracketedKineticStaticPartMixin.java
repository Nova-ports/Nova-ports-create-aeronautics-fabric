package dev.simulated_team.simulated.mixin.sable_render;

import com.zurrtum.create.content.decoration.bracket.BracketedBlockEntityBehaviour;
import com.zurrtum.create.content.kinetics.simpleRelays.BracketedKineticBlockEntity;
import dev.ryanhcode.sable.api.client.SubLevelStaticModelSource;
import net.minecraft.world.level.block.state.BlockState;
import org.jetbrains.annotations.Nullable;
import org.spongepowered.asm.mixin.Mixin;

@Mixin(value = BracketedKineticBlockEntity.class, remap = false)
public abstract class BracketedKineticStaticPartMixin implements SubLevelStaticModelSource {
    @Override
    public @Nullable BlockState sable$getStaticPartState() {
        final BracketedKineticBlockEntity kinetic = (BracketedKineticBlockEntity) (Object) this;
        final BracketedBlockEntityBehaviour bracket = kinetic.getBehaviour(BracketedBlockEntityBehaviour.TYPE);
        return bracket != null ? bracket.getBracket() : null;
    }
}
