package xyz.crunchmunch.mods.gourmand.client

import de.phyrone.brig.wrapper.executesNoResult
import de.phyrone.brig.wrapper.getArgument
import de.phyrone.brig.wrapper.literal
import net.fabricmc.api.ClientModInitializer
import net.fabricmc.fabric.api.client.command.v2.ClientCommandRegistrationCallback
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayConnectionEvents
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking
import net.fabricmc.fabric.api.client.rendering.v1.hud.HudElementRegistry
import net.fabricmc.fabric.api.client.rendering.v1.level.LevelExtractionEvents
import net.fabricmc.loader.api.FabricLoader
import net.minecraft.client.Minecraft
import net.minecraft.commands.Commands
import net.minecraft.commands.arguments.ResourceArgument
import net.minecraft.core.Holder
import net.minecraft.core.registries.Registries
import net.minecraft.gizmos.GizmoStyle
import net.minecraft.gizmos.Gizmos
import net.minecraft.gizmos.TextGizmo
import net.minecraft.network.chat.Component
import net.minecraft.network.syncher.EntityDataAccessor
import net.minecraft.world.entity.EntityType
import net.minecraft.world.phys.Vec3
import xyz.crunchmunch.mods.gourmand.Gourmand
import xyz.crunchmunch.mods.gourmand.api.GourmandLevelAttachments
import xyz.crunchmunch.mods.gourmand.api.IgnoredBlockUpdateRegistry
import xyz.crunchmunch.mods.gourmand.network.clientbound.IgnoredBlockUpdateListPacket
import xyz.crunchmunch.mods.gourmand.network.serverbound.ModListPacket
import java.awt.Color
import java.lang.reflect.Field
import java.lang.reflect.Modifier
import java.util.*

class GourmandClient : ClientModInitializer {
    private val debugShowSerializers = Collections.synchronizedSet(mutableSetOf<EntityType<*>>())
    private val entityDataSerializers = object : ClassValue<List<Field>>() {
        override fun computeValue(type: Class<*>): List<Field> {
            val serializers = mutableListOf<Field>()

            var currentClass: Class<*>? = type
            while (currentClass != null && currentClass != Any::class.java) {
                for (field in currentClass.declaredFields) {
                    if (field.type == EntityDataAccessor::class.java && Modifier.isStatic(field.modifiers)) {
                        field.isAccessible = true
                        serializers.add(field)
                    }
                }

                currentClass = currentClass.superclass
            }

            return serializers
        }
    }

