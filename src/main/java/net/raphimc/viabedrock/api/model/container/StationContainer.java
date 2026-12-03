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
import net.raphimc.viabedrock.api.model.container.player.HudContainer;
import net.raphimc.viabedrock.protocol.data.enums.bedrock.generated.ContainerType;
import net.raphimc.viabedrock.protocol.rewriter.ItemRewriter;
import net.raphimc.viabedrock.protocol.storage.InventoryTracker;

public abstract class StationContainer extends MenuContainer implements InventoryStation {

    private final Layout layout;

    protected StationContainer(final UserConnection user, final byte containerId, final ContainerType type, final TextComponent title, final BlockPosition position,
                               final Layout layout, final String... validBlockTags) {
        super(user, containerId, type, title, position, layout.inputs().size() + 1, validBlockTags);
        this.layout = layout;
    }

    @Override
    public final HudContainer hud() {
        return this.user.get(InventoryTracker.class).getHudContainer();
    }

    @Override
    public final Layout layout() {
        return this.layout;
    }

    @Override
    protected final Item[] getJavaMenuItems() {
        final Item[] items = new Item[this.menuSize()];
        this.writeJavaSlots(this.user.get(ItemRewriter.class), items);
        return items;
    }

}
