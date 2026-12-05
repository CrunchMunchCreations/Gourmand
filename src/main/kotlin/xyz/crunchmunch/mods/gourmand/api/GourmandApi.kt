package xyz.crunchmunch.mods.gourmand.api

import net.minecraft.resources.Identifier
import net.minecraft.server.level.ServerLevel
import net.minecraft.world.entity.player.Player
import xyz.crunchmunch.mods.gourmand.api.debug.DebugArea
import xyz.crunchmunch.mods.gourmand.api.debug.DebugPath

object GourmandApi {
    @JvmStatic
    fun ServerLevel.setDebugPath(id: Identifier, path: DebugPath) {
        val existingPathMap = this.getAttachedOrCreate(GourmandLevelAttachments.DEBUG_PATHS).toMutableMap()
        existingPathMap[id] = path
        this.setAttached(GourmandLevelAttachments.DEBUG_PATHS, existingPathMap)
    }

    @JvmStatic
    fun ServerLevel.removeDebugPath(id: Identifier) {
        val existingPathMap = this.getAttachedOrCreate(GourmandLevelAttachments.DEBUG_PATHS).toMutableMap()
        existingPathMap.remove(id)

        this.setAttached(GourmandLevelAttachments.DEBUG_PATHS, existingPathMap)
    }

    @JvmStatic
    fun ServerLevel.setDebugArea(id: Identifier, area: DebugArea) {
        val existingAreaMap = this.getAttachedOrCreate(GourmandLevelAttachments.DEBUG_AREAS).toMutableMap()
        existingAreaMap[id] = area

        this.setAttached(GourmandLevelAttachments.DEBUG_AREAS, existingAreaMap)
    }

    @JvmStatic
    fun ServerLevel.removeDebugArea(id: Identifier) {
        val existingAreaMap = this.getAttachedOrCreate(GourmandLevelAttachments.DEBUG_AREAS).toMutableMap()
        existingAreaMap.remove(id)

        this.setAttached(GourmandLevelAttachments.DEBUG_AREAS, existingAreaMap)
    }

    @JvmStatic
    fun Player.hasGourmand(): Boolean {
        return this.hasAttached(GourmandEntityAttachments.HAS_GOURMAND)
    }
}
