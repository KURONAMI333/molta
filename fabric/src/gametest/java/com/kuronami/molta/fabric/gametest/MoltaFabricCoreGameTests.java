package com.kuronami.molta.fabric.gametest;

import com.kuronami.molta.Molta;
import com.kuronami.molta.entity.HarvesterBotEntity;
import com.kuronami.molta.entity.ScavengerBotEntity;
import com.kuronami.molta.entity.SteamAutomatonEntity;
import com.kuronami.molta.event.ForgeTemperEvents;
import com.kuronami.molta.fabric.adapter.AnchorCoreChunkSavedData;
import com.kuronami.molta.fabric.adapter.FabricFluidStorage;
import com.kuronami.molta.fabric.adapter.FabricItemStorage;
import com.kuronami.molta.machine.MachineFootprint;
import com.kuronami.molta.platform.MoltaPlatform;
import com.kuronami.molta.registry.ModBlocks;
import com.kuronami.molta.registry.ModCreativeTabs;
import com.kuronami.molta.registry.ModDataComponents;
import com.kuronami.molta.registry.ModEntities;
import com.kuronami.molta.registry.ModFluids;
import com.kuronami.molta.registry.ModItems;
import com.kuronami.molta.registry.block.AbstractPipeBlock;
import com.kuronami.molta.registry.block.MetalCrateBlock;
import com.kuronami.molta.registry.block.PipeConnection;
import com.kuronami.molta.registry.block.SteamBoilerBlock;
import com.kuronami.molta.registry.block.SteamCrusherBlock;
import com.kuronami.molta.registry.blockentity.AnchorCoreBlockEntity;
import com.kuronami.molta.registry.blockentity.CastIronTankBlockEntity;
import com.kuronami.molta.registry.blockentity.ItemFilterBlockEntity;
import com.kuronami.molta.registry.blockentity.MetalCrateBlockEntity;
import com.kuronami.molta.registry.blockentity.SteamBoilerBlockEntity;
import com.kuronami.molta.registry.blockentity.SteamCrusherBlockEntity;
import com.kuronami.molta.registry.bridge.MoltaFluidDef;
import com.kuronami.molta.registry.menu.ModMenus;
import com.kuronami.molta.transfer.FluidUnits;
import com.kuronami.molta.transfer.MoltaFluidHandler;
import com.kuronami.molta.transfer.MoltaFluidStack;
import com.kuronami.molta.transfer.MoltaFluidTank;
import com.kuronami.molta.transfer.MoltaItemInventory;
import net.fabricmc.fabric.api.gametest.v1.FabricGameTest;
import net.fabricmc.fabric.api.registry.CompostingChanceRegistry;
import net.fabricmc.fabric.api.registry.FuelRegistry;
import net.fabricmc.fabric.api.transfer.v1.context.ContainerItemContext;
import net.fabricmc.fabric.api.transfer.v1.fluid.FluidConstants;
import net.fabricmc.fabric.api.transfer.v1.fluid.FluidStorage;
import net.fabricmc.fabric.api.transfer.v1.fluid.FluidVariant;
import net.fabricmc.fabric.api.transfer.v1.fluid.FluidVariantAttributes;
import net.fabricmc.fabric.api.transfer.v1.item.ItemStorage;
import net.fabricmc.fabric.api.transfer.v1.item.ItemVariant;
import net.fabricmc.fabric.api.transfer.v1.item.base.SingleStackStorage;
import net.fabricmc.fabric.api.transfer.v1.storage.Storage;
import net.fabricmc.fabric.api.transfer.v1.transaction.Transaction;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.Vec3i;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.FluidTags;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.component.ItemAttributeModifiers;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.item.crafting.CraftingInput;
import net.minecraft.world.item.crafting.RecipeHolder;
import net.minecraft.world.item.crafting.RecipeType;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.material.Fluids;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;

import java.util.List;
import java.util.Optional;
import java.util.concurrent.atomic.AtomicInteger;

/**
 * Core Fabric 1.21.1 GameTest suite verifying registrations, crafting
 * remainders, Transfer API 81-droplet boundary & rollback semantics, steam
 * machine end-to-end operation, AnchorCore private region tickets, tempering
 * attributes, metal crates, and steam automatons.
 */
public final class MoltaFabricCoreGameTests implements FabricGameTest {

    // ---- 1. Registrations, 28 fluids, water physics tags, fuel/compost, compat recipe conditions ----

