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

import com.viaversion.viaversion.api.connection.StorableObject;
import com.viaversion.viaversion.api.minecraft.BlockPosition;
import com.viaversion.viaversion.api.minecraft.entities.EntityTypes26_3;
import com.viaversion.viaversion.api.minecraft.entitydata.EntityData;
import com.viaversion.viaversion.api.protocol.packet.Direction;
import com.viaversion.viaversion.api.protocol.packet.State;
import com.viaversion.viaversion.api.protocol.version.ProtocolVersion;
import com.viaversion.viaversion.api.type.Types;
import com.viaversion.viaversion.connection.UserConnectionImpl;
import com.viaversion.viaversion.exception.CancelException;
import com.viaversion.viaversion.protocol.ProtocolPipelineImpl;
import com.viaversion.viaversion.protocol.packet.PacketWrapperImpl;
import com.viaversion.viaversion.protocols.v26_2to26_3.packet.ClientboundPackets26_3;
import com.vdurmont.semver4j.Semver;
import io.netty.buffer.ByteBuf;
import io.netty.buffer.Unpooled;
import io.netty.channel.embedded.EmbeddedChannel;
import net.raphimc.viabedrock.api.BedrockProtocolVersion;
import net.raphimc.viabedrock.api.model.entity.ClientPlayerEntity;
import net.raphimc.viabedrock.api.model.entity.Entity;
import net.raphimc.viabedrock.protocol.BedrockProtocol;
import net.raphimc.viabedrock.protocol.ClientboundBedrockPackets;
import net.raphimc.viabedrock.protocol.data.ProtocolConstants;
import net.raphimc.viabedrock.protocol.data.enums.Dimension;
import net.raphimc.viabedrock.protocol.data.enums.bedrock.ActorDataIds;
import net.raphimc.viabedrock.protocol.data.enums.bedrock.ActorFlags;
import net.raphimc.viabedrock.protocol.data.enums.bedrock.LevelEvent;
import net.raphimc.viabedrock.protocol.data.enums.bedrock.generated.ActorEvent;
import net.raphimc.viabedrock.protocol.data.enums.bedrock.generated.GameType;
import net.raphimc.viabedrock.protocol.data.enums.bedrock.generated.SharedTypes_Legacy_ActorDamageCause;
import net.raphimc.viabedrock.protocol.data.enums.java.generated.SoundSource;
import net.raphimc.viabedrock.protocol.model.BlockProperties;
import net.raphimc.viabedrock.protocol.model.PlayerAbilities;
import net.raphimc.viabedrock.protocol.model.Position3f;
import net.raphimc.viabedrock.protocol.rewriter.BlockStateRewriter;
import net.raphimc.viabedrock.protocol.storage.ChunkTracker;
import net.raphimc.viabedrock.protocol.storage.EntityTracker;
import net.raphimc.viabedrock.protocol.storage.GameSessionStorage;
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
    private final Queue<ByteBuf> packets = new ArrayDeque<>();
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
            try (WorldSoundsTest test = new WorldSoundsTest(protocol, ProtocolVersion.v26_2)) {
                test.olderClient();
            }
            System.out.println("Mining hit, block destruction, mob and global sound tests passed");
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
        this.expectSound(ClientboundPackets26_3.SOUND, "block.wood.break", SoundSource.BLOCKS);
        this.levelEvent(LevelEvent.ParticlesDestroyBlock, BLOCK, wood);
        this.expectDestruction(2014, BLOCK, wood);
        this.levelSound("break", BLOCK, -1, "", false, -1, null);
        this.expectSound(ClientboundPackets26_3.SOUND, "entity.item.break", SoundSource.PLAYERS);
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
        try {
            final PacketWrapperImpl wrapper = new PacketWrapperImpl(type, input, this);
            this.protocol.transform(Direction.CLIENTBOUND, State.PLAY, wrapper);
            if (!wrapper.isCancelled()) {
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
            check(actualEvent == event && Types.BLOCK_POSITION1_14.read(packet).equals(new BlockPosition((int) position.x(), (int) position.y(), (int) position.z()))
                && packet.readInt() == this.blocks.javaId(state), "Incorrect Java block destruction event " + actualEvent);
        } finally {
            packet.release();
        }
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
    public void close() {
        this.packets.forEach(ByteBuf::release);
        ((EmbeddedChannel) this.getChannel()).finishAndReleaseAll();
    }

    private record Sound(Position3f position, int entityId, float volume, float pitch) {
    }

}
