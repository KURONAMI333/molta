package com.kuronami.molta.item;

import com.kuronami.molta.registry.ModFluids;
import net.minecraft.core.BlockPos;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.BucketItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.material.Fluid;
import net.minecraft.world.phys.BlockHitResult;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.fluids.capability.IFluidHandler;

import java.util.function.Supplier;

/**
 * A bucket of steam. Right-clicking a block that exposes a fluid handler
 * pours the whole 1,000 mB into it and returns an empty bucket (survival).
 * The fluid itself is never placed as a block.
 */
public class SteamBucketItem extends BucketItem {
    private final Supplier<? extends Fluid> fluidSupplier;

    public SteamBucketItem(Supplier<? extends Fluid> fluid, Properties properties) {
        super(fluid.get(), properties);
        this.fluidSupplier = fluid;
    }

    @Override
    public InteractionResult useOn(UseOnContext ctx) {
        Level level = ctx.getLevel();
        Player player = ctx.getPlayer();
        BlockPos clickedPos = ctx.getClickedPos();
        IFluidHandler handler = level.getCapability(Capabilities.FluidHandler.BLOCK,
                clickedPos, ctx.getClickedFace());
        if (handler == null) {
            return InteractionResult.PASS;
        }
        FluidStack stack = new FluidStack(fluidSupplier.get(), 1000);
        int accepted = handler.fill(stack, IFluidHandler.FluidAction.SIMULATE);
        if (accepted < 1000) {
            return InteractionResult.PASS;
        }
        if (!level.isClientSide()) {
            handler.fill(stack, IFluidHandler.FluidAction.EXECUTE);
            if (player != null && !player.isCreative()) {
                ItemStack held = ctx.getItemInHand();
                held.shrink(1);
                ItemStack empty = new ItemStack(Items.BUCKET);
                if (!player.getInventory().add(empty)) {
                    player.drop(empty, false);
                }
            }
        }
        return InteractionResult.SUCCESS;
    }

    @Override
    public InteractionResultHolder<ItemStack> use(Level level, Player player, net.minecraft.world.InteractionHand hand) {
        return InteractionResultHolder.pass(player.getItemInHand(hand));
    }

    @Override
    public boolean emptyContents(Player player, Level level, BlockPos pos, BlockHitResult hitResult) {
        return false;
    }

    @Override
    public boolean emptyContents(Player player, Level level, BlockPos pos, BlockHitResult hitResult,
            ItemStack container) {
        return false;
    }
}
