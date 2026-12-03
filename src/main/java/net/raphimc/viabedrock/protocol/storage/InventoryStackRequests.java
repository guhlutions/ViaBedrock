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

import com.viaversion.viaversion.api.connection.UserConnection;
import com.viaversion.viaversion.api.protocol.packet.PacketWrapper;
import com.viaversion.viaversion.api.type.Types;
import net.raphimc.viabedrock.ViaBedrock;
import net.raphimc.viabedrock.api.model.container.Container;
import net.raphimc.viabedrock.api.model.container.FurnaceContainer;
import net.raphimc.viabedrock.api.model.container.InventoryStation;
import net.raphimc.viabedrock.api.model.container.MenuContainer;
import net.raphimc.viabedrock.api.model.container.MerchantContainer;
import net.raphimc.viabedrock.api.model.container.StonecutterContainer;
import net.raphimc.viabedrock.api.model.container.WorkbenchContainer;
import net.raphimc.viabedrock.api.model.container.player.InventoryContainer;
import net.raphimc.viabedrock.api.util.PacketFactory;
import net.raphimc.viabedrock.protocol.BedrockProtocol;
import net.raphimc.viabedrock.protocol.ServerboundBedrockPackets;
import net.raphimc.viabedrock.protocol.data.enums.bedrock.ComplexInventoryTransaction_Type;
import net.raphimc.viabedrock.protocol.data.enums.bedrock.generated.ContainerEnumName;
import net.raphimc.viabedrock.protocol.data.enums.bedrock.generated.ContainerType;
import net.raphimc.viabedrock.protocol.data.enums.bedrock.generated.InteractPacketPayload_Action;
import net.raphimc.viabedrock.protocol.data.enums.bedrock.generated.ItemStackNetResult;
import net.raphimc.viabedrock.protocol.model.BedrockItem;
import net.raphimc.viabedrock.protocol.model.FullContainerName;
import net.raphimc.viabedrock.protocol.model.inventory.BedrockInventoryTransaction;
import net.raphimc.viabedrock.protocol.model.inventory.InventoryTransactionData;
import net.raphimc.viabedrock.protocol.rewriter.InventoryTransactionRewriter;
import net.raphimc.viabedrock.protocol.rewriter.ItemRewriter;
import net.raphimc.viabedrock.protocol.types.BedrockTypes;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.concurrent.TimeUnit;
import java.util.function.BiPredicate;

public final class InventoryStackRequests {

    private static final int MAX_QUEUED_CLICKS = 64;
    private static final long TIMEOUT = TimeUnit.SECONDS.toNanos(5);

    private final UserConnection user;
    private final InventoryTracker inventory;
    private final InventoryClick.Slot cursor;
    private final Deque<MenuAction> clicks = new ArrayDeque<>();

    private int nextRequestId = -1;
    private PendingRequest pending;
    private long openDeadline;
    private boolean closeAfterOpen;
    private Container closingContainer;
    private InventoryClick.Slot cursorSource;
    private int cursorSourceCapacity;
    private long lastResync;

    InventoryStackRequests(final UserConnection user, final InventoryTracker inventory) {
        this.user = user;
        this.inventory = inventory;
        this.cursor = new InventoryClick.Slot(inventory.getHudContainer(), 0, ContainerEnumName.CursorContainer, 0);
    }

    public void handleClick(final PacketWrapper wrapper) {
        wrapper.cancel();
        final InventoryClick click = InventoryClick.read(wrapper);
        if (click == null) {
            this.syncJavaInventory();
            return;
        }
        this.queuePlayerAction(new MenuAction(click.containerId(), (screen, plan) -> click.plan(this.inventory, screen, this.user.get(ItemRewriter.class), plan)));
    }

    public void placeRecipe(final int containerId, final int recipeId, final boolean useMaxItems) {
        final CraftingRecipeBook book = this.inventory.getRecipeBook();
        if (book.display(recipeId) == null) {
            return;
        }
        this.queuePlayerAction(new MenuAction(containerId, (screen, plan) -> {
            final CraftingRecipeBook.Display display = book.display(recipeId);
            if (display == null) {
                return true;
            }
            final CraftingRecipes.Recipe recipe = display.recipe();
            final ItemRewriter rewriter = this.user.get(ItemRewriter.class);
            final InventoryClick.Plan placement = new InventoryClick.Plan(plan.requestId);
            final boolean placed;
            if (screen instanceof FurnaceContainer furnace && furnace.recipeStation().equals(recipe.station())) {
                placed = FurnacePlacement.place(this.inventory, rewriter, furnace, recipe, useMaxItems, placement);
            } else if (screen instanceof InventoryStation station && recipe.isCrafting()) {
                final int gridWidth = screen instanceof InventoryContainer ? 2 : screen instanceof WorkbenchContainer ? 3 : 0;
                if (!recipe.fits(gridWidth)) {
                    return true;
                }
                placed = CraftingPlacement.place(this.inventory, rewriter, station, gridWidth, recipe, useMaxItems, placement);
            } else {
                return true;
            }
            if (placed) {
                plan.actions.addAll(placement.actions);
                plan.changes.putAll(placement.changes);
            } else if (placement.missingStackId) {
                plan.missingStackId = true;
                return false;
            } else {
                book.showGhost(containerId, display);
            }
            return true;
        }));
    }

