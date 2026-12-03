/*
 * This file is part of ViaBedrock - https://github.com/RaphiMC/ViaBedrock
 * Copyright (C) 2023-2026 RK_01/RaphiMC and contributors
 *
 * This program is free software: you can redistribute it and/or modify
 * it under the terms of the GNU General Public License as published by
 * the Free Software Foundation, either version 3 of the License, or
 * (at your option) any later version.
 *
 * This program is distributed in the hope that it will be useful,
 * but WITHOUT ANY WARRANTY; without even the implied warranty of
 * MERCHANTABILITY or FITNESS FOR A PARTICULAR PURPOSE.  See the
 * GNU General Public License for more details.
 *
 * You should have received a copy of the GNU General Public License
 * along with this program.  If not, see <http://www.gnu.org/licenses/>.
 */
package net.raphimc.viabedrock.test;

import com.viaversion.nbt.tag.CompoundTag;
import com.viaversion.viaversion.api.connection.StorableObject;
import com.viaversion.viaversion.api.minecraft.BlockChangeRecord;
import com.viaversion.viaversion.api.minecraft.BlockFace;
import com.viaversion.viaversion.api.minecraft.BlockPosition;
import com.viaversion.viaversion.api.minecraft.chunks.Chunk;
import com.viaversion.viaversion.api.minecraft.chunks.Heightmap;
import com.viaversion.viaversion.api.minecraft.chunks.PaletteType;
import com.viaversion.viaversion.api.minecraft.entities.EntityTypes26_3;
import com.viaversion.viaversion.api.minecraft.entitydata.EntityData;
import com.viaversion.viaversion.api.minecraft.item.Item;
import com.viaversion.viaversion.api.protocol.packet.Direction;
import com.viaversion.viaversion.api.protocol.packet.PacketType;
import com.viaversion.viaversion.api.protocol.packet.State;
import com.viaversion.viaversion.api.protocol.version.ProtocolVersion;
import com.viaversion.viaversion.api.type.Types;
import com.viaversion.viaversion.api.type.types.chunk.ChunkType26_1;
import com.viaversion.viaversion.api.type.types.version.VersionedTypes;
import com.viaversion.viaversion.connection.UserConnectionImpl;
import com.viaversion.viaversion.exception.CancelException;
import com.viaversion.viaversion.protocol.ProtocolPipelineImpl;
import com.viaversion.viaversion.protocol.packet.PacketWrapperImpl;
import com.viaversion.viaversion.protocols.v26_2to26_3.packet.ClientboundPackets26_3;
import com.viaversion.viaversion.protocols.v26_2to26_3.packet.ServerboundPackets26_3;
import com.viaversion.viaversion.util.CompactArrayUtil;
import com.viaversion.viaversion.util.MathUtil;
import com.vdurmont.semver4j.Semver;
import io.netty.buffer.ByteBuf;
import io.netty.buffer.ByteBufUtil;
import io.netty.buffer.Unpooled;
import io.netty.channel.embedded.EmbeddedChannel;
import net.raphimc.viabedrock.api.BedrockProtocolVersion;
import net.raphimc.viabedrock.api.chunk.bitarray.BitArrayVersion;
import net.raphimc.viabedrock.api.chunk.datapalette.BedrockDataPalette;
import net.raphimc.viabedrock.api.model.BlockState;
import net.raphimc.viabedrock.api.model.entity.ClientPlayerEntity;
import net.raphimc.viabedrock.api.model.entity.Entity;
import net.raphimc.viabedrock.protocol.BedrockProtocol;
import net.raphimc.viabedrock.protocol.ClientboundBedrockPackets;
import net.raphimc.viabedrock.protocol.ServerboundBedrockPackets;
import net.raphimc.viabedrock.protocol.data.ProtocolConstants;
import net.raphimc.viabedrock.protocol.data.enums.bedrock.ComplexInventoryTransaction_Type;
import net.raphimc.viabedrock.protocol.data.enums.Dimension;
import net.raphimc.viabedrock.protocol.data.enums.bedrock.ActorDataIds;
import net.raphimc.viabedrock.protocol.data.enums.bedrock.ActorFlags;
import net.raphimc.viabedrock.protocol.data.enums.bedrock.LevelEvent;
import net.raphimc.viabedrock.protocol.data.enums.bedrock.generated.ActorEvent;
import net.raphimc.viabedrock.protocol.data.enums.bedrock.generated.ContainerID;
import net.raphimc.viabedrock.protocol.data.enums.bedrock.generated.GameType;
import net.raphimc.viabedrock.protocol.data.enums.bedrock.generated.HandSlot;
import net.raphimc.viabedrock.protocol.data.enums.bedrock.generated.ItemUseActionType;
import net.raphimc.viabedrock.protocol.data.enums.bedrock.generated.ItemUseClientCooldownState;
import net.raphimc.viabedrock.protocol.data.enums.bedrock.generated.ItemUsePredictedResult;
import net.raphimc.viabedrock.protocol.data.enums.bedrock.generated.ItemUseTriggerType;
import net.raphimc.viabedrock.protocol.data.enums.bedrock.generated.ItemVersion;
import net.raphimc.viabedrock.protocol.data.enums.bedrock.generated.SharedTypes_Legacy_ActorDamageCause;
import net.raphimc.viabedrock.protocol.data.enums.java.GameEventType;
import net.raphimc.viabedrock.protocol.data.enums.java.generated.HeightmapType;
import net.raphimc.viabedrock.protocol.data.enums.java.generated.PlayerActionAction;
import net.raphimc.viabedrock.protocol.data.enums.java.generated.SoundSource;
import net.raphimc.viabedrock.protocol.data.generated.java.RegistryKeys;
import net.raphimc.viabedrock.protocol.model.BedrockItem;
import net.raphimc.viabedrock.protocol.model.BlockChangeEntry;
import net.raphimc.viabedrock.protocol.model.BlockProperties;
import net.raphimc.viabedrock.protocol.model.ItemEntry;
import net.raphimc.viabedrock.protocol.model.PlayerAbilities;
import net.raphimc.viabedrock.protocol.model.Position3f;
import net.raphimc.viabedrock.protocol.rewriter.BlockStateRewriter;
import net.raphimc.viabedrock.protocol.rewriter.ItemRewriter;
import net.raphimc.viabedrock.protocol.storage.ChunkTracker;
import net.raphimc.viabedrock.protocol.storage.EntityTracker;
import net.raphimc.viabedrock.protocol.storage.GameSessionStorage;
import net.raphimc.viabedrock.protocol.storage.InventoryTracker;
import net.raphimc.viabedrock.protocol.storage.ResourcePackStorage;
import net.raphimc.viabedrock.protocol.types.BedrockTypes;
import net.raphimc.viabedrock.protocol.types.entitydata.EntityDataTypesBedrock;
import net.raphimc.viabedrock.tool.ToolPlatform;

import java.util.ArrayDeque;
import java.util.List;
import java.util.Queue;
import java.util.UUID;

public final class WorldSoundsTest extends UserConnectionImpl implements AutoCloseable {

