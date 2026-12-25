package com.kuronami.molta.compat.jade;

import com.kuronami.molta.Molta;
import com.kuronami.molta.entity.HarvesterBotEntity;
import com.kuronami.molta.entity.ScavengerBotEntity;
import com.kuronami.molta.entity.SteamAutomatonEntity;
import com.kuronami.molta.entity.SteamBuggyEntity;
import com.kuronami.molta.machine.MachineFootprint;
import com.kuronami.molta.registry.ModBlocks;
import com.kuronami.molta.registry.block.SteamBoilerBlock;
import com.kuronami.molta.registry.block.SteamCrusherBlock;
import com.kuronami.molta.registry.block.SteamFurnaceBlock;
import com.kuronami.molta.registry.block.SteamRollerBlock;
import com.kuronami.molta.registry.block.CastIronTankBlock;
import com.kuronami.molta.registry.block.WaterIntakeBlock;
import com.kuronami.molta.registry.block.HeavyBlastDoorBlock;
import com.kuronami.molta.registry.block.MachinePartBlock;
import com.kuronami.molta.registry.block.BlastDoorPartBlock;
import com.kuronami.molta.registry.block.AlloyMixerBlock;
import com.kuronami.molta.registry.block.CastingStamperBlock;
import com.kuronami.molta.registry.block.CrucibleMelterBlock;
import com.kuronami.molta.registry.block.OreWasherBlock;
import com.kuronami.molta.registry.block.SteamSawBlock;
import com.kuronami.molta.registry.block.SteamPumpBlock;
import com.kuronami.molta.registry.block.HighPressureBoilerControllerBlock;
import com.kuronami.molta.registry.block.HighPressureBoilerVentBlock;
import com.kuronami.molta.registry.block.DistillationAlembicBlock;
import com.kuronami.molta.registry.block.QuenchingBathBlock;
import com.kuronami.molta.registry.block.MagmaCoreControllerBlock;
import com.kuronami.molta.registry.block.AnchorCoreBlock;
import com.kuronami.molta.registry.block.LargeBronzeVaultBlock;
import com.kuronami.molta.registry.block.LargeBronzeTankBlock;
import com.kuronami.molta.registry.block.CoolingJacketBlock;
import com.kuronami.molta.registry.block.CopperPipeNozzleBlock;
import com.kuronami.molta.registry.block.FluidFilterBlock;
import com.kuronami.molta.registry.block.GreatForgePressBlock;
import com.kuronami.molta.registry.block.HpBoilerPartBlock;
import com.kuronami.molta.registry.block.ItemFilterBlock;
import com.kuronami.molta.registry.block.MagmaBoilerBlock;
import com.kuronami.molta.registry.block.MoltenSpoutBlock;
import com.kuronami.molta.registry.block.MoltenTroughBlock;
import com.kuronami.molta.registry.block.PressureDrumBlock;
import com.kuronami.molta.registry.block.PressureGaugeBlock;
import com.kuronami.molta.registry.block.PressureRegulatorBlock;
import com.kuronami.molta.registry.block.SteamChargingStandBlock;
import com.kuronami.molta.registry.block.SteamWhistleBlock;
import com.kuronami.molta.registry.block.SubterraneanBoreBlock;
import com.kuronami.molta.registry.block.SubterraneanRelayBlock;
import com.kuronami.molta.registry.block.WasteHeatBoilerBlock;
import com.kuronami.molta.registry.block.SteamCrafterBlock;
import com.kuronami.molta.registry.block.SteamBreakerBlock;
import com.kuronami.molta.registry.block.SteamPlacerBlock;
import com.kuronami.molta.registry.blockentity.*;
import com.kuronami.molta.registry.block.FluidBottlerBlock;
import com.kuronami.molta.registry.block.SteamScavengerDockBlock;
import com.kuronami.molta.registry.block.SteamHarvesterDockBlock;
import com.kuronami.molta.registry.block.SteamDronePortBlock;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;
import snownee.jade.api.Accessor;
import snownee.jade.api.BlockAccessor;
import snownee.jade.api.IWailaClientRegistration;
import snownee.jade.api.IWailaCommonRegistration;
import snownee.jade.api.IWailaPlugin;
import snownee.jade.api.WailaPlugin;

@WailaPlugin(Molta.MODID)
public class MoltaJadePlugin implements IWailaPlugin {
    public static final ResourceLocation PLUGIN_UID =
            new ResourceLocation(Molta.MODID, Molta.MODID);