    @GameTest(template = FabricGameTest.EMPTY_STRUCTURE, timeoutTicks = 100)
    public void registrationsFluidsTagsFuelAndCompatConditions(GameTestHelper helper) {
        helper.assertTrue("Fabric".equals(MoltaPlatform.get().getPlatformName()),
                "platform name must be Fabric, got: " + MoltaPlatform.get().getPlatformName());

        // 28 fluid definitions = 56 source + flowing fluids
        helper.assertValueEqual(28, ModFluids.ALL_DEFS.size(), "expected 28 fluid definitions");
        int placeableCount = 0;
        for (MoltaFluidDef def : ModFluids.ALL_DEFS) {
            var source = def.source().get();
            var flowing = def.flowing().get();
            helper.assertTrue(BuiltInRegistries.FLUID.getKey(source).equals(
                            ResourceLocation.fromNamespaceAndPath(Molta.MODID, def.id())),
                    "source fluid id mismatch: " + def.id());
            helper.assertTrue(BuiltInRegistries.FLUID.getKey(flowing).equals(
                            ResourceLocation.fromNamespaceAndPath(Molta.MODID, def.flowingId())),
                    "flowing fluid id mismatch: " + def.flowingId());
            FluidVariant variant = FluidVariant.of(source);
            helper.assertValueEqual(def.temperature(), FluidVariantAttributes.getTemperature(variant),
                    "fluid temperature mismatch for " + def.id());
            helper.assertValueEqual(def.lightLevel(), FluidVariantAttributes.getLuminance(variant),
                    "fluid luminance mismatch for " + def.id());
            helper.assertTrue(def.isLighterThanAir() == FluidVariantAttributes.isLighterThanAir(variant),
                    "fluid buoyancy mismatch for " + def.id());
            if (def.isPlaceable()) {
                placeableCount++;
                helper.assertTrue(source.builtInRegistryHolder().is(FluidTags.WATER),
                        "placeable fluid missing minecraft:water tag: " + def.id());
                helper.assertTrue(flowing.builtInRegistryHolder().is(FluidTags.WATER),
                        "placeable flowing fluid missing minecraft:water tag: " + def.flowingId());
            }
        }
        helper.assertValueEqual(26, placeableCount, "expected 26 placeable fluids");

        // Key registries: creative tab, menus, entities, guide book resource
        helper.assertTrue(ModCreativeTabs.MOLTA_TAB.isBound(), "MOLTA_TAB not bound");
        helper.assertTrue(ModMenus.STEAM_BOILER.isBound() && ModMenus.STEAM_AUTOMATON.isBound(),
                "core menus not bound");
        helper.assertTrue(ModEntities.STEAM_AUTOMATON.isBound() && ModEntities.STEAM_BUGGY.isBound(),
                "core entities not bound");

        // Fuel & compost registries
        Integer sawdustBurn = FuelRegistry.INSTANCE.get(ModItems.SAWDUST.get());
        Integer briquetteBurn = FuelRegistry.INSTANCE.get(ModItems.SAWDUST_BRIQUETTE.get());
        Float sawdustCompost = CompostingChanceRegistry.INSTANCE.get(ModItems.SAWDUST.get());
        helper.assertTrue(sawdustBurn != null && sawdustBurn == 100, "sawdust burn time must be 100");
        helper.assertTrue(briquetteBurn != null && briquetteBurn == 1600, "briquette burn time must be 1600");
        helper.assertTrue(sawdustCompost != null && Math.abs(sawdustCompost - 0.5F) < 0.001F,
                "sawdust compost chance must be 0.5");

        // fabric:load_conditions: brass alloy recipe must NOT load when c:ingots/brass is empty
        var recipeManager = helper.getLevel().getRecipeManager();
        Optional<RecipeHolder<?>> brassRecipe = recipeManager.byKey(
                ResourceLocation.fromNamespaceAndPath(Molta.MODID, "alloying/brass"));
        helper.assertTrue(brassRecipe.isEmpty(),
                "compat recipe alloying/brass should be filtered out by fabric:load_conditions");
        Optional<RecipeHolder<?>> bronzeRecipe = recipeManager.byKey(
                ResourceLocation.fromNamespaceAndPath(Molta.MODID, "alloying/bronze"));
        helper.assertTrue(bronzeRecipe.isPresent(),
                "native recipe alloying/bronze must be loaded");

        // Kuronami's Guide book data resource present on server data pack
        var guideBook = helper.getLevel().getServer().getResourceManager()
                .getResource(ResourceLocation.fromNamespaceAndPath(Molta.MODID, "kuronami_guide/books/molta.json"));
        helper.assertTrue(guideBook.isPresent(), "kuronami_guide book resource missing");

        helper.succeed();
    }

    // ---- 2. SmithingHammer crafting remainder (P1-3) ----