    private static final Position3f PLAYER_POSITION = new Position3f(-10.5F, 66F, 20.25F);
    private static final Position3f BLOCK = new Position3f(-12F, 64F, 20F);
    private static final int BED_ITEM_ID = 421;
    private static final int OAK_DOOR_ITEM_ID = 362;
    private static final int CHERRY_DOOR_ITEM_ID = -531;
    private static final int PLANKS_ITEM_ID = -900;
    private final Queue<ByteBuf> packets = new ArrayDeque<>();
    private final Queue<ByteBuf> inventoryTransactions = new ArrayDeque<>();
    private final BedrockProtocol protocol;
    private final BlockStateRewriter blocks;
    private final ClientPlayerEntity player;
    private ChunkTracker chunks;

    public static void main(final String[] args) throws Exception {
        ToolPlatform.init();
        try {
            BedrockProtocol.MAPPINGS.load();
            final BedrockProtocol protocol = new BedrockProtocol();
            protocol.setClientVersion(ProtocolConstants.JAVA_VERSION);
            protocol.setServerVersion(BedrockProtocolVersion.BEDROCK_LATEST);
            protocol.initialize();
            try (WorldSoundsTest test = new WorldSoundsTest(protocol, ProtocolConstants.JAVA_VERSION)) {
                test.miningHits();
                test.blockDestruction();
                test.mobSounds();
                test.globalSound();
            }
            try (WorldSoundsTest test = new WorldSoundsTest(protocol, ProtocolConstants.JAVA_VERSION)) {
                test.placementSounds();
            }
            try (WorldSoundsTest test = new WorldSoundsTest(protocol, ProtocolConstants.JAVA_VERSION)) {
                test.prepareBlockInteractions();
                test.localDestructionSounds();
            }
            try (WorldSoundsTest test = new WorldSoundsTest(protocol, ProtocolConstants.JAVA_VERSION)) {
                test.placeOrdinaryBlock();
            }
            try (WorldSoundsTest test = new WorldSoundsTest(protocol, ProtocolConstants.JAVA_VERSION)) {
                test.placeDoor("wooden_door", OAK_DOOR_ITEM_ID, "oak_door", "stone");
            }
            try (WorldSoundsTest test = new WorldSoundsTest(protocol, ProtocolConstants.JAVA_VERSION)) {
                test.placeDoor("cherry_door", CHERRY_DOOR_ITEM_ID, "cherry_door", "cherry_planks");
            }
            try (WorldSoundsTest test = new WorldSoundsTest(protocol, ProtocolConstants.JAVA_VERSION)) {
                test.placeDoorFromSide();
            }
            try (WorldSoundsTest test = new WorldSoundsTest(protocol, ProtocolConstants.JAVA_VERSION)) {
                test.synchronizeDoorHalves();
            }
            try (WorldSoundsTest test = new WorldSoundsTest(protocol, ProtocolConstants.JAVA_VERSION)) {
                test.placeBed();
            }
            try (WorldSoundsTest test = new WorldSoundsTest(protocol, ProtocolConstants.JAVA_VERSION)) {
                test.weather();
            }
            try (WorldSoundsTest test = new WorldSoundsTest(protocol, ProtocolVersion.v26_2)) {
                test.olderClient();
            }
            System.out.println("Block placement, placement sounds, mining hit, block destruction, mob, global sound and weather tests passed");
        } finally {
            ToolPlatform.shutdown();
        }
    }

    private WorldSoundsTest(final BedrockProtocol protocol, final ProtocolVersion clientVersion) {
        super(new EmbeddedChannel(), true);
        this.protocol = protocol;
        this.getProtocolInfo().setProtocolVersion(clientVersion);
        this.getProtocolInfo().setServerProtocolVersion(BedrockProtocolVersion.BEDROCK_LATEST);
        this.getProtocolInfo().setState(State.PLAY);
        new ProtocolPipelineImpl(this).add(protocol);
        this.put(new ResourcePackStorage(List.of()));
        this.get(GameSessionStorage.class).setBedrockVanillaVersion(new Semver("1.26.60"));
        this.blocks = new BlockStateRewriter(new BlockProperties[0], true);
        this.put(this.blocks);
        final EntityTracker entities = new EntityTracker(this);
        this.put(entities);
        this.player = new ClientPlayerEntity(this, 1L, UUID.randomUUID(), new PlayerAbilities(1L, (byte) 1, (byte) 0));
        this.player.setPosition(PLAYER_POSITION);
        this.player.setGameType(GameType.Survival);
        entities.addEntity(this.player, false);
    }

    private void miningHits() throws Exception {
        final int wood = this.blockId("oak_planks");
        final int stone = this.blockId("stone");
        this.levelEvent(LevelEvent.ParticlesCrackBlockEast, BLOCK, wood);
        final Sound woodHit = this.expectSound(ClientboundPackets26_3.SOUND, "block.wood.hit", SoundSource.BLOCKS);
        check(woodHit.position().equals(BLOCK.add(0.5F, 0.5F, 0.5F)) && woodHit.volume() == 0.23F && woodHit.pitch() == 0.5F,
            "The mining hit did not use the correct material, position and gain");
        this.expect(ClientboundPackets26_3.LEVEL_PARTICLES).release();
        this.levelSound("hit", BLOCK, wood, "", false, -1, null);
        this.levelEvent(LevelEvent.ParticlesCrackBlockUp, BLOCK, wood);
        this.expect(ClientboundPackets26_3.LEVEL_PARTICLES).release();
        check(this.packets.isEmpty(), "The same block made another hit sound before the next mining pulse");

        this.chunks = new ChunkTracker(this, Dimension.OVERWORLD) {
            @Override
            public int getBlockState(final BlockPosition position) {
                return stone;
            }
        };
        final Position3f nearby = BLOCK.add(1, 0, 0);
        this.levelSound("hit", nearby, -1, "", false, -1, null);
        this.expectSound(ClientboundPackets26_3.SOUND, "block.stone.hit", SoundSource.BLOCKS);
        this.levelEvent(LevelEvent.ParticlesCrackBlock, nearby, stone);
        this.expect(ClientboundPackets26_3.LEVEL_PARTICLES).release();
        check(this.packets.isEmpty(), "A crack played another hit sound after the server had sent it explicitly");

        Thread.sleep(250L);
        this.levelEvent(LevelEvent.ParticlesCrackBlockEast, BLOCK, wood);
        this.expectSound(ClientboundPackets26_3.SOUND, "block.wood.hit", SoundSource.BLOCKS);
        this.expect(ClientboundPackets26_3.LEVEL_PARTICLES).release();
    }

