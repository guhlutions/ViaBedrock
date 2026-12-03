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
package net.raphimc.viabedrock.test;

import com.viaversion.nbt.tag.CompoundTag;
import com.viaversion.nbt.tag.ListTag;
import com.viaversion.viaversion.api.connection.StorableObject;
import com.viaversion.viaversion.api.minecraft.BlockPosition;
import com.viaversion.viaversion.api.minecraft.Vector3d;
import com.viaversion.viaversion.api.minecraft.data.StructuredDataKey;
import com.viaversion.viaversion.api.minecraft.entities.EntityTypes26_3;
import com.viaversion.viaversion.api.minecraft.entitydata.EntityData;
import com.viaversion.viaversion.api.minecraft.item.HashedStructuredItem;
import com.viaversion.viaversion.api.minecraft.item.Item;
import com.viaversion.viaversion.api.protocol.packet.Direction;
import com.viaversion.viaversion.api.protocol.packet.PacketType;
import com.viaversion.viaversion.api.protocol.packet.State;
import com.viaversion.viaversion.api.type.Types;
import com.viaversion.viaversion.api.type.types.version.VersionedTypes;
import com.viaversion.viaversion.connection.UserConnectionImpl;
import com.viaversion.viaversion.exception.CancelException;
import com.viaversion.viaversion.protocol.ProtocolPipelineImpl;
import com.viaversion.viaversion.protocol.packet.PacketWrapperImpl;
import com.viaversion.viaversion.protocols.v1_21_7to1_21_9.packet.ServerboundConfigurationPackets1_21_9;
import com.viaversion.viaversion.protocols.v26_2to26_3.packet.ClientboundPackets26_3;
import com.viaversion.viaversion.protocols.v26_2to26_3.packet.ServerboundPackets26_3;
import com.vdurmont.semver4j.Semver;
import io.netty.buffer.ByteBuf;
import io.netty.buffer.ByteBufUtil;
import io.netty.buffer.Unpooled;
import io.netty.channel.embedded.EmbeddedChannel;
import net.raphimc.viabedrock.api.BedrockProtocolVersion;
import net.raphimc.viabedrock.api.model.BlockState;
import net.raphimc.viabedrock.api.model.entity.ClientPlayerEntity;
import net.raphimc.viabedrock.api.model.entity.Entity;
import net.raphimc.viabedrock.protocol.BedrockProtocol;
import net.raphimc.viabedrock.protocol.ClientboundBedrockPackets;
import net.raphimc.viabedrock.protocol.ServerboundBedrockPackets;
import net.raphimc.viabedrock.protocol.data.ProtocolConstants;
import net.raphimc.viabedrock.protocol.data.enums.Dimension;
import net.raphimc.viabedrock.protocol.data.enums.bedrock.ActorDataIds;
import net.raphimc.viabedrock.protocol.data.enums.bedrock.CommandRegistry_HardNonTerminal;
import net.raphimc.viabedrock.protocol.data.enums.bedrock.LevelEvent;
import net.raphimc.viabedrock.protocol.data.enums.bedrock.generated.Difficulty;
import net.raphimc.viabedrock.protocol.data.enums.bedrock.generated.ContainerEnumName;
import net.raphimc.viabedrock.protocol.data.enums.bedrock.generated.ContainerID;
import net.raphimc.viabedrock.protocol.data.enums.bedrock.generated.ContainerType;
import net.raphimc.viabedrock.protocol.data.enums.bedrock.generated.GameType;
import net.raphimc.viabedrock.protocol.data.enums.bedrock.generated.GeneratorType;
import net.raphimc.viabedrock.protocol.data.enums.bedrock.generated.InventorySourceFlags;
import net.raphimc.viabedrock.protocol.data.enums.bedrock.generated.InventorySourceType;
import net.raphimc.viabedrock.protocol.data.enums.bedrock.generated.ItemStackNetResult;
import net.raphimc.viabedrock.protocol.data.enums.bedrock.generated.ItemVersion;
import net.raphimc.viabedrock.protocol.data.enums.bedrock.generated.SharedTypes_Legacy_ArmorSlot;
import net.raphimc.viabedrock.protocol.data.enums.bedrock.generated.UnlockedRecipesPacketPayload_PacketType;
import net.raphimc.viabedrock.protocol.data.enums.java.generated.ContainerInput;
import net.raphimc.viabedrock.protocol.data.enums.java.generated.EquipmentSlot;
import net.raphimc.viabedrock.protocol.data.generated.java.EntityDataFields;
import net.raphimc.viabedrock.protocol.model.BedrockItem;
import net.raphimc.viabedrock.protocol.model.BlockProperties;
import net.raphimc.viabedrock.protocol.model.CommandData;
import net.raphimc.viabedrock.protocol.model.FullContainerName;
import net.raphimc.viabedrock.protocol.model.GameRule;
import net.raphimc.viabedrock.protocol.model.ItemEntry;
import net.raphimc.viabedrock.protocol.model.PlayerAbilities;
import net.raphimc.viabedrock.protocol.model.Position3f;
import net.raphimc.viabedrock.protocol.model.inventory.InventorySource;
import net.raphimc.viabedrock.protocol.rewriter.BlockStateRewriter;
import net.raphimc.viabedrock.protocol.rewriter.ItemRewriter;
import net.raphimc.viabedrock.protocol.storage.ChunkTracker;
import net.raphimc.viabedrock.protocol.storage.CommandsStorage;
import net.raphimc.viabedrock.protocol.storage.EntityTracker;
import net.raphimc.viabedrock.protocol.storage.GameRulesStorage;
import net.raphimc.viabedrock.protocol.storage.GameSessionStorage;
import net.raphimc.viabedrock.protocol.storage.InventoryTracker;
import net.raphimc.viabedrock.protocol.storage.PlayerListStorage;
import net.raphimc.viabedrock.protocol.storage.ResourcePackStorage;
import net.raphimc.viabedrock.protocol.types.BedrockTypes;
import net.raphimc.viabedrock.protocol.types.InventoryTypes;
import net.raphimc.viabedrock.protocol.types.entitydata.EntityDataTypesBedrock;
import net.raphimc.viabedrock.tool.ToolPlatform;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

public final class InventoryStackRequestsTest extends UserConnectionImpl implements AutoCloseable {

    private static final int BEDROCK_DIAMOND = 300;
    private static final int BEDROCK_EMERALD = 301;
    private static final int BEDROCK_WOLF_ARMOR = 302;
    private static final int BEDROCK_DIAMOND_HELMET = 303;
    private static final int BEDROCK_PLANKS = -900;
    private static final int BEDROCK_SPRUCE_PLANKS = -901;
    private static final int BEDROCK_CRAFTING_TABLE = 58;
    private static final int BEDROCK_STICK = 280;
    private static final int BEDROCK_WOODEN_PICKAXE = 270;
    private static final int BEDROCK_OAK_DOOR = 362;
    private static final int BEDROCK_BUCKET = 325;
    private static final BlockPosition TARGET = new BlockPosition(0, 64, 0);
    private final Deque<SentPacket> sent = new ArrayDeque<>();
    private final Deque<SentPacket> sentToJava = new ArrayDeque<>();
    private final BedrockProtocol protocol;
    private final InventoryTracker inventory;
    private ChunkTracker chunks;
    private int corrections;

    public static void main(final String[] args) throws Exception {
        ToolPlatform.init();
        try {
            BedrockProtocol.MAPPINGS.load();
            final BedrockProtocol protocol = new BedrockProtocol();
            protocol.setClientVersion(ProtocolConstants.JAVA_VERSION);
            protocol.setServerVersion(BedrockProtocolVersion.BEDROCK_LATEST);
            protocol.initialize();
            try (InventoryStackRequestsTest test = new InventoryStackRequestsTest(protocol)) {
                test.bodyArmor();
            }
            try (InventoryStackRequestsTest test = new InventoryStackRequestsTest(protocol)) {
                test.fallingBlocks();
            }
            try (InventoryStackRequestsTest test = new InventoryStackRequestsTest(protocol)) {
                test.farmAnimalMetadata();
            }
            try (InventoryStackRequestsTest test = new InventoryStackRequestsTest(protocol)) {
                test.earlyLoginPackets();
            }
            try (InventoryStackRequestsTest test = new InventoryStackRequestsTest(protocol)) {
                test.queuedMove();
            }
            try (InventoryStackRequestsTest test = new InventoryStackRequestsTest(protocol)) {
                test.splitRejectAndClose();
            }
            try (InventoryStackRequestsTest test = new InventoryStackRequestsTest(protocol)) {
                test.shiftMoveAndSwap();
            }
            try (InventoryStackRequestsTest test = new InventoryStackRequestsTest(protocol)) {
                test.concurrentServerUpdate();
            }
            try (InventoryStackRequestsTest test = new InventoryStackRequestsTest(protocol)) {
                test.chestSizes();
            }
            try (InventoryStackRequestsTest test = new InventoryStackRequestsTest(protocol)) {
                test.inventoryCrafting();
            }
            try (InventoryStackRequestsTest test = new InventoryStackRequestsTest(protocol)) {
                test.workbenchCrafting();
            }
            try (InventoryStackRequestsTest test = new InventoryStackRequestsTest(protocol)) {
                test.craftOakDoors();
            }
            try (InventoryStackRequestsTest test = new InventoryStackRequestsTest(protocol)) {
                test.inventoryRecipeBook();
            }
            try (InventoryStackRequestsTest test = new InventoryStackRequestsTest(protocol)) {
                test.workbenchRecipeBook();
            }
            try (InventoryStackRequestsTest test = new InventoryStackRequestsTest(protocol)) {
                test.craftingTabsAndCountedIngredients();
            }
            try (InventoryStackRequestsTest test = new InventoryStackRequestsTest(protocol)) {
                test.mapCloningRecipe();
            }
            try (InventoryStackRequestsTest test = new InventoryStackRequestsTest(protocol)) {
                test.workbench();
            }
            for (ContainerType type : List.of(ContainerType.FURNACE, ContainerType.BLAST_FURNACE, ContainerType.SMOKER)) {
                try (InventoryStackRequestsTest test = new InventoryStackRequestsTest(protocol)) {
                    test.furnaceRecipeBook(type);
                }
            }
            try (InventoryStackRequestsTest test = new InventoryStackRequestsTest(protocol)) {
                test.stonecutterRecipes();
            }
            try (InventoryStackRequestsTest test = new InventoryStackRequestsTest(protocol)) {
                test.smithingRecipes();
            }
            try (InventoryStackRequestsTest test = new InventoryStackRequestsTest(protocol)) {
                test.merchant();
            }
            System.out.println("Armor, falling block, login, inventory request, chest, crafting, recipe book, workbench and merchant tests passed");
        } finally {
            ToolPlatform.shutdown();
        }
    }

    private InventoryStackRequestsTest(final BedrockProtocol protocol) {
        super(new EmbeddedChannel(), true);
        this.protocol = protocol;
        this.getProtocolInfo().setProtocolVersion(ProtocolConstants.JAVA_VERSION);
        this.getProtocolInfo().setServerProtocolVersion(BedrockProtocolVersion.BEDROCK_LATEST);
        this.getProtocolInfo().setState(State.PLAY);
        new ProtocolPipelineImpl(this).add(protocol);
        this.inventory = this.get(InventoryTracker.class);
        this.get(GameSessionStorage.class).setInventoryServerAuthoritative(true);
        final EntityTracker entities = new EntityTracker(this);
        this.put(entities);
        final ClientPlayerEntity player = new ClientPlayerEntity(this, 1L, UUID.randomUUID(), new PlayerAbilities(1L, (byte) 1, (byte) 0));
        player.setPosition(new Position3f(0.5F, 65.5F, 1.5F));
        player.setGameType(GameType.Survival);
        entities.addEntity(player, false);
        this.put(new ItemRewriter(this, new ItemEntry[]{
            new ItemEntry("minecraft:diamond", BEDROCK_DIAMOND, false, ItemVersion.None, null),
            new ItemEntry("minecraft:emerald", BEDROCK_EMERALD, false, ItemVersion.None, null)
        }));
    }

    private void prepareMenus(final String block) {
        this.put(new ResourcePackStorage(List.of()));
        this.get(GameSessionStorage.class).setBedrockVanillaVersion(new Semver("1.26.60"));
        this.get(GameSessionStorage.class).setLevelGameType(GameType.Survival);
        final BlockStateRewriter blocks = new BlockStateRewriter(new BlockProperties[0], true);
        this.put(blocks);
        final int blockState = blocks.validBlockStates(block).firstInt();
        this.chunks = new ChunkTracker(this, Dimension.OVERWORLD) {
            @Override
            public int getBlockState(final BlockPosition position) {
                return blockState;
            }
        };
        this.put(new ItemRewriter(this, menuItems()));
    }

    private static ItemEntry[] menuItems() {
        return new ItemEntry[]{
            itemEntry("diamond", BEDROCK_DIAMOND), itemEntry("emerald", BEDROCK_EMERALD), itemEntry("oak_planks", BEDROCK_PLANKS),
            itemEntry("spruce_planks", BEDROCK_SPRUCE_PLANKS),
            itemEntry("wool", 792), itemEntry("log", 794), itemEntry("red_wool", -556), itemEntry("spruce_log", -569),
            itemEntry("filled_map", 423), itemEntry("empty_map", 526),
            itemEntry("stick", BEDROCK_STICK), itemEntry("bucket", BEDROCK_BUCKET), itemEntry("crafting_table", BEDROCK_CRAFTING_TABLE),
            itemEntry("wooden_pickaxe", BEDROCK_WOODEN_PICKAXE), itemEntry("wooden_door", BEDROCK_OAK_DOOR)
        };
    }

