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
package net.raphimc.viabedrock.protocol.rewriter;

import com.viaversion.nbt.tag.CompoundTag;
import com.viaversion.viaversion.api.connection.UserConnection;
import com.viaversion.viaversion.api.minecraft.Holder;
import com.viaversion.viaversion.api.minecraft.data.StructuredDataKey;
import com.viaversion.viaversion.api.minecraft.item.Item;
import com.viaversion.viaversion.api.minecraft.item.data.trim.ArmorTrim26_3;
import com.viaversion.viaversion.util.Key;
import net.raphimc.viabedrock.protocol.BedrockProtocol;
import net.raphimc.viabedrock.protocol.data.generated.java.RegistryKeys;
import net.raphimc.viabedrock.protocol.model.BedrockItem;
import net.raphimc.viabedrock.protocol.storage.GameSessionStorage;

import java.util.Set;

public final class ArmorTrimRewriter {

    private static final String TEMPLATE_SUFFIX = "_armor_trim_smithing_template";

    static void rewrite(final UserConnection user, final CompoundTag trim, final Item item) {
        final CompoundTag registries = getJavaRegistries(user);
        final int material = registryId(registries.getCompoundTag(RegistryKeys.TRIM_MATERIAL), trim.getString("Material", ""));
        final int pattern = registryId(registries.getCompoundTag(RegistryKeys.TRIM_PATTERN), trim.getString("Pattern", ""));
        if (material >= 0 && pattern >= 0) {
            item.dataContainer().set(StructuredDataKey.TRIM26_3, new ArmorTrim26_3(Holder.of(material), Holder.of(pattern)));
        }
    }

    public static BedrockItem trim(final ItemRewriter rewriter, final BedrockItem template, final BedrockItem base, final BedrockItem addition) {
        if (template.isEmpty() || base.isEmpty() || addition.isEmpty()) {
            return null;
        }
        final String templateId = rewriter.getItems().inverse().get(template.identifier());
        final String baseId = rewriter.getItems().inverse().get(base.identifier());
        final String additionId = rewriter.getItems().inverse().get(addition.identifier());
        if (templateId == null || !templateId.endsWith(TEMPLATE_SUFFIX) || baseId == null || additionId == null
            || !BedrockProtocol.MAPPINGS.getBedrockItemTags().getOrDefault(baseId, Set.of()).contains("minecraft:trimmable_armors")) {
            return null;
        }

        final String pattern = templateId.substring(0, templateId.length() - TEMPLATE_SUFFIX.length());
        final String material = switch (additionId) {
            case "minecraft:amethyst_shard" -> "minecraft:amethyst";
            case "minecraft:copper_ingot" -> "minecraft:copper";
            case "minecraft:gold_ingot" -> "minecraft:gold";
            case "minecraft:iron_ingot" -> "minecraft:iron";
            case "minecraft:lapis_lazuli" -> "minecraft:lapis";
            case "minecraft:netherite_ingot" -> "minecraft:netherite";
            case "minecraft:resin_brick" -> "minecraft:resin";
            case "minecraft:diamond", "minecraft:emerald", "minecraft:quartz", "minecraft:redstone" -> additionId;
            default -> null;
        };
        final CompoundTag registries = getJavaRegistries(rewriter.user());
        if (material == null || registryId(registries.getCompoundTag(RegistryKeys.TRIM_PATTERN), pattern) < 0
            || registryId(registries.getCompoundTag(RegistryKeys.TRIM_MATERIAL), material) < 0) {
            return null;
        }

        final CompoundTag previous = base.tag() != null ? base.tag().getCompoundTag("Trim") : null;
        if (previous != null && material.equals(Key.namespaced(previous.getString("Material", "")))
            && pattern.equals(Key.namespaced(previous.getString("Pattern", "")))) {
            return null;
        }

        final BedrockItem result = base.copy();
        result.setAmount(1);
        result.setNetId(null);
        if (result.tag() == null) {
            result.setTag(new CompoundTag());
        }
        final CompoundTag trim = new CompoundTag();
        trim.putString("Material", Key.stripMinecraftNamespace(material));
        trim.putString("Pattern", Key.stripMinecraftNamespace(pattern));
        result.tag().put("Trim", trim);
        return result;
    }

    private static CompoundTag getJavaRegistries(final UserConnection user) {
        final GameSessionStorage session = user.get(GameSessionStorage.class);
        return session != null && session.getBedrockVanillaVersion() != null ? session.getJavaRegistries() : BedrockProtocol.MAPPINGS.getJavaRegistries();
    }

    private static int registryId(final CompoundTag registry, final String identifier) {
        if (registry != null) {
            final String key = Key.namespaced(identifier);
            int id = 0;
            for (String candidate : registry.keySet()) {
                if (candidate.equals(key)) {
                    return id;
                }
                id++;
            }
        }
        return -1;
    }

    private ArmorTrimRewriter() {
    }

}