    @GameTest(template = FabricGameTest.EMPTY_STRUCTURE, timeoutTicks = 100)
    public void smithingHammerRemainsAfterCrafting(GameTestHelper helper) {
        ItemStack hammer = new ItemStack(ModItems.SMITHING_HAMMER.get());
        ItemStack directRemainder = hammer.getRecipeRemainder();
        helper.assertTrue(!directRemainder.isEmpty() && directRemainder.is(ModItems.SMITHING_HAMMER.get()),
                "SmithingHammerItem#getRecipeRemainder returned empty or wrong item: " + directRemainder);
        ItemStack platformRemainder = MoltaPlatform.get().getCraftingRemainingItem(hammer);
        helper.assertTrue(platformRemainder.is(ModItems.SMITHING_HAMMER.get()),
                "MoltaPlatform#getCraftingRemainingItem returned wrong item: " + platformRemainder);

        // Execute a real crafting recipe using the smithing hammer + 2 bronze ingots -> bronze plate
        CraftingInput input = CraftingInput.of(3, 1, List.of(
                new ItemStack(ModItems.SMITHING_HAMMER.get()),
                new ItemStack(ModItems.BRONZE_INGOT.get()),
                new ItemStack(ModItems.BRONZE_INGOT.get())));
        var recipeOpt = helper.getLevel().getRecipeManager()
                .getRecipeFor(RecipeType.CRAFTING, input, helper.getLevel());
        helper.assertTrue(recipeOpt.isPresent(), "expected crafting recipe for hammer + 2 bronze ingots");
        var remaining = recipeOpt.get().value().getRemainingItems(input);
        helper.assertTrue(remaining.size() >= 3 && remaining.get(0).is(ModItems.SMITHING_HAMMER.get()),
                "smithing hammer was consumed by crafting recipe! remaining=" + remaining);
        helper.assertTrue(remaining.get(1).isEmpty() && remaining.get(2).isEmpty(),
                "bronze ingots should have no remainder");

        helper.succeed();
    }

    // ---- 3. Transfer API: 81 droplets, fractional rejection, rollback + zero notifications (P0-4 / P2-3) ----

    @GameTest(template = FabricGameTest.EMPTY_STRUCTURE, timeoutTicks = 100)
    public void transferApiDropletsFractionalRejectionAndRollback(GameTestHelper helper) {
        // 3a. Direct tank notification + rollback + fractional droplet contract
        AtomicInteger fluidNotifies = new AtomicInteger(0);
        MoltaFluidTank trackingTank = new MoltaFluidTank(4000) {
            @Override
            protected void onContentsChanged() {
                fluidNotifies.incrementAndGet();
            }
        };
        FabricFluidStorage fluidStorage = new FabricFluidStorage(trackingTank);
        FluidVariant water = FluidVariant.of(Fluids.WATER);

        // Fractional (< 81 droplets) rejected; 100 droplets floors to 81 droplets (1 mB)
        try (Transaction tx = Transaction.openOuter()) {
            long sub = fluidStorage.insert(water, 80L, tx);
            helper.assertTrue(sub == 0L, "sub-1mB (80 droplets) must be rejected, got " + sub);
            long floored = fluidStorage.insert(water, 100L, tx);
            helper.assertTrue(floored == FluidUnits.DROPLETS_PER_MB,
                    "100 droplets must floor to 81 droplets, got " + floored);
            helper.assertValueEqual(1, trackingTank.getFluidAmount(), "tank should hold 1 mB inside tx");
            helper.assertValueEqual(0, fluidNotifies.get(), "onContentsChanged must be deferred inside tx");
            // Abort by closing without commit
        }
        helper.assertValueEqual(0, trackingTank.getFluidAmount(), "aborted tx must restore tank to 0 mB");
        helper.assertValueEqual(0, fluidNotifies.get(), "aborted tx must fire 0 notifications");

        // Committed tx fires onContentsChanged exactly once
        try (Transaction tx = Transaction.openOuter()) {
            long inserted = fluidStorage.insert(water, FluidUnits.mbToDroplets(1000), tx);
            helper.assertTrue(inserted == FluidConstants.BUCKET, "expected 81000 droplets inserted");
            helper.assertValueEqual(0, fluidNotifies.get(), "must not notify before commit");
            tx.commit();
        }
        helper.assertValueEqual(1000, trackingTank.getFluidAmount(), "committed tx must persist 1000 mB");
        helper.assertValueEqual(1, fluidNotifies.get(), "committed tx must fire onContentsChanged once");

        // 3b. Direct item inventory rollback + zero notifications on abort
        AtomicInteger itemNotifies = new AtomicInteger(0);
        MoltaItemInventory trackingInv = new MoltaItemInventory(4) {
            @Override
            protected void onContentsChanged(int slot) {
                itemNotifies.incrementAndGet();
            }
        };
        FabricItemStorage itemStorage = new FabricItemStorage(trackingInv);
        ItemVariant iron = ItemVariant.of(Items.IRON_INGOT);
        try (Transaction tx = Transaction.openOuter()) {
            long inserted = itemStorage.insert(iron, 16, tx);
            helper.assertTrue(inserted == 16, "expected 16 iron inserted");
            helper.assertValueEqual(0, itemNotifies.get(), "item notify must defer inside tx");
            // abort
        }
        helper.assertTrue(trackingInv.getStackInSlot(0).isEmpty(), "aborted item tx must roll back");
        helper.assertValueEqual(0, itemNotifies.get(), "aborted item tx must fire 0 notifications");

        // 3c. Block lookup on CAST_IRON_TANK + ITEM lookup on STEAM_BUCKET
        BlockPos tankPos = new BlockPos(2, 1, 2);
        helper.setBlock(tankPos, ModBlocks.CAST_IRON_TANK.get());
        BlockPos absTank = helper.absolutePos(tankPos);
        Storage<FluidVariant> worldTank = FluidStorage.SIDED.find(helper.getLevel(), absTank, Direction.UP);
        helper.assertTrue(worldTank != null, "CAST_IRON_TANK must expose FluidStorage.SIDED");
        try (Transaction tx = Transaction.openOuter()) {
            long ins = worldTank.insert(water, FluidConstants.BUCKET, tx);
            helper.assertTrue(ins == FluidConstants.BUCKET, "world tank must accept 1 bucket");
            tx.commit();
        }
        CastIronTankBlockEntity tankBe = helper.getBlockEntity(tankPos);
        helper.assertValueEqual(1000, tankBe.getFluidHandler().getFluidInTank(0).getAmount(),
                "world tank BE should hold 1000 mB");

        // Steam bucket item storage drains 81,000 droplets and exchanges to empty bucket
        SingleStackStorage bucketSlot = new SingleStackStorage() {
            private ItemStack stack = new ItemStack(ModItems.STEAM_BUCKET.get());

            @Override
            protected ItemStack getStack() {
                return stack;
            }

            @Override
            protected void setStack(ItemStack stack) {
                this.stack = stack;
            }
        };
        Storage<FluidVariant> bucketStorage = FluidStorage.ITEM.find(
                new ItemStack(ModItems.STEAM_BUCKET.get()), ContainerItemContext.ofSingleSlot(bucketSlot));
        helper.assertTrue(bucketStorage != null, "STEAM_BUCKET must expose FluidStorage.ITEM");
        try (Transaction tx = Transaction.openOuter()) {
            long drained = bucketStorage.extract(FluidVariant.of(ModFluids.STEAM.get()), FluidConstants.BUCKET, tx);
            helper.assertTrue(drained == FluidConstants.BUCKET, "steam bucket must drain 81,000 droplets");
            tx.commit();
        }
        helper.assertTrue(bucketSlot.getResource().isOf(Items.BUCKET),
                "drained steam bucket must turn into empty bucket");

        helper.succeed();
    }