    override fun onInitializeClient() {
        ClientPlayConnectionEvents.JOIN.register { _, _, _ ->
            if (ClientPlayNetworking.canSend(ModListPacket.TYPE)) {
                ClientPlayNetworking.send(ModListPacket(
                    FabricLoader.getInstance().allMods
                        .filter {
                            !it.metadata.containsCustomValue("fabric-loom:generated") // Remove all JiJ'd libraries
                        }
                        .associate {
                            it.metadata.id to it.metadata.version.friendlyString
                        }
                ))
            }
        }

        ClientPlayNetworking.registerGlobalReceiver(IgnoredBlockUpdateListPacket.TYPE) { packet, ctx ->
            for (state in packet.states) {
                IgnoredBlockUpdateRegistry.registerState(state)
            }
        }

        var lastPos = Vec3.ZERO

        ClientTickEvents.END_CLIENT_TICK.register { client ->
            val camera = client.cameraEntity
            if (camera != null && camera != client.player) { // only trigger if actively spectating someone
                if (camera.position() != lastPos) {
                    lastPos = camera.position()
                    client.framerateLimitTracker.onInputReceived()
                }
            }
        }

        LevelExtractionEvents.END_EXTRACTION.register { context ->
            val debugPaths = context.level().getAttached(GourmandLevelAttachments.DEBUG_PATHS) ?: emptyMap()

            for ((id, path) in debugPaths) {
                var wasInit = false
                lateinit var start: Vec3

                for (point in path.points) {
                    if (!wasInit) {
                        start = point
                        wasInit = true
                        Gizmos.billboardText(id.toString(), point, TextGizmo.Style.whiteAndCentered())
                        Gizmos.circle(point, 2.5f, GizmoStyle.fill(Color.GREEN.rgb))
                        continue
                    }

                    Gizmos.circle(point, 2f, GizmoStyle.fill(path.color))
                    Gizmos.line(start, point, path.color)
                    start = point
                }

                if (path.points.isNotEmpty()) {
                    Gizmos.circle(path.points.last(), 2.5f, GizmoStyle.fill(Color.RED.rgb))
                }
            }

            val debugAreas = context.level().getAttached(GourmandLevelAttachments.DEBUG_AREAS) ?: emptyMap()

            for ((id, area) in debugAreas) {
                Gizmos.cuboid(area.area, GizmoStyle.stroke(area.color, 8f))
                Gizmos.billboardText("$id", area.area.minPosition, TextGizmo.Style.whiteAndCentered())
            }
        }

        LevelExtractionEvents.END_EXTRACTION.register { context ->
            if (debugShowSerializers.isNotEmpty()) {
                var total = 0

                for (entity in context.level().entitiesForRendering()) {
                    if (entity.distanceToSqr(context.camera().position()) >= 16.0 * 16.0)
                        continue

                    if (debugShowSerializers.contains(entity.type) && total++ <= 15) {
                        val serializers = entityDataSerializers.get(entity::class.java)

                        var row = 0
                        Gizmos.billboardTextOverMob(entity, row++, entity.type.descriptionId, -1, 0.25f)
                            .setAlwaysOnTop()
                            .persistForMillis(10)

                        for (serializerField in serializers) {
                            Gizmos.billboardTextOverMob(entity, row++, "${serializerField.name}: ${entity.entityData.get(serializerField.get(null) as EntityDataAccessor<*>)}", -1, 0.25f)
                                .setAlwaysOnTop()
                                .persistForMillis(10)
                        }
                    }
                }
            }
        }

        HudElementRegistry.addLast(Gourmand.id("debug/spectated_serializers")) { graphics, deltaTracker ->
            val player = Minecraft.getInstance().player

            if (player != null) {
                val camera = Minecraft.getInstance().cameraEntity

                if (camera != null && camera != player) {
                    if (debugShowSerializers.contains(camera.type)) {
                        val font = Minecraft.getInstance().font
                        var y = 0

                        graphics.text(font, "Spectated entity: ${camera.type.builtInRegistryHolder().key().identifier()}", 0, y, -1); y += font.lineHeight
                        val serializers = entityDataSerializers.get(camera::class.java)
                        for (serializerField in serializers) {
                            graphics.text(font, "${serializerField.name}: ${camera.entityData.get(serializerField.get(null) as EntityDataAccessor<*>)}", 0, y, -1); y += font.lineHeight
                        }
                    }
                }
            }
        }

        ClientCommandRegistrationCallback.EVENT.register { dispatcher, context ->
            dispatcher.literal("gourmandclient") {
                literal("debug") {
                    require { Commands.LEVEL_GAMEMASTERS.check(this.permissions()) }

                    literal("serializers") {
                        literal("add") {
                            argument("type", ResourceArgument.resource(context, Registries.ENTITY_TYPE)) {
                                executesNoResult {
                                    val type = it.getArgument<Holder.Reference<EntityType<*>>>("type")

                                    if (debugShowSerializers.add(type.value()))
                                        sendFeedback(Component.literal("[Gourmand] Added entity ${type.key().identifier()} to data serializer debug."))
                                    else
                                        sendError(Component.literal("[Gourmand] Entity ${type.key().identifier()} is already on the debug set!"))
                                }
                            }
                        }

                        literal("remove") {
                            argument("type", ResourceArgument.resource(context, Registries.ENTITY_TYPE)) {
                                executesNoResult {
                                    val type = it.getArgument<Holder.Reference<EntityType<*>>>("type")

                                    if (debugShowSerializers.remove(type.value()))
                                        sendFeedback(Component.literal("[Gourmand] Removed entity ${type.key().identifier()} from data serializer debug."))
                                    else
                                        sendError(Component.literal("[Gourmand] Entity ${type.key().identifier()} is not on the debug set!"))
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}