    private void queuePlayerAction(final MenuAction click) {
        if (this.closingContainer != null || this.closeAfterOpen || this.inventory.getPendingCloseContainer() != null) {
            this.syncJavaInventory();
            return;
        }

        final boolean playerInventory = click.containerId() == this.inventory.getInventoryContainer().javaContainerId();
        final Container current = this.inventory.getCurrentContainer();
        if (current == null ? !playerInventory || this.inventory.isAnyScreenOpen() : Byte.toUnsignedInt(current.javaContainerId()) != click.containerId()) {
            this.syncJavaInventory();
            return;
        }
        if (this.clicks.size() >= MAX_QUEUED_CLICKS) {
            this.clicks.clear();
            this.syncJavaInventory();
            return;
        }

        this.clicks.addLast(click);
        if (current == null && this.openDeadline == 0) {
            this.openDeadline = System.nanoTime() + TIMEOUT;
            final PacketWrapper interact = PacketWrapper.create(ServerboundBedrockPackets.INTERACT, this.user);
            interact.write(Types.UNSIGNED_BYTE, (short) InteractPacketPayload_Action.OpenInventory.getValue());
            interact.write(BedrockTypes.UNSIGNED_VAR_LONG, this.user.get(EntityTracker.class).getClientPlayer().runtimeId());
            interact.write(BedrockTypes.OPTIONAL_POSITION_3F, null);
            interact.sendToServer(BedrockProtocol.class);
        }
        this.drainClicks(false);
    }

    public void selectTrade(final int index) {
        if (!(this.inventory.getCurrentContainer() instanceof MerchantContainer merchant) || this.closingContainer != null
            || merchant.offer(index) == null || this.clicks.size() >= MAX_QUEUED_CLICKS) {
            return;
        }
        this.clicks.addLast(new MenuAction(Byte.toUnsignedInt(merchant.javaContainerId()),
            (screen, plan) -> screen == merchant && this.fillTrade(merchant, index, plan)));
        this.drainClicks(true);
    }

    public void selectStonecutter(final int containerId, final int button) {
        if (!(this.inventory.getCurrentContainer() instanceof StonecutterContainer stonecutter)) {
            return;
        }
        this.queuePlayerAction(new MenuAction(containerId, (screen, plan) -> {
            if (screen == stonecutter) {
                stonecutter.selectJavaRecipe(button);
            }
            return true;
        }));
    }

    private boolean fillTrade(final MerchantContainer merchant, final int index, final InventoryClick.Plan plan) {
        final MerchantContainer.Offer offer = merchant.offer(index);
        if (offer == null) {
            return false;
        }
        merchant.select(index);
        final ItemRewriter rewriter = this.user.get(ItemRewriter.class);
        final InventoryClick.Slot[] player = InventoryClick.playerSlots(this.inventory, false);
        for (int i = 0; i < merchant.layout().inputs().size(); i++) {
            final InventoryClick.Slot input = InventoryClick.stationInput(merchant, i);
            if ((offer.soldOut() || !offer.accepts(i, plan.item(input))) && !plan.returnToInventory(input, player, rewriter, false)) {
                return false;
            }
        }
        if (offer.soldOut()) {
            return true;
        }
        for (int i = 0; i < merchant.layout().inputs().size(); i++) {
            if (offer.price(i) == 0) {
                continue;
            }
            final InventoryClick.Slot input = InventoryClick.stationInput(merchant, i);
            for (InventoryClick.Slot source : player) {
                final BedrockItem item = plan.item(source);
                final BedrockItem current = plan.item(input);
                if (!offer.accepts(i, item) || !current.isEmpty() && !InventoryClick.canStack(current, item)) {
                    continue;
                }
                final int room = rewriter.maxStackSize(item) - InventoryClick.amount(current);
                if (room <= 0) {
                    break;
                }
                final int count = Math.min(room, item.amount());
                if (!plan.transfer(source, input, count)) {
                    return false;
                }
            }
        }
        return true;
    }