    private static ItemEntry itemEntry(final String name, final int id) {
        return new ItemEntry("minecraft:" + name, id, false, ItemVersion.None, null);
    }

    @Override
    public <T extends StorableObject> T get(final Class<T> type) {
        return type == ChunkTracker.class && this.chunks != null ? type.cast(this.chunks) : super.get(type);
    }

    private void bodyArmor() throws Exception {
        final int containerId = ContainerID.CONTAINER_ID_ARMOR.getValue();
        final int slot = SharedTypes_Legacy_ArmorSlot.Body.getValue();
        this.receiveInventorySlot(containerId, slot, 0, 0, 0);
        check(this.inventory.getArmorContainer().size() == 5 && this.sentToJava.isEmpty(), "An empty body slot must be accepted without updating the Java inventory");

        this.put(new ItemRewriter(this, new ItemEntry[]{
            itemEntry("diamond", BEDROCK_DIAMOND), itemEntry("wolf_armor", BEDROCK_WOLF_ARMOR), itemEntry("diamond_helmet", BEDROCK_DIAMOND_HELMET)
        }));
        this.setItem(9, BEDROCK_DIAMOND, 3, 10);
        this.receiveInventorySlot(containerId, 0, BEDROCK_DIAMOND_HELMET, 1, 21);
        this.expectInventorySlot(5, 1);
        this.receiveInventorySlot(containerId, slot, BEDROCK_WOLF_ARMOR, 1, 20);
        final int wolfArmor = hashed("minecraft:wolf_armor", 1).identifier();
        check(this.expectBodyEquipment().identifier() == wolfArmor && this.inventory.getArmorContainer().getItem(slot).netId() == 20,
            "The body slot was not stored and translated as equipment");
        check(this.sentToJava.isEmpty(), "The body slot also sent a Java inventory update");

        final ByteBuf damage = Unpooled.buffer().writeByte(1);
        BedrockTypes.VAR_INT.write(damage, slot);
        damage.writeShortLE(5);
        this.receive(Direction.CLIENTBOUND, ClientboundBedrockPackets.PLAYER_ARMOR_DAMAGE, damage);
        check(Integer.valueOf(5).equals(this.expectBodyEquipment().dataContainer().get(StructuredDataKey.DAMAGE)), "Damage to body armor was lost");

        this.receiveArmorContents(containerId, 4);
        this.checkArmorLayout();
        check(this.inventory.getArmorContainer().getItem(slot).netId() == 20, "A four-slot snapshot removed body armor");
        this.receiveArmorContents(containerId, 5);
        check(this.expectBodyEquipment().isEmpty(), "A five-slot snapshot failed to clear body armor");
        this.checkArmorLayout();

        final ByteBuf transaction = Unpooled.buffer().writeByte(0).writeBoolean(false).writeByte(0).writeByte(1);
        InventoryTypes.INVENTORY_SOURCE.write(transaction, new InventorySource(InventorySourceType.Container_Inventory, containerId, InventorySourceFlags.No_Flag));
        transaction.writeByte(slot);
        writeSlotItem(transaction, 0, 0, 0, 0);
        writeSlotItem(transaction, BEDROCK_WOLF_ARMOR, 1, 22, 0);
        this.receive(Direction.CLIENTBOUND, ClientboundBedrockPackets.INVENTORY_TRANSACTION, transaction);
        check(this.expectBodyEquipment().identifier() == wolfArmor, "The inventory transaction failed to equip body armor");
        this.inventory.getArmorContainer().clearItems();
        check(this.expectBodyEquipment().isEmpty() && this.sentToJava.isEmpty(), "Clearing armor left body equipment on the client");
    }

    private Item expectBodyEquipment() {
        final ByteBuf packet = this.expectJava(ClientboundPackets26_3.SET_EQUIPMENT);
        try {
            check(Types.VAR_INT.read(packet) == this.get(EntityTracker.class).getClientPlayer().javaId()
                && packet.readUnsignedByte() == EquipmentSlot.BODY.ordinal(), "Incorrect Java body equipment address");
            return VersionedTypes.V26_3.item.read(packet);
        } finally {
            packet.release();
        }
    }

    private void receiveArmorContents(final int container, final int size) throws Exception {
        final ByteBuf packet = Unpooled.buffer();
        BedrockTypes.UNSIGNED_VAR_INT.write(packet, container);
        BedrockTypes.UNSIGNED_VAR_INT.write(packet, size);
        writeSlotItem(packet, BEDROCK_DIAMOND_HELMET, 1, 21, 0);
        for (int i = 1; i < size; i++) {
            writeSlotItem(packet, 0, 0, 0, 0);
        }
        BedrockTypes.FULL_CONTAINER_NAME.write(packet, new FullContainerName(ContainerEnumName.ArmorContainer, null));
        writeSlotItem(packet, 0, 0, 0, 0);
        this.receive(Direction.CLIENTBOUND, ClientboundBedrockPackets.INVENTORY_CONTENT, packet);
    }

    private void checkArmorLayout() {
        final Item[] inventory = this.expectContent(0);
        check(inventory.length == 46 && inventory[5].identifier() == hashed("minecraft:diamond_helmet", 1).identifier()
            && inventory[9].identifier() == diamond(3).identifier() && inventory[9].amount() == 3, "The body slot changed the Java inventory layout");
    }

    private void fallingBlocks() throws Exception {
        this.put(new BlockStateRewriter(new BlockProperties[0], true));
        final int snowState = BedrockProtocol.MAPPINGS.getJavaBlockStates().get(BlockState.fromString("minecraft:snow[layers=4]"));
        this.checkFallingBlockSpawn(2, -533875639, snowState);
        this.checkFallingBlockSpawn(3, -1, ProtocolConstants.JAVA_AIR_ID);
        this.checkFallingBlockSpawn(4, null, ProtocolConstants.JAVA_AIR_ID);

        final BlockStateRewriter palette = new BlockStateRewriter(new BlockProperties[0], false);
        this.put(palette);
        final int gravelState = BedrockProtocol.MAPPINGS.getJavaBlockStates().get(BlockState.fromString("minecraft:gravel"));
        this.checkFallingBlockSpawn(5, palette.validBlockStates("minecraft:gravel").firstInt(), gravelState);
    }

    private void checkFallingBlockSpawn(final long id, final Integer bedrockState, final int expectedJavaState) throws Exception {
        final ByteBuf packet = Unpooled.buffer();
        BedrockTypes.VAR_LONG.write(packet, id);
        BedrockTypes.UNSIGNED_VAR_LONG.write(packet, id);
        BedrockTypes.STRING.write(packet, "minecraft:falling_block");
        BedrockTypes.POSITION_3F.write(packet, new Position3f(0.5F, 65, 0.5F));
        BedrockTypes.POSITION_3F.write(packet, Position3f.ZERO); // Motion.
        BedrockTypes.POSITION_3F.write(packet, Position3f.ZERO); // Rotation.
        packet.writeFloatLE(0).writeByte(0); // Body rotation and empty attributes.
        final EntityData[] metadata = bedrockState != null
            ? new EntityData[]{new EntityData(ActorDataIds.VARIANT.getValue(), EntityDataTypesBedrock.INT, bedrockState)} : new EntityData[0];
        BedrockTypes.ENTITY_DATA_ARRAY.write(packet, metadata);
        packet.writeZero(4); // Empty entity properties and links, no passenger of blocks.
        this.receive(Direction.CLIENTBOUND, ClientboundBedrockPackets.ADD_ENTITY, packet);

        final ByteBuf spawn = this.expectJava(ClientboundPackets26_3.ADD_ENTITY);
        try {
            Types.VAR_INT.read(spawn); // Java entity ID.
            Types.UUID.read(spawn);
            check(Types.VAR_INT.read(spawn) == EntityTypes26_3.FALLING_BLOCK.getId(), "Incorrect falling block entity type");
            spawn.skipBytes(24); // Position.
            Types.LOW_PRECISION_VECTOR.read(spawn);
            spawn.skipBytes(3); // Rotation.
            final int javaState = Types.VAR_INT.read(spawn);
            check(javaState == expectedJavaState, "Incorrect falling block state " + javaState + " for Bedrock variant " + bedrockState);
        } finally {
            spawn.release();
        }
        this.expectJava(ClientboundPackets26_3.SET_ENTITY_DATA).release();
    }

    private void farmAnimalMetadata() {
        final Entity goat = new Entity(this, 2, 2, "minecraft:goat", 2, UUID.randomUUID(), EntityTypes26_3.GOAT);
        final int screaming = goat.getJavaEntityDataIndex(EntityDataFields.IS_SCREAMING_GOAT);
        final List<EntityData> javaData = new ArrayList<>();
        goat.updateEntityData(new EntityData[]{
            new EntityData(ActorDataIds.VARIANT.getValue(), EntityDataTypesBedrock.INT, 1),
            new EntityData(ActorDataIds.TARGET.getValue(), EntityDataTypesBedrock.LONG, -81_604_378_621L)
        }, javaData);
        check(javaData.size() == 1 && javaData.get(0).id() == screaming
            && javaData.get(0).dataType() == VersionedTypes.V26_3.entityDataTypes().booleanType
            && Boolean.TRUE.equals(javaData.get(0).value()), "The Bedrock screamer did not become a screaming goat in Java");

        javaData.clear();
        goat.updateEntityData(new EntityData[]{new EntityData(ActorDataIds.VARIANT.getValue(), EntityDataTypesBedrock.INT, 0)}, javaData);
        check(javaData.size() == 1 && javaData.get(0).id() == screaming
            && Boolean.FALSE.equals(javaData.get(0).value()), "The normal goat variant did not clear the screaming state");

        javaData.clear();
        final Entity pig = new Entity(this, 3, 3, "minecraft:pig", 3, UUID.randomUUID(), EntityTypes26_3.PIG);
        pig.updateEntityData(new EntityData[]{new EntityData(ActorDataIds.TARGET.getValue(), EntityDataTypesBedrock.LONG, -4_294_967_295L)}, javaData);
        check(javaData.isEmpty(), "The Bedrock pig target created Java entity data");
    }