    @GameTest(template = FabricGameTest.EMPTY_STRUCTURE, timeoutTicks = 120)
    public void transferApiItemWrapperAbortAndNestedAbort(GameTestHelper helper) {
        // STEAM_CRUSHER: external item handler is the RestrictedItemHandler wrapper
        // over the crusher inventory (input slot 0).
        BlockPos crusherPos = new BlockPos(2, 1, 2);
        helper.setBlock(crusherPos, ModBlocks.STEAM_CRUSHER.get().defaultBlockState());
        BlockPos crusherAbs = helper.absolutePos(crusherPos);
        Storage<ItemVariant> crusherStorage = ItemStorage.SIDED.find(helper.getLevel(), crusherAbs, Direction.UP);
        helper.assertTrue(crusherStorage != null, "STEAM_CRUSHER must expose ItemStorage.SIDED");
        SteamCrusherBlockEntity crusher = (SteamCrusherBlockEntity) helper.getBlockEntity(crusherPos);
        // Abort: insert into input slot 0 inside a tx, close without commit.
        try (Transaction tx = Transaction.openOuter()) {
            long inserted = crusherStorage.insert(ItemVariant.of(Items.IRON_INGOT), 1, tx);
            helper.assertTrue(inserted == 1,
                    "crusher input slot must accept 1 iron ingot, got " + inserted);
        }
        helper.assertTrue(crusher.getInventory().getStackInSlot(0).isEmpty(),
                "aborted crusher insert must roll back slot 0");
        // Nested abort: outer insert survives, inner insert is rolled back by inner abort.
        try (Transaction outerTx = Transaction.openOuter()) {
            helper.assertTrue(crusherStorage.insert(ItemVariant.of(Items.IRON_INGOT), 1, outerTx) == 1,
                    "outer tx must insert 1 iron ingot");
            try (Transaction innerTx = Transaction.openNested(outerTx)) {
                helper.assertTrue(crusherStorage.insert(ItemVariant.of(Items.IRON_INGOT), 1, innerTx) == 1,
                        "inner tx must insert 1 iron ingot");
                // innerTx is closed without commit -> nested abort
            }
            outerTx.commit();
        }
        helper.assertValueEqual(1, crusher.getInventory().getStackInSlot(0).getCount(),
                "nested abort must keep only the outer insert");

        // STEAM_BOILER: external item handler is the BoilerItemHandler wrapper
        // (fuel slot 0).
        BlockPos boilerPos = new BlockPos(4, 1, 2);
        helper.setBlock(boilerPos, ModBlocks.STEAM_BOILER.get().defaultBlockState());
        BlockPos boilerAbs = helper.absolutePos(boilerPos);
        Storage<ItemVariant> boilerStorage = ItemStorage.SIDED.find(helper.getLevel(), boilerAbs, Direction.UP);
        helper.assertTrue(boilerStorage != null, "STEAM_BOILER must expose ItemStorage.SIDED");
        SteamBoilerBlockEntity boiler = (SteamBoilerBlockEntity) helper.getBlockEntity(boilerPos);
        try (Transaction tx = Transaction.openOuter()) {
            long inserted = boilerStorage.insert(ItemVariant.of(Items.COAL), 1, tx);
            helper.assertTrue(inserted == 1,
                    "boiler fuel slot must accept 1 coal, got " + inserted);
        }
        helper.assertTrue(boiler.getInventory().getStackInSlot(0).isEmpty(),
                "aborted boiler insert must roll back slot 0");

        // ITEM_FILTER: external item handler is the BufferHandler wrapper
        // (buffer slot 9).
        BlockPos itemFilterPos = new BlockPos(6, 1, 2);
        helper.setBlock(itemFilterPos, ModBlocks.ITEM_FILTER.get().defaultBlockState());
        BlockPos itemFilterAbs = helper.absolutePos(itemFilterPos);
        Storage<ItemVariant> itemFilterStorage = ItemStorage.SIDED.find(helper.getLevel(), itemFilterAbs, Direction.UP);
        helper.assertTrue(itemFilterStorage != null, "ITEM_FILTER must expose ItemStorage.SIDED");
        ItemFilterBlockEntity itemFilter = (ItemFilterBlockEntity) helper.getBlockEntity(itemFilterPos);
        try (Transaction tx = Transaction.openOuter()) {
            long inserted = itemFilterStorage.insert(ItemVariant.of(Items.IRON_INGOT), 1, tx);
            helper.assertTrue(inserted == 1,
                    "item filter buffer slot must accept 1 iron ingot, got " + inserted);
        }
        helper.assertTrue(itemFilter.getInventory().getStackInSlot(ItemFilterBlockEntity.BUFFER_SLOT).isEmpty(),
                "aborted item filter insert must roll back the buffer slot");

        // SIDE_PORT: without a controller the proxy resolves no target, so the
        // storage exists but insert is rejected; the abort contract still holds.
        BlockPos sidePortPos = new BlockPos(8, 1, 2);
        helper.setBlock(sidePortPos, ModBlocks.SIDE_PORT.get().defaultBlockState());
        BlockPos sidePortAbs = helper.absolutePos(sidePortPos);
        Storage<ItemVariant> sidePortStorage = ItemStorage.SIDED.find(helper.getLevel(), sidePortAbs, Direction.UP);
        helper.assertTrue(sidePortStorage != null, "SIDE_PORT must expose ItemStorage.SIDED");

        helper.succeed();
    }

