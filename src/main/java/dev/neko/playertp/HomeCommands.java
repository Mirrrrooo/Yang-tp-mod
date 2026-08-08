package dev.neko.playertp;

import com.mojang.brigadier.CommandDispatcher;
import com.mojang.brigadier.arguments.StringArgumentType;
import com.mojang.brigadier.exceptions.CommandSyntaxException;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.commands.SharedSuggestionProvider;
import net.minecraft.core.registries.Registries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.game.ClientboundSetExperiencePacket;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.SimpleMenuProvider;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.ChestMenu;
import net.minecraft.world.inventory.ClickType;
import net.minecraft.world.inventory.MenuType;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.saveddata.SavedData;
import net.minecraftforge.registries.ForgeRegistries;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

final class HomeCommands {
    private static final String DEFAULT_HOME = "home";
    private static final String DEFAULT_ICON = "minecraft:compass";
    private static final int MAX_HOMES = 10;
    private static final int MAX_NAME_LENGTH = 32;

    private HomeCommands() {
    }

    static void register(CommandDispatcher<CommandSourceStack> dispatcher) {
        dispatcher.register(Commands.literal("sethome")
                .requires(source -> source.hasPermission(0))
                .executes(context -> setHome(context.getSource(), DEFAULT_HOME))
                .then(Commands.argument("name", StringArgumentType.word())
                        .executes(context -> setHome(
                                context.getSource(), StringArgumentType.getString(context, "name")
                        ))));

        dispatcher.register(Commands.literal("home")
                .requires(source -> source.hasPermission(0))
                .executes(context -> goHome(context.getSource(), DEFAULT_HOME))
                .then(Commands.argument("name", StringArgumentType.word())
                        .suggests((context, builder) -> SharedSuggestionProvider.suggest(
                                data(context.getSource().getServer())
                                        .homesFor(context.getSource().getEntity() == null
                                                ? null
                                                : context.getSource().getEntity().getUUID())
                                        .keySet(),
                                builder
                        ))
                        .executes(context -> goHome(
                                context.getSource(), StringArgumentType.getString(context, "name")
                        ))));

        dispatcher.register(Commands.literal("homes")
                .requires(source -> source.hasPermission(0))
                .executes(context -> openHomes(context.getSource())));

        dispatcher.register(Commands.literal("delhome")
                .requires(source -> source.hasPermission(0))
                .executes(context -> deleteHome(context.getSource(), DEFAULT_HOME))
                .then(Commands.argument("name", StringArgumentType.word())
                        .suggests((context, builder) -> SharedSuggestionProvider.suggest(
                                data(context.getSource().getServer())
                                        .homesFor(context.getSource().getEntity() == null
                                                ? null
                                                : context.getSource().getEntity().getUUID())
                                        .keySet(),
                                builder
                        ))
                        .executes(context -> deleteHome(
                                context.getSource(), StringArgumentType.getString(context, "name")
                        ))));

        dispatcher.register(Commands.literal("back")
                .requires(source -> source.hasPermission(0))
                .executes(context -> goBack(context.getSource())));

        dispatcher.register(Commands.literal("yhelp")
                .requires(source -> source.hasPermission(0))
                .executes(context -> showHelp(context.getSource())));
    }

    private static int setHome(CommandSourceStack source, String name) throws CommandSyntaxException {
        ServerPlayer player = source.getPlayerOrException();
        if (name.length() > MAX_NAME_LENGTH) {
            source.sendFailure(text("\u5bb6\u7684\u540d\u79f0\u4e0d\u80fd\u8d85\u8fc7 32 \u4e2a\u5b57\u7b26"));
            return 0;
        }

        HomeSavedData data = data(source.getServer());
        Map<String, HomePosition> homes = data.homesFor(player.getUUID());
        if (!homes.containsKey(name) && homes.size() >= MAX_HOMES) {
            source.sendFailure(text("\u4f60\u6700\u591a\u53ea\u80fd\u4fdd\u5b58 10 \u4e2a\u5bb6"));
            return 0;
        }

        HomePosition oldHome = homes.get(name);
        homes.put(name, new HomePosition(
                player.serverLevel().dimension().location().toString(),
                player.getX(), player.getY(), player.getZ(),
                player.getYRot(), player.getXRot(),
                oldHome == null ? DEFAULT_ICON : oldHome.icon()
        ));
        data.setDirty();
        source.sendSuccess(() -> text("\u5df2\u4fdd\u5b58\u5bb6\uff1a" + name), false);
        return 1;
    }

