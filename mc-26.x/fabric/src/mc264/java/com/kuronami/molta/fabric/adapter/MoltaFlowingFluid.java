package com.kuronami.molta.fabric.adapter;

import com.kuronami.molta.Molta;
import com.kuronami.molta.registry.bridge.MoltaFluidDef;
import com.kuronami.molta.registry.bridge.MoltaReg;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.LevelAccessor;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.LiquidBlock;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.material.FlowingFluid;
import net.minecraft.world.level.material.Fluid;
import net.minecraft.world.level.material.FluidState;

/**
 * Clean-room {@link FlowingFluid} implementation for Fabric 26.4 backed by
 * {@link MoltaFluidDef}. 26.4 models source and flowing as states of one
 * fluid, so both variants are complete flowing fluids.
 */
public class MoltaFlowingFluid extends FlowingFluid {

    protected final MoltaFluidDef def;

    protected MoltaFlowingFluid(MoltaFluidDef def) {
        super(propertiesFor(def));
        this.def = def;
    }

    private static Fluid.Properties propertiesFor(MoltaFluidDef def) {
        Fluid.Properties props = Fluid.Properties.of()
                .explosionResistance(100.0F);
        if (def.bucketSupplier() != null) {
            Identifier bucketId = def.bucketSupplier() instanceof MoltaReg<?> reg
                    ? reg.id()
                    : Identifier.fromNamespaceAndPath(Molta.MODID, def.id() + "_bucket");
            props.bucketItem(ResourceKey.create(Registries.ITEM, bucketId));
        }
        return props;
    }

    public MoltaFluidDef def() {
        return def;
    }

    @Override
    protected boolean canConvertToSource(ServerLevel level) {
        return false;
    }

    @Override
    protected void beforeDestroyingBlock(LevelAccessor level, BlockPos pos, BlockState state) {
        BlockEntity be = state.hasBlockEntity() ? level.getBlockEntity(pos) : null;
        Block.dropResources(state, level, pos, be);
    }

    @Override
    protected int getSlopeFindDistance(LevelReader level) {
        return 4;
    }

    @Override
    protected int getDropOff(LevelReader level) {
        return 1;
    }

    @Override
    protected boolean canBeReplacedWith(FluidState state, BlockGetter level, BlockPos pos,
            FluidState other, Direction direction) {
        return direction == Direction.DOWN
                && !(other.getType() instanceof MoltaFlowingFluid fluid && fluid.def == this.def);
    }

    @Override
    public int getTickDelay(LevelReader level) {
        return 5;
    }

    @Override
    protected BlockState createLegacyBlock(FluidState state) {
        if (def.blockSupplier() == null) {
            return Blocks.AIR.defaultBlockState();
        }
        return def.blockSupplier().get().defaultBlockState()
                .setValue(LiquidBlock.LEVEL, getLegacyLevel(state));
    }

    /** 26.4 registers one entry per id; both variants share the same behavior. */
    public static class Source extends MoltaFlowingFluid {
        public Source(MoltaFluidDef def) {
            super(def);
        }
    }

    /** 26.4 registers one entry per id; both variants share the same behavior. */
    public static class Flowing extends MoltaFlowingFluid {
        public Flowing(MoltaFluidDef def) {
            super(def);
        }
    }
}