    // ---- 4. Boiler + Pipe + Crusher end-to-end (including ServerBlockEntityEvents.BLOCK_ENTITY_LOAD onLoad) ----

    @GameTest(template = FabricGameTest.EMPTY_STRUCTURE, timeoutTicks = 240)
    public void boilerPipeCrusherEndToEnd(GameTestHelper helper) {
        // Place Boiler at (2, 1, 2) facing SOUTH (1x2x1 footprint: controller + MACHINE_PART directly above)
        BlockPos boilerPos = new BlockPos(2, 1, 2);
        Direction boilerFacing = Direction.SOUTH;
        helper.setBlock(boilerPos, ModBlocks.STEAM_BOILER.get().defaultBlockState()
                .setValue(SteamBoilerBlock.FACING, boilerFacing));
        for (Vec3i offset : SteamBoilerBlock.FOOTPRINT.worldOffsets(boilerFacing)) {
            helper.setBlock(boilerPos.offset(offset),
                    MachineFootprint.withOffset(ModBlocks.MACHINE_PART.get(), offset));
        }

        // Place Pipe at (3, 1, 2) connecting WEST (boiler at (2,1,2)) and EAST (crusher at (4,1,2))
        BlockPos pipePos = new BlockPos(3, 1, 2);
        BlockState pipeState = ModBlocks.CAST_IRON_FLUID_PIPE.get().defaultBlockState()
                .setValue(AbstractPipeBlock.property(Direction.WEST), PipeConnection.EXTRACT)
                .setValue(AbstractPipeBlock.property(Direction.EAST), PipeConnection.NORMAL);
        helper.setBlock(pipePos, pipeState);

        // Place Crusher at (4, 1, 2) facing EAST (footprint extends SOUTH/UP, never overlaps pipe)
        BlockPos crusherPos = new BlockPos(4, 1, 2);
        Direction crusherFacing = Direction.EAST;
        helper.setBlock(crusherPos, ModBlocks.STEAM_CRUSHER.get().defaultBlockState()
                .setValue(SteamCrusherBlock.FACING, crusherFacing));
        for (Vec3i offset : SteamCrusherBlock.FOOTPRINT.worldOffsets(crusherFacing)) {
            helper.setBlock(crusherPos.offset(offset),
                    MachineFootprint.withOffset(ModBlocks.MACHINE_PART.get(), offset));
        }

        SteamBoilerBlockEntity boiler = helper.getBlockEntity(boilerPos);
        SteamCrusherBlockEntity crusher = helper.getBlockEntity(crusherPos);
        helper.assertTrue(boiler != null && crusher != null, "boiler or crusher BE missing");

        // Feed water + coal into boiler and raw iron into crusher
        boiler.getWaterTank().fill(new MoltaFluidStack(Fluids.WATER, 4000), MoltaFluidHandler.FluidAction.EXECUTE);
        boiler.getInventory().insertItem(0, new ItemStack(Items.COAL, 4), false);
        crusher.getInventory().insertItem(0, new ItemStack(Items.RAW_IRON, 1), false);

        // Verify MACHINE_PART proxy (above boiler) exposes FluidStorage.SIDED on Fabric
        BlockPos partAbs = helper.absolutePos(boilerPos.above());
        helper.assertTrue(FluidStorage.SIDED.find(helper.getLevel(), partAbs, Direction.EAST) != null,
                "MACHINE_PART proxy must expose FluidStorage.SIDED");

        helper.succeedWhen(() -> {
            ItemStack out1 = crusher.getInventory().getStackInSlot(1);
            ItemStack out2 = crusher.getInventory().getStackInSlot(2);
            boolean produced = !out1.isEmpty() || !out2.isEmpty();
            helper.assertTrue(produced,
                    "crusher has not produced crushed output yet (boilerSteam="
                            + boiler.getSteamTank().getFluidAmount()
                            + ", crusherSteam=" + crusher.getSteamTank().getFluidAmount() + ")");
        });
    }

