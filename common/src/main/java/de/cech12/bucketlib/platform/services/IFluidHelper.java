package de.cech12.bucketlib.platform.services;

import net.minecraft.client.Minecraft;
import net.minecraft.client.color.block.BlockTintSource;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.dispenser.BlockSource;
import net.minecraft.core.dispenser.DispenseBehavior;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.material.Fluid;
import net.minecraft.world.level.material.Fluids;
import org.jetbrains.annotations.Nullable;

/**
 * Common fluid helper service interface.
 */
public interface IFluidHelper {

    Component getFluidDescription(Fluid fluid);

    int getFluidTemperature(Fluid fluid);

    default int getFluidTintColor(ItemStack stack) {
        var fluid = getContainedFluid(stack);
        if (fluid == Fluids.WATER) {
            return -12618012;
        }
        BlockTintSource tintSource = Minecraft.getInstance()
                .getModelManager()
                .getFluidStateModelSet()
                .get(fluid.defaultFluidState())
                .tintSource();
        return tintSource != null ? tintSource.color(fluid.defaultFluidState().createLegacyBlock()) : -1;
    }

    int getFluidLightLevel(Fluid fluid);

    boolean isFluidLighterThanAir(Fluid fluid);

    boolean hasMilkFluid();

    Fluid getMilkFluid();

    DispenseBehavior.DispenseResult dispenseFluidContainer(BlockSource source, ItemStack stack);

    Fluid getContainedFluid(ItemStack stack);

    ItemStack addFluid(ItemStack stack, Fluid fluid);

    ItemStack removeFluid(ItemStack stack, ServerLevel level, @Nullable Player player);

    FluidInteractionResult tryPickUpFluid(ItemStack stack, Player player, Level level, InteractionHand interactionHand, BlockPos pos, Direction direction);

    FluidInteractionResult tryPlaceFluid(ItemStack stack, Player player, Level level, InteractionHand interactionHand, BlockPos pos);

    void curePotionEffects(LivingEntity entity, ItemStack curativeItem);

    record FluidInteractionResult(boolean success, ItemStack stack) {}

}
