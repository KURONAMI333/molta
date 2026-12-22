package com.kuronami.molta.registry.block;

import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Stream;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Guards the MC 26.x block-removal contract. {@code LevelChunk#setBlockState}
 * calls {@code BlockEntity#preRemoveSideEffects} and then
 * {@code removeBlockEntity} before {@code BlockBehaviour#affectNeighborsAfterRemoval},
 * so the removal hook can never see the block entity: every contents drop,
 * ticket release and crate payload must live on the block entity instead.
 */
class BlockRemovalContractTest {

    private static final String REMOVAL_HOOK = "affectNeighborsAfterRemoval";
    private static final String PRE_REMOVE = "preRemoveSideEffects";

    /** Block entities that must carry the contents drop or teardown for their block. */
    private static final List<String> MACHINE_BLOCK_ENTITIES = List.of(
            "AbstractSteamProcessingBlockEntity",
            "AnchorCoreBlockEntity",
            "CastIronTankBlockEntity",
            "FluidFilterBlockEntity",
            "HighPressureBoilerBlockEntity",
            "HighPressureBoilerVentBlockEntity",
            "HpBoilerPartBlockEntity",
            "ItemFilterBlockEntity",
            "LargeBronzeTankBlockEntity",
            "LargeBronzeVaultBlockEntity",
            "MagmaBoilerBlockEntity",
            "MagmaCoreBlockEntity",
            "MetalCrateBlockEntity",
            "SteamBoilerBlockEntity",
            "SteamBreakerBlockEntity",
            "SteamChargingStandBlockEntity",
            "SteamDronePortBlockEntity",
            "SteamHarvesterDockBlockEntity",
            "SteamScavengerDockBlockEntity",
            "SubterraneanRelayBlockEntity");

    private static Path commonRoot() {
        Path path = Path.of("src/main/java/com/kuronami/molta");
        if (!Files.isDirectory(path)) {
            path = Path.of("mod-183-molta/mc-26.x/common/src/main/java/com/kuronami/molta");
        }
        assertTrue(Files.isDirectory(path), path + " missing");
        return path;
    }

    private static String methodBody(String source, String methodName) {
        Pattern signature = Pattern.compile("\\b" + Pattern.quote(methodName) + "\\s*\\(");
        Matcher matcher = signature.matcher(source);
        while (matcher.find()) {
            int open = source.indexOf('{', matcher.end());
            if (open < 0) {
                continue;
            }
            int depth = 0;
            for (int i = open; i < source.length(); i++) {
                char c = source.charAt(i);
                if (c == '{') {
                    depth++;
                } else if (c == '}') {
                    depth--;
                    if (depth == 0) {
                        return source.substring(open, i + 1);
                    }
                }
            }
            return null;
        }
        return null;
    }

    @Test
    void removalHookNeverLooksUpTheAlreadyRemovedBlockEntity() throws IOException {
        Path blockDir = commonRoot().resolve("registry/block");
        assertTrue(Files.isDirectory(blockDir), blockDir + " missing");
        int scannedBlocks = 0;
        int scannedHooks = 0;
        try (Stream<Path> files = Files.list(blockDir)) {
            for (Path file : files.filter(p -> p.getFileName().toString().endsWith("Block.java")).toList()) {
                String source = Files.readString(file);
                String body = methodBody(source, REMOVAL_HOOK);
                scannedBlocks++;
                if (body == null) {
                    continue;
                }
                scannedHooks++;
                assertFalse(body.contains("getBlockEntity"),
                        file.getFileName() + " must not look up a block entity in "
                                + REMOVAL_HOOK + ": the block entity is already removed. "
                                + "Move the work to " + PRE_REMOVE + ".");
            }
        }
        assertTrue(scannedBlocks > 20, "only " + scannedBlocks + " block files scanned");
        assertTrue(scannedHooks > 10, "only " + scannedHooks + " " + REMOVAL_HOOK + " hooks found");
    }

    @Test
    void machineBlockEntitiesOverridePreRemoveSideEffects() throws IOException {
        Path entityDir = commonRoot().resolve("registry/blockentity");
        assertTrue(Files.isDirectory(entityDir), entityDir + " missing");
        Pattern override = Pattern.compile("@Override\\s+public void " + PRE_REMOVE + "\\s*\\(");
        for (String name : MACHINE_BLOCK_ENTITIES) {
            Path file = entityDir.resolve(name + ".java");
            assertTrue(Files.isRegularFile(file), file + " missing");
            assertTrue(override.matcher(Files.readString(file)).find(),
                    name + " must override " + PRE_REMOVE + " to drop its contents");
        }
    }
}
