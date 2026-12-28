package com.bibireden.playerex.state

import net.minecraft.nbt.NbtOps
import net.minecraft.world.level.chunk.ChunkAccess
import net.minecraftforge.event.level.ChunkDataEvent
import net.minecraftforge.common.MinecraftForge
import java.util.Collections
import java.util.WeakHashMap
import net.minecraft.nbt.CompoundTag
import net.minecraft.world.entity.player.Player
import net.minecraftforge.eventbus.api.IEventBus

object NeoForgeAttachments {
    private fun persisted(player: Player): CompoundTag {
        val tag = player.persistentData
        if (!tag.contains(Player.PERSISTED_NBT_TAG, 10)) tag.put(Player.PERSISTED_NBT_TAG, CompoundTag())
        return tag.getCompound(Player.PERSISTED_NBT_TAG)
    }
    fun init(bus: IEventBus) {
        val chunks = Collections.synchronizedMap(WeakHashMap<ChunkAccess, ChunkExperienceState>())
        MinecraftForge.EVENT_BUS.addListener { event: ChunkDataEvent.Load ->
            event.data.get("playerex:xp")?.let { tag ->
                ChunkExperienceState.CODEC.parse(NbtOps.INSTANCE,tag).result().ifPresent { chunks[event.chunk] = it }
            }
        }
        MinecraftForge.EVENT_BUS.addListener { event: ChunkDataEvent.Save ->
            chunks[event.chunk]?.let { state ->
                event.data.put("playerex:xp", ChunkExperienceState.CODEC.encodeStart(NbtOps.INSTANCE,state).getOrThrow(false){error(it)})
            }
        }
        PlatformStateStorage.install(
            { player -> persisted(player).get("playerex:player")?.let { PlayerExState.CODEC.parse(NbtOps.INSTANCE,it).result().orElse(null) } ?: PlayerExState.EMPTY },
            { player,state -> persisted(player).put("playerex:player",PlayerExState.CODEC.encodeStart(NbtOps.INSTANCE,state).getOrThrow(false){ error(it) }) },
            { chunk -> chunks[chunk] ?: ChunkExperienceState.EMPTY },
            { chunk,state -> chunks[chunk] = state; chunk.isUnsaved = true }
        )
    }
}