    private void blockDestruction() throws Exception {
        final int suspiciousSand = this.blockId("suspicious_sand");
        this.levelEvent(LevelEvent.ParticlesDestroyBlockNoSound, BLOCK, suspiciousSand);
        this.expectDestruction(2014, BLOCK, suspiciousSand);

        final int wood = this.blockId("oak_planks");
        this.levelEvent(LevelEvent.ParticlesDestroyBlock, BLOCK, wood);
        this.expectDestruction(2001, BLOCK, wood);
        this.levelSound("break", BLOCK, wood, "", false, -1, null);
        check(this.packets.isEmpty(), "An explicit sound duplicated the block destruction sound");
        this.levelSound("break", BLOCK, wood, "", false, -1, null);
        check(this.packets.isEmpty(), "A repeated explicit sound duplicated the block destruction sound");

        final Position3f nearby = BLOCK.add(1, 0, 0);
        final Position3f fireAt = nearby.add(1, 0, 0);
        this.levelSound("break", nearby, wood, "", false, -1, fireAt);
        check(this.expectSound(ClientboundPackets26_3.SOUND, "block.wood.break", SoundSource.BLOCKS).position().equals(fireAt),
            "The translated break sound lost its explicit playback position");
        this.levelEvent(LevelEvent.ParticlesDestroyBlock, nearby, wood);
        this.expectDestruction(2014, nearby, wood);
        this.levelSound("break", BLOCK, Integer.MAX_VALUE, "", false, -1, null);
        check(this.packets.isEmpty(), "An unmapped block break played the item break sound");
        this.levelSound("break", BLOCK, -1, "", false, -1, null);
        this.expectSound(ClientboundPackets26_3.SOUND, "entity.item.break", SoundSource.PLAYERS);
    }

    private void placementSounds() throws Exception {
        this.prepareBlockInteractions();
        final int wood = this.blockId("oak_planks");
        final int stone = this.blockId("stone");
        final int remoteId = 35;
        this.get(EntityTracker.class).addEntity(new Entity(this, remoteId, 3, "minecraft:player", 17, UUID.randomUUID(), EntityTypes26_3.PLAYER), false);

        final Position3f placed = BLOCK.add(0, 1, 0);
        this.levelSound("place", PLAYER_POSITION, wood, "minecraft:player", false, remoteId, placed);
        check(this.expectSound(ClientboundPackets26_3.SOUND, "block.wood.place", SoundSource.BLOCKS).position().equals(placed),
            "The other player's placement sound did not originate at the placed block");
        this.levelSound("place", placed, stone, ":", false, 0, null);
        this.expectSound(ClientboundPackets26_3.SOUND, "block.stone.place", SoundSource.BLOCKS);
        this.levelSound("place", placed, this.blockId("grass_block"), ":", false, -1, null);
        this.expectSound(ClientboundPackets26_3.SOUND, "block.grass.place", SoundSource.BLOCKS);

        // The Java client has its own sound for each successful predicted placement.
        this.useItemOn(BLOCK);
        this.levelSound("place", placed, wood, "minecraft:player", false, remoteId, null);
        this.expectSound(ClientboundPackets26_3.SOUND, "block.wood.place", SoundSource.BLOCKS);
        this.levelSound("place", placed.add(1, 0, 0), wood, ":", false, -1, null);
        this.expectSound(ClientboundPackets26_3.SOUND, "block.wood.place", SoundSource.BLOCKS);
        this.levelSound("place", placed, stone, ":", false, -1, null);
        this.expectSound(ClientboundPackets26_3.SOUND, "block.stone.place", SoundSource.BLOCKS);
        this.levelSound("place", placed, wood, ":", false, -1, null);
        check(this.packets.isEmpty(), "An anonymous sound echoed the local placement");

        this.useItemOn(BLOCK);
        this.levelSound("place", BLOCK, wood, "minecraft:player", false, this.player.uniqueId(), null);
        check(this.packets.isEmpty(), "The local actor's placement emitted a second sound");
        this.levelSound("place", BLOCK, wood, ":", false, 0, null);
        this.expectSound(ClientboundPackets26_3.SOUND, "block.wood.place", SoundSource.BLOCKS);

        this.useItemOn(BLOCK);
        this.chunks.handleBlockChange(blockPosition(BLOCK), 0, wood);
        this.levelSound("place", BLOCK, -1, ":", false, 0, null);
        check(this.packets.isEmpty(), "Replacing the clicked block emitted a second sound when the server omitted the block state");
    }

    private void placeOrdinaryBlock() throws Exception {
        this.prepareBlockInteractions();
        final BlockPosition support = blockPosition(BLOCK);
        final BlockPosition adjacent = support.getRelative(BlockFace.TOP);
        final BlockPosition above = adjacent.getRelative(BlockFace.TOP);
        final int stone = this.blockId("stone");
        final int dirt = this.blockId("dirt");
        final int planks = this.blockId("oak_planks");
        this.chunks.handleBlockChange(support, 0, stone);

        this.useItemOn(support, 0, 1);
        this.useItemOn(adjacent, 0, 2);
        this.useItemOn(support, 1, 3);
        this.chunks.tick();
        check(this.packets.isEmpty(), "Java received a block acknowledgement before the Bedrock block update");

        this.updateBlock(support, dirt, this.blocks.javaId(dirt));
        this.chunks.tick();
        check(this.packets.isEmpty(), "A different block on the clicked position acknowledged a pending placement");

        this.updateBlock(adjacent, planks, this.blocks.javaId(planks));
        this.chunks.tick();
        this.expectBlockAcknowledgement(1);
        check(this.packets.isEmpty(), "One placement acknowledged both predicted blocks in a tower");

        this.updateBlock(above, planks, this.blocks.javaId(planks));
        this.chunks.tick();
        this.expectBlockAcknowledgement(3);

        final BlockPosition replaceable = support.getRelative(BlockFace.NORTH);
        this.chunks.handleBlockChange(replaceable, 0, this.blockId("short_grass"));
        this.useItemOn(replaceable, 0, 4);
        this.updateBlock(replaceable, planks, this.blocks.javaId(planks));
        this.chunks.tick();
        this.expectBlockAcknowledgement(4);
        check(this.packets.isEmpty(), "Unexpected Java packets remained after the ordinary block placements");
    }

    private void placeDoor(final String bedrockDoor, final int doorItemId, final String javaDoor, final String supportBlock) throws Exception {
        this.prepareBlockInteractions(new ItemEntry("minecraft:" + bedrockDoor, doorItemId, false, ItemVersion.None, null));
        this.get(GameSessionStorage.class).setInventoryServerAuthoritative(true);
        final BlockPosition support = blockPosition(BLOCK);
        final BlockPosition lower = blockPosition(BLOCK.add(0, 1, 0));
        final BlockPosition upper = blockPosition(BLOCK.add(0, 2, 0));
        final int supportStateId = this.blockId(supportBlock);
        this.chunks.handleBlockChange(support, 0, supportStateId);
        this.updateHotbarStack(doorItemId, javaDoor, 3, 41);

        this.useItemOn(support, 0, 4);
        this.expectDoorPlacementTransaction(support, supportStateId, doorItemId, 3, 41);
        this.chunks.tick();
        check(this.packets.isEmpty(), "Java received a placement acknowledgement before the Bedrock block updates");

        // A later offhand click must not acknowledge the earlier placement while either half is unresolved.
        this.useItemOn(support, 1, 5);
        check(this.packets.isEmpty() && this.inventoryTransactions.isEmpty(), "The offhand click overtook the pending door placement");

        this.updateDoorHalf(lower, bedrockDoor, javaDoor, "lower", 0);
        this.chunks.tick();
        check(this.packets.isEmpty(), "Java received a placement acknowledgement with only the lower half confirmed");
        this.updateDoorHalf(upper, bedrockDoor, javaDoor, "upper", 1);
        this.expectBlockUpdate(lower, doorStateId(javaDoor, "lower", "left", false));
        this.chunks.tick();
        this.expectBlockAcknowledgement(5);

        this.updateHotbarStack(doorItemId, javaDoor, 2, 42);
        // The existing door must not confirm a second placement at the same position.
        this.useItemOn(support, 0, 6);
        this.expectDoorPlacementTransaction(support, supportStateId, doorItemId, 2, 42);
        this.chunks.tick();
        check(this.packets.isEmpty(), "An existing door falsely confirmed a new placement");
        Thread.sleep(550);
        this.chunks.tick();
        this.expectBlockAcknowledgement(6);
        check(this.packets.isEmpty(), "Unexpected Java packets remained after the door placement");
    }

