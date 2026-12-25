/*
 * This class contains code derived from NeoForge's DispenseFluidContainer
 * (net.neoforged.neoforge.transfer.fluid.DispenseFluidContainer)
 * Source: https://github.com/neoforged/NeoForge
 *
 * The original code is copyright (c) Forge Development LLC and contributors,
 * licensed under the GNU Lesser General Public License v2.1 only (LGPL-2.1-only).
 * See LICENSE-LGPLv2.1 in the project root for the full license text.
 *
 * All other code in this project is licensed under the MIT License.
 */
package de.cech12.bucketlib.item;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.dispenser.BlockSource;
import net.minecraft.core.dispenser.DefaultDispenseItemBehavior;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.DispenserBlock;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.transfer.ResourceHandler;
import net.neoforged.neoforge.transfer.access.ItemAccess;
import net.neoforged.neoforge.transfer.fluid.FluidResource;
import net.neoforged.neoforge.transfer.fluid.FluidUtil;
import net.neoforged.neoforge.transfer.item.ItemResource;
import net.neoforged.neoforge.transfer.item.ItemStacksResourceHandler;
import net.neoforged.neoforge.transfer.item.ItemUtil;
import org.jetbrains.annotations.NotNull;

/**
 * Replacement for {@link net.neoforged.neoforge.transfer.fluid.DispenseFluidContainer}, which loses the result when the
 * dispensed stack contains only one item. It is fixed in NeoForge 26.x, so this class is only needed for 1.21.11.
 * <a href="https://github.com/cech12/BucketLib/issues/128">Issue 128</a>
 */
public final class DispenseFluidContainerBehavior extends DefaultDispenseItemBehavior {

    @Override
    @NotNull
    public ItemStack execute(@NotNull BlockSource source, @NotNull ItemStack stack) {
        //slot 0 contains the stack, slot 1 gets the changed item if there are other items left in slot 0
        ItemStacksResourceHandler slots = new ItemStacksResourceHandler(2);
        slots.set(0, ItemResource.of(stack), stack.getCount());
        ResourceHandler<FluidResource> fluidHandler = ItemAccess.forHandlerIndex(slots, 0).oneByOne().getCapability(Capabilities.Fluid.ITEM);
        if (fluidHandler == null) {
            return super.execute(source, stack);
        }

        Direction facing = source.state().getValue(DispenserBlock.FACING);
        BlockPos pos = source.pos().relative(facing);
        if (FluidUtil.tryPickupFluid(fluidHandler, null, source.level(), pos, facing.getOpposite()).isEmpty()
                && FluidUtil.tryPlaceFluid(fluidHandler, null, source.level(), InteractionHand.MAIN_HAND, pos).isEmpty()) {
            return super.execute(source, stack);
        }

        ItemStack changedItem = ItemUtil.getStack(slots, 1);
        if (changedItem.isEmpty()) {
            //the only item was changed in slot 0 or the used item broke
            return ItemUtil.getStack(slots, 0);
        }
        return this.consumeWithRemainder(source, stack, changedItem);
    }

}
