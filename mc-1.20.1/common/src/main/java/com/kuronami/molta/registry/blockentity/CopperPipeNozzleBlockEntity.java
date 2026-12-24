package com.kuronami.molta.registry.blockentity;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundSource;

import com.kuronami.molta.registry.ModBlockEntities;
import com.kuronami.molta.registry.ModFluids;
import com.kuronami.molta.registry.ModParticles;
import com.kuronami.molta.registry.block.CopperPipeNozzleBlock;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.TamableAnimal;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.decoration.ArmorStand;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.RecipeType;
import net.minecraft.world.item.crafting.SmeltingRecipe;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.BonemealableBlock;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.material.Fluid;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import com.kuronami.molta.transfer.MoltaFluidStack;
import com.kuronami.molta.transfer.MoltaFluidHandler;
import com.kuronami.molta.transfer.MoltaFluidTank;
import software.bernie.geckolib.animatable.GeoBlockEntity;
import software.bernie.geckolib.core.animatable.instance.AnimatableInstanceCache;
import software.bernie.geckolib.core.animation.AnimationController;
import software.bernie.geckolib.core.animation.AnimationState;
import software.bernie.geckolib.core.object.PlayState;
import software.bernie.geckolib.core.animation.RawAnimation;
import software.bernie.geckolib.core.animation.AnimatableManager;
import software.bernie.geckolib.util.GeckoLibUtil;

import javax.annotation.Nullable;
import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;
import java.util.function.Supplier;

/**
 * Copper pipe nozzle: holds one of five fluids (2,000 mB) and sprays it
 * along its facing while fed. The fluid in the tank selects the mode:
 * blaze fuel burns hostiles and smelts dropped items, steam and superheated
 * steam push entities along the jet, growth mist bonemeals plants, and
 * healing mist mends players and tamed animals. Redstone halts the spray.
 */
public class CopperPipeNozzleBlockEntity extends BlockEntity implements GeoBlockEntity {
    public static final int CAPACITY_MB = 2000;
    public static final int BLAZE_RANGE = 6;
    public static final int STEAM_RANGE = 8;
    public static final int SUPERHEATED_RANGE = 12;
    public static final int JET_DAMAGE_INTERVAL = 5;
    public static final int MIST_INTERVAL = 20;
    public static final int SMELT_INTERVAL = 20;
    public static final int DEPLOY_TICKS = 18;
    public static final double STEAM_PUSH_SPEED = 0.45;
    public static final double SUPERHEATED_PUSH_SPEED = 0.65;
    public static final int MOLTEN_RANGE = 5;
    public static final float MOLTEN_DAMAGE = 4.0F;
    public static final float MOLTEN_IGNITE_SECONDS = 4.0F;
    public static final int MOLTEN_SLOWNESS_TICKS = 40;

    public enum Mode {
        BLAZE(4, ModFluids.GEOTHERMAL_FUEL, ModFluids.GEOTHERMAL_FUEL_FLOWING),
        STEAM(4, ModFluids.STEAM, ModFluids.STEAM_FLOWING),
        SUPERHEATED_STEAM(4, ModFluids.SUPERHEATED_STEAM, ModFluids.SUPERHEATED_STEAM_FLOWING),
        GROWTH_MIST(2, ModFluids.GROWTH_MIST, ModFluids.GROWTH_MIST_FLOWING),
        HEALING_MIST(2, ModFluids.HEALING_MIST, ModFluids.HEALING_MIST_FLOWING),
        MOLTEN_METAL(8, null, null);

        private final int costPerTick;
        @Nullable
        private final Supplier<? extends Fluid> source;
        @Nullable
        private final Supplier<? extends Fluid> flowing;

        Mode(int costPerTick, @Nullable Supplier<? extends Fluid> source,
                @Nullable Supplier<? extends Fluid> flowing) {
            this.costPerTick = costPerTick;
            this.source = source;
            this.flowing = flowing;
        }

        public int costPerTick() {
            return costPerTick;
        }

        boolean isMolten() {
            return source == null || flowing == null;
        }

        boolean matches(Fluid fluid) {
            if (isMolten()) {
                return MoltenTroughBlockEntity.isHotFluid(new MoltaFluidStack(fluid, 1));
            }
            return fluid == source.get() || fluid == flowing.get();
        }
    }

