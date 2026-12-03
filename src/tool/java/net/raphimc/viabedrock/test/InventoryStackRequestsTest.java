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

import com.viaversion.viaversion.api.minecraft.BlockPosition;
import com.viaversion.viaversion.api.minecraft.item.HashedStructuredItem;
import com.viaversion.viaversion.api.protocol.packet.Direction;
import com.viaversion.viaversion.api.protocol.packet.PacketType;
import com.viaversion.viaversion.api.protocol.packet.State;
import com.viaversion.viaversion.api.type.Types;
import com.viaversion.viaversion.connection.UserConnectionImpl;
import com.viaversion.viaversion.exception.CancelException;
import com.viaversion.viaversion.protocol.ProtocolPipelineImpl;
import com.viaversion.viaversion.protocol.packet.PacketWrapperImpl;
import com.viaversion.viaversion.protocols.v26_2to26_3.packet.ServerboundPackets26_3;
import io.netty.buffer.ByteBuf;
import io.netty.buffer.ByteBufUtil;
import io.netty.buffer.Unpooled;
import io.netty.channel.embedded.EmbeddedChannel;
import net.raphimc.viabedrock.api.BedrockProtocolVersion;
import net.raphimc.viabedrock.api.model.entity.ClientPlayerEntity;
import net.raphimc.viabedrock.protocol.BedrockProtocol;
import net.raphimc.viabedrock.protocol.ClientboundBedrockPackets;
import net.raphimc.viabedrock.protocol.ServerboundBedrockPackets;
import net.raphimc.viabedrock.protocol.data.ProtocolConstants;
import net.raphimc.viabedrock.protocol.data.enums.bedrock.generated.ContainerEnumName;
import net.raphimc.viabedrock.protocol.data.enums.bedrock.generated.ContainerType;
import net.raphimc.viabedrock.protocol.data.enums.bedrock.generated.ItemStackNetResult;
import net.raphimc.viabedrock.protocol.data.enums.bedrock.generated.ItemVersion;
import net.raphimc.viabedrock.protocol.data.enums.java.generated.ContainerInput;
import net.raphimc.viabedrock.protocol.model.BedrockItem;
import net.raphimc.viabedrock.protocol.model.ItemEntry;
import net.raphimc.viabedrock.protocol.model.PlayerAbilities;
import net.raphimc.viabedrock.protocol.rewriter.ItemRewriter;
import net.raphimc.viabedrock.protocol.storage.EntityTracker;
import net.raphimc.viabedrock.protocol.storage.GameSessionStorage;
import net.raphimc.viabedrock.protocol.storage.InventoryTracker;
import net.raphimc.viabedrock.protocol.types.BedrockTypes;
import net.raphimc.viabedrock.tool.ToolPlatform;

import java.util.ArrayDeque;
import java.util.Deque;
import java.util.Map;
import java.util.UUID;

public final class InventoryStackRequestsTest extends UserConnectionImpl implements AutoCloseable {

    private static final int BEDROCK_DIAMOND = 300;
    private static final int BEDROCK_EMERALD = 301;
    private final Deque<SentPacket> sent = new ArrayDeque<>();
    private final BedrockProtocol protocol;
    private final InventoryTracker inventory;
    private int corrections;

    public static void main(final String[] args) throws Exception {
        ToolPlatform.init();
        try {
            BedrockProtocol.MAPPINGS.load();
            final BedrockProtocol protocol = new BedrockProtocol();
            protocol.setClientVersion(ProtocolConstants.JAVA_VERSION);
            protocol.setServerVersion(BedrockProtocolVersion.BEDROCK_LATEST);
            protocol.initialize();
            try (InventoryStackRequestsTest test = new InventoryStackRequestsTest(protocol)) {
                test.queuedMove();
            }
            try (InventoryStackRequestsTest test = new InventoryStackRequestsTest(protocol)) {
                test.splitRejectAndClose();
            }
            try (InventoryStackRequestsTest test = new InventoryStackRequestsTest(protocol)) {
                test.shiftMoveAndSwap();
            }
            try (InventoryStackRequestsTest test = new InventoryStackRequestsTest(protocol)) {
                test.concurrentServerUpdate();
            }
            System.out.println("Inventory request tests passed");
        } finally {
            ToolPlatform.shutdown();
        }
    }

