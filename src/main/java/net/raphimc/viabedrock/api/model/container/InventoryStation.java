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

import com.viaversion.viaversion.api.minecraft.item.Item;
import net.raphimc.viabedrock.api.model.container.player.HudContainer;
import net.raphimc.viabedrock.protocol.data.enums.bedrock.generated.ContainerEnumName;
import net.raphimc.viabedrock.protocol.model.BedrockItem;
import net.raphimc.viabedrock.protocol.rewriter.ItemRewriter;

import java.util.List;
import java.util.stream.IntStream;

public interface InventoryStation {

    Layout layout();

    HudContainer hud();

    Result result(BedrockItem[] inputs);

    default void writeJavaSlots(final ItemRewriter rewriter, final Item[] items) {
        final Layout layout = this.layout();
        final HudContainer hud = this.hud();
        final BedrockItem[] inputs = new BedrockItem[layout.inputs().size()];
        for (int i = 0; i < inputs.length; i++) {
            inputs[i] = hud.getItem(layout.hudSlot(i));
            items[layout.firstJavaInput() + i] = rewriter.javaItem(inputs[i]);
        }
        final Result result = this.result(inputs);
        items[layout.resultSlot()] = rewriter.javaItem(result != null ? result.outputs().get(0) : BedrockItem.empty());
    }

    record Layout(List<Integer> hudSlots, int firstJavaInput, int resultSlot, List<ContainerEnumName> inputs) {

        public Layout(final int firstHudInput, final int firstJavaInput, final int resultSlot, final List<ContainerEnumName> inputs) {
            this(IntStream.range(firstHudInput, firstHudInput + inputs.size()).boxed().toList(), firstJavaInput, resultSlot, inputs);
        }

        public int firstHudInput() {
            return this.hudSlots.get(0);
        }

        public int inputIndex(final int javaSlot) {
            final int index = javaSlot - this.firstJavaInput;
            return index >= 0 && index < this.inputs.size() ? index : -1;
        }

        public int hudSlot(final int input) {
            return this.hudSlots.get(input);
        }

        public boolean hasHudSlot(final int slot) {
            return this.hudSlots.contains(slot);
        }

    }

    record Result(int networkId, int[] consumption, List<BedrockItem> outputs, boolean crafting) {
    }

}