    @Override
    public void register(IWailaCommonRegistration registration) {
        var provider = new MoltaServerDataProvider();
        registration.registerBlockDataProvider(provider, SteamBoilerBlockEntity.class);
        registration.registerBlockDataProvider(provider, SteamCrusherBlockEntity.class);
        registration.registerBlockDataProvider(provider, SteamFurnaceBlockEntity.class);
        registration.registerBlockDataProvider(provider, SteamRollerBlockEntity.class);
        registration.registerBlockDataProvider(provider, CastIronTankBlockEntity.class);
        registration.registerBlockDataProvider(provider, WaterIntakeBlockEntity.class);
        registration.registerBlockDataProvider(provider, HeavyBlastDoorBlockEntity.class);
        registration.registerBlockDataProvider(provider, CrucibleMelterBlockEntity.class);
        registration.registerBlockDataProvider(provider, AlloyMixerBlockEntity.class);
        registration.registerBlockDataProvider(provider, CastingStamperBlockEntity.class);
        registration.registerBlockDataProvider(provider, OreWasherBlockEntity.class);
        registration.registerBlockDataProvider(provider, SteamSawBlockEntity.class);
        registration.registerBlockDataProvider(provider, SteamPumpBlockEntity.class);
        registration.registerBlockDataProvider(provider, HighPressureBoilerBlockEntity.class);
        registration.registerBlockDataProvider(provider, HighPressureBoilerVentBlockEntity.class);
        registration.registerBlockDataProvider(provider, DistillationAlembicBlockEntity.class);
        registration.registerBlockDataProvider(provider, QuenchingBathBlockEntity.class);
        registration.registerBlockDataProvider(provider, MagmaCoreBlockEntity.class);
        registration.registerBlockDataProvider(provider, MagmaBoilerBlockEntity.class);
        registration.registerBlockDataProvider(provider, SubterraneanBoreBlockEntity.class);
        registration.registerBlockDataProvider(provider, GreatForgePressBlockEntity.class);
        registration.registerBlockDataProvider(provider, AnchorCoreBlockEntity.class);
        registration.registerBlockDataProvider(provider, SubterraneanRelayBlockEntity.class);
        registration.registerBlockDataProvider(provider, PressureDrumBlockEntity.class);
        registration.registerBlockDataProvider(provider, PressureGaugeBlockEntity.class);
        registration.registerBlockDataProvider(provider, PressureRegulatorBlockEntity.class);
        registration.registerBlockDataProvider(provider, LargeBronzeVaultBlockEntity.class);
        registration.registerBlockDataProvider(provider, LargeBronzeTankBlockEntity.class);
        registration.registerBlockDataProvider(provider, CoolingJacketBlockEntity.class);
        registration.registerBlockDataProvider(provider, CopperPipeNozzleBlockEntity.class);
        registration.registerBlockDataProvider(provider, SteamChargingStandBlockEntity.class);
        registration.registerBlockDataProvider(provider, ItemFilterBlockEntity.class);
        registration.registerBlockDataProvider(provider, FluidFilterBlockEntity.class);
        registration.registerBlockDataProvider(provider, WasteHeatBoilerBlockEntity.class);
        registration.registerBlockDataProvider(provider, SteamWhistleBlockEntity.class);
        registration.registerBlockDataProvider(provider, MoltenTroughBlockEntity.class);
        registration.registerBlockDataProvider(provider, MoltenSpoutBlockEntity.class);
        registration.registerBlockDataProvider(provider, SteamCrafterBlockEntity.class);
        registration.registerBlockDataProvider(provider, SteamBreakerBlockEntity.class);
        registration.registerBlockDataProvider(provider, SteamPlacerBlockEntity.class);
        registration.registerBlockDataProvider(provider, FluidBottlerBlockEntity.class);
        registration.registerBlockDataProvider(provider,
                SteamScavengerDockBlockEntity.class);
        registration.registerBlockDataProvider(provider,
                SteamHarvesterDockBlockEntity.class);
        registration.registerBlockDataProvider(provider,
                SteamDronePortBlockEntity.class);
        registration.registerBlockDataProvider(provider,
                SteamDigesterBlockEntity.class);
        var entityProvider = new MoltaEntityServerDataProvider();
        registration.registerEntityDataProvider(entityProvider, SteamAutomatonEntity.class);
        registration.registerEntityDataProvider(entityProvider, SteamBuggyEntity.class);
        registration.registerEntityDataProvider(entityProvider, HarvesterBotEntity.class);
        registration.registerEntityDataProvider(entityProvider, ScavengerBotEntity.class);
    }