    private void earlyLoginPackets() throws Exception {
        this.getProtocolInfo().setState(State.CONFIGURATION);
        this.getProtocolInfo().setUuid(UUID.randomUUID());
        this.getProtocolInfo().setUsername("LoginTest");
        this.put(new ResourcePackStorage(List.of()));
        this.remove(ItemRewriter.class);
        this.remove(EntityTracker.class);

        final UUID listEntry = UUID.randomUUID();
        final PlayerListStorage playerList = this.get(PlayerListStorage.class);
        playerList.addPlayer(listEntry, 7L, "OtherPlayer");
        final ByteBuf playerListPacket = Unpooled.buffer().writeByte(1).writeByte(0).writeByte(1);
        BedrockTypes.UUID.write(playerListPacket, listEntry);
        this.receive(Direction.CLIENTBOUND, ClientboundBedrockPackets.PLAYER_LIST, playerListPacket);
        final ByteBuf event = Unpooled.buffer();
        BedrockTypes.VAR_INT.write(event, LevelEvent.ParticlesBlockExplosion.getValue());
        final CompoundTag particles = new CompoundTag();
        particles.putInt("size", 1);
        BedrockTypes.COMPOUND_TAG_VALUE.write(event, particles);
        this.receive(Direction.CLIENTBOUND, ClientboundBedrockPackets.LEVEL_EVENT_GENERIC, event);
        for (ClientboundBedrockPackets ignored : List.of(ClientboundBedrockPackets.SYNC_WORLD_CLOCKS,
            ClientboundBedrockPackets.JIGSAW_STRUCTURE_DATA, ClientboundBedrockPackets.VOXEL_SHAPES)) {
            this.receive(Direction.CLIENTBOUND, ignored, Unpooled.buffer().writeByte(0));
        }

        this.receiveInventorySlot(ContainerID.CONTAINER_ID_ARMOR.getValue(), SharedTypes_Legacy_ArmorSlot.Body.getValue(), 0, 0, 0);
        this.receiveInventorySlot(ContainerID.CONTAINER_ID_INVENTORY.getValue(), 9, BEDROCK_DIAMOND, 2, 61);
        // Normal transaction, one action from the player inventory, slot 9.
        final ByteBuf transaction = Unpooled.buffer().writeByte(0).writeBoolean(false).writeByte(0).writeByte(1);
        InventoryTypes.INVENTORY_SOURCE.write(transaction, new InventorySource(InventorySourceType.Container_Inventory, ContainerID.CONTAINER_ID_INVENTORY.getValue(), InventorySourceFlags.No_Flag));
        transaction.writeByte(9);
        writeSlotItem(transaction, BEDROCK_DIAMOND, 2, 61, 0);
        writeSlotItem(transaction, BEDROCK_DIAMOND, 3, 62, 0);
        this.receive(Direction.CLIENTBOUND, ClientboundBedrockPackets.INVENTORY_TRANSACTION, transaction);
        this.unlockRecipes(UnlockedRecipesPacketPayload_PacketType.InitiallyUnlockedRecipes, "sticks", "legacy_block_recipe");
        this.sendRecipes();
        this.sendLegacyBlockRecipe();
        check(this.sentToJava.isEmpty() && playerList.containsPlayer(listEntry), "Play packets were processed during configuration");
        check(this.inventory.getInventoryContainer().getItem(9).isEmpty(), "Inventory changed before START_GAME");

        this.receive(Direction.CLIENTBOUND, ClientboundBedrockPackets.START_GAME, startGame());
        check(this.getProtocolInfo().getServerState() == State.PLAY, "START_GAME did not enter the world");
        check(!playerList.containsPlayer(listEntry), "The early Bedrock player list was discarded");
        check(this.sentToJava.stream().anyMatch(packet -> packet.id == ClientboundPackets26_3.LEVEL_PARTICLES.getId()), "The early world event was discarded");
        check(this.inventory.getInventoryContainer().getItem(9).isEmpty(), "Inventory changed before ITEM_REGISTRY");
        this.sentToJava.clear();

        this.receiveInventorySlot(ContainerID.CONTAINER_ID_INVENTORY.getValue(), 9, BEDROCK_DIAMOND, 4, 63);
        check(this.sentToJava.isEmpty(), "An item update overtook the packets waiting for ITEM_REGISTRY");
        final ByteBuf registry = Unpooled.buffer();
        BedrockTypes.ITEM_ENTRY_ARRAY.write(registry, menuItems());
        this.receive(Direction.CLIENTBOUND, ClientboundBedrockPackets.ITEM_REGISTRY, registry);
        this.expectInventorySlot(9, 2);
        check(this.expectContent(0)[9].amount() == 3, "The early inventory transaction was discarded");
        this.expectRecipeBook(0, 77);
        this.expectLegacyBlockRecipe();
        this.expectInventorySlot(9, 4);
        check(this.inventory.getInventoryContainer().getItem(9).netId() == 63, "The inventory did not retain the last server stack ID");
        final BedrockItem[] ingredients = BedrockItem.emptyArray(9);
        ingredients[0] = new BedrockItem(BEDROCK_DIAMOND);
        ingredients[1] = new BedrockItem(BEDROCK_EMERALD);
        check(this.inventory.getCraftingRecipes().match(ingredients, 3) != null, "The pre-login crafting data was discarded");
        final BedrockItem[] modernIngredients = {new BedrockItem(-556), new BedrockItem(-569), BedrockItem.empty(), BedrockItem.empty()};
        final var legacyRecipe = this.inventory.getCraftingRecipes().match(modernIngredients, 2);
        check(legacyRecipe != null && legacyRecipe.networkId() == 81, "The legacy recipe did not accept the modern block item IDs");

        this.receive(Direction.SERVERBOUND, ServerboundConfigurationPackets1_21_9.FINISH_CONFIGURATION, Unpooled.buffer(0));
        this.receiveInventorySlot(ContainerID.CONTAINER_ID_INVENTORY.getValue(), 9, BEDROCK_DIAMOND, 5, 64);
        this.expectInventorySlot(9, 5);
        check(this.inventory.getInventoryContainer().getItem(9).netId() == 64, "Play updates stalled after replaying the login packets");

        this.receive(Direction.CLIENTBOUND, ClientboundBedrockPackets.CAMERA_SPLINE, Unpooled.buffer().writeByte(0));
        check(this.sentToJava.isEmpty(), "An empty Bedrock camera registry produced a Java packet");
        final ByteBuf entityData = Unpooled.buffer().writeByte(1); // Runtime ID.
        BedrockTypes.ENTITY_DATA_ARRAY.write(entityData, new EntityData[]{new EntityData(141, EntityDataTypesBedrock.LONG, -1L)});
        entityData.writeZero(3); // Empty property lists and zero tick.
        this.receive(Direction.CLIENTBOUND, ClientboundBedrockPackets.SET_ENTITY_DATA, entityData);
        this.expectJava(ClientboundPackets26_3.SET_ENTITY_DATA).release();
        check(this.get(EntityTracker.class).getClientPlayer().entityData().containsKey(ActorDataIds.FIREWORK_SHOOTER_ID),
            "The Bedrock firework shooter metadata was not recognized");

        this.get(GameSessionStorage.class).setCommandsEnabled(true);
        final CommandData[] commands = {
            command("clock", "marker", CommandRegistry_HardNonTerminal.ClockTimeMarkerName),
            command("code", "arguments", CommandRegistry_HardNonTerminal.CodeBuilderArgs)
        };
        new CommandsStorage(this, commands).updateCommandTree();
        this.expectJava(ClientboundPackets26_3.COMMANDS).release();
    }

    private static CommandData command(final String name, final String arg, final CommandRegistry_HardNonTerminal type) {
        final CommandData.OverloadData.ParamData parameter = new CommandData.OverloadData.ParamData(arg, false, (short) 0, type, null, null, null);
        final CommandData.OverloadData overload = new CommandData.OverloadData(false, new CommandData.OverloadData.ParamData[]{parameter});
        return new CommandData(name, "", 0, (byte) 0, null, new CommandData.OverloadData[]{overload});
    }

    private void expectInventorySlot(final int slot, final int amount) {
        final ByteBuf packet = this.expectJava(ClientboundPackets26_3.CONTAINER_SET_SLOT);
        try {
            check(Types.VAR_INT.read(packet) == 0, "Incorrect Java inventory ID");
            Types.VAR_INT.read(packet); // Revision.
            check(packet.readShort() == slot && VersionedTypes.V26_3.item.read(packet).amount() == amount, "Incorrect inventory slot or item count");
        } finally {
            packet.release();
        }
    }

    private static ByteBuf startGame() {
        final ByteBuf packet = Unpooled.buffer();
        BedrockTypes.VAR_LONG.write(packet, 1L);
        BedrockTypes.UNSIGNED_VAR_LONG.write(packet, 1L);
        BedrockTypes.VAR_INT.write(packet, GameType.Survival.getValue());
        BedrockTypes.POSITION_3F.write(packet, new Position3f(0.5F, 64, 0.5F));
        packet.writeZero(8); // Player rotation.
        packet.writeLongLE(0).writeShortLE(0).writeByte(0); // Seed and spawn biome.
        BedrockTypes.VAR_INT.write(packet, Dimension.OVERWORLD.ordinal());
        BedrockTypes.VAR_INT.write(packet, GeneratorType.Overworld.getValue());
        BedrockTypes.VAR_INT.write(packet, GameType.Survival.getValue());
        packet.writeBoolean(false); // Hardcore.
        BedrockTypes.VAR_INT.write(packet, Difficulty.Normal.getValue());
        BedrockTypes.BLOCK_POSITION.write(packet, TARGET);
        packet.writeZero(9); // Achievement, editor, day cycle and education settings.
        packet.writeFloatLE(0).writeFloatLE(0); // Weather.
        packet.writeZero(7); // Broadcast and command options.
        packet.writeByte(0).writeIntLE(0); // Game rules and experiments.
        packet.writeBoolean(false).writeBoolean(false).writeBoolean(false).writeByte(1); // Experiment, bonus chest, map and permission.
        packet.writeIntLE(4).writeZero(10); // Tick range and pack, template and persona flags.
        BedrockTypes.STRING.write(packet, "1.26.60");
        packet.writeIntLE(0).writeIntLE(0).writeBoolean(false); // World limits and Nether type.
        packet.writeZero(7); // Education URI, experimental gameplay, chat and editor options.
        packet.writeByte(0); // Level ID.
        BedrockTypes.STRING.write(packet, "Login test");
        packet.writeByte(0).writeBoolean(false).writeByte(0).writeBoolean(true); // Template, trial, rewind and block breaking.
        packet.writeLongLE(0).writeByte(0).writeByte(0); // Time, enchantment seed and block properties.
        packet.writeByte(0).writeBoolean(true).writeByte(0); // Correlation ID, inventory authority and engine.
        BedrockTypes.NETWORK_TAG.write(packet, new CompoundTag());
        packet.writeLongLE(0).writeZero(16); // Registry checksum and world template UUID.
        packet.writeBoolean(false).writeBoolean(true).writeBoolean(false).writeBoolean(false); // World generation, hashed IDs, sounds and join info.
        packet.writeZero(4); // Server, scenario, world and owner IDs.
        return packet;
    }

    private void chestSizes() throws Exception {
        this.prepareMenus("minecraft:chest");
        this.open();
        this.closeScreen(0);
        this.expect(ServerboundBedrockPackets.CONTAINER_CLOSE);
        this.sentToJava.clear();

        this.interactWithBlock();
        this.open(6, ContainerType.CONTAINER);
        check(this.sentToJava.isEmpty(), "Chest opened before the server sent its size");
        this.receive(Direction.CLIENTBOUND, ClientboundBedrockPackets.CONTAINER_CLOSE,
            Unpooled.buffer().writeByte(5).writeByte(ContainerType.NONE.getValue()).writeBoolean(false));
        this.setItem(9, BEDROCK_EMERALD, 2, 15);
        this.chestContents(6, 27);
        this.expectOpen(6, 2);
        final Item[] smallChest = this.expectContent(6);
        check(smallChest.length == 63 && smallChest[27].identifier() == hashed("minecraft:emerald", 2).identifier(), "Incorrect single-chest layout");
        this.closeScreen(6);
        this.expect(ServerboundBedrockPackets.CONTAINER_CLOSE);
        this.sentToJava.clear();

        this.open(200, ContainerType.CONTAINER);
        this.chestContents(200, 54);
        this.expectOpen(200, 5);
        final Item[] largeChest = this.expectContent(200);
        check(largeChest.length == 90 && largeChest[53].amount() == 3 && largeChest[54].amount() == 2, "Incorrect double-chest layout");
        this.click(200, 53, 0, ContainerInput.PICKUP, Map.of(53, HashedStructuredItem.empty()), diamond(3));
        this.expectRequest("0101010000030700352a0000003b00000000000000ffffffff");
        this.accept(-1, new Slot(ContainerEnumName.LevelEntityContainer, 53, 0, 0), Slot.cursor(3, 70));
        check(this.inventory.getCurrentContainer().getItem(53).isEmpty() && this.inventory.getHudContainer().getItem(0).netId() == 70,
            "The lower half of the double chest could not be moved");
    }

    private void inventoryCrafting() throws Exception {
        this.prepareMenus("minecraft:crafting_table");
        this.sendRecipes();
        this.receiveInventorySlot(ContainerID.CONTAINER_ID_INVENTORY.getValue(), 14, BEDROCK_PLANKS, 4, 21);
        this.expectInventorySlot(14, 4);
        final HashedStructuredItem empty = HashedStructuredItem.empty();
        this.click(14, 0, ContainerInput.PICKUP, Map.of(14, empty), hashed("minecraft:oak_planks", 4));
        this.expect(ServerboundBedrockPackets.INTERACT);
        this.open();
        this.expectRequest("0101010000041d000e150000003b00000000000000ffffffff");
        this.accept(-1, Slot.inventory(14, 0, 0), Slot.cursor(4, 22));
        this.expectContent(0);

        this.dragIngredients(0, "minecraft:oak_planks", 1, 2, 3, 4);
        this.expectRequest("0105040101013b0000160000000d001c000000000101013b0000fdffffff0d001d00000000"
            + "0101013b0000fdffffff0d001e000000000101013b0000fdffffff0d001f0000000000ffffffff");
        this.accept(-3, Slot.cursor(0, 0), Slot.crafting(28, 1, 31), Slot.crafting(29, 1, 32), Slot.crafting(30, 1, 33), Slot.crafting(31, 1, 34));
        final Item[] contents = this.expectContent(0);
        final HashedStructuredItem table = hashed("minecraft:crafting_table", 1);
        check(contents[0].identifier() == table.identifier() && contents[4].amount() == 1, "The 2x2 grid did not show a crafting table");

        this.click(0, 0, ContainerInput.PICKUP, Map.of(), table);
        final String craft = this.expect(ServerboundBedrockPackets.ITEM_STACK_REQUEST);
        check(craft.startsWith("0109070a0c4f01") && craft.contains("0505010d001f220000000000013c0032fbffffff3b000000000000"),
            "Crafting a table did not use the 2x2 inputs or transfer the result to the cursor: " + craft);
        this.accept(-5, Slot.crafting(28, 0, 0), Slot.crafting(29, 0, 0), Slot.crafting(30, 0, 0), Slot.crafting(31, 0, 0), Slot.cursor(1, 51));
        check(this.expectContent(0)[0].isEmpty() && this.inventory.getHudContainer().getItem(31).isEmpty(), "The 2x2 craft did not consume its ingredients");
        this.click(37, 0, ContainerInput.PICKUP, Map.of(37, table), empty);
        this.expectRequest("010d010101013b0000330000001c00010000000000ffffffff");
        this.accept(-7, Slot.cursor(0, 0), Slot.hotbar(1, 1, 52));
        check(this.expectContent(0)[37].identifier() == table.identifier(), "The crafting table did not reach the hotbar");

        this.updateHud(29, BEDROCK_PLANKS, 1, 61);
        check(this.expectContent(0)[0].isEmpty(), "One plank produced a 2x2 result");
        final HashedStructuredItem plank = hashed("minecraft:oak_planks", 1);
        this.click(2, 0, ContainerInput.PICKUP, Map.of(2, empty), plank);
        this.expectRequest("0111010000010d001d3d0000003b00000000000000ffffffff");
        this.accept(-9, Slot.crafting(29, 0, 0), Slot.cursor(1, 62));
        this.expectContent(0);
        this.click(4, 0, ContainerInput.PICKUP, Map.of(4, plank), empty);
        this.expectRequest("0115010101013b00003e0000000d001f0000000000ffffffff");
        this.accept(-11, Slot.cursor(0, 0), Slot.crafting(31, 1, 63));
        this.expectContent(0);
        this.updateHud(29, BEDROCK_PLANKS, 1, 64);
        check(this.expectContent(0)[0].identifier() == hashed("minecraft:stick", 4).identifier(), "A server slot update did not refresh the 2x2 result");
        this.closeScreen(0);
        this.expect(ServerboundBedrockPackets.ITEM_STACK_REQUEST);
        this.accept(-13, Slot.crafting(29, 0, 0), Slot.crafting(31, 0, 0), Slot.inventory(9, 2, 65));
        this.expect(ServerboundBedrockPackets.CONTAINER_CLOSE);
        check(this.inventory.getHudContainer().getItem(29).isEmpty() && this.expectContent(0)[9].amount() == 2, "Closing the 2x2 grid stranded ingredients");
    }