    private static int goHome(CommandSourceStack source, String name) throws CommandSyntaxException {
        ServerPlayer player = source.getPlayerOrException();
        HomePosition home = data(source.getServer()).homesFor(player.getUUID()).get(name);
        if (home == null) {
            source.sendFailure(text("\u627e\u4e0d\u5230\u5bb6\uff1a" + name + "\uff0c\u8bf7\u5148\u4f7f\u7528 /sethome " + name));
            return 0;
        }

        ResourceLocation dimensionId = ResourceLocation.tryParse(home.dimension());
        ServerLevel level = dimensionId == null ? null : source.getServer().getLevel(
                ResourceKey.create(Registries.DIMENSION, dimensionId)
        );
        if (level == null) {
            source.sendFailure(text("\u5bb6\u6240\u5728\u7684\u7ef4\u5ea6\u5df2\u4e0d\u5b58\u5728\uff1a" + name));
            return 0;
        }

        rememberBack(player);
        teleport(player, level, home);
        source.sendSuccess(() -> text("\u5df2\u56de\u5230\u5bb6\uff1a" + name), false);
        return 1;
    }

    private static int goBack(CommandSourceStack source) throws CommandSyntaxException {
        ServerPlayer player = source.getPlayerOrException();
        HomeSavedData data = data(source.getServer());
        HomePosition back = data.backFor(player.getUUID());
        if (back == null) {
            source.sendFailure(text("\u6ca1\u6709\u53ef\u4ee5\u8fd4\u56de\u7684\u4f20\u9001\u70b9\u6216\u6b7b\u4ea1\u70b9"));
            return 0;
        }

        ServerLevel level = findLevel(source.getServer(), back);
        if (level == null) {
            source.sendFailure(text("\u8fd4\u56de\u70b9\u6240\u5728\u7684\u7ef4\u5ea6\u5df2\u4e0d\u5b58\u5728"));
            return 0;
        }

        HomePosition current = positionOf(player);
        data.setBack(player.getUUID(), current);
        teleport(player, level, back);
        source.sendSuccess(() -> text("\u5df2\u8fd4\u56de\u4e0a\u4e00\u4e2a\u4f4d\u7f6e"), false);
        return 1;
    }

    private static int openHomes(CommandSourceStack source) throws CommandSyntaxException {
        ServerPlayer player = source.getPlayerOrException();
        Map<String, HomePosition> homes = data(source.getServer()).homesFor(player.getUUID());
        if (homes.isEmpty()) {
            source.sendFailure(text("\u4f60\u8fd8\u6ca1\u6709\u4fdd\u5b58\u4efb\u4f55\u5bb6\uff0c\u8bf7\u4f7f\u7528 /sethome"));
            return 0;
        }

        List<String> homeNames = new ArrayList<>(homes.keySet());
        SimpleContainer container = new SimpleContainer(27);
        for (int index = 0; index < homeNames.size(); index++) {
            HomePosition home = homes.get(homeNames.get(index));
            ResourceLocation iconId = ResourceLocation.tryParse(home.icon());
            ItemStack icon = iconId == null || !ForgeRegistries.ITEMS.containsKey(iconId)
                    ? new ItemStack(Items.COMPASS)
                    : new ItemStack(ForgeRegistries.ITEMS.getValue(iconId));
            if (icon.isEmpty()) {
                icon = new ItemStack(Items.COMPASS);
            }
            icon.setHoverName(text(homeNames.get(index) + " [\u5de6\u952e\u4f20\u9001 | \u53f3\u952e\u7f16\u8f91]"));
            container.setItem(index, icon);
        }

        player.openMenu(new SimpleMenuProvider(
                (containerId, inventory, ignored) -> new HomesMenu(
                        containerId, inventory, container, homeNames
                ),
                text("Yang\u306etp - Homes (" + homes.size() + "/10)")
        ));
        return homes.size();
    }