    private void placeBed() throws Exception {
        this.prepareBlockInteractions(new ItemEntry("minecraft:bed", BED_ITEM_ID, false, ItemVersion.None, null));
        this.get(GameSessionStorage.class).setInventoryServerAuthoritative(true);
        final BlockPosition support = blockPosition(BLOCK);
        final BlockPosition foot = support.getRelative(BlockFace.TOP);
        final BlockPosition head = foot.getRelative(BlockFace.SOUTH);
        final int planks = this.blockId("oak_planks");
        this.chunks.handleBlockChange(support, 0, planks);
        this.chunks.handleBlockChange(support.getRelative(BlockFace.SOUTH), 0, planks);
        this.updateHotbarStack(BED_ITEM_ID, "white_bed", 1, 41);

        this.useItemOn(support, 0, 1);
        this.chunks.tick();
        check(this.packets.isEmpty(), "Java received a bed placement acknowledgement before the Bedrock block updates");

        final int footState = this.blocks.bedrockId(BlockState.fromString("minecraft:bed[direction=0,head_piece_bit=0,occupied_bit=0]"));
        this.updateBlock(foot, footState, this.blocks.javaId(footState));
        this.chunks.tick();
        check(this.packets.isEmpty(), "Java acknowledged the bed placement before the head arrived");

        final int headState = this.blocks.bedrockId(BlockState.fromString("minecraft:bed[direction=0,head_piece_bit=1,occupied_bit=0]"));
        this.updateBlock(head, headState, this.blocks.javaId(headState));
        this.chunks.tick();
        this.expectBlockAcknowledgement(1);
        check(this.packets.isEmpty(), "Unexpected Java packets remained after the bed placement");
    }

    private void placeDoorFromSide() throws Exception {
        this.prepareBlockInteractions(new ItemEntry("minecraft:cherry_door", CHERRY_DOOR_ITEM_ID, false, ItemVersion.None, null));
        this.get(GameSessionStorage.class).setInventoryServerAuthoritative(true);
        final BlockPosition support = blockPosition(BLOCK);
        final BlockPosition wall = support.getRelative(BlockFace.TOP).getRelative(BlockFace.EAST);
        final int planks = this.blockId("cherry_planks");
        this.chunks.handleBlockChange(support, 0, planks);
        this.chunks.handleBlockChange(wall, 0, planks);
        this.updateHotbarStack(CHERRY_DOOR_ITEM_ID, "cherry_door", 3, 41);

        final Position3f sideHit = new Position3f(0, 0.5F, 0.5F);
        this.useItemOn(wall, 0, 1, 4, sideHit);
        this.expectDoorPlacementTransaction(support, planks, CHERRY_DOOR_ITEM_ID, 3, 41, 1, new Position3f(0.999F, 1F, 0.5F));

        final int workbench = this.blockId("crafting_table");
        this.chunks.handleBlockChange(wall, 0, workbench);
        this.useItemOn(wall, 0, 2, 4, sideHit);
        this.expectDoorPlacementTransaction(wall, workbench, CHERRY_DOOR_ITEM_ID, 3, 41, 4, sideHit);
    }

    private void synchronizeDoorHalves() throws Exception {
        this.prepareBlockInteractions();
        final BlockPosition lower = blockPosition(BLOCK);
        final BlockPosition upper = lower.getRelative(BlockFace.TOP);
        final int lowerClosed = this.blocks.bedrockId(BlockState.fromString("minecraft:cherry_door[door_hinge_bit=0,minecraft:cardinal_direction=east,open_bit=0,upper_block_bit=0]"));
        final int lowerOpen = this.blocks.bedrockId(BlockState.fromString("minecraft:cherry_door[door_hinge_bit=0,minecraft:cardinal_direction=east,open_bit=1,upper_block_bit=0]"));
        final int upperPlaceholder = this.blocks.bedrockId(BlockState.fromString("minecraft:cherry_door[door_hinge_bit=1,minecraft:cardinal_direction=south,open_bit=0,upper_block_bit=1]"));
        final int javaLowerClosed = doorStateId("cherry_door", "lower", "right", false);
        final int javaUpperClosed = doorStateId("cherry_door", "upper", "right", false);
        this.chunks.handleBlockChange(lower, 0, lowerClosed);
        this.chunks.handleBlockChange(upper, 0, upperPlaceholder);
        this.chunks.sendChunk(lower.x() >> 4, lower.z() >> 4);

        final ByteBuf snapshot = this.expect(ClientboundPackets26_3.LEVEL_CHUNK_WITH_LIGHT);
        try {
            final CompoundTag biomes = this.get(GameSessionStorage.class).getJavaRegistries().getCompoundTag(RegistryKeys.WORLDGEN_BIOME);
            final int blockBits = MathUtil.ceilLog2(BedrockProtocol.MAPPINGS.getJavaBlockStates().size());
            final Chunk chunk = new ChunkType26_1(this.chunks.getWorldHeight() >> 4, blockBits, MathUtil.ceilLog2(biomes.size())).read(snapshot);
            final int section = (lower.y() - this.chunks.getMinY()) >> 4;
            check(chunk.getSections()[section].palette(PaletteType.BLOCKS).idAt(lower.x() & 15, lower.y() & 15, lower.z() & 15) == javaLowerClosed
                    && chunk.getSections()[section].palette(PaletteType.BLOCKS).idAt(upper.x() & 15, upper.y() & 15, upper.z() & 15) == javaUpperClosed,
                "The translated chunk did not synchronize the door's hinge and facing");
        } finally {
            snapshot.release();
        }

        this.updateBlock(lower, lowerOpen, doorStateId("cherry_door", "lower", "right", true));
        this.expectBlockUpdate(upper, doorStateId("cherry_door", "upper", "right", true));
        check(this.chunks.getBlockState(upper) == upperPlaceholder, "Door synchronization changed the stored Bedrock upper state");

        final ByteBuf batch = Unpooled.buffer();
        BedrockTypes.BLOCK_POSITION.write(batch, lower);
        BedrockTypes.BLOCK_CHANGE_ENTRY_ARRAY.write(batch, new BlockChangeEntry[]{new BlockChangeEntry(lower, lowerClosed, 3, 0, 0)});
        BedrockTypes.BLOCK_CHANGE_ENTRY_ARRAY.write(batch, new BlockChangeEntry[0]);
        this.receive(ClientboundBedrockPackets.UPDATE_SUB_CHUNK_BLOCKS, batch);
        final ByteBuf result = this.expect(ClientboundPackets26_3.SECTION_BLOCKS_UPDATE);
        try {
            result.readLong(); // Section position.
            final BlockChangeRecord[] updates = Types.VAR_LONG_BLOCK_CHANGE_ARRAY.read(result);
            check(updates.length == 2 && updates[0].getSectionY() == (lower.y() & 15) && updates[0].getBlockId() == javaLowerClosed
                    && updates[1].getSectionY() == (upper.y() & 15) && updates[1].getBlockId() == javaUpperClosed && !result.isReadable(),
                "A batched update did not close both door halves");
        } finally {
            result.release();
        }
        check(this.packets.isEmpty(), "Unexpected Java packets remained after updating the door halves");
    }

