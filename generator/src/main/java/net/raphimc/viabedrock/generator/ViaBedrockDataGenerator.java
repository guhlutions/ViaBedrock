package net.raphimc.viabedrock.generator;

import net.fabricmc.api.ModInitializer;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.level.EmptyBlockGetter;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.Heightmap;

import java.io.IOException;
import java.lang.reflect.Method;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import java.util.TreeSet;

public final class ViaBedrockDataGenerator implements ModInitializer {

    @Override
    public void onInitialize() {
        try {
            DumpOutput.prepare();
            dumpHeightmapBlockStates();
            dumpSturdyTopBlockStates();
            dumpInteractableBlocks();
            EntityMetadataDumper.dump();
            EffectRegistry.dump();
        } catch (IOException exception) {
            throw new IllegalStateException("Failed to generate Java Edition data", exception);
        }
    }

    private static void dumpHeightmapBlockStates() throws IOException {
        final List<Integer> blockStates = new ArrayList<>();
        for (BlockState state : Block.BLOCK_STATE_REGISTRY) {
            if (Heightmap.Types.MOTION_BLOCKING.isOpaque().test(state)) {
                blockStates.add(Block.BLOCK_STATE_REGISTRY.getId(state));
            }
        }

        final CompoundTag root = new CompoundTag();
        root.putIntArray("motion_blocking", blockStates.stream().mapToInt(Integer::intValue).toArray());
        DumpOutput.writeNbt("heightmap_blockstates.nbt", root);
    }

    private static void dumpSturdyTopBlockStates() throws IOException {
        final List<Integer> blockStates = new ArrayList<>();
        for (BlockState state : Block.BLOCK_STATE_REGISTRY) {
            if (state.isFaceSturdy(EmptyBlockGetter.INSTANCE, BlockPos.ZERO, Direction.UP)) {
                blockStates.add(Block.BLOCK_STATE_REGISTRY.getId(state));
            }
        }

        final CompoundTag root = new CompoundTag();
        root.putIntArray("blockstates", blockStates.stream().mapToInt(Integer::intValue).toArray());
        DumpOutput.writeNbt("sturdy_top_blockstates.nbt", root);
    }

    private static void dumpInteractableBlocks() throws IOException {
        final Set<String> interactableBlocks = new TreeSet<>();
        for (Block block : BuiltInRegistries.BLOCK) {
            if (overridesInteraction(block)) {
                interactableBlocks.add(BuiltInRegistries.BLOCK.getKey(block).toString());
            }
        }
        DumpOutput.writeJson("interactable_blocks.json", interactableBlocks);
    }

    private static boolean overridesInteraction(final Block block) {
        for (Class<?> type = block.getClass(); type != Block.class; type = type.getSuperclass()) {
            for (Method method : type.getDeclaredMethods()) {
                if (method.getName().equals("useItemOn") || method.getName().equals("useWithoutItem")) {
                    return true;
                }
            }
        }
        return false;
    }
}