    private InventoryStackRequestsTest(final BedrockProtocol protocol) {
        super(new EmbeddedChannel(), true);
        this.protocol = protocol;
        this.getProtocolInfo().setProtocolVersion(ProtocolConstants.JAVA_VERSION);
        this.getProtocolInfo().setServerProtocolVersion(BedrockProtocolVersion.BEDROCK_LATEST);
        this.getProtocolInfo().setState(State.PLAY);
        new ProtocolPipelineImpl(this).add(protocol);
        this.inventory = this.get(InventoryTracker.class);
        this.get(GameSessionStorage.class).setInventoryServerAuthoritative(true);
        final EntityTracker entities = new EntityTracker(this);
        this.put(entities);
        entities.addEntity(new ClientPlayerEntity(this, 1L, UUID.randomUUID(), new PlayerAbilities(1L, (byte) 1, (byte) 0)), false);
        this.put(new ItemRewriter(this, new ItemEntry[]{
            new ItemEntry("minecraft:diamond", BEDROCK_DIAMOND, false, ItemVersion.None, null),
            new ItemEntry("minecraft:emerald", BEDROCK_EMERALD, false, ItemVersion.None, null)
        }));
    }

    private void queuedMove() throws Exception {
        this.setItem(14, BEDROCK_DIAMOND, 5, 46);
        this.click(14, 0, ContainerInput.PICKUP, Map.of(14, HashedStructuredItem.empty()), diamond(5));
        this.expect(ServerboundBedrockPackets.INTERACT);
        this.click(37, 0, ContainerInput.PICKUP, Map.of(37, diamond(5)), HashedStructuredItem.empty());
        check(this.sent.isEmpty(), "Clicks must wait for the Bedrock inventory screen");
        this.open();
        final String take = this.expect(ServerboundBedrockPackets.ITEM_STACK_REQUEST);
        check(take.equals("0101010000051d000e2e0000003b00000000000000ffffffff"), "Unexpected Bedrock 2225 take request: " + take);
        check(this.inventory.getInventoryContainer().getItem(14).amount() == 5, "Unacknowledged take changed the inventory mirror");
        this.receive(Direction.SERVERBOUND, ServerboundPackets26_3.CONTAINER_CLOSE, Unpooled.buffer().writeByte(0));
        check(this.sent.isEmpty(), "Closing interrupted an outstanding click");
        this.receive(Direction.CLIENTBOUND, ClientboundBedrockPackets.ITEM_STACK_RESPONSE, Unpooled.wrappedBuffer(ByteBufUtil.decodeHexDump(
            "01000101021d00010e0e00000000003b0001000005019a01000000"
        )));
        final String place = this.expect(ServerboundBedrockPackets.ITEM_STACK_REQUEST);
        check(place.equals("0105010101053b00004d0000001c00010000000000ffffffff"), "Place must use the acknowledged cursor stack ID: " + place);
        this.accept(-3, Slot.cursor(0, 0), Slot.hotbar(1, 5, 83));
        this.expect(ServerboundBedrockPackets.CONTAINER_CLOSE);
        check(this.inventory.getInventoryContainer().getItem(14).isEmpty(), "The source was not cleared");
        check(this.inventory.getInventoryContainer().getItem(1).netId() == 83, "The destination has the wrong network stack ID");
        check(this.inventory.getHudContainer().getItem(0).isEmpty(), "The cursor was not cleared");
    }