    private void workbenchCrafting() throws Exception {
        this.prepareMenus("minecraft:crafting_table");
        this.sendRecipes();
        this.receiveInventorySlot(ContainerID.CONTAINER_ID_INVENTORY.getValue(), 9, BEDROCK_PLANKS, 3, 21);
        this.expectInventorySlot(9, 3);
        this.setItem(10, BEDROCK_STICK, 2, 22);
        this.interactWithBlock();
        this.open(7, ContainerType.WORKBENCH);
        this.expectOpen(7, BedrockProtocol.MAPPINGS.getBedrockToJavaContainers().get(ContainerType.WORKBENCH));
        this.expectContent(7);

        final HashedStructuredItem empty = HashedStructuredItem.empty();
        this.click(7, 10, 0, ContainerInput.PICKUP, Map.of(10, empty), hashed("minecraft:oak_planks", 3));
        this.expect(ServerboundBedrockPackets.ITEM_STACK_REQUEST);
        this.accept(-1, Slot.inventory(9, 0, 0), Slot.cursor(3, 23));
        this.expectContent(0);
        this.expectContent(7);
        this.dragIngredients(7, "minecraft:oak_planks", 1, 2, 3);
        this.expectRequest("0105030101013b0000170000000d0020000000000101013b0000fdffffff0d002100000000"
            + "0101013b0000fdffffff0d00220000000000ffffffff");
        this.accept(-3, Slot.cursor(0, 0), Slot.crafting(32, 1, 31), Slot.crafting(33, 1, 32), Slot.crafting(34, 1, 33));
        this.expectContent(0);
        check(this.expectContent(7)[0].isEmpty(), "A row of planks produced a pickaxe without sticks");

        this.click(7, 11, 0, ContainerInput.PICKUP, Map.of(11, empty), hashed("minecraft:stick", 2));
        this.expect(ServerboundBedrockPackets.ITEM_STACK_REQUEST);
        this.accept(-5, Slot.inventory(10, 0, 0), Slot.cursor(2, 24));
        this.expectContent(0);
        this.expectContent(7);
        this.dragIngredients(7, "minecraft:stick", 5, 8);
        this.expectRequest("010d020101013b0000180000000d0024000000000101013b0000f9ffffff0d00270000000000ffffffff");
        this.accept(-7, Slot.cursor(0, 0), Slot.crafting(36, 1, 34), Slot.crafting(39, 1, 35));
        this.expectContent(0);
        final HashedStructuredItem pickaxe = hashed("minecraft:wooden_pickaxe", 1);
        check(this.expectContent(7)[0].identifier() == pickaxe.identifier(), "The 3x3 recipe did not show a wooden pickaxe");

        this.click(7, 0, 0, ContainerInput.QUICK_MOVE, Map.of(45, pickaxe), empty);
        final String craft = this.expect(ServerboundBedrockPackets.ITEM_STACK_REQUEST);
        check(craft.startsWith("0111080a0c5001") && craft.contains("0505010d0027230000000101013c0032f7ffffff1c000800000000"),
            "Crafting a pickaxe did not consume the 3x3 ingredients or transfer the result to the hotbar: " + craft);
        this.accept(-9, Slot.crafting(32, 0, 0), Slot.crafting(33, 0, 0), Slot.crafting(34, 0, 0), Slot.crafting(36, 0, 0),
            Slot.crafting(39, 0, 0), Slot.hotbar(8, 1, 51));
        check(this.expectContent(0)[44].identifier() == pickaxe.identifier() && this.expectContent(7)[0].isEmpty(), "The workbench craft did not finish");
    }

    private void craftOakDoors() throws Exception {
        this.prepareMenus("minecraft:crafting_table");
        final int doorRecipeId = 3677;
        final ByteBuf recipes = Unpooled.buffer().writeByte(1); // One shaped recipe.
        BedrockTypes.STRING.write(recipes, "minecraft:wooden_door");
        BedrockTypes.VAR_INT.write(recipes, 2);
        BedrockTypes.VAR_INT.write(recipes, 3);
        recipes.writeByte(6);
        for (int i = 0; i < 6; i++) {
            writeRecipeIngredient(recipes, "minecraft:oak_planks", Short.MAX_VALUE);
        }
        recipes.writeByte(1);
        writeRecipeItem(recipes, BEDROCK_OAK_DOOR, 3);
        writeRecipeEnd(recipes, true, doorRecipeId);
        recipes.writeZero(10).writeBoolean(true);
        this.receive(Direction.CLIENTBOUND, ClientboundBedrockPackets.CRAFTING_DATA, recipes);
        this.open(7, ContainerType.WORKBENCH);
        this.expectOpen(7, BedrockProtocol.MAPPINGS.getBedrockToJavaContainers().get(ContainerType.WORKBENCH));
        this.expectContent(7);

        final int[] gridSlots = {32, 33, 35, 36, 38, 39};
        final Slot[] responseSlots = new Slot[gridSlots.length + 1];
        final HashedStructuredItem expected = hashed("minecraft:oak_door", 3);
        for (int i = 0; i < gridSlots.length; i++) {
            this.updateHud(gridSlots[i], BEDROCK_PLANKS, 1, 21 + i);
            final Item result = this.expectContent(7)[0];
            if (i == gridSlots.length - 1) {
                check(result.identifier() == expected.identifier() && result.amount() == 3, "The 2x3 oak recipe did not show three doors");
            }
            responseSlots[i] = Slot.crafting(gridSlots[i], 0, 0);
        }
        this.click(7, 0, 0, ContainerInput.QUICK_MOVE, Map.of(45, expected), HashedStructuredItem.empty());
        final ByteBuf request = Unpooled.wrappedBuffer(ByteBufUtil.decodeHexDump(this.expect(ServerboundBedrockPackets.ITEM_STACK_REQUEST)));
        try {
            check(request.readUnsignedByte() == 1 && BedrockTypes.VAR_INT.read(request) == -1 && request.readUnsignedByte() == 9,
                "Door crafting should send one request with six ingredient consumes");
            check(request.readUnsignedByte() == 10 && request.readUnsignedByte() == 12 && BedrockTypes.UNSIGNED_VAR_INT.read(request) == doorRecipeId
                && request.readUnsignedByte() == 1, "The request did not select the Bedrock door recipe");
            check(request.readUnsignedByte() == 18 && request.readUnsignedByte() == 20 && request.readUnsignedByte() == 1,
                "Door crafting should supply one result descriptor");
            check(request.readUnsignedByte() == 1 && request.readUnsignedByte() == 1 && BedrockTypes.STRING.read(request).equals("minecraft:wooden_door")
                && BedrockTypes.VAR_INT.read(request) == 0 && request.readUnsignedShortLE() == 3 && BedrockTypes.UNSIGNED_VAR_INT.read(request) == 0,
                "Door crafting did not send the three Bedrock door items with their correct metadata");
        } finally {
            request.release();
        }
        responseSlots[gridSlots.length] = Slot.hotbar(8, 3, 41);
        this.accept(-1, responseSlots);
        final Item confirmed = this.expectContent(0)[44];
        check(confirmed.identifier() == expected.identifier() && confirmed.amount() == 3 && this.expectContent(7)[0].isEmpty(),
            "Bedrock confirmation did not leave all three oak doors in the hotbar");
        final BedrockItem doors = this.inventory.getInventoryContainer().getItem(8);
        check(doors.identifier() == BEDROCK_OAK_DOOR && doors.blockRuntimeId() == 0 && doors.netId() == 41,
            "Crafting did not preserve the authoritative Bedrock door stack");
    }

    private void dragIngredients(final int container, final String ingredient, final int... slots) throws Exception {
        final HashedStructuredItem held = hashed(ingredient, slots.length);
        final Map<Integer, HashedStructuredItem> placed = new LinkedHashMap<>();
        this.click(container, -999, 4, ContainerInput.QUICK_CRAFT, Map.of(), held);
        for (int slot : slots) {
            this.click(container, slot, 5, ContainerInput.QUICK_CRAFT, Map.of(), held);
            placed.put(slot, hashed(ingredient, 1));
        }
        this.click(container, -999, 6, ContainerInput.QUICK_CRAFT, placed, HashedStructuredItem.empty());
    }

    private void workbench() throws Exception {
        this.prepareMenus("minecraft:crafting_table");
        this.sendRecipes();
        this.interactWithBlock();
        this.open(7, ContainerType.WORKBENCH);
        this.expectOpen(7, BedrockProtocol.MAPPINGS.getBedrockToJavaContainers().get(ContainerType.WORKBENCH));
        check(this.expectContent(7).length == 46, "Incorrect workbench layout");
        this.inventory.tick();
        check(this.sent.isEmpty() && this.inventory.getCurrentContainer() != null, "Workbench closed while next to the block");
        this.updateHud(36, BEDROCK_PLANKS, 2, 31);
        check(this.expectContent(7)[0].isEmpty(), "A single plank produced a result");
        this.updateHud(39, BEDROCK_PLANKS, 2, 32);
        check(this.expectContent(7)[0].amount() == 4, "The offset, tag-based stick recipe had no output");

        this.click(7, 0, 0, ContainerInput.QUICK_MOVE, Map.of(), HashedStructuredItem.empty());
        final String request = this.expect(ServerboundBedrockPackets.ITEM_STACK_REQUEST);
        check(request.startsWith("0101050a0c4d0212140101010f6d696e6563726166743a737469636b"), "Craft lost the server recipe ID or result descriptor: " + request);
        check(request.contains("0505020d00241f0000000505020d0027200000000101083c0032ffffffff1c000800000000"),
            "Craft did not consume both inputs and transfer eight sticks: " + request);
        check(this.inventory.getHudContainer().getItem(36).amount() == 2 && this.inventory.getInventoryContainer().getItem(8).isEmpty(), "Craft changed before acknowledgement");
        this.accept(-1, Slot.crafting(36, 0, 0), Slot.crafting(39, 0, 0), Slot.hotbar(8, 8, 51));
        check(this.inventory.getHudContainer().getItem(36).isEmpty() && this.inventory.getInventoryContainer().getItem(8).netId() == 51,
            "Craft acceptance did not apply the ingredients and result");
        this.sentToJava.clear();

        this.updateHud(32, BEDROCK_DIAMOND, 1, 62);
        this.expectContent(7);
        this.updateHud(40, BEDROCK_EMERALD, 1, 63);
        check(this.expectContent(7)[0].amount() == 1, "The shapeless recipe did not match unordered inputs");
        this.click(7, 0, 0, ContainerInput.PICKUP, Map.of(), HashedStructuredItem.empty());
        final String withRemainder = this.expect(ServerboundBedrockPackets.ITEM_STACK_REQUEST);
        check(withRemainder.contains("0606000000013c0032fdffffff3b0000000000000606010101013c0032fdffffff1d000900000000"),
            "Craft did not move both the result and the empty bucket: " + withRemainder);
        this.accept(-3, Slot.crafting(32, 0, 0), Slot.crafting(40, 0, 0), Slot.cursor(1, 71), Slot.inventory(9, 1, 72));
        check(this.inventory.getHudContainer().getItem(0).identifier() == BEDROCK_STICK && this.inventory.getInventoryContainer().getItem(9).identifier() == BEDROCK_BUCKET,
            "Craft did not preserve the remainder");

        this.click(7, 1, 0, ContainerInput.PICKUP, Map.of(1, hashed("minecraft:stick", 1)), HashedStructuredItem.empty());
        this.expectRequest("0109010101013b0000470000000d00200000000000ffffffff");
        this.accept(-5, Slot.cursor(0, 0), Slot.crafting(32, 1, 73));
        this.closeScreen(7);
        this.expect(ServerboundBedrockPackets.ITEM_STACK_REQUEST);
        this.accept(-7, Slot.crafting(32, 0, 0), Slot.hotbar(8, 9, 74));
        this.expect(ServerboundBedrockPackets.CONTAINER_CLOSE);
        check(this.inventory.getHudContainer().getItem(32).isEmpty(), "Closing the workbench stranded an ingredient");
    }