    private void expectDoorPlacementTransaction(final BlockPosition support, final int supportStateId, final int doorItemId, final int count, final int stackId) {
        this.expectDoorPlacementTransaction(support, supportStateId, doorItemId, count, stackId, 1, new Position3f(0.5F, 1F, 0.5F));
    }

    private void expectDoorPlacementTransaction(final BlockPosition support, final int supportStateId, final int doorItemId, final int count,
                                                final int stackId, final int face, final Position3f hit) {
        final ByteBuf packet = this.inventoryTransactions.poll();
        check(packet != null, "Missing Bedrock door placement transaction");
        try {
            check(BedrockTypes.VAR_INT.read(packet) == 0 && !packet.readBoolean()
                    && BedrockTypes.UNSIGNED_VAR_INT.read(packet) == ComplexInventoryTransaction_Type.ItemUseTransaction.getValue()
                    && BedrockTypes.UNSIGNED_VAR_INT.read(packet) == 0,
                "The server-authoritative door placement sent speculative inventory actions");
            check(BedrockTypes.VAR_INT.read(packet) == ItemUseActionType.Place.getValue()
                    && packet.readUnsignedByte() == ItemUseTriggerType.Player_Input.getValue()
                    && BedrockTypes.BLOCK_POSITION.read(packet).equals(support) && packet.readUnsignedByte() == face
                    && BedrockTypes.VAR_INT.read(packet) == 0 && packet.readUnsignedByte() == HandSlot.Mainhand.getValue(),
                "The door placement did not preserve the hotbar slot and corrected block face");
            check(packet.readShortLE() == doorItemId && packet.readUnsignedShortLE() == count
                    && BedrockTypes.UNSIGNED_VAR_INT.read(packet) == 0 && packet.readBoolean()
                    && BedrockTypes.VAR_INT.read(packet) == stackId && BedrockTypes.UNSIGNED_VAR_INT.read(packet) == 0,
                "The door placement did not preserve the authoritative item quantity, network ID and zero block runtime ID");
            packet.skipBytes(BedrockTypes.UNSIGNED_VAR_INT.read(packet)); // Item user data.
            BedrockTypes.POSITION_3F.read(packet); // Player position.
            final Position3f click = BedrockTypes.POSITION_3F.read(packet);
            check(click.equals(hit) && BedrockTypes.UNSIGNED_VAR_INT.read(packet) == supportStateId,
                "The door placement did not preserve the target hit and Bedrock block state");
            check(packet.readUnsignedByte() == ItemUsePredictedResult.Failure.getValue()
                    && packet.readUnsignedByte() == ItemUseClientCooldownState.Off.getValue() && !packet.isReadable(),
                "The proxy reported a Bedrock-side placement prediction");
        } finally {
            packet.release();
        }
    }

    private void updateDoorHalf(final BlockPosition position, final String bedrockDoor, final String javaDoor, final String half, final int upperBlockBit) throws Exception {
        final BlockState bedrockState = BlockState.fromString(
            "minecraft:" + bedrockDoor + "[door_hinge_bit=0,minecraft:cardinal_direction=east,open_bit=0,upper_block_bit=" + upperBlockBit + "]");
        this.updateBlock(position, this.blocks.bedrockId(bedrockState), doorStateId(javaDoor, half, "left", false));
    }

    private static int doorStateId(final String javaDoor, final String half, final String hinge, final boolean open) {
        return BedrockProtocol.MAPPINGS.getJavaBlockStates().get(BlockState.fromString(
            "minecraft:" + javaDoor + "[facing=north,half=" + half + ",hinge=" + hinge + ",open=" + open + ",powered=false]"));
    }

    private void updateBlock(final BlockPosition position, final int bedrockStateId, final int javaStateId) throws Exception {
        final ByteBuf packet = Unpooled.buffer();
        BedrockTypes.BLOCK_POSITION.write(packet, position);
        BedrockTypes.UNSIGNED_VAR_INT.write(packet, bedrockStateId);
        packet.writeByte(3).writeByte(0); // Neighbors and network flags, standard block layer.
        this.receive(ClientboundBedrockPackets.UPDATE_BLOCK, packet);
        this.expectBlockUpdate(position, javaStateId);
    }

    private void expectBlockUpdate(final BlockPosition position, final int javaStateId) {
        final ByteBuf updated = this.expect(ClientboundPackets26_3.BLOCK_UPDATE);
        try {
            check(Types.BLOCK_POSITION1_14.read(updated).equals(position)
                    && Types.VAR_INT.readPrimitive(updated) == javaStateId && !updated.isReadable(),
                "Java received an incorrect block update at " + position);
        } finally {
            updated.release();
        }
    }

    private void updateHotbarStack(final int bedrockItemId, final String javaItem, final int count, final int stackId) throws Exception {
        final ByteBuf packet = Unpooled.buffer();
        BedrockTypes.UNSIGNED_VAR_INT.write(packet, ContainerID.CONTAINER_ID_INVENTORY.getValue());
        packet.writeByte(0).writeBoolean(false).writeBoolean(false); // Hotbar slot and absent optional container data.
        packet.writeShortLE(bedrockItemId).writeShortLE(count).writeByte(0).writeBoolean(true);
        BedrockTypes.VAR_INT.write(packet, stackId);
        packet.writeByte(0).writeByte(0); // No block runtime ID or item user data.
        this.receive(ClientboundBedrockPackets.INVENTORY_SLOT, packet);
        final ByteBuf updated = this.expect(ClientboundPackets26_3.CONTAINER_SET_SLOT);
        try {
            check(Types.VAR_INT.readPrimitive(updated) == 0 && Types.VAR_INT.readPrimitive(updated) == 0 && updated.readShort() == 36,
                "The stack update did not target Java's first hotbar slot");
            final Item item = VersionedTypes.V26_3.item.read(updated);
            check(item.identifier() == BedrockProtocol.MAPPINGS.getJavaItems().get("minecraft:" + javaItem) && item.amount() == count && !updated.isReadable(),
                "Java received an incorrect item stack after the Bedrock slot update");
        } finally {
            updated.release();
        }
    }

    private void expectBlockAcknowledgement(final int sequence) {
        final ByteBuf packet = this.expect(ClientboundPackets26_3.BLOCK_CHANGED_ACK);
        try {
            check(Types.VAR_INT.readPrimitive(packet) == sequence && !packet.isReadable(), "Java received an incorrect block acknowledgement sequence");
        } finally {
            packet.release();
        }
    }

