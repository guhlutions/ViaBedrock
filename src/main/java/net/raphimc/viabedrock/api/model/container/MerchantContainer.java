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

import com.viaversion.nbt.tag.CompoundTag;
import com.viaversion.nbt.tag.ListTag;
import com.viaversion.viaversion.api.connection.UserConnection;
import com.viaversion.viaversion.api.minecraft.item.Item;
import com.viaversion.viaversion.api.protocol.packet.PacketWrapper;
import com.viaversion.viaversion.api.type.Types;
import com.viaversion.viaversion.api.type.types.version.VersionedTypes;
import com.viaversion.viaversion.libs.mcstructs.text.TextComponent;
import com.viaversion.viaversion.protocols.v26_2to26_3.packet.ClientboundPackets26_3;
import com.viaversion.viaversion.util.Key;
import net.raphimc.viabedrock.protocol.BedrockProtocol;
import net.raphimc.viabedrock.protocol.data.enums.bedrock.generated.ContainerEnumName;
import net.raphimc.viabedrock.protocol.data.enums.bedrock.generated.ContainerType;
import net.raphimc.viabedrock.protocol.model.BedrockItem;
import net.raphimc.viabedrock.protocol.rewriter.ItemRewriter;

import java.util.ArrayList;
import java.util.List;

public final class MerchantContainer extends StationContainer {

    private static final Layout LAYOUT = new Layout(4, 0, 2, List.of(ContainerEnumName.Trade2Ingredient1Container, ContainerEnumName.Trade2Ingredient2Container));

    private final long merchantId;
    private List<Offer> offers = List.of();
    private int selected = -1;
    private int level;
    private int experience;
    private boolean leveled;

    public MerchantContainer(final UserConnection user, final byte containerId, final TextComponent title, final long merchantId) {
        super(user, containerId, ContainerType.TRADE, title, null, LAYOUT);
        this.merchantId = merchantId;
    }

    public long merchantId() {
        return this.merchantId;
    }

    public void updateOffers(final CompoundTag data, final int tier, final boolean canRestock) {
        final ItemRewriter rewriter = this.user.get(ItemRewriter.class);
        final Offer previouslySelected = this.offer(this.selected);
        final List<Offer> updated = new ArrayList<>();
        final ListTag<CompoundTag> recipes = data.getListTag("Recipes", CompoundTag.class);
        if (recipes != null) {
            for (CompoundTag recipe : recipes) {
                if (recipe.getInt("tier") > tier) {
                    continue;
                }
                final int networkId = recipe.getInt("netId");
                final BedrockItem first = readItem(recipe.getCompoundTag("buyA"), rewriter);
                final boolean hasSecond = recipe.getInt("buyCountB") > 0;
                final BedrockItem second = hasSecond ? readItem(recipe.getCompoundTag("buyB"), rewriter) : BedrockItem.empty();
                final BedrockItem output = readItem(recipe.getCompoundTag("sell"), rewriter);
                if (networkId == 0 || first.isEmpty() || hasSecond && second.isEmpty() || output.isEmpty()
                    || rewriter.javaItem(first).isEmpty() || hasSecond && rewriter.javaItem(second).isEmpty() || rewriter.javaItem(output).isEmpty()) {
                    continue;
                }
                final int base = recipe.getInt("buyCountA");
                updated.add(new Offer(networkId, first, second, output, base > 0 ? base : first.amount(),
                    recipe.getInt("uses"), recipe.getInt("maxUses"), recipe.getInt("traderExp"), recipe.getInt("demand"), recipe.getFloat("priceMultiplierA")));
            }
        }
        this.selected = -1;
        if (previouslySelected != null) {
            for (int i = 0; i < updated.size(); i++) {
                if (previouslySelected.networkId() == updated.get(i).networkId()) {
                    this.selected = i;
                    break;
                }
            }
        }
        this.offers = updated;
        this.level = 1 + Math.max(0, Math.min(tier, 4));
        this.leveled = canRestock;
        this.experience = switch (this.level) {
            case 2 -> 10;
            case 3 -> 70;
            case 4 -> 150;
            case 5 -> 250;
            default -> 0;
        };
    }

