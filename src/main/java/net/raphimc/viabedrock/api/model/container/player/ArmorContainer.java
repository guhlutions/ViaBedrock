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
package net.raphimc.viabedrock.api.model.container.player;

import com.viaversion.viaversion.api.connection.UserConnection;
import com.viaversion.viaversion.api.minecraft.item.Item;
import com.viaversion.viaversion.api.protocol.packet.PacketWrapper;
import com.viaversion.viaversion.api.type.Types;
import com.viaversion.viaversion.api.type.types.version.VersionedTypes;
import com.viaversion.viaversion.protocols.v26_2to26_3.packet.ClientboundPackets26_3;
import net.raphimc.viabedrock.protocol.BedrockProtocol;
import net.raphimc.viabedrock.protocol.data.enums.bedrock.generated.ContainerID;
import net.raphimc.viabedrock.protocol.data.enums.bedrock.generated.ContainerType;
import net.raphimc.viabedrock.protocol.data.enums.bedrock.generated.SharedTypes_Legacy_ArmorSlot;
import net.raphimc.viabedrock.protocol.data.enums.java.generated.EquipmentSlot;
import net.raphimc.viabedrock.protocol.model.BedrockItem;
import net.raphimc.viabedrock.protocol.storage.EntityTracker;

public class ArmorContainer extends InventorySubContainer {

    private static final int BODY_SLOT = SharedTypes_Legacy_ArmorSlot.Body.getValue();

    public ArmorContainer(final UserConnection user) {
        super(user, (byte) ContainerID.CONTAINER_ID_ARMOR.getValue(), ContainerType.ARMOR, BODY_SLOT + 1);
    }

    @Override
    public void clearItems() {
        this.setItem(BODY_SLOT, BedrockItem.empty());
        super.clearItems();
    }

    @Override
    public boolean setItem(final int slot, final BedrockItem item) {
        return super.setItem(slot, item) && slot != BODY_SLOT;
    }

    @Override
    protected Item[] getActualJavaItems() {
        final Item[] items = new Item[BODY_SLOT];
        for (int slot = 0; slot < items.length; slot++) {
            items[slot] = this.getJavaItem(slot);
        }
        return items;
    }

    @Override
    public int javaSlot(final int slot) {
        return slot == BODY_SLOT ? -1 : 5 + slot;
    }

    @Override
    protected void onSlotChanged(final int slot, final BedrockItem oldItem, final BedrockItem newItem) {
        if (slot != BODY_SLOT || oldItem.equals(newItem) || (oldItem.isEmpty() && newItem.isEmpty())) {
            return;
        }

        final PacketWrapper equipment = PacketWrapper.create(ClientboundPackets26_3.SET_EQUIPMENT, this.user);
        equipment.write(Types.VAR_INT, this.user.get(EntityTracker.class).getClientPlayer().javaId()); // entity id
        equipment.write(Types.BYTE, (byte) EquipmentSlot.BODY.ordinal()); // slot
        equipment.write(VersionedTypes.V26_3.item, this.getJavaItem(BODY_SLOT)); // item
        equipment.send(BedrockProtocol.class);
    }

}