    private void localDestructionSounds() throws Exception {
        final int dirt = this.blockId("dirt");
        final int grass = this.blockId("grass_block");
        final BlockPosition position = blockPosition(BLOCK);
        this.chunks.handleBlockChange(position, 0, dirt);
        this.playerAction(PlayerActionAction.START_DESTROY_BLOCK, BLOCK);
        this.levelSound("hit", BLOCK, dirt, "", false, -1, BLOCK.add(1, 0, 0));
        this.levelEvent(LevelEvent.ParticlesCrackBlockUp, BLOCK, dirt);
        this.expect(ClientboundPackets26_3.LEVEL_PARTICLES).release();
        check(this.packets.isEmpty(), "The server repeated the first mining hit the Java client already played");
        Thread.sleep(250L);
        this.levelEvent(LevelEvent.ParticlesCrackBlockUp, BLOCK, dirt);
        this.expectSound(ClientboundPackets26_3.SOUND, "block.gravel.hit", SoundSource.BLOCKS);
        this.expect(ClientboundPackets26_3.LEVEL_PARTICLES).release();
        this.playerAction(PlayerActionAction.STOP_DESTROY_BLOCK, BLOCK);
        this.levelSound("break", BLOCK, this.blockId("coarse_dirt"), "", false, -1, BLOCK.add(1, 0, 0));
        check(this.packets.isEmpty(), "The explicit dirt break echoed the local client's sound");
        this.levelEvent(LevelEvent.ParticlesDestroyBlock, BLOCK, dirt);
        this.expectDestruction(2014, BLOCK, dirt);
        this.levelEvent(LevelEvent.ParticlesCrackBlockUp, BLOCK, dirt);
        this.expect(ClientboundPackets26_3.LEVEL_PARTICLES).release();

        this.chunks.handleBlockChange(position, 0, grass);
        this.playerAction(PlayerActionAction.START_DESTROY_BLOCK, BLOCK);
        this.levelEvent(LevelEvent.ParticlesCrackBlockUp, BLOCK, grass);
        this.expect(ClientboundPackets26_3.LEVEL_PARTICLES).release();
        this.chunks.handleBlockChange(position, 0, this.chunks.bedrockAirId());
        this.playerAction(PlayerActionAction.STOP_DESTROY_BLOCK, BLOCK);
        this.levelEvent(LevelEvent.ParticlesDestroyBlock, BLOCK, grass);
        this.expectDestruction(2014, BLOCK, grass);
        this.levelSound("break", BLOCK, grass, "", false, -1, null);
        check(this.packets.isEmpty(), "The grass break echoed the local sound after an early block update");

        this.chunks.handleBlockChange(position, 0, grass);
        this.levelEvent(LevelEvent.ParticlesDestroyBlock, BLOCK, grass);
        this.expectDestruction(2001, BLOCK, grass);
        this.player.setGameType(GameType.Creative);
        this.playerAction(PlayerActionAction.START_DESTROY_BLOCK, BLOCK);
        this.levelEvent(LevelEvent.ParticlesDestroyBlock, BLOCK, grass);
        this.expectDestruction(2014, BLOCK, grass);
    }

    private void prepareBlockInteractions() {
        this.prepareBlockInteractions(new ItemEntry("minecraft:oak_planks", PLANKS_ITEM_ID, false, ItemVersion.None, null));
        final BedrockItem held = new BedrockItem(PLANKS_ITEM_ID, (short) 0, (byte) 8);
        held.setBlockRuntimeId(this.blockId("oak_planks"));
        this.get(InventoryTracker.class).getInventoryContainer().setItem(0, held);
    }

    private void prepareBlockInteractions(final ItemEntry... items) {
        this.chunks = new ChunkTracker(this, Dimension.OVERWORLD);
        final BlockPosition position = blockPosition(BLOCK);
        this.chunks.createChunk(position.x() >> 4, position.z() >> 4, 0);
        this.put(new ItemRewriter(this, items));
    }

    private void useItemOn(final Position3f position) throws Exception {
        this.useItemOn(blockPosition(position), 0, 1);
    }

    private void useItemOn(final BlockPosition position, final int hand, final int sequence) throws Exception {
        this.useItemOn(position, hand, sequence, 1, new Position3f(0.5F, 1F, 0.5F));
    }

    private void useItemOn(final BlockPosition position, final int hand, final int sequence, final int face, final Position3f hit) throws Exception {
        final ByteBuf packet = Unpooled.buffer();
        Types.VAR_INT.write(packet, hand);
        Types.BLOCK_POSITION1_14.write(packet, position);
        packet.writeByte(face).writeFloat(hit.x()).writeFloat(hit.y()).writeFloat(hit.z()).writeBoolean(false).writeBoolean(false);
        Types.VAR_INT.write(packet, sequence);
        this.receive(Direction.SERVERBOUND, ServerboundPackets26_3.USE_ITEM_ON, packet);
    }

    private void playerAction(final PlayerActionAction action, final Position3f position) throws Exception {
        final ByteBuf packet = Unpooled.buffer();
        Types.VAR_INT.write(packet, action.ordinal());
        Types.BLOCK_POSITION1_14.write(packet, blockPosition(position));
        packet.writeByte(1).writeByte(1); // Upward face and prediction sequence.
        this.receive(Direction.SERVERBOUND, ServerboundPackets26_3.PLAYER_ACTION, packet);
        if (action == PlayerActionAction.STOP_DESTROY_BLOCK) {
            this.expect(ClientboundPackets26_3.BLOCK_UPDATE).release();
        }
        this.expect(ClientboundPackets26_3.BLOCK_CHANGED_ACK).release();
    }

    private void mobSounds() throws Exception {
        final Entity zombie = this.get(EntityTracker.class).addEntity(30, 2, "minecraft:zombie", EntityTypes26_3.ZOMBIE);
        zombie.setPosition(BLOCK);
        this.levelSound("ambient", BLOCK, -1, "", false, 30, null);
        final Sound ambient = this.expectSound(ClientboundPackets26_3.SOUND_ENTITY, "entity.zombie.ambient", SoundSource.HOSTILE);
        check(ambient.entityId() == zombie.javaId(), "The ambient sound was not attached to its actor");

        final Position3f fireAt = BLOCK.add(1, 1, 2);
        this.levelSound("ambient.baby", BLOCK, -1, "zombie", false, 30, fireAt);
        final Sound baby = this.expectSound(ClientboundPackets26_3.SOUND, "entity.zombie.ambient", SoundSource.HOSTILE);
        check(baby.position().equals(fireAt) && baby.pitch() >= 1.3F && baby.pitch() <= 1.7F, "The baby fallback ignored pitch or the explicit source position");
        this.levelSound("ambient.baby", BLOCK, -1, "minecraft:frog", false, -1, null);
        check(this.expectSound(ClientboundPackets26_3.SOUND, "entity.frog.ambient", SoundSource.NEUTRAL).pitch() == 1.2F,
            "A dedicated baby sound received an extra pitch adjustment");

        this.actorEvent(zombie, ActorEvent.HURT);
        this.expectSound(ClientboundPackets26_3.SOUND_ENTITY, "entity.zombie.hurt", SoundSource.HOSTILE);
        this.expect(ClientboundPackets26_3.DAMAGE_EVENT).release();
        this.actorEvent(this.player, ActorEvent.HURT);
        this.expect(ClientboundPackets26_3.DAMAGE_EVENT).release();

        zombie.entityData().put(ActorDataIds.RESERVED_0, new EntityData(ActorDataIds.RESERVED_0.getValue(), EntityDataTypesBedrock.LONG, 1L << ActorFlags.BABY.getValue()));
        zombie.playSound("death");
        check(this.expectSound(ClientboundPackets26_3.SOUND, "entity.zombie.death", SoundSource.HOSTILE).pitch() >= 1.3F,
            "The synthesized death sound missed the mob's age");
        zombie.entityData().put(ActorDataIds.RESERVED_0, new EntityData(ActorDataIds.RESERVED_0.getValue(), EntityDataTypesBedrock.LONG, 1L << ActorFlags.SILENT.getValue()));
        zombie.playSound("death");
        check(this.packets.isEmpty(), "A silent mob produced a sound");
    }

