package dev.neko.playertp;

import com.mojang.brigadier.arguments.StringArgumentType;
import com.mojang.brigadier.exceptions.CommandSyntaxException;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.commands.SharedSuggestionProvider;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.event.RegisterCommandsEvent;
import net.minecraftforge.event.entity.living.LivingDeathEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

@Mod(PlayerTpMod.MOD_ID)
public final class PlayerTpMod {
    public static final String MOD_ID = "player_tp";

    public PlayerTpMod() {
        MinecraftForge.EVENT_BUS.register(this);
    }

    @SubscribeEvent
    public void registerCommands(RegisterCommandsEvent event) {
        HomeCommands.register(event.getDispatcher());
        event.getDispatcher().register(
                Commands.literal("htp")
                        .requires(source -> source.hasPermission(0))
                        .executes(context -> showUsage(context.getSource()))
                        .then(Commands.argument("player", StringArgumentType.word())
                                .suggests((context, builder) -> SharedSuggestionProvider.suggest(
                                        context.getSource().getOnlinePlayerNames(), builder
                                ))
                                .executes(context -> teleportToPlayer(
                                        context.getSource(),
                                        StringArgumentType.getString(context, "player")
                                )))
        );
    }

    @SubscribeEvent
    public void onPlayerDeath(LivingDeathEvent event) {
        if (event.getEntity() instanceof ServerPlayer player) {
            HomeCommands.rememberBack(player);
        }
    }

    private static int showUsage(CommandSourceStack source) {
        source.sendFailure(Component.literal("指令格式错误，正确格式：/htp <玩家名>"));
        return 0;
    }

    private static int teleportToPlayer(CommandSourceStack source, String targetName) throws CommandSyntaxException {
        ServerPlayer player = source.getPlayerOrException();
        ServerPlayer target = source.getServer().getPlayerList().getPlayerByName(targetName);

        if (target == null) {
            source.sendFailure(Component.literal("找不到在线玩家：" + targetName));
            return 0;
        }

        HomeCommands.rememberBack(player);
        player.teleportTo(
                target.serverLevel(),
                target.getX(),
                target.getY(),
                target.getZ(),
                target.getYRot(),
                target.getXRot()
        );
        HomeCommands.syncExperience(player);

        source.sendSuccess(
                () -> Component.translatable("commands.teleport.success.entity.single", player.getDisplayName(), target.getDisplayName()),
                false
        );
        return 1;
    }
}
