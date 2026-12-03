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

import com.viaversion.viaversion.api.minecraft.item.HashedItem;
import com.viaversion.viaversion.api.protocol.packet.PacketWrapper;
import com.viaversion.viaversion.api.type.Types;
import net.raphimc.viabedrock.api.model.container.ChestContainer;
import net.raphimc.viabedrock.api.model.container.Container;
import net.raphimc.viabedrock.api.model.container.player.InventoryContainer;
import net.raphimc.viabedrock.protocol.data.enums.bedrock.generated.ContainerEnumName;
import net.raphimc.viabedrock.protocol.data.enums.bedrock.generated.ItemStackRequestActionType;
import net.raphimc.viabedrock.protocol.data.enums.java.generated.ContainerInput;
import net.raphimc.viabedrock.protocol.model.BedrockItem;
import net.raphimc.viabedrock.protocol.rewriter.ItemRewriter;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

record InventoryClick(int containerId, int slot, int button, ContainerInput input, Map<Integer, HashedItem> changedSlots, HashedItem carriedItem) {

    static InventoryClick read(final PacketWrapper wrapper) {
        final int containerId = wrapper.read(Types.VAR_INT);
        wrapper.read(Types.VAR_INT); // revision
        final int slot = wrapper.read(Types.SHORT);
        final int button = wrapper.read(Types.BYTE);
        final int input = wrapper.read(Types.VAR_INT);
        final int count = wrapper.read(Types.VAR_INT);
        if (input < 0 || input >= ContainerInput.values().length || count < 0 || count > 128) {
            return null;
        }

        final Map<Integer, HashedItem> changedSlots = new LinkedHashMap<>();
        for (int i = 0; i < count; i++) {
            final int changedSlot = wrapper.read(Types.SHORT);
            if (changedSlots.put(changedSlot, wrapper.read(Types.HASHED_ITEM)) != null) {
                return null;
            }
        }
        return new InventoryClick(containerId, slot, button, ContainerInput.values()[input], changedSlots, wrapper.read(Types.HASHED_ITEM));
    }

    boolean plan(final InventoryTracker inventory, final Container screen, final ItemRewriter itemRewriter, final Plan plan) {
        final Slot cursor = new Slot(inventory.getHudContainer(), 0, ContainerEnumName.CursorContainer, 0);
        if (this.changedSlots.isEmpty() && matches(itemRewriter, cursor.item(), this.carriedItem)) {
            return true;
        }

        final Slot clicked = resolve(inventory, screen, this.slot);
        final boolean valid = switch (this.input) {
            case PICKUP -> this.pickup(plan, clicked, cursor);
            case QUICK_MOVE -> this.distribute(plan, inventory, screen, clicked);
            case SWAP -> this.swap(plan, clicked, this.button == 40
                ? new Slot(inventory.getOffhandContainer(), 0, ContainerEnumName.OffhandContainer, 1)
                : this.button >= 0 && this.button < 9 ? playerSlot(inventory, this.button) : null);
            case THROW -> this.button >= 0 && this.button <= 1 && clicked != null && cursor.item().isEmpty()
                && plan.drop(clicked, this.button == 0 ? 1 : amount(clicked.item()));
            case QUICK_CRAFT -> (this.button == 2 || this.button == 6) && this.distribute(plan, inventory, screen, cursor);
            case PICKUP_ALL -> this.collect(plan, inventory, screen, cursor);
            default -> false;
        };
        if (!valid || !matches(itemRewriter, plan.item(cursor), this.carriedItem)) {
            return false;
        }

        // The Java prediction supplies counts and slot choices. Item identities and stack IDs come from Bedrock.
        int changed = plan.changes.size() - (plan.changes.containsKey(cursor) ? 1 : 0);
        for (Map.Entry<Integer, HashedItem> prediction : this.changedSlots.entrySet()) {
            final Slot target = resolve(inventory, screen, prediction.getKey());
            if (target == null || !matches(itemRewriter, plan.item(target), prediction.getValue())) {
                return false;
            }
            if (plan.changes.containsKey(target)) {
                changed--;
            }
        }
        return changed == 0;
    }

