package com.bibireden.playerex.networking

import com.bibireden.playerex.PlayerEX
import com.bibireden.playerex.networking.payload.*
import com.bibireden.playerex.state.ClientPlayerExState
import net.minecraft.network.FriendlyByteBuf
import net.minecraftforge.network.NetworkRegistry
import net.minecraftforge.network.NetworkDirection
import net.minecraftforge.network.PacketDistributor
import net.minecraftforge.network.NetworkEvent

object NeoForgeNetworking {
    private val channel = NetworkRegistry.newSimpleChannel(PlayerEX.id("main"), { "4" }, { it == "4" }, { it == "4" })
    private inline fun <reified P: Any> bind(id: Int, direction: NetworkDirection, codec: StreamCodec<FriendlyByteBuf,P>,
                                            crossinline handle: (P,NetworkEvent.Context) -> Unit) {
        channel.messageBuilder(P::class.java,id,direction)
            .encoder { packet, buf -> codec.encode(buf,packet) }
            .decoder(codec::decode)
            .consumerMainThread { packet, ctx -> handle(packet,ctx.get()) }
            .add()
    }
    fun installSenders() {
        bind(0,NetworkDirection.PLAY_TO_SERVER,LevelRequestPayload.STREAM_CODEC) { p,c -> c.sender?.let { PlayerExRequestRouter.handle(it,p) } }
        bind(1,NetworkDirection.PLAY_TO_SERVER,AttributeMutationPayload.STREAM_CODEC) { p,c -> c.sender?.let { PlayerExRequestRouter.handle(it,p) } }
        bind(2,NetworkDirection.PLAY_TO_CLIENT,PlayerStateSyncPayload.STREAM_CODEC) { p,_ -> ClientPlayerExState.replace(p.state) }
        bind(3,NetworkDirection.PLAY_TO_CLIENT,NotificationPayload.STREAM_CODEC) { p,_ -> ClientNotificationBus.receive(p.notification) }
        PlatformNetworking.installServerSender { player,p -> channel.send(PacketDistributor.PLAYER.with { player },p) }
        PlatformNetworking.installClientSender { channel.sendToServer(it) }
    }
}
