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
package net.raphimc.viabedrock.protocol.storage;

import com.viaversion.viaversion.api.connection.StoredObject;
import com.viaversion.viaversion.api.connection.UserConnection;
import com.viaversion.viaversion.api.protocol.packet.PacketWrapper;
import com.viaversion.viaversion.api.protocol.packet.State;
import com.viaversion.viaversion.exception.InformativeException;
import com.viaversion.viaversion.protocol.packet.PacketWrapperImpl;
import io.netty.buffer.ByteBuf;
import io.netty.buffer.ByteBufUtil;
import io.netty.buffer.Unpooled;
import net.raphimc.viabedrock.protocol.BedrockProtocol;
import net.raphimc.viabedrock.protocol.ClientboundBedrockPackets;
import net.raphimc.viabedrock.protocol.rewriter.ItemRewriter;

import java.util.ArrayDeque;
import java.util.Deque;

public final class InitialPlayPackets extends StoredObject {

    private static final int MAX_PACKETS = 512;
    private static final int MAX_BYTES = 8 * 1024 * 1024;

    private final Deque<QueuedPacket> worldPackets = new ArrayDeque<>();
    private final Deque<QueuedPacket> inventoryPackets = new ArrayDeque<>();
    private int queuedBytes;

    public InitialPlayPackets(final UserConnection user) {
        super(user);
    }

    public boolean defer(final ClientboundBedrockPackets type, final State serverState, final PacketWrapper wrapper) {
        final Deque<QueuedPacket> destination;
        switch (type) {
            case PLAYER_LIST, LEVEL_EVENT_GENERIC -> {
                if (serverState != State.CONFIGURATION) {
                    return false;
                }
                destination = this.worldPackets;
            }
            case INVENTORY_SLOT, INVENTORY_CONTENT, INVENTORY_TRANSACTION, CRAFTING_DATA, UNLOCKED_RECIPES -> {
                if (serverState == State.PLAY) {
                    final ItemRewriter rewriter = this.user().get(ItemRewriter.class);
                    if (rewriter != null && !rewriter.getItems().isEmpty()) {
                        return false;
                    }
                } else if (serverState != State.CONFIGURATION) {
                    return false;
                }
                destination = this.inventoryPackets;
            }
            default -> {
                return false;
            }
        }

        final ByteBuf input = ((PacketWrapperImpl) wrapper).getInputBuffer();
        final int length = input != null ? input.readableBytes() : 0;
        if (this.worldPackets.size() + this.inventoryPackets.size() >= MAX_PACKETS || length > MAX_BYTES - this.queuedBytes) {
            this.worldPackets.clear();
            this.inventoryPackets.clear();
            this.queuedBytes = 0;
            BedrockProtocol.kickForIllegalState(this.user(), "Too much play data arrived before the world and item registry were ready");
        } else {
            final byte[] payload = length == 0 ? new byte[0] : ByteBufUtil.getBytes(input, input.readerIndex(), length, true);
            destination.addLast(new QueuedPacket(type, payload));
            this.queuedBytes += length;
        }
        return true;
    }

    public void sendWorldPackets() throws InformativeException {
        this.send(this.worldPackets);
    }

    public void sendInventoryPackets() throws InformativeException {
        this.send(this.inventoryPackets);
    }

    private void send(final Deque<QueuedPacket> packets) throws InformativeException {
        QueuedPacket queued;
        while ((queued = packets.pollFirst()) != null) {
            this.queuedBytes -= queued.payload().length;
            final ByteBuf data = Unpooled.wrappedBuffer(queued.payload());
            try {
                new PacketWrapperImpl(queued.type(), data, this.user()).send(BedrockProtocol.class, false);
            } finally {
                data.release();
            }
        }
    }

    private record QueuedPacket(ClientboundBedrockPackets type, byte[] payload) {
    }

}
