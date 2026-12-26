package de.cech12.bucketlib.platform;

import de.cech12.bucketlib.platform.services.IFluidHelper;
import de.cech12.bucketlib.util.BucketLibUtil;
import net.minecraft.client.Minecraft;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.dispenser.BlockSource;
import net.minecraft.core.dispenser.DispenseBehavior;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.FluidTags;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.attribute.EnvironmentAttributes;
import net.minecraft.world.item.BucketItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.DispenserBlock;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.material.Fluid;
import net.minecraft.world.level.material.Fluids;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.client.fluid.FluidTintSource;
import net.neoforged.neoforge.common.NeoForgeMod;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.fluids.FluidInstance;
import net.neoforged.neoforge.common.Tags;
import net.neoforged.neoforge.registries.datamaps.builtin.FluidTemperature;
import net.neoforged.neoforge.registries.datamaps.builtin.NeoForgeDataMaps;
import net.neoforged.neoforge.transfer.ResourceHandler;
import net.neoforged.neoforge.transfer.access.ItemAccess;
import net.neoforged.neoforge.transfer.fluid.DispenseFluidContainer;
import net.neoforged.neoforge.transfer.fluid.FluidResource;
import net.neoforged.neoforge.transfer.fluid.FluidUtil;
import net.neoforged.neoforge.transfer.transaction.Transaction;
import org.jetbrains.annotations.Nullable;

/**
 * The fluid service implementation for NeoForge.
 */
public class NeoforgeFluidHelper implements IFluidHelper {

    private static final DispenseFluidContainer dispenseFluidBehavior = DispenseFluidContainer.getInstance();

    @Override
    public Component getFluidDescription(Fluid fluid) {
        return fluid.getDescription();
    }

    @Override
    public int getFluidTemperature(Fluid fluid) {
        var temperature = fluid.builtInRegistryHolder().getData(NeoForgeDataMaps.FLUID_TEMPERATURES);
        return temperature == null ? FluidTemperature.WATER_TEMPERATURE : temperature.kelvin();
    }

    @Override
    public int getFluidTintColor(ItemStack stack) {
        var fluid = FluidUtil.getFirstStackContained(stack);
        FluidTintSource tintSource = Minecraft.getInstance()
                .getModelManager()
                .getFluidStateModelSet()
                .get(fluid.getFluid().defaultFluidState())
                .fluidTintSource();
        return tintSource != null ? tintSource.colorAsStack(fluid) : -1;
    }

    @Override
    public int getFluidLightLevel(Fluid fluid) {
        return fluid.getLightEmission();
    }

    @Override
    public boolean isFluidLighterThanAir(Fluid fluid) {
        return fluid.builtInRegistryHolder().is(Tags.Fluids.LIGHTER_THAN_AIR);
    }

    @Override
    public boolean hasMilkFluid() {
        return NeoForgeMod.MILK.isBound();
    }

    @Override
    public Fluid getMilkFluid() {
        return NeoForgeMod.MILK.get();
    }

    @Override
    public DispenseBehavior.DispenseResult dispenseFluidContainer(BlockSource source, ItemStack stack) {
        if (BucketLibUtil.containsMilk(stack) || containsFluidWithoutBlock(stack)) {
            return DispenseBehavior.DispenseResult.failure();
        }
        BlockPos target = source.pos().relative(source.state().getValue(DispenserBlock.FACING));
        if (waterEvaporates(stack, source.level(), target)) {
            var result = tryPlaceFluid(stack.copyWithCount(1), null, source.level(), null, target);
            return result.success() ? DispenseBehavior.consumeWithRemainder(source, stack, result.stack()) : DispenseBehavior.DispenseResult.failure();
        }
        return dispenseFluidBehavior.execute(source, stack);
    }

    @Override
    public Fluid getContainedFluid(ItemStack stack) {
        if (stack.isEmpty()) {
            return Fluids.EMPTY;
        }
        ResourceHandler<FluidResource> handler = ItemAccess.forStack(stack).getCapability(Capabilities.Fluid.ITEM);
        if (handler != null) {
            return handler.getResource(0).getFluid();
        }
        return Fluids.EMPTY;
    }

