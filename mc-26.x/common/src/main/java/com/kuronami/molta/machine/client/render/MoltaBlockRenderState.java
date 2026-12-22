package com.kuronami.molta.machine.client.render;

import com.geckolib.constant.dataticket.DataTicket;
import com.geckolib.renderer.base.GeoRenderState;
import com.kuronami.molta.transfer.MoltaFluidStack;
import net.minecraft.client.renderer.blockentity.state.BlockEntityRenderState;
import net.minecraft.client.renderer.item.ItemStackRenderState;
import net.minecraft.core.Direction;
import net.minecraft.world.level.Level;
import org.jetbrains.annotations.Nullable;

import java.util.HashMap;
import java.util.Map;

/**
 * Shared {@link BlockEntityRenderState} implementing {@link GeoRenderState} for
 * Molta's GeckoLib 5.x machine block entity renderers on MC 26.x.
 */
public class MoltaBlockRenderState extends BlockEntityRenderState implements GeoRenderState {

    private final Map<DataTicket<?>, Object> geckolibData = new HashMap<>();

    public Direction facing = Direction.NORTH;
    @Nullable
    public Level level;
    public boolean active;
    public int bellowsCount;
    public MoltaFluidStack displayFluid = MoltaFluidStack.EMPTY;
    public int fluidCapacityMb;
    public final ItemStackRenderState workpiece = new ItemStackRenderState();
    public boolean hasWorkpiece;
    public final ItemStackRenderState secondaryWorkpiece = new ItemStackRenderState();
    public boolean hasSecondaryWorkpiece;
    public int customInt;
    public float customFloat;
    public boolean customFlag;

    @Override
    public Map<DataTicket<?>, Object> getDataMap() {
        return geckolibData;
    }
}