    private void globalSound() throws Exception {
        this.levelSound("ambient.cave", new Position3f(Float.NaN, Float.NaN, Float.NaN), -1, "", true, -1, null);
        final Sound sound = this.expectSound(ClientboundPackets26_3.SOUND, "ambient.cave", SoundSource.AMBIENT);
        check(sound.position().equals(PLAYER_POSITION) && sound.volume() == 0.7F, "A global sound used the world origin or an amplified volume");
        this.levelSound("record.null", BLOCK, -1, "", false, -1, null);
        final ByteBuf stop = this.expect(ClientboundPackets26_3.STOP_SOUND);
        try {
            check(stop.readUnsignedByte() == 1 && Types.VAR_INT.readPrimitive(stop) == SoundSource.RECORDS.ordinal(), "Stopping a record did not target the records channel");
        } finally {
            stop.release();
        }
    }

    private void weather() throws Exception {
        this.chunks = new ChunkTracker(this, Dimension.OVERWORLD);
        final GameSessionStorage game = this.get(GameSessionStorage.class);
        this.levelEvent(LevelEvent.StartRaining, PLAYER_POSITION, 65535);
        this.expectWeatherEvent(GameEventType.START_RAINING, 0F);
        this.expectWeatherEvent(GameEventType.RAIN_LEVEL_CHANGE, 1F);
        this.expectWeatherChunk(-1, 1, "plains", true);

        final Position3f moved = new Position3f(32.5F, 66F, 20.25F);
        this.player.setPosition(moved);
        this.expectWeatherChunk(2, 1, "forest", true);
        this.expectWeatherChunk(3, 1, "desert", false);
        this.levelEvent(LevelEvent.StartThunderstorm, moved, 65535);
        this.expectWeatherEvent(GameEventType.THUNDER_LEVEL_CHANGE, 1F);
        check(this.packets.isEmpty(), "Starting thunder reset or moved the rain");

        this.chunks = new ChunkTracker(this, Dimension.NETHER);
        game.syncWeather();
        check(this.packets.isEmpty(), "The Overworld storm was sent to the Nether");
        this.chunks = new ChunkTracker(this, Dimension.OVERWORLD);
        game.syncWeather();
        this.expectWeatherEvent(GameEventType.START_RAINING, 0F);
        this.expectWeatherEvent(GameEventType.RAIN_LEVEL_CHANGE, 1F);
        this.expectWeatherEvent(GameEventType.THUNDER_LEVEL_CHANGE, 1F);
        this.levelEvent(LevelEvent.StopThunderstorm, moved, 0);
        this.expectWeatherEvent(GameEventType.THUNDER_LEVEL_CHANGE, 0F);
        this.levelEvent(LevelEvent.StopRaining, moved, 0);
        this.expectWeatherEvent(GameEventType.STOP_RAINING, 0F);
        this.expectWeatherEvent(GameEventType.RAIN_LEVEL_CHANGE, 0F);
        check(this.packets.isEmpty(), "Unexpected weather packets remained");
    }

    private void expectWeatherChunk(final int x, final int z, final String biome, final boolean precipitation) throws Exception {
        final ByteBuf data = Unpooled.buffer();
        final int sections = this.chunks.getWorldHeight() >> 4;
        final ByteBuf packet = Unpooled.buffer();
        try {
            final BedrockDataPalette palette = new BedrockDataPalette(BitArrayVersion.V0);
            palette.addId(BedrockProtocol.MAPPINGS.getBedrockBiomes().get(biome));
            BedrockTypes.RUNTIME_DATA_PALETTE.write(data, palette);
            for (int section = 1; section < sections; section++) {
                BedrockTypes.RUNTIME_DATA_PALETTE.write(data, null); // Use the previous section's biome.
            }
            data.writeByte(0); // No border blocks.
            BedrockTypes.VAR_INT.write(packet, x);
            BedrockTypes.VAR_INT.write(packet, z);
            BedrockTypes.VAR_INT.write(packet, Dimension.OVERWORLD.ordinal());
            packet.writeZero(4); // No block sections, subchunk requests, cache or blob IDs.
            BedrockTypes.BYTE_ARRAY.write(packet, ByteBufUtil.getBytes(data));
            packet.writeBoolean(false); // Initial chunk, no biome update.
            this.receive(ClientboundBedrockPackets.LEVEL_CHUNK, packet.retain());
        } finally {
            packet.release();
            data.release();
        }

        final CompoundTag registry = this.get(GameSessionStorage.class).getJavaRegistries().getCompoundTag(RegistryKeys.WORLDGEN_BIOME);
        final int blockBits = MathUtil.ceilLog2(BedrockProtocol.MAPPINGS.getJavaBlockStates().size());
        final ByteBuf javaPacket = this.expect(ClientboundPackets26_3.LEVEL_CHUNK_WITH_LIGHT);
        try {
            final Chunk chunk = new ChunkType26_1(sections, blockBits, MathUtil.ceilLog2(registry.size())).read(javaPacket);
            check(chunk.getX() == x && chunk.getZ() == z, "The translated chunk has the wrong position");
            final int cameraSection = (66 - this.chunks.getMinY()) >> 4;
            final int biomeId = chunk.getSections()[cameraSection].palette(PaletteType.BIOMES).idAt(0);
            final String sentBiome = List.copyOf(registry.keySet()).get(biomeId);
            check(sentBiome.equals("minecraft:" + biome) && (registry.getCompoundTag(sentBiome).getNumberTag("has_precipitation").asByte() != 0) == precipitation,
                "Rain would use a different biome at the new camera position");
            for (Heightmap map : chunk.heightmaps()) {
                if (map.type() == HeightmapType.MOTION_BLOCKING.ordinal()) {
                    CompactArrayUtil.iterateCompactArrayWithPadding(MathUtil.ceilLog2(this.chunks.getWorldHeight() + 1), 256, map.data(),
                        (column, height) -> check(height == 0, "An empty column blocked precipitation at column " + column));
                    return;
                }
            }
            throw new AssertionError("Missing heightmap for precipitation");
        } finally {
            javaPacket.release();
        }
    }

