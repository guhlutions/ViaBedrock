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
package net.raphimc.viabedrock.api.model.container;

import com.viaversion.viaversion.api.connection.UserConnection;
import com.viaversion.viaversion.api.minecraft.BlockPosition;
import com.viaversion.viaversion.api.minecraft.item.Item;
import com.viaversion.viaversion.libs.mcstructs.text.TextComponent;
import net.raphimc.viabedrock.api.model.container.player.InventoryContainer;
import net.raphimc.viabedrock.protocol.BedrockProtocol;
import net.raphimc.viabedrock.protocol.data.enums.bedrock.generated.ContainerType;
import net.raphimc.viabedrock.protocol.storage.InventoryTracker;

import java.util.Arrays;

public abstract class MenuContainer extends Container {

    protected MenuContainer(final UserConnection user, final byte containerId, final ContainerType type, final TextComponent title, final BlockPosition position, final int size, final String... validBlockTags) {
        super(user, containerId, type, title, position, size, validBlockTags);
    }

    public int javaMenuType() {
        return BedrockProtocol.MAPPINGS.getBedrockToJavaContainers().get(this.type());
    }

    public boolean isReady() {
        return true;
    }

    public int menuSize() {
        return this.size();
    }

    protected Item[] getJavaMenuItems() {
        return super.getJavaItems();
    }

    @Override
    public final Item[] getJavaItems() {
        final InventoryContainer inventory = this.user.get(InventoryTracker.class).getInventoryContainer();
        final Item[] menuItems = this.getJavaMenuItems();
        final Item[] items = Arrays.copyOf(menuItems, menuItems.length + inventory.size());
        for (int i = 0; i < inventory.size(); i++) {
            items[menuItems.length + i] = inventory.getJavaItem((i + 9) % inventory.size());
        }
        return items;
    }

}