    private boolean pickup(final Plan plan, final Slot clicked, final Slot cursor) {
        if (this.button < 0 || this.button > 1) {
            return false;
        }
        final int held = amount(cursor.item());
        if (this.slot == -999) {
            return plan.drop(cursor, this.button == 0 ? held : 1);
        }
        if (clicked == null) {
            return false;
        }
        if (held == 0) {
            final int count = amount(clicked.item());
            return plan.transfer(clicked, cursor, this.button == 0 ? count : (count + 1) / 2);
        }
        if (clicked.item().isEmpty() || canStack(cursor.item(), clicked.item())) {
            final int count = held - amount(this.carriedItem);
            return count > 0 && (this.button == 0 || count == 1) && plan.transfer(cursor, clicked, count);
        }
        return plan.swap(cursor, clicked);
    }

    private boolean swap(final Plan plan, final Slot clicked, final Slot hotbar) {
        if (clicked == null || hotbar == null || clicked.equals(hotbar)) {
            return false;
        }
        if (clicked.item().isEmpty()) {
            return plan.transfer(hotbar, clicked, amount(hotbar.item()));
        }
        if (hotbar.item().isEmpty()) {
            return plan.transfer(clicked, hotbar, amount(clicked.item()));
        }
        return plan.swap(hotbar, clicked);
    }

    private boolean distribute(final Plan plan, final InventoryTracker inventory, final Container screen, final Slot source) {
        if (source == null || source.item().isEmpty()) {
            return false;
        }
        for (Map.Entry<Integer, HashedItem> prediction : this.changedSlots.entrySet()) {
            final Slot destination = resolve(inventory, screen, prediction.getKey());
            if (destination == null) {
                return false;
            }
            if (!source.equals(destination)) {
                final int count = amount(prediction.getValue()) - amount(destination.item());
                if (!plan.transfer(source, destination, count)) {
                    return false;
                }
            }
        }
        return !plan.actions.isEmpty();
    }

    private boolean collect(final Plan plan, final InventoryTracker inventory, final Container screen, final Slot cursor) {
        if (cursor.item().isEmpty()) {
            return false;
        }
        for (Map.Entry<Integer, HashedItem> prediction : this.changedSlots.entrySet()) {
            final Slot source = resolve(inventory, screen, prediction.getKey());
            if (source == null || !plan.transfer(source, cursor, amount(source.item()) - amount(prediction.getValue()))) {
                return false;
            }
        }
        return !plan.actions.isEmpty();
    }

    static Slot playerSlot(final InventoryTracker inventory, final int slot) {
        final ContainerEnumName name = slot < 9 ? ContainerEnumName.HotbarContainer : ContainerEnumName.InventoryContainer;
        return new Slot(inventory.getInventoryContainer(), slot, name, slot);
    }

    private static Slot resolve(final InventoryTracker inventory, final Container screen, final int javaSlot) {
        if (screen instanceof InventoryContainer) {
            if (javaSlot >= 5 && javaSlot <= 8) {
                final int slot = javaSlot - 5;
                return new Slot(inventory.getArmorContainer(), slot, ContainerEnumName.ArmorContainer, slot);
            }
            if (javaSlot == 45) {
                return new Slot(inventory.getOffhandContainer(), 0, ContainerEnumName.OffhandContainer, 1);
            }
            if (javaSlot >= 9 && javaSlot <= 44) {
                return playerSlot(inventory, javaSlot < 36 ? javaSlot : javaSlot - 36);
            }
        } else if (screen instanceof ChestContainer && javaSlot >= 0) {
            if (javaSlot < screen.size()) {
                return new Slot(screen, javaSlot, ContainerEnumName.LevelEntityContainer, javaSlot);
            }
            final int slot = javaSlot - screen.size();
            if (slot < 36) {
                return playerSlot(inventory, (slot + 9) % 36);
            }
        }
        return null;
    }