    public void writeOffers(final PacketWrapper wrapper) {
        final ItemRewriter rewriter = this.user.get(ItemRewriter.class);
        wrapper.write(Types.VAR_INT, Byte.toUnsignedInt(this.javaContainerId()));
        wrapper.write(Types.VAR_INT, this.offers.size());
        for (Offer offer : this.offers) {
            writeCost(wrapper, rewriter.javaItem(offer.first()), offer.basePrice());
            wrapper.write(VersionedTypes.V26_3.item, rewriter.javaItem(offer.output()));
            wrapper.write(Types.BOOLEAN, !offer.second().isEmpty());
            if (!offer.second().isEmpty()) {
                writeCost(wrapper, rewriter.javaItem(offer.second()), offer.second().amount());
            }
            wrapper.write(Types.BOOLEAN, offer.soldOut());
            wrapper.write(Types.INT, offer.uses());
            wrapper.write(Types.INT, offer.maxUses());
            wrapper.write(Types.INT, offer.experience());
            final int demandIncrease = Math.max(0, (int) Math.floor((float) (offer.basePrice() * offer.demand()) * offer.multiplier()));
            wrapper.write(Types.INT, offer.first().amount() - offer.basePrice() - demandIncrease);
            wrapper.write(Types.FLOAT, offer.multiplier());
            wrapper.write(Types.INT, offer.demand());
        }
        wrapper.write(Types.VAR_INT, this.level);
        wrapper.write(Types.VAR_INT, this.experience);
        wrapper.write(Types.BOOLEAN, this.leveled);
        wrapper.write(Types.BOOLEAN, this.leveled);
    }

    public Offer offer(final int index) {
        return index >= 0 && index < this.offers.size() ? this.offers.get(index) : null;
    }

    public void select(final int index) {
        this.selected = index;
    }

    public Runnable onTradeAccepted(final int networkId) {
        final List<Offer> before = this.offers;
        return () -> {
            if (this.offers != before) {
                return; // UPDATE_TRADE already refreshed the offers.
            }
            for (int i = 0; i < before.size(); i++) {
                final Offer offer = before.get(i);
                if (offer.networkId() == networkId) {
                    before.set(i, new Offer(networkId, offer.first(), offer.second(), offer.output(), offer.basePrice(),
                        offer.uses() + 1, offer.maxUses(), offer.experience(), offer.demand(), offer.multiplier()));
                    this.experience += offer.experience();
                    final PacketWrapper update = PacketWrapper.create(ClientboundPackets26_3.MERCHANT_OFFERS, this.user);
                    this.writeOffers(update);
                    update.send(BedrockProtocol.class);
                    return;
                }
            }
        };
    }

    @Override
    public Result result(final BedrockItem[] inputs) {
        final Offer selectedOffer = this.offer(this.selected);
        if (selectedOffer != null && !inputs[0].isEmpty()) {
            return selectedOffer.result(inputs);
        }
        for (Offer offer : this.offers) {
            final Result result = offer.result(inputs);
            if (result != null) {
                return result;
            }
        }
        return null;
    }

    private static void writeCost(final PacketWrapper wrapper, final Item item, final int count) {
        wrapper.write(Types.VAR_INT, item.identifier());
        wrapper.write(Types.VAR_INT, count);
        wrapper.write(Types.VAR_INT, 0); // Component predicates. Bedrock validates the actual input stack.
    }

    private static BedrockItem readItem(final CompoundTag tag, final ItemRewriter rewriter) {
        if (tag == null || tag.getString("Name", "").isEmpty()) {
            return BedrockItem.empty();
        }
        final Integer id = rewriter.getItems().get(Key.namespaced(tag.getString("Name")));
        final int count = tag.getInt("Count");
        if (id == null || id == 0 || count <= 0 || count > 255) {
            return BedrockItem.empty();
        }
        final BedrockItem item = new BedrockItem(id, tag.getShort("Damage"), (byte) count, tag.getCompoundTag("tag"));
        rewriter.setDefaultBlockState(item);
        return item;
    }

    public record Offer(int networkId, BedrockItem first, BedrockItem second, BedrockItem output, int basePrice,
                        int uses, int maxUses, int experience, int demand, float multiplier) {

        public boolean soldOut() {
            return this.uses >= this.maxUses;
        }

        public boolean accepts(final int input, final BedrockItem item) {
            final BedrockItem cost = input == 0 ? this.first : this.second;
            if (cost.isEmpty()) {
                return item.isEmpty();
            }
            return !item.isEmpty() && cost.identifier() == item.identifier()
                && (cost.data() == Short.MAX_VALUE || cost.data() == item.data())
                && (cost.tag() == null || cost.tag().isEmpty() || cost.tag().equals(item.tag()));
        }

        public int price(final int input) {
            return input == 0 ? this.first.amount() : this.second.amount();
        }

        Result result(final BedrockItem[] inputs) {
            if (this.soldOut() || !this.accepts(0, inputs[0]) || !this.accepts(1, inputs[1])
                || inputs[0].amount() < this.first.amount() || inputs[1].amount() < this.second.amount()) {
                return null;
            }
            return new Result(this.networkId, new int[]{this.first.amount(), this.second.amount()}, List.of(this.output), false);
        }

    }

}