    private void splitRejectAndClose() throws Exception {
        this.open();
        this.setItem(14, BEDROCK_DIAMOND, 5, 46);
        this.click(14, 1, ContainerInput.PICKUP, Map.of(14, diamond(2)), diamond(3));
        check(this.expect(ServerboundBedrockPackets.ITEM_STACK_REQUEST).startsWith("010101000003"), "Right-click must take the larger half");
        this.accept(-1, Slot.inventory(14, 2, 79), Slot.cursor(3, 80));
        this.click(37, 1, ContainerInput.PICKUP, Map.of(37, diamond(1)), diamond(2));
        this.expect(ServerboundBedrockPackets.ITEM_STACK_REQUEST);
        this.click(38, 0, ContainerInput.PICKUP, Map.of(38, diamond(2)), HashedStructuredItem.empty());
        final int correctionsBefore = this.corrections;
        this.receive(Direction.CLIENTBOUND, ClientboundBedrockPackets.ITEM_STACK_RESPONSE, Unpooled.buffer()
            .writeByte(1).writeByte(ItemStackNetResult.CannotPlaceItem.getValue()).writeByte(5).writeBoolean(false));
        check(this.sent.isEmpty(), "A queued click was replayed after its prerequisite failed");
        check(this.inventory.getInventoryContainer().getItem(1).isEmpty(), "Rejected placement changed the destination");
        check(this.inventory.getHudContainer().getItem(0).amount() == 3 && this.corrections > correctionsBefore, "Rejected placement did not restore the Java cursor");

        this.receive(Direction.SERVERBOUND, ServerboundPackets26_3.CONTAINER_CLOSE, Unpooled.buffer().writeByte(0));
        this.expect(ServerboundBedrockPackets.ITEM_STACK_REQUEST);
        check(this.sent.isEmpty(), "The window closed before the cursor was returned");
        this.accept(-5, Slot.inventory(14, 5, 82), Slot.cursor(0, 0));
        check(this.expect(ServerboundBedrockPackets.CONTAINER_CLOSE).equals("05ff00"), "Close must address the open Bedrock inventory");
        check(this.inventory.getInventoryContainer().getItem(14).amount() == 5, "Closing did not return the held stack");
    }

    private void shiftMoveAndSwap() throws Exception {
        this.open();
        this.setItem(14, BEDROCK_DIAMOND, 8, 53);
        this.setItem(1, BEDROCK_DIAMOND, 63, 54);
        this.click(14, 0, ContainerInput.QUICK_MOVE, Map.of(14, HashedStructuredItem.empty(), 37, diamond(64), 38, diamond(7)), HashedStructuredItem.empty());
        final String shift = this.expect(ServerboundBedrockPackets.ITEM_STACK_REQUEST);
        check(shift.startsWith("010102") && shift.contains("1d000effffffff"), "Second transfer must use the current request ID");
        this.accept(-1, Slot.inventory(14, 0, 0), Slot.hotbar(1, 64, 55), Slot.hotbar(2, 7, 56));
        check(this.inventory.getInventoryContainer().getItem(1).amount() == 64 && this.inventory.getInventoryContainer().getItem(2).amount() == 7, "Shift-click did not merge and move the right amounts");

        this.setItem(14, BEDROCK_EMERALD, 2, 57);
        this.click(14, 2, ContainerInput.SWAP, Map.of(14, diamond(7), 38, hashed("minecraft:emerald", 2)), HashedStructuredItem.empty());
        check(this.expect(ServerboundBedrockPackets.ITEM_STACK_REQUEST).startsWith("0105010202"), "The hotbar key must issue a swap");
        this.accept(-3, Slot.inventory(14, 7, 58), Slot.hotbar(2, 2, 59));
        check(this.inventory.getInventoryContainer().getItem(2).identifier() == BEDROCK_EMERALD, "The swap lost the item identity");
    }

    private void concurrentServerUpdate() throws Exception {
        this.open();
        this.setItem(14, BEDROCK_DIAMOND, 5, 46);
        this.click(14, 0, ContainerInput.PICKUP, Map.of(14, HashedStructuredItem.empty()), diamond(5));
        this.expect(ServerboundBedrockPackets.ITEM_STACK_REQUEST);
        this.setItem(14, BEDROCK_EMERALD, 2, 47);
        this.accept(-1, Slot.inventory(14, 0, 0), Slot.cursor(5, 77));
        this.expect(ServerboundBedrockPackets.INVENTORY_TRANSACTION);
        check(this.inventory.getInventoryContainer().getItem(14).identifier() == BEDROCK_EMERALD, "A click reply overwrote a newer server slot update");
        check(this.inventory.getHudContainer().getItem(0).isEmpty(), "The reply was applied only partially");
    }