    void containerOpened(final Container container) {
        this.openDeadline = 0;
        if (this.closeAfterOpen && container.type() == ContainerType.INVENTORY) {
            this.closingContainer = container;
        }
        this.closeAfterOpen = false;
        this.drainClicks(false);
    }

    void containerClosed(final Container container) {
        this.clicks.clear();
        if (this.closingContainer == container) {
            this.closingContainer = null;
        }
    }

    public void close(final int containerId) {
        final Container container = this.inventory.getCurrentContainer();
        if (container != null && Byte.toUnsignedInt(container.javaContainerId()) == containerId) {
            this.closingContainer = container;
            this.drainClicks(false);
        } else if (containerId == this.inventory.getInventoryContainer().javaContainerId() && this.openDeadline != 0) {
            this.clicks.clear();
            this.closeAfterOpen = true;
        }
    }

    void tick() {
        final long now = System.nanoTime();
        if (this.openDeadline != 0 && now - this.openDeadline >= 0) {
            this.openDeadline = 0;
            this.closeAfterOpen = false;
            this.clicks.clear();
            this.syncJavaInventory();
        }
        if (this.pending != null && now - this.pending.deadline >= 0) {
            ViaBedrock.getPlatform().getLogger().warning("Timed out waiting for Bedrock inventory request " + this.pending.plan.requestId);
            this.finishRequest(false, true);
        }
    }

    public void handleResponse(final PacketWrapper wrapper) {
        wrapper.cancel();
        final int count = wrapper.read(BedrockTypes.UNSIGNED_VAR_INT);
        for (int i = 0; i < count; i++) {
            final int status = wrapper.read(Types.UNSIGNED_BYTE);
            final int requestId = wrapper.read(BedrockTypes.VAR_INT);
            final List<ResponseSlot> slots = readResponseSlots(wrapper);
            if (this.pending == null || this.pending.plan.requestId != requestId) {
                continue;
            }
            final ItemStackNetResult result = ItemStackNetResult.getByValue(status);
            if (result == ItemStackNetResult.Success) {
                final boolean applied = this.applyResponse(slots);
                if (this.pending.screen == this.inventory.getCurrentContainer() && this.pending.plan.onAccepted != null) {
                    this.pending.plan.onAccepted.run();
                }
                if (!applied) {
                    ViaBedrock.getPlatform().getLogger().warning("Refreshing the inventory after an out-of-sync reply for request " + requestId);
                }
                this.finishRequest(applied, !applied);
            } else {
                ViaBedrock.getPlatform().getLogger().warning("Bedrock rejected inventory request " + requestId + " with status " + status + " (" + result + ")");
                this.finishRequest(false, result == ItemStackNetResult.InvalidItemNetId
                    || result == ItemStackNetResult.FailedToValidateSrcSlot || result == ItemStackNetResult.FailedToValidateDstSlot);
            }
        }
    }

    private void drainClicks(boolean updateClient) {
        final Container current = this.inventory.getCurrentContainer();
        if (this.pending != null || current == null) {
            return;
        }

        MenuAction click;
        while ((click = this.clicks.pollFirst()) != null) {
            final GameSessionStorage game = this.user.get(GameSessionStorage.class);
            final InventoryClick.Plan plan = new InventoryClick.Plan(this.nextRequestId);
            if (!game.isInventoryServerAuthoritative() || click.containerId() != Byte.toUnsignedInt(current.javaContainerId())
                || !click.planner().test(current, plan)) {
                this.clicks.clear();
                if (plan.missingStackId) {
                    this.requestInventorySnapshot();
                }
                updateClient = true;
                break;
            }
            if (!plan.actions.isEmpty()) {
                this.send(current, plan, false);
                return;
            }
        }

        if (this.closingContainer == current) {
            final InventoryClick.Plan returns = this.returnHeldItems(current);
            if (returns != null) {
                this.send(current, returns, true);
            } else {
                this.finishClose(current);
            }
        } else if (updateClient) {
            this.syncJavaInventory();
        }
    }

    private void send(final Container screen, final InventoryClick.Plan plan, final boolean beforeClose) {
        final PacketWrapper request = PacketWrapper.create(ServerboundBedrockPackets.ITEM_STACK_REQUEST, this.user);
        writeRequest(request, plan);
        this.nextRequestId = this.nextRequestId == Integer.MIN_VALUE + 1 ? -1 : this.nextRequestId - 2;
        this.pending = new PendingRequest(screen, plan, System.nanoTime() + TIMEOUT, beforeClose);
        request.sendToServer(BedrockProtocol.class);
    }

