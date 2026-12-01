package xyz.crunchmunch.mods.gourmand

import com.mojang.brigadier.Message
import com.mojang.brigadier.arguments.StringArgumentType
import com.mojang.brigadier.exceptions.DynamicCommandExceptionType
import de.phyrone.brig.wrapper.literal
import net.fabricmc.api.ModInitializer
import net.fabricmc.fabric.api.command.v2.CommandRegistrationCallback
import net.fabricmc.fabric.api.event.player.AttackEntityCallback
import net.fabricmc.fabric.api.event.player.UseEntityCallback
import net.fabricmc.fabric.api.event.registry.DynamicRegistries
import net.fabricmc.fabric.api.networking.v1.PayloadTypeRegistry
import net.fabricmc.fabric.api.networking.v1.ServerPlayConnectionEvents
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking
import net.fabricmc.loader.api.FabricLoader
import net.fabricmc.loader.api.Version
import net.minecraft.commands.Commands
import net.minecraft.commands.SharedSuggestionProvider
import net.minecraft.commands.arguments.EntityArgument
import net.minecraft.commands.arguments.ResourceKeyArgument
import net.minecraft.network.chat.Component
import net.minecraft.network.chat.TextColor
import net.minecraft.resources.Identifier
import net.minecraft.world.InteractionResult
import xyz.crunchmunch.mods.gourmand.api.*
import xyz.crunchmunch.mods.gourmand.api.behavior.TriggerableEntityBehavior
import xyz.crunchmunch.mods.gourmand.api.behavior.trigger.BehaviorTriggerTypes
import xyz.crunchmunch.mods.gourmand.api.impl.behavior.GourmandBehaviorTypes
import xyz.crunchmunch.mods.gourmand.network.clientbound.IgnoredBlockUpdateListPacket
import xyz.crunchmunch.mods.gourmand.network.serverbound.ModListPacket