    @Override
    public ItemStack addFluid(ItemStack stack, Fluid fluid) {
        ItemAccess access = ItemAccess.forStack(stack.copy());
        ResourceHandler<FluidResource> handler = access.getCapability(Capabilities.Fluid.ITEM);
        if (handler != null) {
            try (Transaction transaction = Transaction.open(null)) {
                FluidResource resource = FluidResource.of(fluid);
                int insertedAmount = handler.insert(resource, FluidInstance.BUCKET_VOLUME, transaction);
                if (insertedAmount == FluidInstance.BUCKET_VOLUME) {
                    transaction.commit();
                    stack = access.getResource().toStack();
                }
            }
        }
        return stack;
    }

    @Override
    public ItemStack removeFluid(ItemStack stack, ServerLevel level, @Nullable Player player) {
        ItemAccess access = ItemAccess.forStack(stack.copy());
        ResourceHandler<FluidResource> handler = access.getCapability(Capabilities.Fluid.ITEM);
        if (handler != null) {
            FluidResource resource = handler.getResource(0);
            if (!resource.isEmpty()) {
                try (Transaction transaction = Transaction.open(null)) {
                    int extractedAmount = handler.extract(resource, FluidInstance.BUCKET_VOLUME, transaction);
                    if (extractedAmount == FluidInstance.BUCKET_VOLUME) {
                        //damaging is done by fluid handler
                        transaction.commit();
                        stack = access.getResource().toStack();
                    }
                }
            }
        }
        return stack;
    }

    @Override
    public FluidInteractionResult tryPickUpFluid(ItemStack stack, Player player, Level level, InteractionHand interactionHand, BlockPos pos, Direction direction) {
        ItemAccess access = ItemAccess.forStack(stack.copyWithCount(1));
        ResourceHandler<FluidResource> handler = access.getCapability(Capabilities.Fluid.ITEM);
        FluidStack pickedFluidStack = FluidUtil.tryPickupFluid(handler, player, level, pos, direction, null);
        return new FluidInteractionResult(!pickedFluidStack.isEmpty(), access.getResource().toStack());
    }

    /** NeoForge's FluidUtil does not check that a fluid has a block (e.g. gases) and would place air instead. */
    private boolean containsFluidWithoutBlock(ItemStack stack) {
        Fluid fluid = getContainedFluid(stack);
        return fluid != Fluids.EMPTY && fluid.defaultFluidState().createLegacyBlock().isAir();
    }

    private boolean waterEvaporates(ItemStack stack, Level level, BlockPos pos) {
        return level.environmentAttributes().getValue(EnvironmentAttributes.WATER_EVAPORATES, pos)
                && getContainedFluid(stack).builtInRegistryHolder().is(FluidTags.WATER);
    }

    @Override
    public FluidInteractionResult tryPlaceFluid(ItemStack stack, Player player, Level level, InteractionHand interactionHand, BlockPos pos) {
        if (BucketLibUtil.containsMilk(stack) || containsFluidWithoutBlock(stack)) {
            return new FluidInteractionResult(false, stack);
        }
        // NeoForge's FluidUtil only checks custom vaporization hooks. Vanilla also checks the dimension.
        if (waterEvaporates(stack, level, pos)) {
            if (((BucketItem) Items.WATER_BUCKET).emptyContents(player, level, pos, null)) {
                return new FluidInteractionResult(true, removeFluid(stack, level instanceof ServerLevel server ? server : null, player));
            }
            return new FluidInteractionResult(false, stack);
        }
        ItemAccess access = ItemAccess.forStack(stack.copy());
        ResourceHandler<FluidResource> handler = access.getCapability(Capabilities.Fluid.ITEM);
        FluidStack placedFluidStack = FluidUtil.tryPlaceFluid(handler, player, level, pos, false, null);
        return new FluidInteractionResult(!placedFluidStack.isEmpty(), access.getResource().toStack());
    }

    @Override
    public void curePotionEffects(LivingEntity entity, ItemStack curativeItem) {
        entity.removeAllEffects(); //wait for https://github.com/neoforged/NeoForge/pull/1603
    }

}