    private void open() throws Exception {
        final ByteBuf packet = Unpooled.buffer().writeByte(5).writeByte(ContainerType.INVENTORY.getValue());
        BedrockTypes.BLOCK_POSITION.write(packet, new BlockPosition(0, 0, 0));
        BedrockTypes.VAR_LONG.write(packet, 1L);
        this.receive(Direction.CLIENTBOUND, ClientboundBedrockPackets.CONTAINER_OPEN, packet);
    }

    private void click(final int slot, final int button, final ContainerInput input, final Map<Integer, HashedStructuredItem> slots, final HashedStructuredItem cursor) throws Exception {
        final ByteBuf packet = Unpooled.buffer().writeByte(0).writeByte(0).writeShort(slot).writeByte(button).writeByte(input.ordinal()).writeByte(slots.size());
        for (Map.Entry<Integer, HashedStructuredItem> entry : slots.entrySet()) {
            packet.writeShort(entry.getKey());
            Types.HASHED_ITEM.write(packet, entry.getValue());
        }
        Types.HASHED_ITEM.write(packet, cursor);
        this.receive(Direction.SERVERBOUND, ServerboundPackets26_3.CONTAINER_CLICK, packet);
    }

    private void accept(final int requestId, final Slot... slots) throws Exception {
        final ByteBuf packet = Unpooled.buffer().writeByte(1).writeByte(0);
        BedrockTypes.VAR_INT.write(packet, requestId);
        packet.writeBoolean(true).writeByte(slots.length);
        for (Slot slot : slots) {
            packet.writeByte(slot.name.getValue()).writeBoolean(false).writeByte(1).writeByte(slot.index).writeByte(slot.index).writeByte(slot.amount).writeBoolean(slot.id != 0);
            if (slot.id != 0) {
                BedrockTypes.VAR_INT.write(packet, slot.id);
            }
            packet.writeByte(0).writeBoolean(false).writeByte(0);
        }
        this.receive(Direction.CLIENTBOUND, ClientboundBedrockPackets.ITEM_STACK_RESPONSE, packet);
    }

    private void receive(final Direction direction, final PacketType type, final ByteBuf packet) throws Exception {
        try {
            this.protocol.transform(direction, State.PLAY, new PacketWrapperImpl(type, packet, this));
        } catch (final CancelException ignored) {
            // The proxy consumed the original packet.
        } finally {
            packet.release();
        }
    }

    private String expect(final ServerboundBedrockPackets type) {
        final SentPacket packet = this.sent.pollFirst();
        check(packet != null && packet.id == type.getId(), "Expected " + type + ", got " + packet);
        return packet.body;
    }

    private void setItem(final int slot, final int identifier, final int amount, final int stackId) {
        final BedrockItem item = new BedrockItem(identifier, (short) 0, (byte) amount);
        item.setNetId(stackId);
        this.inventory.getInventoryContainer().setItem(slot, item);
    }

    private static HashedStructuredItem diamond(final int count) {
        return hashed("minecraft:diamond", count);
    }

    private static HashedStructuredItem hashed(final String identifier, final int count) {
        return new HashedStructuredItem(BedrockProtocol.MAPPINGS.getJavaItems().get(identifier), count);
    }

    private static void check(final boolean condition, final String message) {
        if (!condition) {
            throw new AssertionError(message);
        }
    }

    @Override
    public void sendRawPacketToServer(final ByteBuf packet) {
        try {
            this.sent.addLast(new SentPacket(Types.VAR_INT.readPrimitive(packet), ByteBufUtil.hexDump(packet)));
        } finally {
            packet.release();
        }
    }

    @Override
    public void sendRawPacket(final ByteBuf packet) {
        this.corrections++;
        packet.release();
    }

    @Override
    public void close() {
        ((EmbeddedChannel) this.getChannel()).finishAndReleaseAll();
    }

    private record SentPacket(int id, String body) {
    }

    private record Slot(ContainerEnumName name, int index, int amount, int id) {

        static Slot inventory(final int index, final int amount, final int id) {
            return new Slot(ContainerEnumName.InventoryContainer, index, amount, id);
        }

        static Slot hotbar(final int index, final int amount, final int id) {
            return new Slot(ContainerEnumName.HotbarContainer, index, amount, id);
        }

        static Slot cursor(final int amount, final int id) {
            return new Slot(ContainerEnumName.CursorContainer, 0, amount, id);
        }

    }

}
