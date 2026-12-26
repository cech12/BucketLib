package de.cech12.bucketlib.mixin;

import de.cech12.bucketlib.api.item.UniversalBucketItem;
import de.cech12.bucketlib.util.BucketLibUtil;
import net.minecraft.core.Direction;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.entity.AbstractFurnaceBlockEntity;
import net.minecraft.world.level.material.Fluids;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin({AbstractFurnaceBlockEntity.class})
public abstract class AbstractFurnaceBlockEntityMixin {

    @Inject(at = @At("RETURN"), method = "canTakeItemThroughFace", cancellable = true)
    public void canTakeItemThroughFaceProxy(final int slot, final ItemStack itemStack, final Direction direction, CallbackInfoReturnable<Boolean> cir) {
        if (!cir.getReturnValue() && direction == Direction.DOWN && slot == 1 && !itemStack.isEmpty() && itemStack.getItem() instanceof UniversalBucketItem
                && (BucketLibUtil.isEmpty(itemStack) || BucketLibUtil.getFluid(itemStack) == Fluids.WATER)
        ) {
            cir.setReturnValue(true);
        }
    }

}
