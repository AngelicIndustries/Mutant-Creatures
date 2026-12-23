package industries.angelic.mutantcreatures.mixins;

import net.minecraft.block.Block;
import net.minecraft.item.ItemStack;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Invoker;

@Mixin(Block.class)
public interface AccessorBlock {

    /** The stack silk touch gives for this block. */
    @Invoker("createStackedBlock")
    ItemStack mutantcreatures$createStackedBlock(int meta);
}
