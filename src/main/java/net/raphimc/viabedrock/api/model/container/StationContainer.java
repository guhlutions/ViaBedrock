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
import net.raphimc.viabedrock.protocol.data.enums.bedrock.generated.ContainerEnumName;
import net.raphimc.viabedrock.protocol.data.enums.bedrock.generated.ContainerType;
import net.raphimc.viabedrock.protocol.model.BedrockItem;
import net.raphimc.viabedrock.protocol.rewriter.ItemRewriter;
import net.raphimc.viabedrock.protocol.storage.InventoryTracker;

import java.util.List;

public abstract class StationContainer extends MenuContainer {

    private final int firstHudSlot;
    private final int firstInputSlot;
    private final int resultSlot;
    private final ContainerEnumName[] inputNames;

    protected StationContainer(final UserConnection user, final byte containerId, final ContainerType type, final TextComponent title, final BlockPosition position,
                               final int firstHudSlot, final int firstInputSlot, final int resultSlot, final ContainerEnumName[] inputNames, final String... validBlockTags) {
        super(user, containerId, type, title, position, inputNames.length + 1, validBlockTags);
        this.firstHudSlot = firstHudSlot;
        this.firstInputSlot = firstInputSlot;
        this.resultSlot = resultSlot;
        this.inputNames = inputNames;
    }

    public final HudContainer hud() {
        return this.user.get(InventoryTracker.class).getHudContainer();
    }

    public final int inputCount() {
        return this.inputNames.length;
    }

    public final int inputIndex(final int javaSlot) {
        return javaSlot >= this.firstInputSlot && javaSlot < this.firstInputSlot + this.inputCount() ? javaSlot - this.firstInputSlot : -1;
    }

    public final int hudSlot(final int input) {
        return this.firstHudSlot + input;
    }

    public final boolean hasHudSlot(final int slot) {
        return slot >= this.firstHudSlot && slot < this.firstHudSlot + this.inputCount();
    }

    public final ContainerEnumName inputName(final int input) {
        return this.inputNames[input];
    }

    public final int resultSlot() {
        return this.resultSlot;
    }

    public abstract Result result(BedrockItem[] inputs);

    @Override
    protected final Item[] getJavaMenuItems() {
        final ItemRewriter rewriter = this.user.get(ItemRewriter.class);
        final BedrockItem[] inputs = new BedrockItem[this.inputCount()];
        final Item[] items = new Item[this.menuSize()];
        for (int i = 0; i < inputs.length; i++) {
            inputs[i] = this.hud().getItem(this.hudSlot(i));
            items[this.firstInputSlot + i] = rewriter.javaItem(inputs[i]);
        }
        final Result result = this.result(inputs);
        items[this.resultSlot] = rewriter.javaItem(result != null ? result.outputs().get(0) : BedrockItem.empty());
        return items;
    }

    public record Result(int networkId, int[] consumption, List<BedrockItem> outputs, boolean crafting) {
    }

}