class Gourmand : ModInitializer {
    override fun onInitialize() {
        GourmandRegistries.init()
        GourmandBehaviorTypes.init()
        GourmandEntityAttachments.init()
        GourmandLevelAttachments.init()
        GourmandPermissions.init()

        // Dynamic registries
        DynamicRegistries.registerSynced(GourmandRegistryKeys.BEHAVIOR, TriggerableEntityBehavior.CODEC)

        // Network packets
        PayloadTypeRegistry.serverboundPlay().registerLarge(ModListPacket.TYPE, ModListPacket.CODEC, 1_000_000)
        PayloadTypeRegistry.clientboundPlay().register(IgnoredBlockUpdateListPacket.TYPE, IgnoredBlockUpdateListPacket.CODEC)

        ServerPlayNetworking.registerGlobalReceiver(ModListPacket.TYPE) { packet, ctx ->
            ctx.player().setAttached(GourmandEntityAttachments.MOD_IDS, packet.modIdsToVersions)
        }

        ServerPlayConnectionEvents.JOIN.register { handler, _, _ ->
            if (ServerPlayNetworking.canSend(handler, IgnoredBlockUpdateListPacket.TYPE)) {
                ServerPlayNetworking.send(handler.player, IgnoredBlockUpdateListPacket(IgnoredBlockUpdateRegistry.states))
                handler.player.setAttached(GourmandEntityAttachments.HAS_GOURMAND, Unit)
            }
        }

        CommandRegistrationCallback.EVENT.register { dispatcher, _, _ ->
            dispatcher.literal("gourmand") {
                require { Commands.LEVEL_GAMEMASTERS.check(permissions()) }

                literal("behavior") {
                    literal("add") {
                        argument("entity", EntityArgument.entities()) {
                            argument("behavior", ResourceKeyArgument.key(GourmandRegistryKeys.BEHAVIOR)) {
                                executes { ctx ->
                                    val entities = EntityArgument.getEntities(ctx, "entity")
                                    val behaviorId = ResourceKeyArgument.getRegistryKey(ctx, "behavior", GourmandRegistryKeys.BEHAVIOR,
                                        DynamicCommandExceptionType {
                                            Message {
                                                "Unknown behavior ID $it"
                                            }
                                        })

                                    var count = 0
                                    for (entity in entities) {
                                        val list = entity.getAttachedOrElse(GourmandEntityAttachments.BEHAVIORS, listOf()).toMutableList()
                                        if (!list.contains(behaviorId)) {
                                            list.add(behaviorId)
                                            count++

                                            entity.setAttached(GourmandEntityAttachments.BEHAVIORS, list)
                                        }
                                    }

                                    sendSuccess({ Component.literal("Added behavior ${behaviorId.identifier()} to $count entities.") }, true)

                                    count
                                }
                            }
                        }
                    }

                    literal("remove") {
                        argument("entity", EntityArgument.entities()) {
                            argument("behavior_id", ResourceKeyArgument.key(GourmandRegistryKeys.BEHAVIOR)) {
                                executes { ctx ->
                                    val entities = EntityArgument.getEntities(ctx, "entity")
                                    val behaviorId = ResourceKeyArgument.getRegistryKey(ctx, "behavior", GourmandRegistryKeys.BEHAVIOR,
                                        DynamicCommandExceptionType {
                                            Message {
                                                "Unknown behavior ID $it"
                                            }
                                        })

                                    var count = 0
                                    for (entity in entities) {
                                        val list = entity.getAttachedOrElse(GourmandEntityAttachments.BEHAVIORS, listOf()).toMutableList()
                                        if (list.contains(behaviorId)) {
                                            list.remove(behaviorId)
                                            count++

                                            entity.setAttached(GourmandEntityAttachments.BEHAVIORS, list)
                                        }
                                    }

                                    sendSuccess({ Component.literal("Removed behavior ${behaviorId.identifier()} from $count entities.") }, true)

                                    count
                                }
                            }
                        }
                    }

                    literal("list") {
                        argument("entity", EntityArgument.entity()) {
                            executes { ctx ->
                                val entity = EntityArgument.getEntity(ctx, "entity")
                                val behaviors = entity.getAttachedOrElse(GourmandEntityAttachments.BEHAVIORS, emptyList())

                                if (behaviors.isNotEmpty()) {
                                    ctx.source.sendSuccess({ Component.literal("Entity ").append(entity.displayName).append(" has ${behaviors.size} behaviors:") }, false)
                                } else {
                                    ctx.source.sendSuccess({ Component.literal("Entity ").append(entity.displayName).append(" has no behaviors.") }, false)
                                }

                                for (key in behaviors) {
                                    ctx.source.sendSuccess({ Component.literal("- ${key.identifier()}") }, false)
                                }

                                behaviors.size
                            }
                        }
                    }
                }

                literal("mods") {
                    argument("player", EntityArgument.player()) {
                        executes { ctx ->
                            val player = EntityArgument.getPlayer(ctx, "player")

                            if (!player.hasAttached(GourmandEntityAttachments.MOD_IDS)) {
                                sendFailure(Component.empty().append(player.displayName).append(" does not have Gourmand installed!"))
                                return@executes 0
                            }

                            val mods = player.getAttachedOrThrow(GourmandEntityAttachments.MOD_IDS)
                            sendSystemMessage(Component.empty().append(player.displayName).append(" has ${mods.size} mods installed:"))
                            for ((modId, version) in mods) {
                                sendSystemMessage(Component.literal(" - $modId v$version"))
                            }

                            mods.size
                        }
                    }
                }

                literal("version") {
                    argument("player", EntityArgument.players()) {
                        argument("mod_id", StringArgumentType.word()) {
                            suggest { ctx ->
                                val modIds = mutableSetOf<String>()

                                for (player in ctx.source.server.playerList.players) {
                                    player.getAttached(GourmandEntityAttachments.MOD_IDS)?.keys?.let {
                                        modIds += it
                                    }
                                }

                                SharedSuggestionProvider.suggest(modIds, this)
                            }

                            executes { ctx ->
                                val players = EntityArgument.getPlayers(ctx, "player")
                                val modId = StringArgumentType.getString(ctx, "mod_id")

                                val serverVersion = FabricLoader.getInstance().getModContainer(modId).map { it.metadata.version }.orElse(null)
                                var playersWithGourmand = 0

                                if (serverVersion == null)
                                    sendFailure(Component.literal("Server does not have $modId installed!"))
                                else
                                    sendSystemMessage(Component.literal("Server has $modId version ${serverVersion.friendlyString}"))

                                for (player in players) {
                                    val mods = player.getAttached(GourmandEntityAttachments.MOD_IDS)
                                    val clientModVersion = mods?.get(modId)

                                    if (clientModVersion != null) {
                                        val clientVersion = Version.parse(clientModVersion)
                                        playersWithGourmand++

                                        sendSystemMessage(Component.literal(" - ")
                                            .append(player.displayName)
                                            .append(": v")
                                            .append(
                                                Component.literal(clientModVersion)
                                                    .withColor(
                                                        if (serverVersion == null)
                                                            TextColor.WHITE
                                                        else if (clientVersion == serverVersion)
                                                            TextColor.GREEN
                                                        else if (clientVersion > serverVersion)
                                                            TextColor.YELLOW
                                                        else
                                                            TextColor.RED
                                                    )
                                            )
                                        )
                                    } else {
                                        sendFailure(Component.literal(" - ")
                                            .append(player.displayName)
                                            .append(" does not have mod ID $modId installed!"))
                                    }
                                }

                                0
                            }
                        }

                        executes { ctx ->
                            val players = EntityArgument.getPlayers(ctx, "player")
                            val serverVersion = FabricLoader.getInstance().getModContainer(MOD_ID).orElseThrow().metadata.version
                            var playersWithGourmand = 0

                            sendSystemMessage(Component.literal("Server has Gourmand v${serverVersion.friendlyString}"))

                            for (player in players) {
                                val mods = player.getAttached(GourmandEntityAttachments.MOD_IDS)
                                val gourmandVersion = mods?.get(MOD_ID)

                                if (gourmandVersion != null) {
                                    val clientVersion = Version.parse(gourmandVersion)
                                    playersWithGourmand++

                                    sendSystemMessage(Component.literal(" - ")
                                        .append(player.displayName)
                                        .append(": v")
                                        .append(
                                            Component.literal(gourmandVersion)
                                                .withColor(
                                                    if (clientVersion == serverVersion)
                                                        TextColor.GREEN
                                                    else if (clientVersion > serverVersion)
                                                        TextColor.YELLOW
                                                    else
                                                        TextColor.RED
                                                )
                                        )
                                    )
                                } else {
                                    sendFailure(Component.literal(" - ")
                                        .append(player.displayName)
                                        .append(" does not have Gourmand installed!"))
                                }
                            }

                            playersWithGourmand
                        }
                    }

                    executes {
                        val version = FabricLoader.getInstance().getModContainer(MOD_ID).orElseThrow().metadata.version.friendlyString
                        sendSystemMessage(Component.literal("Gourmand on server: v$version"))

                        1
                    }
                }
            }
        }

        AttackEntityCallback.EVENT.register { player, _, hand, entity, _ ->
            val stack = player.getItemInHand(hand)

            if (!stack.isEmpty && player.cooldowns.isOnCooldown(stack))
                return@register InteractionResult.PASS

            BehaviorTriggerTypes.triggerBehaviors(entity, player, BehaviorTriggerTypes.ATTACK)
            InteractionResult.PASS
        }

        UseEntityCallback.EVENT.register { player, _, _, entity, _ ->
            BehaviorTriggerTypes.triggerBehaviors(entity, player, BehaviorTriggerTypes.INTERACT)
            InteractionResult.PASS
        }
    }

    companion object {
        const val MOD_ID = "gourmand"

        @JvmStatic
        fun id(path: String): Identifier = Identifier.fromNamespaceAndPath(MOD_ID, path)
    }
}