    private void merchant() throws Exception {
        this.prepareMenus("minecraft:chest");
        this.setItem(9, BEDROCK_DIAMOND, 5, 40);
        this.setItem(10, BEDROCK_EMERALD, 1, 41);
        final Entity trader = new Entity(this, 2, 2, "minecraft:villager_v2", 2, UUID.randomUUID(), EntityTypes26_3.VILLAGER);
        trader.setPosition(new Position3f(0.5F, 64, 0.5F));
        this.get(EntityTracker.class).addEntity(trader, false);
        final ByteBuf interact = Unpooled.buffer().writeByte(2).writeByte(0);
        Types.LOW_PRECISION_VECTOR.write(interact, new Vector3d(0, 1, 0));
        interact.writeBoolean(false);
        this.receive(Direction.SERVERBOUND, ServerboundPackets26_3.INTERACT, interact);
        this.expect(ServerboundBedrockPackets.INVENTORY_TRANSACTION);
        this.sendOffers(0);
        this.expectOpen(8, BedrockProtocol.MAPPINGS.getBedrockToJavaContainers().get(ContainerType.TRADE));
        final ByteBuf offers = this.expectJava(ClientboundPackets26_3.MERCHANT_OFFERS);
        try {
            check(Types.VAR_INT.read(offers) == 8 && Types.VAR_INT.read(offers) == 2, "Java must get only unlocked offers");
            check(Types.VAR_INT.read(offers) == diamond(1).identifier() && Types.VAR_INT.read(offers) == 1 && Types.VAR_INT.read(offers) == 0,
                "The first merchant cost was not sent in Java format");
        } finally {
            offers.release();
        }
        check(this.expectContent(8).length == 39, "Incorrect merchant layout");
        this.receive(Direction.SERVERBOUND, ServerboundPackets26_3.SELECT_TRADE, Unpooled.buffer().writeByte(0));
        this.expectRequest("0101010101051d0009280000002f00040000000000ffffffff");
        final Slot firstCost = new Slot(ContainerEnumName.Trade2Ingredient1Container, 4, 5, 50);
        this.accept(-1, Slot.inventory(9, 0, 0), firstCost);
        this.expectContent(0);
        check(this.expectContent(8)[2].identifier() == hashed("minecraft:emerald", 1).identifier(), "Filling the trade did not produce the preview");
        this.click(8, 2, 0, ContainerInput.PICKUP, Map.of(), HashedStructuredItem.empty());
        this.expectRequest("0105030a0c03010505022f0004320000000000013c0032fdffffff3b00000000000000ffffffff");
        this.receive(Direction.CLIENTBOUND, ClientboundBedrockPackets.ITEM_STACK_RESPONSE, Unpooled.buffer().writeByte(1)
            .writeByte(ItemStackNetResult.Error.getValue()).writeByte(5).writeBoolean(false));
        check(this.inventory.getHudContainer().getItem(4).amount() == 5 && this.inventory.getHudContainer().getItem(0).isEmpty(),
            "A rejected trade still charged or gave items");
        this.click(8, 2, 0, ContainerInput.PICKUP, Map.of(), HashedStructuredItem.empty());
        this.expect(ServerboundBedrockPackets.ITEM_STACK_REQUEST);
        this.accept(-5, new Slot(ContainerEnumName.Trade2Ingredient1Container, 4, 3, 53), Slot.cursor(1, 54));
        check(this.inventory.getHudContainer().getItem(4).amount() == 3 && this.inventory.getHudContainer().getItem(0).netId() == 54,
            "The confirmed trade did not update its inputs and output");
        this.sentToJava.clear();
        this.sendOffers(1);
        this.expectJava(ClientboundPackets26_3.MERCHANT_OFFERS).release();
        this.expectContent(8);

        this.receive(Direction.SERVERBOUND, ServerboundPackets26_3.SELECT_TRADE, Unpooled.buffer().writeByte(1));
        this.expectRequest("010d010101011d000a290000003000050000000000ffffffff");
        this.accept(-7, Slot.inventory(10, 0, 0), new Slot(ContainerEnumName.Trade2Ingredient2Container, 5, 1, 58));
        this.click(8, 2, 0, ContainerInput.QUICK_MOVE, Map.of(), hashed("minecraft:emerald", 1));
        final String secondTrade = this.expect(ServerboundBedrockPackets.ITEM_STACK_REQUEST);
        check(secondTrade.contains("0505012f0004350000000505013000053a000000"), "Second trade did not consume both ingredients");
        this.accept(-9, new Slot(ContainerEnumName.Trade2Ingredient1Container, 4, 2, 59),
            new Slot(ContainerEnumName.Trade2Ingredient2Container, 5, 0, 0), Slot.hotbar(8, 1, 60));
        check(this.inventory.getInventoryContainer().getItem(8).identifier() == BEDROCK_STICK, "Shift-click did not transfer the merchant's result");
        this.closeScreen(8);
        this.expect(ServerboundBedrockPackets.ITEM_STACK_REQUEST);
        check(this.sent.isEmpty(), "The merchant closed before returning the inputs and cursor");
        this.accept(-11, Slot.inventory(9, 1, 67), Slot.inventory(10, 2, 68), Slot.cursor(0, 0),
            new Slot(ContainerEnumName.Trade2Ingredient1Container, 4, 0, 0));
        this.expect(ServerboundBedrockPackets.CONTAINER_CLOSE);
        check(this.inventory.getHudContainer().getItem(4).isEmpty() && this.inventory.getHudContainer().getItem(5).isEmpty(), "Closing a merchant stranded the payment items");
    }

    private void interactWithBlock() throws Exception {
        final ByteBuf interact = Unpooled.buffer().writeByte(0);
        Types.BLOCK_POSITION1_14.write(interact, TARGET);
        interact.writeByte(3).writeFloat(0.5F).writeFloat(0.5F).writeFloat(1).writeBoolean(false).writeBoolean(false).writeByte(1);
        this.receive(Direction.SERVERBOUND, ServerboundPackets26_3.USE_ITEM_ON, interact);
        this.expect(ServerboundBedrockPackets.PLAYER_ACTION);
        this.expect(ServerboundBedrockPackets.INVENTORY_TRANSACTION);
        this.expect(ServerboundBedrockPackets.PLAYER_ACTION);
        this.expectJava(ClientboundPackets26_3.BLOCK_CHANGED_ACK).release();
    }

    private void chestContents(final int container, final int size) throws Exception {
        final ByteBuf packet = Unpooled.buffer();
        BedrockTypes.UNSIGNED_VAR_INT.write(packet, container);
        BedrockTypes.UNSIGNED_VAR_INT.write(packet, size);
        for (int i = 0; i < size - 1; i++) {
            writeSlotItem(packet, 0, 0, 0, 0);
        }
        writeSlotItem(packet, BEDROCK_DIAMOND, 3, 42, 0);
        BedrockTypes.FULL_CONTAINER_NAME.write(packet, new FullContainerName(ContainerEnumName.LevelEntityContainer, null));
        writeSlotItem(packet, 0, 0, 0, 0);
        this.receive(Direction.CLIENTBOUND, ClientboundBedrockPackets.INVENTORY_CONTENT, packet);
    }

    private void updateHud(final int index, final int id, final int count, final int stackId) throws Exception {
        this.receiveInventorySlot(ContainerID.CONTAINER_ID_PLAYER_ONLY_UI.getValue(), index, id, count, stackId);
    }

    private void receiveInventorySlot(final int container, final int index, final int id, final int count, final int stackId) throws Exception {
        final ByteBuf packet = Unpooled.buffer();
        BedrockTypes.UNSIGNED_VAR_INT.write(packet, container);
        BedrockTypes.UNSIGNED_VAR_INT.write(packet, index);
        packet.writeBoolean(false).writeBoolean(false); // No optional container name or storage item.
        final int blockState = id == BEDROCK_PLANKS ? this.get(BlockStateRewriter.class).validBlockStates("minecraft:oak_planks").firstInt() : 0;
        writeSlotItem(packet, id, count, stackId, blockState);
        this.receive(Direction.CLIENTBOUND, ClientboundBedrockPackets.INVENTORY_SLOT, packet);
    }

    private static void writeSlotItem(final ByteBuf packet, final int id, final int count, final int stackId, final int blockState) {
        packet.writeShortLE(id).writeShortLE(count).writeByte(0).writeBoolean(stackId != 0);
        if (stackId != 0) {
            BedrockTypes.VAR_INT.write(packet, stackId);
        }
        BedrockTypes.UNSIGNED_VAR_INT.write(packet, blockState);
        packet.writeByte(0); // No item user data.
    }

    private void inventoryRecipeBook() throws Exception {
        this.prepareMenus("minecraft:crafting_table");
        this.put(new GameRulesStorage(this, new GameRule[0]));
        this.sendRecipes();
        check(this.sentToJava.isEmpty(), "Locked recipes appeared in the book");
        this.unlockRecipes(UnlockedRecipesPacketPayload_PacketType.NewlyUnlockedRecipes, "minecraft:sticks");
        this.expectRecipeBook(3, 77);
        this.unlockRecipes(UnlockedRecipesPacketPayload_PacketType.NewlyUnlockedRecipes, "sticks");
        check(this.sentToJava.isEmpty(), "A duplicate unlock added the recipe again");
        this.unlockRecipes(UnlockedRecipesPacketPayload_PacketType.RemoveUnlockedRecipes, "sticks");
        final ByteBuf removal = this.expectJava(ClientboundPackets26_3.RECIPE_BOOK_REMOVE);
        try {
            check(Types.VAR_INT.read(removal) == 1 && Types.VAR_INT.read(removal) == 77 && !removal.isReadable(), "The locked recipe stayed in the book");
        } finally {
            removal.release();
        }

        this.recipeUnlocking(false);
        this.expectRecipeBook(0, 77, 78, 79, 80);
        this.setItem(14, BEDROCK_PLANKS, 8, 21);
        this.placeRecipe(0, 79, false);
        this.expect(ServerboundBedrockPackets.INTERACT);
        this.open();
        check(this.expect(ServerboundBedrockPackets.ITEM_STACK_REQUEST).startsWith("010104010101"), "The recipe did not place four inputs");
        this.accept(-1, Slot.inventory(14, 4, 22), Slot.crafting(28, 1, 23), Slot.crafting(29, 1, 24), Slot.crafting(30, 1, 25), Slot.crafting(31, 1, 26));
        final Item[] contents = this.expectContent(0);
        check(contents[0].identifier() == hashed("minecraft:crafting_table", 1).identifier() && contents[14].amount() == 4,
            "The recipe book did not fill the 2x2 grid with the expected items");
        this.placeRecipe(0, 80, false);
        check(this.sent.isEmpty() && this.sentToJava.isEmpty(), "A 3x3 recipe was placed in the inventory");
    }

    private void workbenchRecipeBook() throws Exception {
        this.prepareMenus("minecraft:crafting_table");
        this.put(new GameRulesStorage(this, new GameRule[0]));
        this.recipeUnlocking(false);
        this.sendRecipes();
        this.expectRecipeBook(0, 77, 78, 79, 80);
        this.open(7, ContainerType.WORKBENCH);
        this.expectOpen(7, BedrockProtocol.MAPPINGS.getBedrockToJavaContainers().get(ContainerType.WORKBENCH));
        this.expectContent(7);
        this.placeRecipe(7, 80, false);
        this.expectJava(ClientboundPackets26_3.PLACE_GHOST_RECIPE).release();
        check(this.sent.isEmpty() && this.sentToJava.isEmpty(), "The recipe without ingredients moved items");

        this.setItem(14, BEDROCK_PLANKS, 7, 21);
        this.setItem(15, BEDROCK_STICK, 5, 22);
        this.placeRecipe(7, 80, true);
        check(this.expect(ServerboundBedrockPackets.ITEM_STACK_REQUEST).startsWith("010105010102"), "Shift-click did not place two sets of inputs");
        this.accept(-1, Slot.inventory(14, 1, 23), Slot.inventory(15, 1, 24), Slot.crafting(32, 2, 25), Slot.crafting(33, 2, 26),
            Slot.crafting(34, 2, 27), Slot.crafting(36, 2, 28), Slot.crafting(39, 2, 29));
        this.expectContent(0);
        final Item[] contents = this.expectContent(7);
        check(contents[0].identifier() == hashed("minecraft:wooden_pickaxe", 1).identifier() && contents[8].amount() == 2,
            "The recipe book did not fill the 3x3 grid with the expected items");
    }

    private void unlockRecipes(final UnlockedRecipesPacketPayload_PacketType type, final String... identifiers) throws Exception {
        final ByteBuf packet = Unpooled.buffer().writeIntLE(type.getValue());
        BedrockTypes.STRING_ARRAY.write(packet, identifiers);
        this.receive(Direction.CLIENTBOUND, ClientboundBedrockPackets.UNLOCKED_RECIPES, packet);
    }

    private void recipeUnlocking(final boolean enabled) throws Exception {
        final ByteBuf packet = Unpooled.buffer();
        BedrockTypes.GAME_RULE_ARRAY.write(packet, new GameRule[]{new GameRule("recipesUnlock", true, enabled)});
        this.receive(Direction.CLIENTBOUND, ClientboundBedrockPackets.GAME_RULES_CHANGED, packet);
    }

    private void placeRecipe(final int containerId, final int recipeId, final boolean useMaxItems) throws Exception {
        final ByteBuf packet = Unpooled.buffer();
        Types.VAR_INT.write(packet, containerId);
        Types.VAR_INT.write(packet, recipeId);
        packet.writeBoolean(useMaxItems);
        this.receive(Direction.SERVERBOUND, ServerboundPackets26_3.PLACE_RECIPE, packet);
    }

