package de.cech12.bucketlib.item;

import de.cech12.bucketlib.api.item.UniversalBucketItem;
import de.cech12.bucketlib.platform.Services;
import de.cech12.bucketlib.platform.services.IFluidHelper;
import de.cech12.bucketlib.util.BucketLibUtil;
import de.cech12.bucketlib.util.RegistryUtil;
import net.minecraft.core.BlockPos;
import net.minecraft.core.dispenser.BlockSource;
import net.minecraft.core.dispenser.DefaultDispenseItemBehavior;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.item.DispensibleContainerItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.BucketPickup;
import net.minecraft.world.level.block.DispenserBlock;
import net.minecraft.world.level.block.state.BlockState;
import org.jetbrains.annotations.NotNull;

public class UniversalBucketDispenseBehaviour extends DefaultDispenseItemBehavior {

    private static final UniversalBucketDispenseBehaviour INSTANCE = new UniversalBucketDispenseBehaviour();

    public static UniversalBucketDispenseBehaviour getInstance()
    {
        return INSTANCE;
    }

    private UniversalBucketDispenseBehaviour() {}

    private final DefaultDispenseItemBehavior dispenseBehavior = new DefaultDispenseItemBehavior();

    @Override
    @NotNull
    public ItemStack execute(@NotNull BlockSource source, @NotNull ItemStack stack) {
        if (stack.getItem() instanceof UniversalBucketItem) {
            if (BucketLibUtil.isEmpty(stack)) {
                return fillBucket(source, stack);
            } else {
                return emptyBucket(source, stack);
            }
        }
        return Services.FLUID.dispenseFluidContainer(source, stack);
    }

    private ItemStack fillBucket(@NotNull BlockSource source, @NotNull ItemStack stack) {
        ServerLevel level = source.level();
        BlockPos pickupPosition = source.pos().relative(source.state().getValue(DispenserBlock.FACING));
        BlockState blockState = level.getBlockState(pickupPosition);
        RegistryUtil.BucketBlock bucketBlock = RegistryUtil.getBucketBlock(blockState.getBlock());
        if (bucketBlock != null
                && stack.getItem() instanceof UniversalBucketItem universalBucketItem
                && universalBucketItem.canHoldBlock(bucketBlock.block())
                && bucketBlock.block() instanceof BucketPickup bucketPickup
        ) {
            //pickup block
            ItemStack vanillaStack = bucketPickup.pickupBlock(null, level, pickupPosition, blockState);
            if (!vanillaStack.isEmpty()) {
                if (stack.getCount() == 1) {
                    return BucketLibUtil.addBlock(stack, bucketBlock.block());
                }
                ItemStack usedStack = stack.copy();
                usedStack.setCount(1);
                ItemStack resultStack = BucketLibUtil.addBlock(usedStack, bucketBlock.block());
                if (stack.getCount() == 1) {
                    return resultStack;
                }
                if (!(source.blockEntity()).insertItem(resultStack).isEmpty()) {
                    this.dispenseBehavior.dispense(source, resultStack);
                }
                ItemStack stackCopy = stack.copy();
                stackCopy.shrink(1);
                return stackCopy;
            }
        }
        return Services.FLUID.dispenseFluidContainer(source, stack);
    }

    private ItemStack emptyBucket(@NotNull BlockSource source, @NotNull ItemStack stack) {
        ServerLevel level = source.level();
        BlockPos placePosition = source.pos().relative(source.state().getValue(DispenserBlock.FACING));
        if (BucketLibUtil.containsBlock(stack)) {
            //place block
            Block placeBlock = BucketLibUtil.getBlock(stack);
            if (placeBlock != null
                    && placeBlock.asItem() instanceof DispensibleContainerItem dispensibleContainerItem
                    && dispensibleContainerItem.emptyContents(null, level, placePosition, null)
            ) {
                return BucketLibUtil.removeBlock(stack, level, null, true);
            }
        } else if (BucketLibUtil.containsEntityType(stack)
                && stack.getItem() instanceof UniversalBucketItem bucketItem
        ) {
            //place entity
            if (BucketLibUtil.containsFluid(stack)) {
                //fluid can only be placed correctly if the entity is not inside
                ItemStack stackWithoutEntity = BucketLibUtil.removeEntityData(stack.copyWithCount(1), level, null, false);
                IFluidHelper.FluidInteractionResult result = Services.FLUID.tryPlaceFluid(stackWithoutEntity, null, level, null, placePosition);
                if (!result.success()) {
                    //like vanilla, a bucket whose fluid cannot be placed is dropped with the entity inside
                    return super.execute(source, stack);
                }
                bucketItem.spawnEntityFromBucket(null, source.level(), stack, placePosition, false);
                if (stack.getCount() == 1) {
                    return result.stack();
                }
                if (!(source.blockEntity()).insertItem(result.stack()).isEmpty()) {
                    this.dispenseBehavior.dispense(source, result.stack());
                }
                ItemStack stackCopy = stack.copy();
                stackCopy.shrink(1);
                return stackCopy;
            } else {
                return bucketItem.spawnEntityFromBucket(null, source.level(), stack, placePosition, true);
            }
        }
        return Services.FLUID.dispenseFluidContainer(source, stack);
    }

}