    static void writeRequest(final PacketWrapper wrapper, final InventoryClick.Plan plan) {
        wrapper.write(BedrockTypes.UNSIGNED_VAR_INT, 1); // request count
        wrapper.write(BedrockTypes.VAR_INT, plan.requestId);
        wrapper.write(BedrockTypes.UNSIGNED_VAR_INT, plan.actions.size());
        for (InventoryClick.Action action : plan.actions) {
            final int type = action.type().getValue();
            wrapper.write(BedrockTypes.UNSIGNED_VAR_INT, type >= 9 ? type - 2 : type); // The variant omits the two removed container actions.
            wrapper.write(Types.BYTE, (byte) type);
            action.payload().accept(wrapper);
        }
        wrapper.write(BedrockTypes.UNSIGNED_VAR_INT, 0); // strings to filter
        wrapper.write(BedrockTypes.INT_LE, -1); // filter origin
    }

    static void writeSlot(final PacketWrapper wrapper, final InventoryClick.SlotReference reference) {
        wrapper.write(BedrockTypes.FULL_CONTAINER_NAME, new FullContainerName(reference.name(), null));
        wrapper.write(Types.UNSIGNED_BYTE, (short) reference.networkIndex());
        wrapper.write(BedrockTypes.INT_LE, reference.stackId()); // The stack ID in a request slot is a fixed-width field.
    }

    static List<ResponseSlot> readResponseSlots(final PacketWrapper wrapper) {
        final List<ResponseSlot> slots = new ArrayList<>();
        if (wrapper.read(Types.BOOLEAN)) {
            final int containerCount = wrapper.read(BedrockTypes.UNSIGNED_VAR_INT);
            for (int i = 0; i < containerCount; i++) {
                final FullContainerName container = wrapper.read(BedrockTypes.FULL_CONTAINER_NAME);
                final int slotCount = wrapper.read(BedrockTypes.UNSIGNED_VAR_INT);
                for (int j = 0; j < slotCount; j++) {
                    final int slot = wrapper.read(Types.UNSIGNED_BYTE);
                    wrapper.read(Types.UNSIGNED_BYTE); // actual slot
                    final int amount = wrapper.read(Types.UNSIGNED_BYTE);
                    final Integer stackId = wrapper.read(Types.BOOLEAN) ? wrapper.read(BedrockTypes.VAR_INT) : null;
                    wrapper.read(BedrockTypes.STRING); // custom name
                    wrapper.read(BedrockTypes.OPTIONAL_STRING); // filtered custom name
                    wrapper.read(BedrockTypes.VAR_INT); // durability correction
                    slots.add(new ResponseSlot(container.name(), slot, amount, stackId));
                }
            }
        }
        return slots;
    }

    private boolean applyResponse(final List<ResponseSlot> slots) {
        final Map<InventoryClick.Slot, BedrockItem> confirmed = new LinkedHashMap<>();
        for (Map.Entry<InventoryClick.Slot, InventoryClick.Change> entry : this.pending.plan.changes.entrySet()) {
            final InventoryClick.Slot slot = entry.getKey();
            final InventoryClick.Change change = entry.getValue();
            final BedrockItem current = slot.item();
            final ResponseSlot response = slots.stream().filter(s -> s.matches(slot)).findFirst().orElse(null);
            if (response == null) {
                return false;
            }
            if (response.amount == InventoryClick.amount(current) && (current.isEmpty() || Objects.equals(current.netId(), response.stackId))) {
                continue; // An inventory update already supplied the confirmed stack.
            }
            if (!current.equals(change.before()) || (response.amount > 0 && (change.after().isEmpty() || response.stackId == null || response.stackId <= 0))) {
                return false;
            }
            final BedrockItem item = response.amount == 0 ? BedrockItem.empty() : change.after().copy();
            item.setAmount(response.amount);
            item.setNetId(response.stackId);
            confirmed.put(slot, item);
        }
        for (Map.Entry<InventoryClick.Slot, BedrockItem> entry : confirmed.entrySet()) {
            final InventoryClick.Slot slot = entry.getKey();
            slot.container().setItem(slot.index(), entry.getValue());
        }

        if (this.cursor.item().isEmpty()) {
            this.cursorSource = null;
        } else if (this.pending.plan.changes.containsKey(this.cursor)) {
            for (Map.Entry<InventoryClick.Slot, InventoryClick.Change> entry : this.pending.plan.changes.entrySet()) {
                final BedrockItem before = entry.getValue().before();
                if (entry.getKey().container() instanceof InventoryContainer && !before.isDifferent(this.cursor.item())) {
                    this.cursorSource = entry.getKey();
                    this.cursorSourceCapacity = before.amount();
                    break;
                }
            }
        }
        return true;
    }