    @Override
    public void registerClient(IWailaClientRegistration registration) {
        registration.addConfig(PLUGIN_UID, true);
        registration.addRayTraceCallback((hitResult, originalAccessor, accessor) ->
                redirectMachinePart(registration, accessor));
        var provider = new MoltaBlockComponentProvider();
        registration.registerBlockComponent(provider, SteamBoilerBlock.class);
        registration.registerBlockComponent(provider, SteamCrusherBlock.class);
        registration.registerBlockComponent(provider, SteamFurnaceBlock.class);
        registration.registerBlockComponent(provider, SteamRollerBlock.class);
        registration.registerBlockComponent(provider, CastIronTankBlock.class);
        registration.registerBlockComponent(provider, WaterIntakeBlock.class);
        registration.registerBlockComponent(provider, HeavyBlastDoorBlock.class);
        registration.registerBlockComponent(provider, MachinePartBlock.class);
        registration.registerBlockComponent(provider, BlastDoorPartBlock.class);
        registration.registerBlockComponent(provider, CrucibleMelterBlock.class);
        registration.registerBlockComponent(provider, AlloyMixerBlock.class);
        registration.registerBlockComponent(provider, CastingStamperBlock.class);
        registration.registerBlockComponent(provider, OreWasherBlock.class);
        registration.registerBlockComponent(provider, SteamSawBlock.class);
        registration.registerBlockComponent(provider, SteamPumpBlock.class);
        registration.registerBlockComponent(provider, HighPressureBoilerControllerBlock.class);
        registration.registerBlockComponent(provider, HighPressureBoilerVentBlock.class);
        registration.registerBlockComponent(provider, DistillationAlembicBlock.class);
        registration.registerBlockComponent(provider, QuenchingBathBlock.class);
        registration.registerBlockComponent(provider, MagmaCoreControllerBlock.class);
        registration.registerBlockComponent(provider, MagmaBoilerBlock.class);
        registration.registerBlockComponent(provider, SubterraneanBoreBlock.class);
        registration.registerBlockComponent(provider, GreatForgePressBlock.class);
        registration.registerBlockComponent(provider, AnchorCoreBlock.class);
        registration.registerBlockComponent(provider, SubterraneanRelayBlock.class);
        registration.registerBlockComponent(provider, PressureDrumBlock.class);
        registration.registerBlockComponent(provider, PressureGaugeBlock.class);
        registration.registerBlockComponent(provider, PressureRegulatorBlock.class);
        registration.registerBlockComponent(provider, LargeBronzeVaultBlock.class);
        registration.registerBlockComponent(provider, LargeBronzeTankBlock.class);
        registration.registerBlockComponent(provider, CoolingJacketBlock.class);
        registration.registerBlockComponent(provider, CopperPipeNozzleBlock.class);
        registration.registerBlockComponent(provider, SteamChargingStandBlock.class);
        registration.registerBlockComponent(provider, ItemFilterBlock.class);
        registration.registerBlockComponent(provider, FluidFilterBlock.class);
        registration.registerBlockComponent(provider, WasteHeatBoilerBlock.class);
        registration.registerBlockComponent(provider, SteamWhistleBlock.class);
        registration.registerBlockComponent(provider, MoltenTroughBlock.class);
        registration.registerBlockComponent(provider, MoltenSpoutBlock.class);
        registration.registerBlockComponent(provider, SteamCrafterBlock.class);
        registration.registerBlockComponent(provider, SteamBreakerBlock.class);
        registration.registerBlockComponent(provider, SteamPlacerBlock.class);
        registration.registerBlockComponent(provider, FluidBottlerBlock.class);
        registration.registerBlockComponent(provider, SteamScavengerDockBlock.class);
        registration.registerBlockComponent(provider, SteamHarvesterDockBlock.class);
        registration.registerBlockComponent(provider, SteamDronePortBlock.class);
        registration.registerBlockComponent(provider,
                com.kuronami.molta.registry.block.SteamDigesterBlock.class);
        var entityProvider = new MoltaEntityComponentProvider();
        registration.registerEntityComponent(entityProvider, SteamAutomatonEntity.class);
        registration.registerEntityComponent(entityProvider, SteamBuggyEntity.class);
        registration.registerEntityComponent(entityProvider, HarvesterBotEntity.class);
        registration.registerEntityComponent(entityProvider, ScavengerBotEntity.class);
    }

    /**
     * Shows a machine part as its controller, so the Jade header carries the
     * real machine name (magma core, steam boiler, ...) instead of the generic
     * proxy block name.
     */
    private static Accessor<?> redirectMachinePart(IWailaClientRegistration registration,
            Accessor<?> accessor) {
        if (!(accessor instanceof BlockAccessor blockAccessor)) {
            return accessor;
        }
        BlockState state = blockAccessor.getBlockState();
        if (!state.is(ModBlocks.MACHINE_PART.get()) && !state.is(ModBlocks.BLAST_DOOR_PART.get())
                && !(state.getBlock() instanceof HpBoilerPartBlock)) {
            return accessor;
        }
        Level level = blockAccessor.getLevel();
        BlockPos master = MachineFootprint.masterPos(blockAccessor.getPosition(), state);
        if (level == null || !level.isLoaded(master)) {
            return accessor;
        }
        BlockHitResult hit = blockAccessor.getHitResult();
        return registration.blockAccessor()
                .from(blockAccessor)
                .hit(new BlockHitResult(hit.getLocation(), hit.getDirection(), master, hit.isInside()))
                .blockState(level.getBlockState(master))
                .blockEntity(() -> level.getBlockEntity(master))
                .build();
    }
}