    // ---- 5. AnchorCore private TicketType & /forceload non-interference (P2-2) ----

    @GameTest(template = FabricGameTest.EMPTY_STRUCTURE, timeoutTicks = 120)
    public void anchorCorePrivateTicketNoForceloadCollision(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        BlockPos pos1 = new BlockPos(2, 1, 2);
        BlockPos pos2 = new BlockPos(4, 1, 2);
        helper.setBlock(pos1, ModBlocks.ANCHOR_CORE.get());
        helper.setBlock(pos2, ModBlocks.ANCHOR_CORE.get());

        AnchorCoreBlockEntity anchor1 = helper.getBlockEntity(pos1);
        AnchorCoreBlockEntity anchor2 = helper.getBlockEntity(pos2);
        helper.assertTrue(anchor1 != null && anchor2 != null, "anchor core BE missing");

        ChunkPos centerChunk = new ChunkPos(helper.absolutePos(pos1));
        boolean wasForceloadedBefore = level.getForcedChunks().contains(centerChunk.toLong());

        // Feed superheated steam to anchor 1 and tick once
        anchor1.getSteamTank().fill(
                new MoltaFluidStack(ModFluids.SUPERHEATED_STEAM.get(), 4000),
                MoltaFluidHandler.FluidAction.EXECUTE);
        anchor1.serverTick();

        AnchorCoreChunkSavedData data = AnchorCoreChunkSavedData.get(level);
        helper.assertTrue(anchor1.isForcingChunks(), "anchor1 must enter forcing state");
        helper.assertTrue(data.isChunkAnchored(centerChunk), "center chunk must be tracked by AnchorCoreChunkSavedData");
        helper.assertValueEqual(1, data.ownerRefCount(centerChunk), "expected refcount 1 for single anchor");
        helper.assertTrue(level.getForcedChunks().contains(centerChunk.toLong()) == wasForceloadedBefore,
                "AnchorCore must NOT mutate ServerLevel#setChunkForced (/forceload set)");

        // Activate anchor 2 in the same chunk -> refcount becomes 2
        anchor2.getSteamTank().fill(
                new MoltaFluidStack(ModFluids.SUPERHEATED_STEAM.get(), 4000),
                MoltaFluidHandler.FluidAction.EXECUTE);
        anchor2.serverTick();
        helper.assertValueEqual(2, data.ownerRefCount(centerChunk), "expected refcount 2 with two overlapping anchors");

        // Release anchor 1 -> chunk stays anchored with refcount 1
        anchor1.releaseAllTickets();
        helper.assertValueEqual(1, data.ownerRefCount(centerChunk), "expected refcount 1 after releasing anchor1");
        helper.assertTrue(data.isChunkAnchored(centerChunk), "chunk must remain anchored while anchor2 is active");

        // Release anchor 2 -> refcount drops to 0 (no leak)
        anchor2.releaseAllTickets();
        helper.assertValueEqual(0, data.ownerRefCount(centerChunk), "expected refcount 0 after releasing both anchors");
        helper.assertTrue(!data.isChunkAnchored(centerChunk), "chunk should no longer be anchored");

        helper.succeed();
    }

    // ---- 6. Forge-tempering ATTRIBUTE_MODIFIERS for attack damage & mining speed (P1-2) ----

