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
import com.kuronami.molta.registry.block.LargeBronzeVaultBlockBase;
import com.kuronami.molta.registry.block.LargeBronzeTankBlockBase;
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
import com.kuronami.molta.registry.block.FluidBottlerBlock;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.Identifier;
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
    public static final Identifier PLUGIN_UID =
            Identifier.fromNamespaceAndPath(Molta.MODID, Molta.MODID);

    @Override
    public void register(IWailaCommonRegistration registration) {
        var provider = new MoltaServerDataProvider();
        registration.registerBlockDataProvider(provider, SteamBoilerBlock.class);
        registration.registerBlockDataProvider(provider, SteamCrusherBlock.class);
        registration.registerBlockDataProvider(provider, SteamFurnaceBlock.class);
        registration.registerBlockDataProvider(provider, SteamRollerBlock.class);
        registration.registerBlockDataProvider(provider, CastIronTankBlock.class);
        registration.registerBlockDataProvider(provider, WaterIntakeBlock.class);
        registration.registerBlockDataProvider(provider, HeavyBlastDoorBlock.class);
        registration.registerBlockDataProvider(provider, MachinePartBlock.class);
        registration.registerBlockDataProvider(provider, BlastDoorPartBlock.class);
        registration.registerBlockDataProvider(provider, CrucibleMelterBlock.class);
        registration.registerBlockDataProvider(provider, AlloyMixerBlock.class);
        registration.registerBlockDataProvider(provider, CastingStamperBlock.class);
        registration.registerBlockDataProvider(provider, OreWasherBlock.class);
        registration.registerBlockDataProvider(provider, SteamSawBlock.class);
        registration.registerBlockDataProvider(provider, SteamPumpBlock.class);
        registration.registerBlockDataProvider(provider, HighPressureBoilerControllerBlock.class);
        registration.registerBlockDataProvider(provider, HighPressureBoilerVentBlock.class);
        registration.registerBlockDataProvider(provider, DistillationAlembicBlock.class);
        registration.registerBlockDataProvider(provider, QuenchingBathBlock.class);
        registration.registerBlockDataProvider(provider, MagmaCoreControllerBlock.class);
        registration.registerBlockDataProvider(provider, MagmaBoilerBlock.class);
        registration.registerBlockDataProvider(provider, SubterraneanBoreBlock.class);
        registration.registerBlockDataProvider(provider, GreatForgePressBlock.class);
        registration.registerBlockDataProvider(provider, AnchorCoreBlock.class);
        registration.registerBlockDataProvider(provider, SubterraneanRelayBlock.class);
        registration.registerBlockDataProvider(provider, PressureDrumBlock.class);
        registration.registerBlockDataProvider(provider, PressureGaugeBlock.class);
        registration.registerBlockDataProvider(provider, PressureRegulatorBlock.class);
        registration.registerBlockDataProvider(provider, LargeBronzeVaultBlockBase.class);
        registration.registerBlockDataProvider(provider, LargeBronzeTankBlockBase.class);
        registration.registerBlockDataProvider(provider, CoolingJacketBlock.class);
        registration.registerBlockDataProvider(provider, CopperPipeNozzleBlock.class);
        registration.registerBlockDataProvider(provider, SteamChargingStandBlock.class);
        registration.registerBlockDataProvider(provider, ItemFilterBlock.class);
        registration.registerBlockDataProvider(provider, FluidFilterBlock.class);
        registration.registerBlockDataProvider(provider, WasteHeatBoilerBlock.class);
        registration.registerBlockDataProvider(provider, SteamWhistleBlock.class);
        registration.registerBlockDataProvider(provider, MoltenTroughBlock.class);
        registration.registerBlockDataProvider(provider, MoltenSpoutBlock.class);
        registration.registerBlockDataProvider(provider, SteamCrafterBlock.class);
        registration.registerBlockDataProvider(provider, SteamBreakerBlock.class);
        registration.registerBlockDataProvider(provider, SteamPlacerBlock.class);
        registration.registerBlockDataProvider(provider, FluidBottlerBlock.class);
        registration.registerBlockDataProvider(provider,
                com.kuronami.molta.registry.block.SteamScavengerDockBlock.class);
        registration.registerBlockDataProvider(provider,
                com.kuronami.molta.registry.block.SteamHarvesterDockBlock.class);
        registration.registerBlockDataProvider(provider,
                com.kuronami.molta.registry.block.SteamDronePortBlock.class);
        registration.registerBlockDataProvider(provider,
                com.kuronami.molta.registry.block.SteamDigesterBlock.class);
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
        registration.registerBlockComponent(provider, LargeBronzeVaultBlockBase.class);
        registration.registerBlockComponent(provider, LargeBronzeTankBlockBase.class);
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
        registration.registerBlockComponent(provider,
                com.kuronami.molta.registry.block.SteamScavengerDockBlock.class);
        registration.registerBlockComponent(provider,
                com.kuronami.molta.registry.block.SteamHarvesterDockBlock.class);
        registration.registerBlockComponent(provider,
                com.kuronami.molta.registry.block.SteamDronePortBlock.class);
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