    private final AnimatableInstanceCache cache = GeckoLibUtil.createInstanceCache(this);
    private final MoltaFluidTank tank = new MoltaFluidTank(CAPACITY_MB,
            stack -> modeOf(stack.getFluid()) != null) {
        @Override
        protected void onContentsChanged() {
            setChanged();
        }
    };
    private final MoltaFluidHandler externalFluidHandler = new NozzleFluidHandler();

    private Mode mode;
    private boolean active;
    private int tickCount;
    private int deployedTicks;

    public CopperPipeNozzleBlockEntity(BlockPos pos, BlockState state) {
        super(ModBlockEntities.COPPER_PIPE_NOZZLE.get(), pos, state);
    }

    public MoltaFluidTank getTank() {
        return tank;
    }

    public MoltaFluidHandler externalFluidHandler() {
        return externalFluidHandler;
    }

    public int getFluidAmount() {
        return tank.getFluidAmount();
    }

    public Mode getMode() {
        return mode;
    }

    public boolean isActive() {
        return active;
    }

    public boolean hasRedstoneSignal() {
        return level != null && level.hasNeighborSignal(worldPosition);
    }

    @Nullable
    public static Mode modeOf(Fluid fluid) {
        if (fluid == null) {
            return null;
        }
        for (Mode candidate : Mode.values()) {
            if (candidate.matches(fluid)) {
                return candidate;
            }
        }
        return null;
    }

    public void serverTick() {
        if (level == null || !(level instanceof ServerLevel server)) {
            return;
        }
        tickCount++;
        if (deployedTicks < DEPLOY_TICKS + 1) {
            deployedTicks++;
        }
        boolean deployCrossed = deployedTicks == DEPLOY_TICKS + 1;
        Mode prevMode = mode;
        boolean prevActive = active;

        MoltaFluidStack fluid = tank.getFluidInTank(0);
        Mode detected = fluid.isEmpty() ? null : modeOf(fluid.getFluid());
        Direction facing = getBlockState().getValue(CopperPipeNozzleBlock.FACING);
        mode = detected;
        if (detected == null || level.hasNeighborSignal(worldPosition)
                || fluid.getAmount() < detected.costPerTick()) {
            active = false;
        } else {
            active = true;
            tank.drain(detected.costPerTick(), MoltaFluidHandler.FluidAction.EXECUTE);
            applyMode(server, facing, detected);
        }
        if (mode != prevMode || active != prevActive || deployCrossed) {
            setChanged();
            level.sendBlockUpdated(worldPosition, getBlockState(), getBlockState(), 3);
        } else if (active) {
            setChanged();
        }
    }