    private static void openHomeEditor(ServerPlayer player, String homeName) {
        HomePosition home = data(player.getServer()).homesFor(player.getUUID()).get(homeName);
        if (home == null) {
            player.sendSystemMessage(text("\u627e\u4e0d\u5230\u5bb6\uff1a" + homeName));
            return;
        }

        SimpleContainer container = new SimpleContainer(27);
        ItemStack instruction = new ItemStack(Items.PAPER);
        instruction.setHoverName(text("\u70b9\u51fb\u4e0b\u65b9\u80cc\u5305\u4e2d\u7684\u7269\u54c1\u66f4\u6362\u56fe\u6807"));
        container.setItem(11, instruction);

        ResourceLocation iconId = ResourceLocation.tryParse(home.icon());
        ItemStack currentIcon = iconId == null || !ForgeRegistries.ITEMS.containsKey(iconId)
                ? new ItemStack(Items.COMPASS)
                : new ItemStack(ForgeRegistries.ITEMS.getValue(iconId));
        if (currentIcon.isEmpty()) {
            currentIcon = new ItemStack(Items.COMPASS);
        }
        currentIcon.setHoverName(text("\u5f53\u524d\u56fe\u6807\uff1a" + homeName));
        container.setItem(15, currentIcon);

        player.openMenu(new SimpleMenuProvider(
                (containerId, inventory, ignored) -> new HomeEditMenu(
                        containerId, inventory, container, homeName
                ),
                text("\u7f16\u8f91 Home\uff1a" + homeName)
        ));
    }

    private static int deleteHome(CommandSourceStack source, String name) throws CommandSyntaxException {
        ServerPlayer player = source.getPlayerOrException();
        HomeSavedData data = data(source.getServer());
        Map<String, HomePosition> homes = data.homesFor(player.getUUID());
        if (homes.remove(name) == null) {
            source.sendFailure(text("\u627e\u4e0d\u5230\u5bb6\uff1a" + name));
            return 0;
        }

        data.setDirty();
        source.sendSuccess(() -> text("\u5df2\u5220\u9664\u5bb6\uff1a" + name), false);
        return 1;
    }

    private static boolean setHomeIcon(ServerPlayer player, String name, ItemStack selectedItem) {
        HomeSavedData data = data(player.getServer());
        Map<String, HomePosition> homes = data.homesFor(player.getUUID());
        HomePosition home = homes.get(name);
        if (home == null) {
            player.sendSystemMessage(text("\u627e\u4e0d\u5230\u5bb6\uff1a" + name));
            return false;
        }

        if (selectedItem.isEmpty()) {
            return false;
        }

        ResourceLocation iconId = ForgeRegistries.ITEMS.getKey(selectedItem.getItem());
        if (iconId == null) {
            player.sendSystemMessage(text("\u65e0\u6cd5\u8bc6\u522b\u8fd9\u4e2a\u7269\u54c1\u7684\u6ce8\u518c\u540d"));
            return false;
        }

        String icon = iconId.toString();
        homes.put(name, new HomePosition(
                home.dimension(), home.x(), home.y(), home.z(), home.yaw(), home.pitch(), icon
        ));
        data.setDirty();
        player.sendSystemMessage(text("\u5df2\u66f4\u6362\u5bb6\u7684\u56fe\u6807\uff1a" + name));
        return true;
    }