    private static boolean matches(final ItemRewriter itemRewriter, final BedrockItem item, final HashedItem expected) {
        return item.isEmpty() ? expected.isEmpty()
            : amount(expected) == amount(item) && itemRewriter.javaItem(item).identifier() == expected.identifier();
    }

    static int amount(final BedrockItem item) {
        return item.isEmpty() ? 0 : item.amount();
    }

    private static int amount(final HashedItem item) {
        return item.isEmpty() ? 0 : item.amount();
    }

    private static boolean canStack(final BedrockItem first, final BedrockItem second) {
        return !first.isDifferent(second) && Arrays.equals(first.canPlace(), second.canPlace()) && Arrays.equals(first.canBreak(), second.canBreak());
    }

    private static BedrockItem withAmount(final BedrockItem item, final int amount) {
        if (amount == 0) {
            return BedrockItem.empty();
        }
        final BedrockItem copy = item.copy();
        copy.setAmount(amount);
        return copy;
    }

    record Slot(Container container, int index, ContainerEnumName name, int networkIndex) {

        BedrockItem item() {
            return this.container.getItem(this.index);
        }

    }

    record SlotReference(Slot slot, int stackId) {
    }

    record Action(ItemStackRequestActionType type, SlotReference source, SlotReference destination, int count) {
    }

    record Change(BedrockItem before, BedrockItem after) {
    }

    static final class Plan {

        final int requestId;
        final List<Action> actions = new ArrayList<>();
        final Map<Slot, Change> changes = new LinkedHashMap<>();
        boolean missingStackId;

        Plan(final int requestId) {
            this.requestId = requestId;
        }

        BedrockItem item(final Slot slot) {
            final Change change = this.changes.get(slot);
            return change != null ? change.after : slot.item();
        }

        boolean transfer(final Slot source, final Slot destination, final int count) {
            final BedrockItem from = this.item(source);
            final BedrockItem to = this.item(destination);
            if (source.equals(destination) || count <= 0 || count > amount(from) || count + amount(to) > 255 || (!to.isEmpty() && !canStack(from, to))) {
                return false;
            }
            final ItemStackRequestActionType type = destination.name == ContainerEnumName.CursorContainer ? ItemStackRequestActionType.Take : ItemStackRequestActionType.Place;
            if (!this.add(type, source, destination, count)) {
                return false;
            }
            this.change(source, withAmount(from, amount(from) - count));
            this.change(destination, withAmount(to.isEmpty() ? from : to, amount(to) + count));
            return true;
        }

        boolean swap(final Slot source, final Slot destination) {
            if (!this.add(ItemStackRequestActionType.Swap, source, destination, 0)) {
                return false;
            }
            final BedrockItem from = this.item(source);
            this.change(source, this.item(destination));
            this.change(destination, from);
            return true;
        }

        boolean drop(final Slot source, final int count) {
            final BedrockItem item = this.item(source);
            if (count <= 0 || count > amount(item) || !this.add(ItemStackRequestActionType.Drop, source, null, count)) {
                return false;
            }
            this.change(source, withAmount(item, amount(item) - count));
            return true;
        }

        private boolean add(final ItemStackRequestActionType type, final Slot source, final Slot destination, final int count) {
            final SlotReference sourceRef = this.reference(source);
            final SlotReference destinationRef = destination != null ? this.reference(destination) : null;
            if (sourceRef == null || (destination != null && destinationRef == null)) {
                return false;
            }
            this.actions.add(new Action(type, sourceRef, destinationRef, count));
            return true;
        }

        private SlotReference reference(final Slot slot) {
            final BedrockItem item = this.item(slot);
            if (item.isEmpty()) {
                return new SlotReference(slot, 0);
            }
            if (this.changes.containsKey(slot)) {
                return new SlotReference(slot, this.requestId);
            }
            if (item.netId() == null || item.netId() <= 0) {
                this.missingStackId = true;
                return null;
            }
            return new SlotReference(slot, item.netId());
        }

        private void change(final Slot slot, final BedrockItem item) {
            this.changes.put(slot, new Change(slot.item(), item));
        }

    }

}