    private void applyMode(ServerLevel server, Direction facing, Mode activeMode) {
        switch (activeMode) {
            case BLAZE -> {
                List<BlockPos> cells = lineCells(worldPosition, facing, BLAZE_RANGE);
                sendJetParticles(server, cells, ParticleTypes.FLAME);
                if (tickCount % JET_DAMAGE_INTERVAL == 0) {
                    for (LivingEntity living : blazeTargets(server, cells, null)) {
                        living.hurt(server.damageSources().onFire(), 2.0F);
                        living.setSecondsOnFire(2);
                    }
                }
                if (tickCount % SMELT_INTERVAL == 0) {
                    smeltItemsInJet(server, cells);
                }
            }
            case STEAM -> applySteam(server, facing, STEAM_RANGE, STEAM_PUSH_SPEED);
            case SUPERHEATED_STEAM -> applySteam(server, facing, SUPERHEATED_RANGE, SUPERHEATED_PUSH_SPEED);
            case GROWTH_MIST -> applyGrowth(server, facing);
            case HEALING_MIST -> applyHealing(server, facing);
            case MOLTEN_METAL -> {
                List<BlockPos> cells = lineCellsUntilSolid(server, worldPosition, facing, MOLTEN_RANGE);
                sendJetParticles(server, cells, ModParticles.MOLTEN_DROP.get());
                if (tickCount % 3 == 0) {
                    sendJetParticles(server, cells, ModParticles.FORGE_SPARK.get());
                }
                if (tickCount % JET_DAMAGE_INTERVAL == 0) {
                    for (LivingEntity living : blazeTargets(server, cells, null)) {
                        living.hurt(server.damageSources().lava(), MOLTEN_DAMAGE);
                        living.setSecondsOnFire((int) MOLTEN_IGNITE_SECONDS);
                        living.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN,
                                MOLTEN_SLOWNESS_TICKS, 0));
                    }
                }
            }
        }
    }

    private void applySteam(ServerLevel server, Direction facing, int range, double speed) {
        List<BlockPos> cells = lineCells(worldPosition, facing, range);
        sendJetParticles(server, cells, ModParticles.STEAM_JET.get());
        applySteamFlow(server, cells, Vec3.atLowerCornerOf(facing.getNormal()), speed, null);
    }

    private void applyGrowth(ServerLevel server, Direction facing) {
        List<BlockPos> cells = mistAreaCells(worldPosition, facing);
        if (tickCount % 4 == 0) {
            for (int i = 0; i < 2; i++) {
                BlockPos cell = cells.get(server.random.nextInt(cells.size()));
                BlockState state = server.getBlockState(cell);
                if (state.getBlock() instanceof BonemealableBlock bonemealable
                        && bonemealable.isValidBonemealTarget(server, cell, state, false)) {
                    bonemealable.performBonemeal(server, server.random, cell, state);
                }
            }
        }
        if (tickCount % 5 == 0) {
            BlockPos cell = cells.get(server.random.nextInt(cells.size()));
            server.sendParticles(ParticleTypes.HAPPY_VILLAGER,
                    cell.getX() + 0.5, cell.getY() + 0.5, cell.getZ() + 0.5,
                    3, 0.25, 0.25, 0.25, 0.02);
        }
    }

    private void applyHealing(ServerLevel server, Direction facing) {
        List<BlockPos> cells = mistAreaCells(worldPosition, facing);
        if (tickCount % MIST_INTERVAL == 0) {
            for (Entity entity : entitiesInCells(server, cells)) {
                boolean healable = entity instanceof Player
                        || (entity instanceof TamableAnimal tamable && tamable.isTame());
                if (healable && entity instanceof LivingEntity living
                        && living.getHealth() > 0.0F && living.getHealth() < living.getMaxHealth()) {
                    living.heal(1.0F);
                    server.sendParticles(ParticleTypes.HEART,
                            living.getX(), living.getY() + living.getBbHeight() + 0.3, living.getZ(),
                            2, 0.2, 0.2, 0.2, 0.0);
                }
            }
        }
    }

    /** Cells straight ahead of {@code origin}, 1..range steps along {@code facing}. */
    public static List<BlockPos> lineCells(BlockPos origin, Direction facing, int range) {
        List<BlockPos> cells = new ArrayList<>(range);
        for (int i = 1; i <= range; i++) {
            cells.add(origin.relative(facing, i));
        }
        return cells;
    }

    /** Cells straight ahead of {@code origin}, stopping before the first solid collision block. */
    public static List<BlockPos> lineCellsUntilSolid(Level level, BlockPos origin, Direction facing, int range) {
        List<BlockPos> cells = new ArrayList<>(range);
        for (int i = 1; i <= range; i++) {
            BlockPos pos = origin.relative(facing, i);
            if (!level.isLoaded(pos) || !level.getBlockState(pos).getCollisionShape(level, pos).isEmpty()) {
                break;
            }
            cells.add(pos);
        }
        return cells;
    }

    /** The 5x3x5 mist volume ahead of {@code origin} (depth 5 along facing). */
    public static List<BlockPos> mistAreaCells(BlockPos origin, Direction facing) {
        List<BlockPos> cells = new ArrayList<>();
        if (facing.getAxis() == Direction.Axis.Y) {
            for (int dist = 1; dist <= 5; dist++) {
                for (int x = -2; x <= 2; x++) {
                    for (int z = -2; z <= 2; z++) {
                        cells.add(origin.relative(facing, dist).offset(x, 0, z));
                    }
                }
            }
            return cells;
        }
        Direction right = facing.getClockWise();
        for (int dist = 1; dist <= 5; dist++) {
            for (int side = -2; side <= 2; side++) {
                for (int up = -1; up <= 1; up++) {
                    cells.add(origin.relative(facing, dist).relative(right, side).above(up));
                }
            }
        }
        return cells;
    }

    public static AABB cellBox(BlockPos pos) {
        return new AABB(pos).inflate(0.3);
    }

    public static Set<Entity> entitiesInCells(Level level, List<BlockPos> cells) {
        Set<Entity> found = new LinkedHashSet<>();
        for (BlockPos cell : cells) {
            found.addAll(level.getEntitiesOfClass(Entity.class, cellBox(cell)));
        }
        return found;
    }

    /** Hostile-side living targets for a blaze jet; protected entities are skipped. */
    public static List<LivingEntity> blazeTargets(Level level, List<BlockPos> cells,
            @Nullable Entity source) {
        List<LivingEntity> targets = new ArrayList<>();
        for (Entity entity : entitiesInCells(level, cells)) {
            if (entity instanceof LivingEntity living && !isProtectedFromBlaze(entity, source)) {
                targets.add(living);
            }
        }
        return targets;
    }

    /** Players, tamed animals and the shooter's allies never take blaze damage. */
    public static boolean isProtectedFromBlaze(Entity entity, @Nullable Entity source) {
        if (entity instanceof ArmorStand) {
            return true;
        }
        if (entity instanceof Player) {
            return true;
        }
        if (entity instanceof TamableAnimal tamable && tamable.isTame()) {
            return true;
        }
        return source != null && entity.isAlliedTo(source);
    }

    /** Pushes every entity in the cells along {@code dir} at {@code speed}, clearing fall distance. */
    public static void applySteamFlow(Level level, List<BlockPos> cells, Vec3 dir, double speed,
            @Nullable Entity exclude) {
        Vec3 direction = dir.normalize();
        for (Entity entity : entitiesInCells(level, cells)) {
            if (entity == exclude) {
                continue;
            }
            entity.resetFallDistance();
            Vec3 velocity = entity.getDeltaMovement();
            double along = velocity.dot(direction);
            Vec3 replaced = velocity.subtract(direction.scale(along)).add(direction.scale(speed));
            entity.setDeltaMovement(replaced);
            entity.hurtMarked = true;
            if (entity instanceof ServerPlayer serverPlayer) {
                serverPlayer.connection.aboveGroundTickCount = 0;
                serverPlayer.connection.clientIsFloating = false;
            }
        }
    }

    /** Smelts dropped items in the jet cells through the vanilla smelting recipes. */
    public static void smeltItemsInJet(ServerLevel server, List<BlockPos> cells) {
        for (Entity entity : entitiesInCells(server, cells)) {
            if (!(entity instanceof ItemEntity itemEntity)) {
                continue;
            }
            ItemStack input = itemEntity.getItem();
            if (input.isEmpty()) {
                continue;
            }
            var recipe = server.getRecipeManager().getRecipeFor(
                    RecipeType.SMELTING, new SimpleContainer(input.copy()), server);
            if (recipe.isEmpty()) {
                continue;
            }
            SmeltingRecipe holder = recipe.get();
            ItemStack assembled = holder.assemble(new SimpleContainer(input.copy()),
                    server.registryAccess());
            if (assembled.isEmpty()) {
                continue;
            }
            ItemStack result = assembled.copy();
            int wanted = input.getCount() * result.getCount();
            int remaining = wanted;
            while (remaining > 0) {
                int count = Math.min(remaining, result.getMaxStackSize());
                ItemStack drop = result.copy();
                drop.setCount(count);
                ItemEntity melted = new ItemEntity(server, itemEntity.getX(), itemEntity.getY(),
                        itemEntity.getZ(), drop);
                melted.setDeltaMovement(itemEntity.getDeltaMovement());
                melted.setDefaultPickUpDelay();
                server.addFreshEntity(melted);
                remaining -= count;
            }
            itemEntity.discard();
        }
    }

    private static void sendJetParticles(ServerLevel server, List<BlockPos> cells,
            net.minecraft.core.particles.ParticleOptions particle) {
        for (BlockPos cell : cells) {
            server.sendParticles(particle, cell.getX() + 0.5, cell.getY() + 0.5, cell.getZ() + 0.5,
                    1, 0.2, 0.2, 0.2, 0.01);
        }
    }

    @Override
    public void registerControllers(AnimatableManager.ControllerRegistrar controllers) {
        AnimationController<CopperPipeNozzleBlockEntity> controller =
                new AnimationController<>(this, "nozzle", 2, this::handleAnimation);
        controller.setSoundKeyframeHandler(event -> {
            if (level != null && level.isClientSide) {
                ResourceLocation id = ResourceLocation.tryParse(event.getKeyframeData().getSound());
                if (id != null) {
                    SoundEvent sound = BuiltInRegistries.SOUND_EVENT.get(id);
                    if (sound != null) {
                        level.playLocalSound(worldPosition.getX() + 0.5, worldPosition.getY() + 0.5, worldPosition.getZ() + 0.5, sound, SoundSource.BLOCKS, 1.0F, 1.0F, false);
                    }
                }
            }
        });
        controllers.add(controller);
    }

    private PlayState handleAnimation(AnimationState<CopperPipeNozzleBlockEntity> state) {
        if (deployedTicks <= DEPLOY_TICKS) {
            return state.setAndContinue(RawAnimation.begin()
                    .thenPlay("animation.copper_pipe_nozzle.deploy"));
        }
        if (active && mode != null) {
            String anim = mode == Mode.SUPERHEATED_STEAM
                    ? "animation.copper_pipe_nozzle.overclock"
                    : "animation.copper_pipe_nozzle.work";
            return state.setAndContinue(RawAnimation.begin().thenLoop(anim));
        }
        return state.setAndContinue(RawAnimation.begin().thenLoop("animation.copper_pipe_nozzle.idle"));
    }

    @Override
    public AnimatableInstanceCache getAnimatableInstanceCache() {
        return cache;
    }

    /** Fill-only external view: pipes push fluid in, never pull it out. */
    private final class NozzleFluidHandler implements MoltaFluidHandler {
        @Override
        public int getTanks() {
            return 1;
        }

        @Override
        public MoltaFluidStack getFluidInTank(int tank) {
            return tank == 0 ? CopperPipeNozzleBlockEntity.this.tank.getFluidInTank(0) : MoltaFluidStack.EMPTY;
        }

        @Override
        public int getTankCapacity(int tank) {
            return CAPACITY_MB;
        }

        @Override
        public boolean isFluidValid(int tank, MoltaFluidStack stack) {
            return tank == 0 && modeOf(stack.getFluid()) != null;
        }

        @Override
        public int fill(MoltaFluidStack resource, FluidAction action) {
            if (resource.isEmpty() || modeOf(resource.getFluid()) == null) {
                return 0;
            }
            return CopperPipeNozzleBlockEntity.this.tank.fill(resource, action);
        }

        @Override
        public MoltaFluidStack drain(MoltaFluidStack resource, FluidAction action) {
            return MoltaFluidStack.EMPTY;
        }

        @Override
        public MoltaFluidStack drain(int maxDrain, FluidAction action) {
            return MoltaFluidStack.EMPTY;
        }

        @Override
        public Object captureSnapshot() {
            return tank.captureSnapshot();
        }

        @Override
        public void restoreSnapshot(Object snapshot) {
            tank.restoreSnapshot(snapshot);
        }

        @Override
        public void onFinalCommit() {
            tank.onFinalCommit();
        }
    }

    @Override
    protected void saveAdditional(CompoundTag tag) {
        super.saveAdditional(tag);
        tag.put("Tank", tank.writeToNBT(new CompoundTag()));
        tag.putBoolean("Active", active);
        tag.putInt("Mode", mode == null ? -1 : mode.ordinal());
        tag.putInt("TickCount", tickCount);
        tag.putInt("DeployedTicks", deployedTicks);
    }

    @Override
    public void load(CompoundTag tag) {
        super.load(tag);
        if (tag.contains("Tank")) {
            tank.readFromNBT(tag.getCompound("Tank"));
        }
        active = tag.getBoolean("Active");
        int savedMode = tag.getInt("Mode");
        Mode tankMode = tank.getFluidInTank(0).isEmpty() ? null : modeOf(tank.getFluidInTank(0).getFluid());
        mode = savedMode >= 0 && savedMode < Mode.values().length ? Mode.values()[savedMode] : tankMode;
        if (tankMode != null) {
            mode = tankMode;
        }
        tickCount = tag.getInt("TickCount");
        deployedTicks = tag.getInt("DeployedTicks");
    }

    @Override
    public CompoundTag getUpdateTag() {
        CompoundTag tag = new CompoundTag();
        saveAdditional(tag);
        return tag;
    }

    @Nullable
    @Override
    public net.minecraft.network.protocol.Packet<net.minecraft.network.protocol.game.ClientGamePacketListener> getUpdatePacket() {
        return net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket.create(this);
    }
}