    private void expectWeatherEvent(final GameEventType type, final float level) {
        final ByteBuf packet = this.expect(ClientboundPackets26_3.GAME_EVENT);
        try {
            check(packet.readUnsignedByte() == type.ordinal() && packet.readFloat() == level && !packet.isReadable(), "Incorrect global weather event " + type);
        } finally {
            packet.release();
        }
    }

    private void olderClient() throws Exception {
        final int wood = this.blockId("oak_planks");
        this.levelEvent(LevelEvent.ParticlesCrackBlockNorth, BLOCK, wood);
        this.expect(ClientboundPackets26_3.LEVEL_PARTICLES).release();
        this.levelEvent(LevelEvent.ParticlesDestroyBlockNoSound, BLOCK, wood);
        this.expect(ClientboundPackets26_3.LEVEL_PARTICLES).release();
        check(this.packets.isEmpty(), "An older Java client received an extra mining or destruction sound");
    }

    private int blockId(final String name) {
        return this.blocks.validBlockStates("minecraft:" + name).firstInt();
    }

    private void levelEvent(final LevelEvent event, final Position3f position, final int data) throws Exception {
        final ByteBuf packet = Unpooled.buffer();
        BedrockTypes.VAR_INT.write(packet, event.getValue());
        BedrockTypes.POSITION_3F.write(packet, position);
        BedrockTypes.VAR_INT.write(packet, data);
        this.receive(ClientboundBedrockPackets.LEVEL_EVENT, packet);
    }

    private void levelSound(final String event, final Position3f position, final int data, final String entity, final boolean global,
                            final long entityId, final Position3f fireAt) throws Exception {
        final ByteBuf packet = Unpooled.buffer();
        BedrockTypes.STRING.write(packet, event);
        BedrockTypes.POSITION_3F.write(packet, position);
        BedrockTypes.VAR_INT.write(packet, data);
        BedrockTypes.STRING.write(packet, entity);
        packet.writeBoolean(false).writeBoolean(global).writeLongLE(entityId);
        BedrockTypes.OPTIONAL_POSITION_3F.write(packet, fireAt);
        this.receive(ClientboundBedrockPackets.LEVEL_SOUND_EVENT, packet);
    }

    private void actorEvent(final Entity entity, final ActorEvent event) throws Exception {
        final ByteBuf packet = Unpooled.buffer();
        BedrockTypes.UNSIGNED_VAR_LONG.write(packet, entity.runtimeId());
        packet.writeByte(event.getValue());
        BedrockTypes.VAR_INT.write(packet, SharedTypes_Legacy_ActorDamageCause.Override.getValue());
        BedrockTypes.OPTIONAL_POSITION_3F.write(packet, null);
        this.receive(ClientboundBedrockPackets.ENTITY_EVENT, packet);
    }

    private void receive(final ClientboundBedrockPackets type, final ByteBuf input) throws Exception {
        this.receive(Direction.CLIENTBOUND, type, input);
    }

    private void receive(final Direction direction, final PacketType type, final ByteBuf input) throws Exception {
        try {
            final PacketWrapperImpl wrapper = new PacketWrapperImpl(type, input, this);
            this.protocol.transform(direction, State.PLAY, wrapper);
            if (!wrapper.isCancelled()) {
                check(direction == Direction.CLIENTBOUND, "The proxy did not consume the Java block action");
                final ByteBuf packet = Unpooled.buffer();
                try {
                    wrapper.writeToBuffer(packet);
                    this.packets.add(packet.retain());
                } finally {
                    packet.release();
                }
            }
        } catch (final CancelException ignored) {
            // Some Bedrock packets are consumed or translated into several Java packets.
        } finally {
            input.release();
        }
    }

    private Sound expectSound(final ClientboundPackets26_3 type, final String sound, final SoundSource category) {
        final ByteBuf packet = this.expect(type);
        try {
            final int soundId = Types.SOUND_EVENT.read(packet).id();
            check(soundId == BedrockProtocol.MAPPINGS.getJavaSounds().get("minecraft:" + sound)
                && Types.VAR_INT.readPrimitive(packet) == category.ordinal(), "Unexpected sound or category for " + sound + ": " + BedrockProtocol.MAPPINGS.getJavaSounds().inverse().get(soundId));
            final boolean entitySound = type == ClientboundPackets26_3.SOUND_ENTITY;
            final int entityId = entitySound ? Types.VAR_INT.readPrimitive(packet) : -1;
            final Position3f position = !entitySound ? new Position3f(packet.readInt() / 8F, packet.readInt() / 8F, packet.readInt() / 8F) : null;
            final Sound received = new Sound(position, entityId, packet.readFloat(), packet.readFloat());
            packet.readLong(); // Sound seed.
            check(!packet.isReadable(), "Extra fields in the Java sound packet");
            return received;
        } finally {
            packet.release();
        }
    }

    private void expectDestruction(final int event, final Position3f position, final int state) {
        final ByteBuf packet = this.expect(ClientboundPackets26_3.LEVEL_EVENT);
        try {
            final int actualEvent = packet.readInt();
            check(actualEvent == event && Types.BLOCK_POSITION1_14.read(packet).equals(blockPosition(position))
                && packet.readInt() == this.blocks.javaId(state), "Incorrect Java block destruction event " + actualEvent);
        } finally {
            packet.release();
        }
    }

    private static BlockPosition blockPosition(final Position3f position) {
        return new BlockPosition((int) Math.floor(position.x()), (int) Math.floor(position.y()), (int) Math.floor(position.z()));
    }

    private ByteBuf expect(final ClientboundPackets26_3 type) {
        final ByteBuf packet = this.packets.poll();
        check(packet != null, "Missing Java " + type + " packet");
        final int id = Types.VAR_INT.readPrimitive(packet);
        if (id != type.getId()) {
            packet.release();
            throw new AssertionError("Expected Java " + type + " but got packet ID " + id);
        }
        return packet;
    }

    private static void check(final boolean condition, final String message) {
        if (!condition) {
            throw new AssertionError(message);
        }
    }

    @Override
    public <T extends StorableObject> T get(final Class<T> type) {
        return type == ChunkTracker.class && this.chunks != null ? type.cast(this.chunks) : super.get(type);
    }

    @Override
    public void sendRawPacket(final ByteBuf packet) {
        this.packets.add(packet);
    }

    @Override
    public void sendRawPacketToServer(final ByteBuf packet) {
        try {
            if (Types.VAR_INT.readPrimitive(packet) == ServerboundBedrockPackets.INVENTORY_TRANSACTION.getId()) {
                this.inventoryTransactions.add(packet.retain());
            }
        } finally {
            packet.release();
        }
    }

    @Override
    public void close() {
        this.packets.forEach(ByteBuf::release);
        this.inventoryTransactions.forEach(ByteBuf::release);
        ((EmbeddedChannel) this.getChannel()).finishAndReleaseAll();
    }

    private record Sound(Position3f position, int entityId, float volume, float pitch) {
    }

}