    @GameTest(template = FabricGameTest.EMPTY_STRUCTURE, timeoutTicks = 100)
    public void forgeTemperingAppliesAttackDamageAndMiningSpeedAttributes(GameTestHelper helper) {
        ItemStack sword = new ItemStack(Items.IRON_SWORD);
        sword.set(ModDataComponents.FORGE_TEMPERED.get(), true);
        helper.assertTrue(ForgeTemperEvents.applyTemperingModifiers(sword),
                "applyTemperingModifiers should update tempered sword");
        ItemAttributeModifiers swordMods = sword.get(DataComponents.ATTRIBUTE_MODIFIERS);
        helper.assertTrue(swordMods != null && swordMods.modifiers().stream()
                        .anyMatch(e -> e.matches(Attributes.ATTACK_DAMAGE, ForgeTemperEvents.TEMPERED_DAMAGE_ID)),
                "tempered sword missing ATTACK_DAMAGE modifier");

        ItemStack pickaxe = new ItemStack(Items.IRON_PICKAXE);
        pickaxe.set(ModDataComponents.FORGE_TEMPERED.get(), true);
        helper.assertTrue(ForgeTemperEvents.applyTemperingModifiers(pickaxe),
                "applyTemperingModifiers should update tempered pickaxe");
        ItemAttributeModifiers pickMods = pickaxe.get(DataComponents.ATTRIBUTE_MODIFIERS);
        helper.assertTrue(pickMods != null && pickMods.modifiers().stream()
                        .anyMatch(e -> e.matches(Attributes.BLOCK_BREAK_SPEED, ForgeTemperEvents.TEMPERED_MINING_SPEED_ID)),
                "tempered pickaxe missing BLOCK_BREAK_SPEED modifier");

        helper.succeed();
    }

    // ---- 7. MetalCrate 6-way facing, front display, hammer pickup, Size resize compat ----

    @GameTest(template = FabricGameTest.EMPTY_STRUCTURE, timeoutTicks = 120)
    public void metalCrateSixWayFacingHammerPickupAndSizeCompat(GameTestHelper helper) {
        BlockPos pos = new BlockPos(2, 1, 2);
        for (Direction dir : Direction.values()) {
            helper.setBlock(pos, ModBlocks.CAST_IRON_CRATE.get().defaultBlockState()
                    .setValue(MetalCrateBlock.FACING, dir));
            helper.assertTrue(helper.getBlockState(pos).getValue(MetalCrateBlock.FACING) == dir,
                    "MetalCrate failed to hold facing " + dir);
        }

        // Insert via Fabric ItemStorage.SIDED and verify auto front display item updates
        BlockPos abs = helper.absolutePos(pos);
        Storage<ItemVariant> storage = ItemStorage.SIDED.find(helper.getLevel(), abs, Direction.UP);
        helper.assertTrue(storage != null, "MetalCrate must expose ItemStorage.SIDED");
        try (Transaction tx = Transaction.openOuter()) {
            long inserted = storage.insert(ItemVariant.of(Items.COPPER_INGOT), 12, tx);
            helper.assertTrue(inserted == 12, "crate must accept 12 copper ingots");
            tx.commit();
        }
        MetalCrateBlockEntity crate = helper.getBlockEntity(pos);
        helper.assertTrue(crate.getDisplayItem().is(Items.COPPER_INGOT),
                "crate auto front display should show copper ingot, got: " + crate.getDisplayItem());

        // Sneak + smithing hammer pickup
        Player player = helper.makeMockPlayer(GameType.SURVIVAL);
        player.setShiftKeyDown(true);
        player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(ModItems.SMITHING_HAMMER.get()));
        BlockHitResult hit = new BlockHitResult(Vec3.atCenterOf(abs), Direction.UP, abs, false);
        InteractionResult pickupResult = player.getMainHandItem().useOn(
                new UseOnContext(helper.getLevel(), player, InteractionHand.MAIN_HAND, player.getMainHandItem(), hit));
        helper.assertTrue(pickupResult.consumesAction(), "hammer pickup of crate did not consume");
        helper.assertTrue(helper.getBlockState(pos).isAir(), "crate block should be removed on hammer pickup");

        // Clean up dropped item entities if any
        List<ItemEntity> drops = helper.getLevel().getEntitiesOfClass(ItemEntity.class, new AABB(abs).inflate(3.0));
        drops.forEach(ItemEntity::discard);

        // Size resize compatibility on MoltaItemInventory (54 -> 108)
        MoltaItemInventory inv = new MoltaItemInventory(54);
        inv.setStackInSlot(0, new ItemStack(Items.DIAMOND, 3));
        CompoundTag serialized = inv.serializeNBT(helper.getLevel().registryAccess());
        serialized.putInt("Size", 108);
        MoltaItemInventory resized = new MoltaItemInventory(54);
        resized.deserializeNBT(helper.getLevel().registryAccess(), serialized);
        helper.assertValueEqual(108, resized.getSlots(), "Size key must resize inventory to 108");
        helper.assertTrue(resized.getStackInSlot(0).is(Items.DIAMOND) && resized.getStackInSlot(0).getCount() == 3,
                "resized inventory lost slot 0 stack");