    private void expectRecipeBook(final int flags, final int... ids) {
        final ByteBuf packet = this.expectJava(ClientboundPackets26_3.RECIPE_BOOK_ADD);
        try {
            check(Types.VAR_INT.read(packet) == ids.length, "Unexpected number of recipe book entries");
            for (int id : ids) {
                check(Types.VAR_INT.read(packet) == id, "Recipe display ID does not match the Bedrock recipe");
                final int displayType = Types.VAR_INT.read(packet);
                if (displayType == 1) {
                    final int width = Types.VAR_INT.read(packet);
                    final int height = Types.VAR_INT.read(packet);
                    check(width == (id == 77 ? 1 : id == 79 ? 2 : 3) && height == (id == 80 ? 3 : 2), "Recipe dimensions changed");
                } else {
                    check(displayType == 0 && id == 78, "Unexpected shapeless recipe");
                }
                final int slots = Types.VAR_INT.read(packet);
                int occupied = 0;
                for (int i = 0; i < slots; i++) {
                    final int slot = Types.VAR_INT.read(packet);
                    if (slot == 10) {
                        check(Types.VAR_INT.read(packet) == 2, "The planks tag did not expose both variants");
                        for (int alternative = 0; alternative < 2; alternative++) {
                            check(Types.VAR_INT.read(packet) == 4 && Types.VAR_INT.read(packet) > 0, "Incorrect planks variant");
                        }
                    } else if (slot != 0) {
                        check(slot == 4 && Types.VAR_INT.read(packet) > 0, "Incorrect recipe ingredient display");
                    }
                    if (slot != 0) {
                        occupied++;
                    }
                }
                if (id == 78) {
                    check(Types.VAR_INT.read(packet) == 10 && Types.VAR_INT.read(packet) == 2, "The second crafting output is missing");
                }
                for (int result = 0; result < (id == 78 ? 2 : 1); result++) {
                    check(Types.VAR_INT.read(packet) == 5 && !VersionedTypes.V26_3.itemTemplate().read(packet).isEmpty(), "Missing recipe result item");
                }
                check(Types.VAR_INT.read(packet) == 4 && Types.VAR_INT.read(packet) == hashed("minecraft:crafting_table", 1).identifier(), "Incorrect crafting station");
                check(Types.OPTIONAL_VAR_INT.read(packet) == null && Types.VAR_INT.read(packet) == (id == 80 ? 2 : 3) && packet.readBoolean(), "Invalid crafting category or requirements");
                final int requirements = Types.VAR_INT.read(packet);
                check(requirements == occupied, "Crafting requirements did not match occupied slots");
                for (int i = 0; i < requirements; i++) {
                    check(Types.HOLDER_SET.read(packet).ids().length > 0, "Missing crafting requirement");
                }
                check(packet.readUnsignedByte() == flags, "Unexpected recipe notification flags");
            }
            check(!packet.readBoolean() && !packet.isReadable(), "The recipe book update replaced the existing book or had extra fields");
        } finally {
            packet.release();
        }
    }

    private void sendRecipes() throws Exception {
        final ByteBuf packet = Unpooled.buffer().writeByte(3);
        writeShapedRecipe(packet, "sticks", BEDROCK_STICK, 4, 77, "P", "P");
        writeShapedRecipe(packet, "crafting_table", BEDROCK_CRAFTING_TABLE, 1, 79, "PP", "PP");
        writeShapedRecipe(packet, "wooden_pickaxe", BEDROCK_WOODEN_PICKAXE, 1, 80, "PPP", " S ", " S ");

        packet.writeByte(1);
        BedrockTypes.STRING.write(packet, "test_shapeless");
        packet.writeByte(2);
        for (String item : List.of("minecraft:emerald", "minecraft:diamond")) {
            packet.writeByte(1);
            BedrockTypes.STRING.write(packet, "name");
            BedrockTypes.STRING.write(packet, item);
            packet.writeByte(0).writeByte(2);
        }
        packet.writeByte(2);
        writeRecipeItem(packet, BEDROCK_STICK, 1);
        writeRecipeItem(packet, BEDROCK_BUCKET, 1);
        writeRecipeEnd(packet, false, 78);
        packet.writeZero(9).writeBoolean(true); // Other recipe lists and clear flag.
        this.receive(Direction.CLIENTBOUND, ClientboundBedrockPackets.CRAFTING_DATA, packet);
    }

    private void sendLegacyBlockRecipe() throws Exception {
        final ByteBuf packet = Unpooled.buffer().writeByte(0).writeByte(1); // One shapeless recipe.
        BedrockTypes.STRING.write(packet, "legacy_block_recipe");
        packet.writeByte(2);
        writeRecipeIngredient(packet, "minecraft:wool", 14);
        writeRecipeIngredient(packet, "minecraft:log", 1);
        packet.writeByte(1);
        writeRecipeItem(packet, BEDROCK_STICK, 1);
        writeRecipeEnd(packet, false, 81);
        packet.writeZero(9).writeBoolean(false); // Keep the recipes already received.
        this.receive(Direction.CLIENTBOUND, ClientboundBedrockPackets.CRAFTING_DATA, packet);
    }

    private static void writeRecipeIngredient(final ByteBuf packet, final String identifier, final int data) {
        writeRecipeIngredient(packet, identifier, data, 1);
    }

    private static void writeRecipeIngredient(final ByteBuf packet, final String identifier, final int data, final int count) {
        packet.writeByte(1);
        BedrockTypes.STRING.write(packet, "name");
        BedrockTypes.STRING.write(packet, identifier);
        BedrockTypes.VAR_INT.write(packet, data);
        BedrockTypes.VAR_INT.write(packet, count);
    }

    private void expectLegacyBlockRecipe() {
        final ByteBuf packet = this.expectJava(ClientboundPackets26_3.RECIPE_BOOK_ADD);
        try {
            check(Types.VAR_INT.read(packet) == 1 && Types.VAR_INT.read(packet) == 81 && Types.VAR_INT.read(packet) == 0 && Types.VAR_INT.read(packet) == 2,
                "Missing shapeless recipe with legacy ingredients");
            for (String identifier : List.of("minecraft:red_wool", "minecraft:spruce_log")) {
                check(Types.VAR_INT.read(packet) == 4 && Types.VAR_INT.read(packet) == hashed(identifier, 1).identifier(),
                    "Legacy recipe ingredient did not upgrade to " + identifier);
            }
        } finally {
            packet.release();
        }
    }

    private void craftingTabsAndCountedIngredients() throws Exception {
        this.prepareMenus("minecraft:crafting_table");
        final List<ItemEntry> items = new ArrayList<>(List.of(menuItems()));
        items.add(itemEntry("lever", 69));
        items.add(itemEntry("shears", 424));
        this.put(new ItemRewriter(this, items.toArray(ItemEntry[]::new)));
        this.put(new GameRulesStorage(this, new GameRule[0]));
        this.recipeUnlocking(false);

        final ByteBuf data = Unpooled.buffer().writeByte(3);
        writeShapedRecipe(data, "building_tab", BEDROCK_PLANKS, 4, 82, "S");
        writeShapedRecipe(data, "redstone_tab", 69, 1, 83, "S");
        writeShapedRecipe(data, "equipment_tab", 424, 1, 84, "S");
        data.writeByte(0); // No ordinary shapeless recipes.
        data.writeByte(1).writeZero(16).writeByte(1); // The next list starts after a client-defined multi recipe.
        data.writeByte(1); // One user-data shapeless recipe.
        BedrockTypes.STRING.write(data, "misc_tab");
        data.writeByte(2);
        writeRecipeIngredient(data, "minecraft:diamond", 0, 2);
        writeRecipeIngredient(data, "minecraft:emerald", 0);
        data.writeByte(1);
        writeRecipeItem(data, BEDROCK_STICK, 1);
        writeRecipeEnd(data, false, 85);
        data.writeZero(6).writeBoolean(true);
        this.receive(Direction.CLIENTBOUND, ClientboundBedrockPackets.CRAFTING_DATA, data);

        final ByteBuf book = this.expectJava(ClientboundPackets26_3.RECIPE_BOOK_ADD);
        try {
            check(Types.VAR_INT.read(book) == 4, "Each crafting category should have one recipe");
            for (int category = 0; category < 4; category++) {
                check(Types.VAR_INT.read(book) == 82 + category, "Missing tab recipe");
                final int type = Types.VAR_INT.read(book);
                if (category < 3) {
                    check(type == 1 && Types.VAR_INT.read(book) == 1 && Types.VAR_INT.read(book) == 1 && Types.VAR_INT.read(book) == 1,
                        "Tab recipe does not fit the inventory grid");
                    check(Types.VAR_INT.read(book) == 4 && Types.VAR_INT.read(book) == hashed("minecraft:stick", 1).identifier(), "Missing shaped ingredient");
                } else {
                    check(type == 0 && Types.VAR_INT.read(book) == 2, "Missing counted shapeless recipe");
                    check(Types.VAR_INT.read(book) == 5 && VersionedTypes.V26_3.itemTemplate().read(book).amount() == 2, "The counted ingredient displays the wrong amount");
                    check(Types.VAR_INT.read(book) == 4 && Types.VAR_INT.read(book) == hashed("minecraft:emerald", 1).identifier(), "Missing shapeless ingredient");
                }
                check(Types.VAR_INT.read(book) == 5 && !VersionedTypes.V26_3.itemTemplate().read(book).isEmpty(), "Missing tab recipe result");
                check(Types.VAR_INT.read(book) == 4 && Types.VAR_INT.read(book) == hashed("minecraft:crafting_table", 1).identifier(), "Missing crafting station");
                check(Types.OPTIONAL_VAR_INT.read(book) == null && Types.VAR_INT.read(book) == category && book.readBoolean(), "Incorrect tab category");
                final int requirements = Types.VAR_INT.read(book);
                check(requirements == (category == 3 ? 3 : 1), "Incorrect counted crafting requirements");
                for (int i = 0; i < requirements; i++) {
                    check(Types.HOLDER_SET.read(book).ids().length == 1, "Missing ingredient alternative");
                }
                check(book.readUnsignedByte() == 0, "Initial recipe displayed an unlock notification");
            }
            check(!book.readBoolean() && !book.isReadable(), "Extra tab recipe data");
        } finally {
            book.release();
        }

        this.setItem(14, BEDROCK_DIAMOND, 4, 41);
        this.setItem(15, BEDROCK_EMERALD, 3, 42);
        this.placeRecipe(0, 85, true);
        this.expect(ServerboundBedrockPackets.INTERACT);
        this.open();
        check(this.expect(ServerboundBedrockPackets.ITEM_STACK_REQUEST).startsWith("010102010104"), "The recipe did not place four diamonds in one slot");
        this.accept(-1, Slot.inventory(14, 0, 0), Slot.inventory(15, 1, 43), Slot.crafting(28, 4, 44), Slot.crafting(29, 2, 45));
        final Item[] contents = this.expectContent(0);
        check(contents[0].identifier() == hashed("minecraft:stick", 1).identifier() && contents[1].amount() == 4 && contents[2].amount() == 2,
            "The counted recipe did not put two sets of ingredients into the grid");
    }

    private void mapCloningRecipe() throws Exception {
        this.prepareMenus("minecraft:crafting_table");
        this.put(new GameRulesStorage(this, new GameRule[0]));
        final ByteBuf data = Unpooled.buffer().writeByte(0).writeByte(0).writeByte(1);
        BedrockTypes.UUID.write(data, UUID.fromString("85939755-ba10-4d9d-a4cc-efb7a8e943c4"));
        BedrockTypes.UNSIGNED_VAR_INT.write(data, 86);
        data.writeZero(8).writeBoolean(true);
        this.receive(Direction.CLIENTBOUND, ClientboundBedrockPackets.CRAFTING_DATA, data);
        final ByteBuf book = this.expectJava(ClientboundPackets26_3.RECIPE_BOOK_ADD);
        try {
            check(Types.VAR_INT.read(book) == 1 && Types.VAR_INT.read(book) == 86 && Types.VAR_INT.read(book) == 0,
                "Missing map cloning recipe in the crafting book");
        } finally {
            book.release();
        }

        final CompoundTag mapData = new CompoundTag();
        mapData.putLong("map_uuid", 1234567L);
        final BedrockItem original = new BedrockItem(423, (short) 4, (byte) 1, mapData);
        final BedrockItem[] grid = {original, new BedrockItem(526), BedrockItem.empty(), BedrockItem.empty()};
        final var copy = this.inventory.getCraftingRecipes().match(grid, 2);
        check(copy != null && copy.networkId() == 86 && copy.consumption()[0] == 1 && copy.consumption()[1] == 1, "Invalid map cloning request");
        final BedrockItem maps = copy.outputs().get(0);
        check(maps.amount() == 2 && maps.data() == original.data() && mapData.equals(maps.tag()), "Map clones lost the original map identity");
        grid[0] = new BedrockItem(423);
        check(this.inventory.getCraftingRecipes().match(grid, 2) == null, "The recipe predicted a map that lacked an identity");
    }

