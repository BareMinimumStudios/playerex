package com.bibireden.playerex.networking

import net.minecraft.resources.ResourceLocation

interface CustomPacketPayload {
    data class Type<P : CustomPacketPayload>(val id: ResourceLocation)
    fun type(): Type<*>
}
interface StreamCodec<B, P> {
    fun encode(buffer: B, value: P)
    fun decode(buffer: B): P
}