        helper.succeed();
    }

    // ---- 8. SteamAutomaton spawn, entity attributes (all 3 mobs), and 18-slot satchel ----

    @GameTest(template = FabricGameTest.EMPTY_STRUCTURE, timeoutTicks = 120)
    public void steamAutomatonSpawnAttributesAndSatchel(GameTestHelper helper) {
        for (int x = 0; x <= 4; x++) {
            for (int z = 0; z <= 4; z++) {
                helper.setBlock(new BlockPos(x, 0, z), Blocks.STONE);
            }
        }

        // Verify all 3 mob entities instantiate cleanly with FabricDefaultAttributeRegistry
        ScavengerBotEntity scavenger = ModEntities.SCAVENGER_BOT.get().create(helper.getLevel());
        HarvesterBotEntity harvester = ModEntities.HARVESTER_BOT.get().create(helper.getLevel());
        helper.assertTrue(scavenger != null && scavenger.getMaxHealth() > 0.0F,
                "ScavengerBot missing registered attributes");
        helper.assertTrue(harvester != null && harvester.getMaxHealth() > 0.0F,
                "HarvesterBot missing registered attributes");

        // Spawn SteamAutomaton via core item
        BlockPos clicked = helper.absolutePos(new BlockPos(2, 0, 2));
        BlockPos expectedHome = clicked.relative(Direction.UP);
        Player player = helper.makeMockPlayer(GameType.SURVIVAL);
        ItemStack core = new ItemStack(ModItems.STEAM_AUTOMATON_CORE.get());
        player.setItemInHand(InteractionHand.MAIN_HAND, core);
        BlockHitResult hit = new BlockHitResult(Vec3.atCenterOf(clicked), Direction.UP, clicked, false);
        InteractionResult useResult = core.getItem().useOn(new UseOnContext(player, InteractionHand.MAIN_HAND, hit));
        helper.assertTrue(useResult.consumesAction(), "automaton core useOn did not consume");

        List<SteamAutomatonEntity> automatons = helper.getLevel().getEntitiesOfClass(
                SteamAutomatonEntity.class, new AABB(expectedHome).inflate(3.0));
        helper.assertValueEqual(1, automatons.size(), "expected 1 spawned SteamAutomaton");
        SteamAutomatonEntity automaton = automatons.get(0);

        helper.assertTrue(automaton.getMaxHealth() >= 40.0F,
                "SteamAutomaton max health attribute unexpected: " + automaton.getMaxHealth());
        helper.assertTrue(automaton.getAttributeValue(Attributes.ATTACK_DAMAGE) > 0.0D,
                "SteamAutomaton attack damage attribute missing");
        helper.assertValueEqual(SteamAutomatonEntity.TOTAL_SLOTS, automaton.getLoadout().getSlots(),
                "SteamAutomaton loadout slot count mismatch");
        helper.assertValueEqual(18, SteamAutomatonEntity.SLOT_SATCHEL_COUNT,
                "SteamAutomaton satchel must have 18 slots");
        int firstSatchel = SteamAutomatonEntity.SLOT_SATCHEL_START;
        helper.assertTrue(automaton.getLoadout().insertItem(firstSatchel, new ItemStack(Items.COAL, 10), false).isEmpty(),
                "SteamAutomaton satchel rejected coal");
        helper.assertValueEqual(10, automaton.getLoadout().getStackInSlot(firstSatchel).getCount(),
                "SteamAutomaton satchel slot mismatch");

        helper.succeed();
    }

    // ---- 9. LivingEntityFallMixin: OverpressureBoots & DwarvenBoots fall damping ----

    @GameTest(template = FabricGameTest.EMPTY_STRUCTURE, timeoutTicks = 100)
    public void steamBootsFallDamageMixinDamping(GameTestHelper helper) {
        Player player = helper.makeMockPlayer(GameType.SURVIVAL);
        player.setHealth(player.getMaxHealth());

        // Overpressure boots negate fall damage completely (multiplier -> 0.0F)
        player.setItemSlot(net.minecraft.world.entity.EquipmentSlot.FEET,
                new ItemStack(ModItems.OVERPRESSURE_BOOTS.get()));
        float hpBefore = player.getHealth();
        boolean hurt = player.causeFallDamage(10.0F, 1.0F, helper.getLevel().damageSources().fall());
        helper.assertTrue(!hurt && player.getHealth() == hpBefore,
                "OverpressureBoots must negate fall damage via LivingEntityFallMixin (hurt="
                        + hurt + ", hp=" + player.getHealth() + "/" + hpBefore + ")");

        // Dwarven boots with charged steam backtank reduce fall damage by 35% (never to 0)
        ItemStack backtank = new ItemStack(ModItems.STEAM_BACKTANK.get());
        com.kuronami.molta.item.SteamBacktankItem.setSteam(backtank, 4000);
        player.setItemSlot(net.minecraft.world.entity.EquipmentSlot.CHEST, backtank);
        player.setItemSlot(net.minecraft.world.entity.EquipmentSlot.FEET,
                new ItemStack(ModItems.DWARVEN_BOOTS.get()));
        int steamBefore = com.kuronami.molta.item.SteamBacktankItem.getSteam(backtank);
        player.causeFallDamage(10.0F, 1.0F, helper.getLevel().damageSources().fall());
        int steamAfter = com.kuronami.molta.item.SteamBacktankItem.getSteam(backtank);
        helper.assertTrue(steamAfter == steamBefore - 80,
                "DwarvenBoots should spend 80 mB steam on fall damping (before=" + steamBefore + ", after=" + steamAfter + ")");

        helper.succeed();
    }
}