    private InventoryClick.Plan returnHeldItems(final Container screen) {
        final InventoryClick.Plan plan = new InventoryClick.Plan(this.nextRequestId);
        if (screen instanceof InventoryStation station) {
            final ItemRewriter rewriter = this.user.get(ItemRewriter.class);
            final InventoryClick.Slot[] player = InventoryClick.playerSlots(this.inventory, false);
            final boolean returnedToSource = screen instanceof InventoryContainer && this.returnCursorToSource(plan);
            if (!returnedToSource && !plan.returnToInventory(this.cursor, player, rewriter, true)) {
                return null;
            }
            for (int i = 0; i < station.layout().inputs().size(); i++) {
                if (!plan.returnToInventory(InventoryClick.stationInput(station, i), player, rewriter, true)) {
                    return null;
                }
            }
            return plan.actions.isEmpty() ? null : plan;
        }
        final BedrockItem held = this.cursor.item();
        if (held.isEmpty()) {
            return null;
        }
        if (this.returnCursorToSource(plan)) {
            return plan;
        }
        for (int i = 0; i < this.inventory.getInventoryContainer().size(); i++) {
            final InventoryClick.Slot slot = InventoryClick.playerSlot(this.inventory, i);
            if (slot.item().isEmpty() && plan.transfer(this.cursor, slot, held.amount())) {
                return plan;
            }
        }
        return null;
    }

    private boolean returnCursorToSource(final InventoryClick.Plan plan) {
        final int held = InventoryClick.amount(this.cursor.item());
        return held > 0 && this.cursorSource != null && InventoryClick.amount(this.cursorSource.item()) + held <= this.cursorSourceCapacity
            && plan.transfer(this.cursor, this.cursorSource, held);
    }

    private void finishRequest(final boolean accepted, final boolean resync) {
        final PendingRequest request = this.pending;
        this.pending = null;
        if (!accepted) {
            this.clicks.clear();
        }
        if (resync) {
            this.requestInventorySnapshot();
        }
        if (request.beforeClose && this.closingContainer == request.screen) {
            this.finishClose(request.screen);
        } else if (this.inventory.getCurrentContainer() == null) {
            this.syncJavaInventory();
        } else {
            this.drainClicks(true);
        }
    }

    private void finishClose(final Container container) {
        this.closingContainer = null;
        this.inventory.markPendingClose(container);
        PacketFactory.sendBedrockContainerClose(this.user, container.containerId(), container.type());
        this.syncJavaInventory();
    }

    private void requestInventorySnapshot() {
        final long now = System.nanoTime();
        if (this.lastResync != 0 && now - this.lastResync < TimeUnit.SECONDS.toNanos(1)) {
            return;
        }
        this.lastResync = now;
        final PacketWrapper request = PacketWrapper.create(ServerboundBedrockPackets.INVENTORY_TRANSACTION, this.user);
        request.write(this.user.get(InventoryTransactionRewriter.class).getInventoryTransactionType(), new BedrockInventoryTransaction(
            0, List.of(), List.of(), ComplexInventoryTransaction_Type.InventoryMismatch, new InventoryTransactionData.MismatchTransactionData()
        ));
        request.sendToServer(BedrockProtocol.class);
    }

    private void syncJavaInventory() {
        PacketFactory.sendJavaContainerSetContent(this.user, this.inventory.getInventoryContainer());
        final Container current = this.inventory.getCurrentContainer();
        if (current instanceof MenuContainer menu && menu.isReady()) {
            PacketFactory.sendJavaContainerSetContent(this.user, menu);
        }
    }

    private record MenuAction(int containerId, BiPredicate<Container, InventoryClick.Plan> planner) {
    }

    record ResponseSlot(ContainerEnumName name, int slot, int amount, Integer stackId) {

        boolean matches(final InventoryClick.Slot address) {
            if (this.name == ContainerEnumName.OffhandContainer && address.name() == this.name) {
                return this.slot == 0 || this.slot == address.networkIndex();
            }
            return this.slot == address.networkIndex() && (this.name == address.name() || (this.name == ContainerEnumName.CombinedHotbarAndInventoryContainer
                && (address.name() == ContainerEnumName.InventoryContainer || address.name() == ContainerEnumName.HotbarContainer)));
        }

    }

    private record PendingRequest(Container screen, InventoryClick.Plan plan, long deadline, boolean beforeClose) {
    }

}
