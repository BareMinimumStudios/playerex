package com.bibireden.playerex.networking

import com.bibireden.playerex.networking.payload.*
import com.bibireden.playerex.networking.payload.PlayerStateSyncPayload
import com.bibireden.playerex.state.ClientPlayerExState
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayConnectionEvents

import net.fabricmc.fabric.api.networking.v1.PacketByteBufs

object FabricClientNetworking {
    fun init() {
        ClientPlayNetworking.registerGlobalReceiver(PlayerStateSyncPayload.TYPE.id) { client, _, buffer, _ ->
            val payload = PlayerStateSyncPayload.STREAM_CODEC.decode(buffer)
            client.execute { ClientPlayerExState.replace(payload.state) }
        }
        ClientPlayNetworking.registerGlobalReceiver(NotificationPayload.TYPE.id) { client, _, buffer, _ ->
            val payload = NotificationPayload.STREAM_CODEC.decode(buffer)
            client.execute { ClientNotificationBus.receive(payload.notification) }
        }
        PlatformNetworking.installClientSender { payload -> val buffer = PacketByteBufs.create()
            when (payload) {
                is AttributeMutationPayload -> AttributeMutationPayload.STREAM_CODEC.encode(buffer, payload)
                is LevelRequestPayload -> LevelRequestPayload.STREAM_CODEC.encode(buffer, payload)
                else -> error("Unexpected packet")
            }
            ClientPlayNetworking.send(payload.type().id, buffer) }
        ClientPlayConnectionEvents.DISCONNECT.register { _, _ ->
            ClientPlayerExState.clear()
            ClientNotificationBus.clear()
        }
    }
}