    private static int showHelp(CommandSourceStack source) {
        source.sendSuccess(() -> text(
                "\u00a76===== Yang\u306etp \u6307\u4ee4\u5e2e\u52a9 =====\n"
                        + "\u00a7e/htp <\u73a9\u5bb6\u540d> \u00a7f- \u4f20\u9001\u5230\u6307\u5b9a\u7684\u5728\u7ebf\u73a9\u5bb6\n"
                        + "\u00a7e/sethome \u00a7f- \u4fdd\u5b58\u9ed8\u8ba4\u5bb6\n"
                        + "\u00a7e/sethome <\u540d\u79f0> \u00a7f- \u4fdd\u5b58\u547d\u540d\u7684\u5bb6\uff0c\u6700\u591a 10 \u4e2a\n"
                        + "\u00a7e/home [\u540d\u79f0] \u00a7f- \u56de\u5230\u9ed8\u8ba4\u5bb6\u6216\u6307\u5b9a\u7684\u5bb6\n"
                        + "\u00a7e/homes \u00a7f- \u6253\u5f00\u5bb6\u7684\u4f20\u9001\u754c\u9762\n"
                        + "\u00a7e/delhome [\u540d\u79f0] \u00a7f- \u5220\u9664\u9ed8\u8ba4\u5bb6\u6216\u6307\u5b9a\u7684\u5bb6\n"
                        + "\u00a7e/back \u00a7f- \u8fd4\u56de\u4e0a\u4e00\u4e2a\u4f20\u9001\u70b9\u6216\u6b7b\u4ea1\u70b9\n"
                        + "\u00a7e/yhelp \u00a7f- \u663e\u793a\u672c\u5e2e\u52a9"
        ), false);
        return 1;
    }

    private static Component text(String value) {
        return Component.literal(value);
    }

    static void rememberBack(ServerPlayer player) {
        data(player.getServer()).setBack(player.getUUID(), positionOf(player));
    }

    private static HomePosition positionOf(ServerPlayer player) {
        return new HomePosition(
                player.serverLevel().dimension().location().toString(),
                player.getX(), player.getY(), player.getZ(),
                player.getYRot(), player.getXRot(), DEFAULT_ICON
        );
    }

    private static ServerLevel findLevel(MinecraftServer server, HomePosition position) {
        ResourceLocation dimensionId = ResourceLocation.tryParse(position.dimension());
        return dimensionId == null ? null : server.getLevel(
                ResourceKey.create(Registries.DIMENSION, dimensionId)
        );
    }

    private static void teleport(ServerPlayer player, ServerLevel level, HomePosition position) {
        player.teleportTo(level, position.x(), position.y(), position.z(), position.yaw(), position.pitch());
        syncExperience(player);
    }

    static void syncExperience(ServerPlayer player) {
        player.connection.send(new ClientboundSetExperiencePacket(
                player.experienceProgress,
                player.totalExperience,
                player.experienceLevel
        ));
    }

    private static HomeSavedData data(MinecraftServer server) {
        return server.overworld().getDataStorage().computeIfAbsent(
                HomeSavedData::load, HomeSavedData::new, "player_tp_homes"
        );
    }

    private record HomePosition(
            String dimension, double x, double y, double z, float yaw, float pitch, String icon
    ) {
    }

    private static final class HomesMenu extends ChestMenu {
        private final List<String> homeNames;

        HomesMenu(int containerId, Inventory inventory, SimpleContainer container, List<String> homeNames) {
            super(MenuType.GENERIC_9x3, containerId, inventory, container, 3);
            this.homeNames = List.copyOf(homeNames);
        }

        @Override
        public void clicked(int slotId, int button, ClickType clickType, Player player) {
            if (clickType != ClickType.PICKUP || slotId < 0 || slotId >= homeNames.size()
                    || !(player instanceof ServerPlayer serverPlayer)) {
                return;
            }

            String homeName = homeNames.get(slotId);
            serverPlayer.closeContainer();
            if (button == 1) {
                openHomeEditor(serverPlayer, homeName);
                return;
            }
            try {
                goHome(serverPlayer.createCommandSourceStack(), homeName);
            } catch (CommandSyntaxException exception) {
                serverPlayer.sendSystemMessage(text("\u4f20\u9001\u5931\u8d25\uff0c\u8bf7\u91cd\u8bd5"));
            }
        }

        @Override
        public ItemStack quickMoveStack(Player player, int slotId) {
            return ItemStack.EMPTY;
        }
    }

    private static final class HomeEditMenu extends ChestMenu {
        private final String homeName;

        HomeEditMenu(int containerId, Inventory inventory, SimpleContainer container, String homeName) {
            super(MenuType.GENERIC_9x3, containerId, inventory, container, 3);
            this.homeName = homeName;
        }

