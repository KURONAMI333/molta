package com.kuronami.molta.machine.client.render;

import com.geckolib.constant.DataTickets;
import com.geckolib.constant.dataticket.DataTicket;
import com.geckolib.renderer.base.GeoRenderState;
import com.kuronami.molta.transfer.MoltaFluidStack;
import it.unimi.dsi.fastutil.objects.Reference2ObjectOpenHashMap;
import net.minecraft.client.renderer.blockentity.state.BlockEntityRenderState;
import net.minecraft.client.renderer.item.ItemStackRenderState;
import net.minecraft.core.Direction;
import net.minecraft.world.level.Level;
import org.jetbrains.annotations.Nullable;

import java.util.Map;

/**
 * Shared {@link BlockEntityRenderState} implementing {@link GeoRenderState} for
 * Molta's GeckoLib 5.x machine block entity renderers on MC 26.x.
 *
 * <p>All {@link GeoRenderState} storage methods ({@code addGeckolibData},
 * {@code hasGeckolibData}, {@code getDataMap}) must be overridden together so
 * they share this subclass's map instead of splitting writes across the map
 * injected onto {@link BlockEntityRenderState} by GeckoLib's mixin.</p>
 */
public class MoltaBlockRenderState extends BlockEntityRenderState implements GeoRenderState {

    private final Map<DataTicket<?>, Object> geckolibData = new Reference2ObjectOpenHashMap<>();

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
    public <D> void addGeckolibData(DataTicket<D> dataTicket, D data) {
        this.geckolibData.put(dataTicket, data);
    }

    @Override
    public boolean hasGeckolibData(DataTicket<?> dataTicket) {
        return this.geckolibData.containsKey(dataTicket);
    }

    @Override
    public int getPackedLight() {
        return this.getOrDefaultGeckolibData(DataTickets.PACKED_LIGHT, this.lightCoords);
    }

    @Override
    public Map<DataTicket<?>, Object> getDataMap() {
        return this.geckolibData;
    }
}