    private void furnaceRecipeBook(final ContainerType type) throws Exception {
        final String station = switch (type) {
            case FURNACE -> "furnace";
            case BLAST_FURNACE -> "blast_furnace";
            case SMOKER -> "smoker";
            default -> throw new AssertionError("Unexpected smelter type " + type);
        };
        final ContainerEnumName ingredientSlot = switch (type) {
            case FURNACE -> ContainerEnumName.FurnaceIngredientContainer;
            case BLAST_FURNACE -> ContainerEnumName.BlastFurnaceIngredientContainer;
            case SMOKER -> ContainerEnumName.SmokerIngredientContainer;
            default -> throw new AssertionError("Unexpected smelter type " + type);
        };
        this.prepareMenus("minecraft:" + station);
        this.put(new GameRulesStorage(this, new GameRule[0]));
        this.recipeUnlocking(false);
        this.sendStationRecipe(station, "minecraft:diamond", BEDROCK_EMERALD, 82);
        this.expectJava(ClientboundPackets26_3.UPDATE_RECIPES).release();
        final ByteBuf book = this.expectJava(ClientboundPackets26_3.RECIPE_BOOK_ADD);
        try {
            check(Types.VAR_INT.read(book) == 1 && Types.VAR_INT.read(book) == 82 && Types.VAR_INT.read(book) == 2,
                "Missing cooking recipe at " + station);
        } finally {
            book.release();
        }

        this.open(7, type);
        this.expectOpen(7, BedrockProtocol.MAPPINGS.getBedrockToJavaContainers().get(type));
        check(this.expectContent(7).length == 39, "Invalid furnace menu size");
        this.expectStationData(7, 3, type == ContainerType.FURNACE ? 200 : 100);
        final ByteBuf progress = Unpooled.buffer().writeByte(7);
        BedrockTypes.VAR_INT.write(progress, 0);
        BedrockTypes.VAR_INT.write(progress, 40);
        this.receive(Direction.CLIENTBOUND, ClientboundBedrockPackets.CONTAINER_SET_DATA, progress);
        this.expectStationData(7, 2, 40);

        this.receiveInventorySlot(7, 1, BEDROCK_STICK, 4, 22);
        this.expectJava(ClientboundPackets26_3.CONTAINER_SET_SLOT).release();
        this.setItem(11, BEDROCK_DIAMOND, 3, 10);
        this.placeRecipe(7, 82, true);
        final String fillRequest = this.expect(ServerboundBedrockPackets.ITEM_STACK_REQUEST);
        check(fillRequest.startsWith("0101010101031d000b0a000000" + String.format("%02x", ingredientSlot.getValue()) + "0000"),
            "Recipe placement did not transfer to the input of " + station + ": " + fillRequest);
        this.accept(-1, Slot.inventory(11, 0, 0), new Slot(ingredientSlot, 0, 3, 12));
        this.expectContent(0);
        final Item[] filled = this.expectContent(7);
        check(filled[0].identifier() == diamond(3).identifier() && filled[0].amount() == 3 && filled[1].amount() == 4,
            "Recipe placement did not preserve the fuel at " + station);

        this.receiveInventorySlot(7, 2, BEDROCK_EMERALD, 2, 24);
        this.expectJava(ClientboundPackets26_3.CONTAINER_SET_SLOT).release();
        this.click(7, 2, 0, ContainerInput.PICKUP, Map.of(2, HashedStructuredItem.empty()), hashed("minecraft:emerald", 2));
        check(this.expect(ServerboundBedrockPackets.ITEM_STACK_REQUEST).startsWith("0105010000021a0002"),
            "Withdrawing a furnace result did not use the server-owned output slot");
        this.accept(-3, new Slot(ContainerEnumName.FurnaceResultContainer, 2, 0, 0), Slot.cursor(2, 25));
        this.expectContent(0);
        check(this.expectContent(7)[2].isEmpty() && this.inventory.getHudContainer().getItem(0).amount() == 2,
            "The furnace result was not moved to the cursor");
    }

    private void stonecutterRecipes() throws Exception {
        this.prepareMenus("minecraft:stonecutter_block");
        this.put(new GameRulesStorage(this, new GameRule[0]));
        this.sendStationRecipe("stonecutter", "minecraft:oak_planks", BEDROCK_STICK, 83);
        final ByteBuf recipes = this.expectJava(ClientboundPackets26_3.UPDATE_RECIPES);
        try {
            check(Types.VAR_INT.read(recipes) == 0 && Types.VAR_INT.read(recipes) == 1, "Missing stonecutter recipe list");
        } finally {
            recipes.release();
        }

        this.open(7, ContainerType.STONECUTTER);
        this.expectOpen(7, BedrockProtocol.MAPPINGS.getBedrockToJavaContainers().get(ContainerType.STONECUTTER));
        check(this.expectContent(7).length == 38, "Invalid stonecutter menu size");
        this.updateHud(3, BEDROCK_PLANKS, 2, 10);
        check(this.expectContent(7)[0].amount() == 2, "The stonecutter input did not reach Java slot zero");
        this.receive(Direction.SERVERBOUND, ServerboundPackets26_3.CONTAINER_BUTTON_CLICK, Unpooled.buffer().writeByte(7).writeByte(0));
        check(this.expect(ServerboundBedrockPackets.STONECUTTER_SET_RECIPE).equals("0700"), "Unexpected Bedrock stonecutter selection");
        final HashedStructuredItem stick = hashed("minecraft:stick", 1);
        check(this.expectContent(7)[1].identifier() == stick.identifier(), "Selecting a stonecutter recipe did not produce the expected preview");
        this.expectStationData(7, 0, 0);
        this.click(7, 1, 0, ContainerInput.PICKUP, Map.of(), stick);
        check(this.expect(ServerboundBedrockPackets.ITEM_STACK_REQUEST).startsWith("0101040a0c5301"), "Invalid server-authoritative stonecutter craft");
        this.accept(-1, new Slot(ContainerEnumName.StonecutterInputContainer, 3, 1, 11), Slot.cursor(1, 12));
        this.expectContent(0);
        check(this.expectContent(7)[0].amount() == 1 && this.inventory.getHudContainer().getItem(0).amount() == 1,
            "Stonecutter craft did not consume one ingredient and transfer one output");
    }

    private void smithingRecipes() throws Exception {
        this.prepareMenus("minecraft:smithing_table");
        final List<ItemEntry> items = new ArrayList<>(List.of(menuItems()));
        items.add(itemEntry("netherite_upgrade_smithing_template", 696));
        items.add(itemEntry("diamond_helmet", 350));
        items.add(itemEntry("netherite_ingot", 624));
        items.add(itemEntry("netherite_helmet", 625));
        this.put(new ItemRewriter(this, items.toArray(ItemEntry[]::new)));
        this.put(new GameRulesStorage(this, new GameRule[0]));
        final ByteBuf recipes = Unpooled.buffer().writeZero(6).writeByte(1);
        BedrockTypes.STRING.write(recipes, "netherite_helmet_smithing");
        writeRecipeIngredient(recipes, "minecraft:netherite_upgrade_smithing_template", 0);
        writeRecipeIngredient(recipes, "minecraft:diamond_helmet", 0);
        writeRecipeIngredient(recipes, "minecraft:netherite_ingot", 0);
        writeRecipeItem(recipes, 625, 1);
        BedrockTypes.STRING.write(recipes, "smithing_table");
        BedrockTypes.UNSIGNED_VAR_INT.write(recipes, 86);
        recipes.writeZero(4).writeBoolean(true); // No further entries, clear existing recipes.
        this.receive(Direction.CLIENTBOUND, ClientboundBedrockPackets.CRAFTING_DATA, recipes);
        this.expectJava(ClientboundPackets26_3.UPDATE_RECIPES).release();
        this.expectJava(ClientboundPackets26_3.RECIPE_BOOK_ADD).release();

        this.open(7, ContainerType.SMITHING_TABLE);
        this.expectOpen(7, BedrockProtocol.MAPPINGS.getBedrockToJavaContainers().get(ContainerType.SMITHING_TABLE));
        check(this.expectContent(7).length == 40, "Invalid smithing menu size");
        this.updateHud(51, 350, 1, 21);
        this.expectContent(7);
        this.updateHud(52, 624, 1, 22);
        this.expectContent(7);
        this.updateHud(53, 696, 1, 23);
        final Item[] smithing = this.expectContent(7);
        final HashedStructuredItem result = hashed("minecraft:netherite_helmet", 1);
        check(smithing[0].identifier() == hashed("minecraft:netherite_upgrade_smithing_template", 1).identifier()
            && smithing[1].identifier() == hashed("minecraft:diamond_helmet", 1).identifier()
            && smithing[2].identifier() == hashed("minecraft:netherite_ingot", 1).identifier()
            && smithing[3].identifier() == result.identifier(), "Smithing inputs or result appeared in the wrong slots");

        this.click(7, 3, 0, ContainerInput.PICKUP, Map.of(), result);
        final String craft = this.expect(ServerboundBedrockPackets.ITEM_STACK_REQUEST);
        check(craft.startsWith("0101060a0c5601") && craft.contains("0505013d0035") && craft.contains("050501030033") && craft.contains("050501040034"),
            "Smithing did not consume the server-owned template, base and addition slots: " + craft);
        this.accept(-1, new Slot(ContainerEnumName.SmithingTableTemplateContainer, 53, 0, 0), new Slot(ContainerEnumName.SmithingTableInputContainer, 51, 0, 0),
            new Slot(ContainerEnumName.SmithingTableMaterialContainer, 52, 0, 0), Slot.cursor(1, 24));
        this.expectContent(0);
        check(this.expectContent(7)[3].isEmpty() && this.inventory.getHudContainer().getItem(0).identifier() == 625,
            "Smithing did not transfer the confirmed helmet to the cursor");
    }

    private void expectStationData(final int containerId, final int property, final int value) {
        final ByteBuf data = this.expectJava(ClientboundPackets26_3.CONTAINER_SET_DATA);
        try {
            check(Types.VAR_INT.read(data) == containerId && data.readShort() == property && data.readShort() == value && !data.isReadable(),
                "Invalid station property " + property);
        } finally {
            data.release();
        }
    }

    private void sendStationRecipe(final String station, final String ingredient, final int output, final int networkId) throws Exception {
        final ByteBuf packet = Unpooled.buffer().writeByte(0).writeByte(1);
        BedrockTypes.STRING.write(packet, station + "_test_recipe");
        packet.writeByte(1);
        writeRecipeIngredient(packet, ingredient, 0);
        packet.writeByte(1);
        writeRecipeItem(packet, output, 1);
        packet.writeZero(16);
        BedrockTypes.STRING.write(packet, station);
        packet.writeByte(0).writeBoolean(false); // Priority, unlock requirement.
        BedrockTypes.UNSIGNED_VAR_INT.write(packet, networkId);
        packet.writeZero(9).writeBoolean(true); // Other recipe lists and clear flag.
        this.receive(Direction.CLIENTBOUND, ClientboundBedrockPackets.CRAFTING_DATA, packet);
    }

    private static void writeShapedRecipe(final ByteBuf packet, final String name, final int item, final int count, final int networkId, final String... rows) {
        final int width = rows[0].length();
        final int height = rows.length;
        BedrockTypes.STRING.write(packet, name);
        BedrockTypes.VAR_INT.write(packet, width);
        BedrockTypes.VAR_INT.write(packet, height);
        BedrockTypes.UNSIGNED_VAR_INT.write(packet, width * height);
        for (String row : rows) {
            for (int column = 0; column < width; column++) {
                final char ingredient = row.charAt(column);
                switch (ingredient) {
                    case 'P' -> {
                        packet.writeByte(1);
                        BedrockTypes.STRING.write(packet, "item_tag");
                        BedrockTypes.STRING.write(packet, "minecraft:planks");
                        BedrockTypes.VAR_INT.write(packet, 32767);
                    }
                    case 'S' -> {
                        packet.writeByte(1);
                        BedrockTypes.STRING.write(packet, "name");
                        BedrockTypes.STRING.write(packet, "minecraft:stick");
                        packet.writeByte(0);
                    }
                    case ' ' -> packet.writeByte(0).writeByte(0);
                    default -> throw new IllegalArgumentException("Unknown recipe ingredient " + ingredient);
                }
                BedrockTypes.VAR_INT.write(packet, ingredient == ' ' ? 0 : 1);
            }
        }
        packet.writeByte(1);
        writeRecipeItem(packet, item, count);
        writeRecipeEnd(packet, true, networkId);
    }

    private static void writeRecipeItem(final ByteBuf packet, final int id, final int count) {
        BedrockTypes.VAR_INT.write(packet, id);
        packet.writeShortLE(count).writeByte(0).writeByte(0).writeByte(0); // Metadata, block state and user data.
    }

    private static void writeRecipeEnd(final ByteBuf packet, final boolean shaped, final int networkId) {
        packet.writeZero(16);
        BedrockTypes.STRING.write(packet, "crafting_table");
        packet.writeByte(0); // Priority.
        if (shaped) {
            packet.writeBoolean(true); // Symmetrical.
        }
        packet.writeBoolean(false); // No unlock requirement.
        BedrockTypes.UNSIGNED_VAR_INT.write(packet, networkId);
    }

    private void sendOffers(final int uses) throws Exception {
        final ByteBuf packet = Unpooled.buffer().writeByte(8).writeByte(ContainerType.TRADE.getValue());
        BedrockTypes.VAR_INT.write(packet, 3); // Offers.
        BedrockTypes.VAR_INT.write(packet, 0); // Current tier.
        BedrockTypes.VAR_LONG.write(packet, 2L);
        BedrockTypes.VAR_LONG.write(packet, 1L);
        BedrockTypes.STRING.write(packet, "Librarian");
        packet.writeBoolean(true).writeBoolean(true);
        final CompoundTag tag = new CompoundTag();
        final ListTag<CompoundTag> recipes = new ListTag<>(CompoundTag.class);
        recipes.add(offer(3, 0, uses, 2, false));
        recipes.add(offer(4, 0, 0, 1, true));
        recipes.add(offer(5, 1, 0, 1, false));
        tag.put("Recipes", recipes);
        BedrockTypes.NETWORK_TAG.write(packet, tag);
        this.receive(Direction.CLIENTBOUND, ClientboundBedrockPackets.UPDATE_TRADE, packet);
    }

    private static CompoundTag offer(final int networkId, final int tier, final int uses, final int diamondCount, final boolean secondCost) {
        final CompoundTag offer = new CompoundTag();
        offer.putInt("netId", networkId);
        offer.putInt("tier", tier);
        offer.putInt("uses", uses);
        offer.putInt("maxUses", 1);
        offer.putInt("buyCountA", 1);
        offer.put("buyA", itemTag("diamond", diamondCount));
        if (secondCost) {
            offer.putInt("buyCountB", 1);
            offer.put("buyB", itemTag("emerald", 1));
        }
        offer.put("sell", itemTag(secondCost ? "stick" : "emerald", 1));
        return offer;
    }

    private static CompoundTag itemTag(final String name, final int count) {
        final CompoundTag item = new CompoundTag();
        item.putString("Name", "minecraft:" + name);
        item.putByte("Count", (byte) count);
        item.putShort("Damage", (short) 0);
        return item;
    }

