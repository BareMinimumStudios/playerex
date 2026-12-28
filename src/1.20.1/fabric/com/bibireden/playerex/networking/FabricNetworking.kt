package com.bibireden.playerex.networking

import com.bibireden.playerex.networking.payload.AttributeMutationPayload
import com.bibireden.playerex.networking.payload.LevelRequestPayload
import com.bibireden.playerex.networking.payload.NotificationPayload
import com.bibireden.playerex.networking.payload.PlayerStateSyncPayload
import net.fabricmc.fabric.api.networking.v1.PacketByteBufs
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking

object FabricNetworking {
    fun init() {

        ServerPlayNetworking.registerGlobalReceiver(AttributeMutationPayload.TYPE.id) { server, player, _, buffer, _ ->
            val payload = AttributeMutationPayload.STREAM_CODEC.decode(buffer)
            server.execute { PlayerExRequestRouter.handle(player, payload) }
        }
        ServerPlayNetworking.registerGlobalReceiver(LevelRequestPayload.TYPE.id) { server, player, _, buffer, _ ->
            val payload = LevelRequestPayload.STREAM_CODEC.decode(buffer)
            server.execute { PlayerExRequestRouter.handle(player, payload) }
        }

        PlatformNetworking.installServerSender { player, payload ->
            val buffer = PacketByteBufs.create()
            when (payload) {
                is PlayerStateSyncPayload -> PlayerStateSyncPayload.STREAM_CODEC.encode(buffer, payload)
                is NotificationPayload -> NotificationPayload.STREAM_CODEC.encode(buffer, payload)
                else -> error("Unexpected packet")
            }
            ServerPlayNetworking.send(player, payload.type().id, buffer)
        }
    }
}