        @Override
        public void clicked(int slotId, int button, ClickType clickType, Player player) {
            if (clickType != ClickType.PICKUP || slotId < 27 || slotId >= slots.size()
                    || !(player instanceof ServerPlayer serverPlayer)) {
                return;
            }

            ItemStack selectedItem = getSlot(slotId).getItem();
            if (setHomeIcon(serverPlayer, homeName, selectedItem)) {
                serverPlayer.closeContainer();
                try {
                    openHomes(serverPlayer.createCommandSourceStack());
                } catch (CommandSyntaxException exception) {
                    serverPlayer.sendSystemMessage(text("\u754c\u9762\u5237\u65b0\u5931\u8d25\uff0c\u8bf7\u91cd\u65b0\u8f93\u5165 /homes"));
                }
            }
        }

        @Override
        public ItemStack quickMoveStack(Player player, int slotId) {
            return ItemStack.EMPTY;
        }
    }

    private static final class HomeSavedData extends SavedData {
        private final Map<UUID, Map<String, HomePosition>> playerHomes = new LinkedHashMap<>();
        private final Map<UUID, HomePosition> backPositions = new LinkedHashMap<>();

        Map<String, HomePosition> homesFor(UUID playerId) {
            if (playerId == null) {
                return Map.of();
            }
            return playerHomes.computeIfAbsent(playerId, ignored -> new LinkedHashMap<>());
        }

        HomePosition backFor(UUID playerId) {
            return backPositions.get(playerId);
        }

        void setBack(UUID playerId, HomePosition position) {
            homesFor(playerId);
            backPositions.put(playerId, position);
            setDirty();
        }

        static HomeSavedData load(CompoundTag root) {
            HomeSavedData data = new HomeSavedData();
            ListTag players = root.getList("Players", Tag.TAG_COMPOUND);
            for (Tag playerElement : players) {
                CompoundTag playerTag = (CompoundTag) playerElement;
                if (!playerTag.hasUUID("Id")) {
                    continue;
                }
                Map<String, HomePosition> homes = data.homesFor(playerTag.getUUID("Id"));
                if (playerTag.contains("Back", Tag.TAG_COMPOUND)) {
                    data.backPositions.put(playerTag.getUUID("Id"), readPosition(playerTag.getCompound("Back")));
                }
                ListTag homeList = playerTag.getList("Homes", Tag.TAG_COMPOUND);
                for (Tag homeElement : homeList) {
                    CompoundTag home = (CompoundTag) homeElement;
                    String name = home.getString("Name");
                    if (!name.isEmpty() && homes.size() < MAX_HOMES) {
                        homes.put(name, readPosition(home));
                    }
                }
            }
            return data;
        }

        @Override
        public CompoundTag save(CompoundTag root) {
            ListTag players = new ListTag();
            playerHomes.forEach((playerId, homes) -> {
                CompoundTag playerTag = new CompoundTag();
                playerTag.putUUID("Id", playerId);
                HomePosition back = backPositions.get(playerId);
                if (back != null) {
                    playerTag.put("Back", writePosition(new CompoundTag(), back));
                }
                ListTag homeList = new ListTag();
                homes.forEach((name, position) -> {
                    CompoundTag home = new CompoundTag();
                    home.putString("Name", name);
                    homeList.add(writePosition(home, position));
                });
                playerTag.put("Homes", homeList);
                players.add(playerTag);
            });
            root.put("Players", players);
            return root;
        }

        private static HomePosition readPosition(CompoundTag tag) {
            return new HomePosition(
                    tag.getString("Dimension"),
                    tag.getDouble("X"), tag.getDouble("Y"), tag.getDouble("Z"),
                    tag.getFloat("Yaw"), tag.getFloat("Pitch"),
                    tag.contains("Icon", Tag.TAG_STRING) ? tag.getString("Icon") : DEFAULT_ICON
            );
        }

        private static CompoundTag writePosition(CompoundTag tag, HomePosition position) {
            tag.putString("Dimension", position.dimension());
            tag.putDouble("X", position.x());
            tag.putDouble("Y", position.y());
            tag.putDouble("Z", position.z());
            tag.putFloat("Yaw", position.yaw());
            tag.putFloat("Pitch", position.pitch());
            tag.putString("Icon", position.icon());
            return tag;
        }
    }
}
