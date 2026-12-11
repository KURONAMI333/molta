package com.kuronami.molta.compat.jade;

import com.kuronami.molta.Molta;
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
import com.kuronami.molta.registry.block.SteamAssemblerBlock;
import com.kuronami.molta.registry.block.OreWasherBlock;
import com.kuronami.molta.registry.block.SteamSawBlock;
import com.kuronami.molta.registry.block.SteamPumpBlock;
import com.kuronami.molta.registry.block.HighPressureBoilerControllerBlock;
import com.kuronami.molta.registry.block.HighPressureBoilerVentBlock;
import com.kuronami.molta.registry.block.DistillationAlembicBlock;
import com.kuronami.molta.registry.block.QuenchingBathBlock;
import com.kuronami.molta.registry.block.MagmaCoreControllerBlock;
import com.kuronami.molta.registry.block.MagmaCorePortBlock;
import net.minecraft.resources.ResourceLocation;
import snownee.jade.api.IWailaClientRegistration;
import snownee.jade.api.IWailaCommonRegistration;
import snownee.jade.api.IWailaPlugin;
import snownee.jade.api.WailaPlugin;

@WailaPlugin(Molta.MODID)
public class MoltaJadePlugin implements IWailaPlugin {
    public static final ResourceLocation PLUGIN_UID =
            ResourceLocation.fromNamespaceAndPath(Molta.MODID, Molta.MODID);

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
        registration.registerBlockDataProvider(provider, SteamAssemblerBlock.class);
        registration.registerBlockDataProvider(provider, OreWasherBlock.class);
        registration.registerBlockDataProvider(provider, SteamSawBlock.class);
        registration.registerBlockDataProvider(provider, SteamPumpBlock.class);
        registration.registerBlockDataProvider(provider, HighPressureBoilerControllerBlock.class);
        registration.registerBlockDataProvider(provider, HighPressureBoilerVentBlock.class);
        registration.registerBlockDataProvider(provider, DistillationAlembicBlock.class);
        registration.registerBlockDataProvider(provider, QuenchingBathBlock.class);
        registration.registerBlockDataProvider(provider, MagmaCoreControllerBlock.class);
        registration.registerBlockDataProvider(provider, MagmaCorePortBlock.class);
    }

    @Override
    public void registerClient(IWailaClientRegistration registration) {
        registration.addConfig(PLUGIN_UID, true);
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
        registration.registerBlockComponent(provider, SteamAssemblerBlock.class);
        registration.registerBlockComponent(provider, OreWasherBlock.class);
        registration.registerBlockComponent(provider, SteamSawBlock.class);
        registration.registerBlockComponent(provider, SteamPumpBlock.class);
        registration.registerBlockComponent(provider, HighPressureBoilerControllerBlock.class);
        registration.registerBlockComponent(provider, HighPressureBoilerVentBlock.class);
        registration.registerBlockComponent(provider, DistillationAlembicBlock.class);
        registration.registerBlockComponent(provider, QuenchingBathBlock.class);
        registration.registerBlockComponent(provider, MagmaCoreControllerBlock.class);
        registration.registerBlockComponent(provider, MagmaCorePortBlock.class);
    }
}