    private void queuedMove() throws Exception {
        this.setItem(14, BEDROCK_DIAMOND, 5, 46);
        this.click(14, 0, ContainerInput.PICKUP, Map.of(14, HashedStructuredItem.empty()), diamond(5));
        this.expect(ServerboundBedrockPackets.INTERACT);
        this.click(37, 0, ContainerInput.PICKUP, Map.of(37, diamond(5)), HashedStructuredItem.empty());
        check(this.sent.isEmpty(), "Clicks must wait for the Bedrock inventory screen");
        this.open();
        final String take = this.expect(ServerboundBedrockPackets.ITEM_STACK_REQUEST);
        check(take.equals("0101010000051d000e2e0000003b00000000000000ffffffff"), "Unexpected Bedrock 2225 take request: " + take);
        check(this.inventory.getInventoryContainer().getItem(14).amount() == 5, "Unacknowledged take changed the inventory mirror");
        this.receive(Direction.SERVERBOUND, ServerboundPackets26_3.CONTAINER_CLOSE, Unpooled.buffer().writeByte(0));
        check(this.sent.isEmpty(), "Closing interrupted an outstanding click");
        this.receive(Direction.CLIENTBOUND, ClientboundBedrockPackets.ITEM_STACK_RESPONSE, Unpooled.wrappedBuffer(ByteBufUtil.decodeHexDump(
            "01000101021d00010e0e00000000003b0001000005019a01000000"
        )));
        final String place = this.expect(ServerboundBedrockPackets.ITEM_STACK_REQUEST);
        check(place.equals("0105010101053b00004d0000001c00010000000000ffffffff"), "Place must use the acknowledged cursor stack ID: " + place);
        this.accept(-3, Slot.cursor(0, 0), Slot.hotbar(1, 5, 83));
        this.expect(ServerboundBedrockPackets.CONTAINER_CLOSE);
        check(this.inventory.getInventoryContainer().getItem(14).isEmpty(), "The source was not cleared");
        check(this.inventory.getInventoryContainer().getItem(1).netId() == 83, "The destination has the wrong network stack ID");
        check(this.inventory.getHudContainer().getItem(0).isEmpty(), "The cursor was not cleared");
    }

    private void splitRejectAndClose() throws Exception {
        this.open();
        this.setItem(14, BEDROCK_DIAMOND, 5, 46);
        this.click(14, 1, ContainerInput.PICKUP, Map.of(14, diamond(2)), diamond(3));
        check(this.expect(ServerboundBedrockPackets.ITEM_STACK_REQUEST).startsWith("010101000003"), "Right-click must take the larger half");
        this.accept(-1, Slot.inventory(14, 2, 79), Slot.cursor(3, 80));
        this.click(37, 1, ContainerInput.PICKUP, Map.of(37, diamond(1)), diamond(2));
        this.expect(ServerboundBedrockPackets.ITEM_STACK_REQUEST);
        this.click(38, 0, ContainerInput.PICKUP, Map.of(38, diamond(2)), HashedStructuredItem.empty());
        final int correctionsBefore = this.corrections;
        this.receive(Direction.CLIENTBOUND, ClientboundBedrockPackets.ITEM_STACK_RESPONSE, Unpooled.buffer()
            .writeByte(1).writeByte(ItemStackNetResult.CannotPlaceItem.getValue()).writeByte(5).writeBoolean(false));
        check(this.sent.isEmpty(), "A queued click was replayed after its prerequisite failed");
        check(this.inventory.getInventoryContainer().getItem(1).isEmpty(), "Rejected placement changed the destination");
        check(this.inventory.getHudContainer().getItem(0).amount() == 3 && this.corrections > correctionsBefore, "Rejected placement did not restore the Java cursor");

        this.receive(Direction.SERVERBOUND, ServerboundPackets26_3.CONTAINER_CLOSE, Unpooled.buffer().writeByte(0));
        this.expect(ServerboundBedrockPackets.ITEM_STACK_REQUEST);
        check(this.sent.isEmpty(), "The window closed before the cursor was returned");
        this.accept(-5, Slot.inventory(14, 5, 82), Slot.cursor(0, 0));
        check(this.expect(ServerboundBedrockPackets.CONTAINER_CLOSE).equals("05ff00"), "Close must address the open Bedrock inventory");
        check(this.inventory.getInventoryContainer().getItem(14).amount() == 5, "Closing did not return the held stack");
    }

    private void shiftMoveAndSwap() throws Exception {
        this.open();
        this.setItem(14, BEDROCK_DIAMOND, 8, 53);
        this.setItem(1, BEDROCK_DIAMOND, 63, 54);
        this.click(14, 0, ContainerInput.QUICK_MOVE, Map.of(14, HashedStructuredItem.empty(), 37, diamond(64), 38, diamond(7)), HashedStructuredItem.empty());
        final String shift = this.expect(ServerboundBedrockPackets.ITEM_STACK_REQUEST);
        check(shift.startsWith("010102") && shift.contains("1d000effffffff"), "Second transfer must use the current request ID");
        this.accept(-1, Slot.inventory(14, 0, 0), Slot.hotbar(1, 64, 55), Slot.hotbar(2, 7, 56));
        check(this.inventory.getInventoryContainer().getItem(1).amount() == 64 && this.inventory.getInventoryContainer().getItem(2).amount() == 7, "Shift-click did not merge and move the right amounts");

        this.setItem(14, BEDROCK_EMERALD, 2, 57);
        this.click(14, 2, ContainerInput.SWAP, Map.of(14, diamond(7), 38, hashed("minecraft:emerald", 2)), HashedStructuredItem.empty());
        check(this.expect(ServerboundBedrockPackets.ITEM_STACK_REQUEST).startsWith("0105010202"), "The hotbar key must issue a swap");
        this.accept(-3, Slot.inventory(14, 7, 58), Slot.hotbar(2, 2, 59));
        check(this.inventory.getInventoryContainer().getItem(2).identifier() == BEDROCK_EMERALD, "The swap lost the item identity");
    }

    private void concurrentServerUpdate() throws Exception {
        this.open();
        this.setItem(14, BEDROCK_DIAMOND, 5, 46);
        this.click(14, 0, ContainerInput.PICKUP, Map.of(14, HashedStructuredItem.empty()), diamond(5));
        this.expect(ServerboundBedrockPackets.ITEM_STACK_REQUEST);
        this.setItem(14, BEDROCK_EMERALD, 2, 47);
        this.accept(-1, Slot.inventory(14, 0, 0), Slot.cursor(5, 77));
        this.expect(ServerboundBedrockPackets.INVENTORY_TRANSACTION);
        check(this.inventory.getInventoryContainer().getItem(14).identifier() == BEDROCK_EMERALD, "A click reply overwrote a newer server slot update");
        check(this.inventory.getHudContainer().getItem(0).isEmpty(), "The reply was applied only partially");
    }

    private void open() throws Exception {
        this.open(5, ContainerType.INVENTORY);
    }

    private void open(final int id, final ContainerType type) throws Exception {
        final ByteBuf packet = Unpooled.buffer().writeByte(id).writeByte(type.getValue());
        BedrockTypes.BLOCK_POSITION.write(packet, TARGET);
        BedrockTypes.VAR_LONG.write(packet, 1L);
        this.receive(Direction.CLIENTBOUND, ClientboundBedrockPackets.CONTAINER_OPEN, packet);
    }

    private void click(final int slot, final int button, final ContainerInput input, final Map<Integer, HashedStructuredItem> slots, final HashedStructuredItem cursor) throws Exception {
        this.click(0, slot, button, input, slots, cursor);
    }

    private void click(final int container, final int slot, final int button, final ContainerInput input, final Map<Integer, HashedStructuredItem> slots, final HashedStructuredItem cursor) throws Exception {
        final ByteBuf packet = Unpooled.buffer();
        Types.VAR_INT.write(packet, container);
        packet.writeByte(0).writeShort(slot).writeByte(button).writeByte(input.ordinal()).writeByte(slots.size());
        for (Map.Entry<Integer, HashedStructuredItem> entry : slots.entrySet()) {
            packet.writeShort(entry.getKey());
            Types.HASHED_ITEM.write(packet, entry.getValue());
        }
        Types.HASHED_ITEM.write(packet, cursor);
        this.receive(Direction.SERVERBOUND, ServerboundPackets26_3.CONTAINER_CLICK, packet);
    }

    private void closeScreen(final int container) throws Exception {
        final ByteBuf packet = Unpooled.buffer();
        Types.VAR_INT.write(packet, container);
        this.receive(Direction.SERVERBOUND, ServerboundPackets26_3.CONTAINER_CLOSE, packet);
    }

    private void accept(final int requestId, final Slot... slots) throws Exception {
        final ByteBuf packet = Unpooled.buffer().writeByte(1).writeByte(0);
        BedrockTypes.VAR_INT.write(packet, requestId);
        packet.writeBoolean(true).writeByte(slots.length);
        for (Slot slot : slots) {
            packet.writeByte(slot.name.getValue()).writeBoolean(false).writeByte(1).writeByte(slot.index).writeByte(slot.index).writeByte(slot.amount).writeBoolean(slot.id != 0);
            if (slot.id != 0) {
                BedrockTypes.VAR_INT.write(packet, slot.id);
            }
            packet.writeByte(0).writeBoolean(false).writeByte(0);
        }
        this.receive(Direction.CLIENTBOUND, ClientboundBedrockPackets.ITEM_STACK_RESPONSE, packet);
    }

    private void receive(final Direction direction, final PacketType type, final ByteBuf packet) throws Exception {
        try {
            final PacketWrapperImpl wrapper = new PacketWrapperImpl(type, packet, this);
            this.protocol.transform(direction, this.getProtocolInfo().getState(direction), wrapper);
            if (!wrapper.isCancelled()) {
                final ByteBuf translated = Unpooled.buffer();
                try {
                    wrapper.writeToBuffer(translated);
                    if (direction == Direction.CLIENTBOUND) {
                        this.captureJava(translated);
                    } else {
                        this.sent.addLast(new SentPacket(Types.VAR_INT.readPrimitive(translated), ByteBufUtil.hexDump(translated)));
                    }
                } finally {
                    translated.release();
                }
            }
        } catch (final CancelException ignored) {
            // The proxy consumed the original packet.
        } finally {
            packet.release();
        }
    }

    private String expect(final ServerboundBedrockPackets type) {
        final SentPacket packet = this.sent.pollFirst();
        check(packet != null && packet.id == type.getId(), "Expected " + type + ", got " + packet);
        return packet.body;
    }

    private void expectRequest(final String expected) {
        final String request = this.expect(ServerboundBedrockPackets.ITEM_STACK_REQUEST);
        check(request.equals(expected), "Unexpected Bedrock inventory request: " + request);
    }

    private ByteBuf expectJava(final ClientboundPackets26_3 type) {
        final SentPacket packet = this.sentToJava.pollFirst();
        check(packet != null && packet.id == type.getId(), "Expected Java " + type + ", got " + packet);
        return Unpooled.wrappedBuffer(ByteBufUtil.decodeHexDump(packet.body));
    }

    private void expectOpen(final int container, final int type) {
        final ByteBuf packet = this.expectJava(ClientboundPackets26_3.OPEN_SCREEN);
        try {
            check(Types.VAR_INT.read(packet) == container && Types.VAR_INT.read(packet) == type, "Incorrect Java screen ID or type");
        } finally {
            packet.release();
        }
    }

    private Item[] expectContent(final int container) {
        final ByteBuf packet = this.expectJava(ClientboundPackets26_3.CONTAINER_SET_CONTENT);
        try {
            check(Types.VAR_INT.read(packet) == container, "Incorrect container receiving the contents");
            Types.VAR_INT.read(packet);
            return VersionedTypes.V26_3.itemArray.read(packet);
        } finally {
            packet.release();
        }
    }

    private void setItem(final int slot, final int identifier, final int amount, final int stackId) {
        final BedrockItem item = new BedrockItem(identifier, (short) 0, (byte) amount);
        item.setNetId(stackId);
        this.inventory.getInventoryContainer().setItem(slot, item);
    }

    private static HashedStructuredItem diamond(final int count) {
        return hashed("minecraft:diamond", count);
    }

    private static HashedStructuredItem hashed(final String identifier, final int count) {
        return new HashedStructuredItem(BedrockProtocol.MAPPINGS.getJavaItems().get(identifier), count);
    }

    private static void check(final boolean condition, final String message) {
        if (!condition) {
            throw new AssertionError(message);
        }
    }

    @Override
    public void sendRawPacketToServer(final ByteBuf packet) {
        try {
            this.sent.addLast(new SentPacket(Types.VAR_INT.readPrimitive(packet), ByteBufUtil.hexDump(packet)));
        } finally {
            packet.release();
        }
    }

    @Override
    public void sendRawPacket(final ByteBuf packet) {
        try {
            this.captureJava(packet);
        } finally {
            packet.release();
        }
    }

    private void captureJava(final ByteBuf packet) {
        this.corrections++;
        this.sentToJava.addLast(new SentPacket(Types.VAR_INT.readPrimitive(packet), ByteBufUtil.hexDump(packet)));
    }

    @Override
    public void close() {
        ((EmbeddedChannel) this.getChannel()).finishAndReleaseAll();
    }

    private record SentPacket(int id, String body) {
    }

    private record Slot(ContainerEnumName name, int index, int amount, int id) {

        static Slot crafting(final int index, final int amount, final int id) {
            return new Slot(ContainerEnumName.CraftingInputContainer, index, amount, id);
        }

        static Slot inventory(final int index, final int amount, final int id) {
            return new Slot(ContainerEnumName.InventoryContainer, index, amount, id);
        }

        static Slot hotbar(final int index, final int amount, final int id) {
            return new Slot(ContainerEnumName.HotbarContainer, index, amount, id);
        }

        static Slot cursor(final int amount, final int id) {
            return new Slot(ContainerEnumName.CursorContainer, 0, amount, id);
        }

    }

}
