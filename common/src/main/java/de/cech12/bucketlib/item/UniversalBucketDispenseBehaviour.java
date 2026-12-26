package de.cech12.bucketlib.item;

import de.cech12.bucketlib.api.item.UniversalBucketItem;
import de.cech12.bucketlib.platform.Services;
import de.cech12.bucketlib.platform.services.IFluidHelper;
import de.cech12.bucketlib.util.BucketLibUtil;
import de.cech12.bucketlib.util.RegistryUtil;
import net.minecraft.core.BlockPos;
import net.minecraft.core.dispenser.BlockSource;
import com.mojang.serialization.MapCodec;
import net.minecraft.core.dispenser.DispenseBehavior;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.item.DispensibleContainerItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.BucketPickup;
import net.minecraft.world.level.block.DispenserBlock;
import net.minecraft.world.level.block.state.BlockState;
import org.jetbrains.annotations.NotNull;

public class UniversalBucketDispenseBehaviour implements DispenseBehavior {

    private static final UniversalBucketDispenseBehaviour INSTANCE = new UniversalBucketDispenseBehaviour();

    public static UniversalBucketDispenseBehaviour getInstance()
    {
        return INSTANCE;
    }

    private UniversalBucketDispenseBehaviour() {}

    public static final MapCodec<UniversalBucketDispenseBehaviour> CODEC = MapCodec.unit(INSTANCE);

    @Override
    public MapCodec<UniversalBucketDispenseBehaviour> codec() {
        return CODEC;
    }

    @Override
    @NotNull
    public DispenseResult execute(@NotNull BlockSource source, @NotNull ItemStack stack) {
        if (stack.getItem() instanceof UniversalBucketItem) {
            if (BucketLibUtil.isEmpty(stack)) {
                return fillBucket(source, stack);
            } else {
                return emptyBucket(source, stack);
            }
        }
        return Services.FLUID.dispenseFluidContainer(source, stack);
    }

    private DispenseResult fillBucket(@NotNull BlockSource source, @NotNull ItemStack stack) {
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
                return DispenseBehavior.consumeWithRemainder(source, stack, BucketLibUtil.addBlock(stack.copyWithCount(1), bucketBlock.block()));
            }
        }
        return Services.FLUID.dispenseFluidContainer(source, stack);
    }

    private DispenseResult emptyBucket(@NotNull BlockSource source, @NotNull ItemStack stack) {
        if (BucketLibUtil.containsBlock(stack)) {
            ItemStack result = placeBlock(source, stack);
            if (result != null) {
                return DispenseResult.success(result);
            }
        } else if (BucketLibUtil.containsEntityType(stack) && stack.getItem() instanceof UniversalBucketItem bucketItem) {
            return this.placeEntity(source, stack, bucketItem);
        }
        return Services.FLUID.dispenseFluidContainer(source, stack);
    }

    /** @return the emptied bucket or null if the block could not be placed */
    private static ItemStack placeBlock(@NotNull BlockSource source, @NotNull ItemStack stack) {
        ServerLevel level = source.level();
        BlockPos placePosition = source.pos().relative(source.state().getValue(DispenserBlock.FACING));
        Block placeBlock = BucketLibUtil.getBlock(stack);
        if (placeBlock != null
                && placeBlock.asItem() instanceof DispensibleContainerItem dispensibleContainerItem
                && dispensibleContainerItem.emptyContents(null, level, placePosition, null)
        ) {
            return BucketLibUtil.removeBlock(stack, level, null, true);
        }
        return null;
    }

    private DispenseResult placeEntity(@NotNull BlockSource source, @NotNull ItemStack stack, UniversalBucketItem bucketItem) {
        ServerLevel level = source.level();
        BlockPos placePosition = source.pos().relative(source.state().getValue(DispenserBlock.FACING));
        if (!BucketLibUtil.containsFluid(stack)) {
            return DispenseResult.success(bucketItem.spawnEntityFromBucket(null, level, stack, placePosition, true));
        }
        //fluid can only be placed correctly if the entity is not inside
        ItemStack stackWithoutEntity = BucketLibUtil.removeEntityData(stack.copyWithCount(1), level, null, false);
        IFluidHelper.FluidInteractionResult result = Services.FLUID.tryPlaceFluid(stackWithoutEntity, null, level, null, placePosition);
        if (!result.success()) {
            //like vanilla, a bucket whose fluid cannot be placed is dropped with the entity inside
            return DispenseResult.failure();
        }
        bucketItem.spawnEntityFromBucket(null, level, stack, placePosition, false);
        return DispenseBehavior.consumeWithRemainder(source, stack, result.stack());
    }
}
