package com.bibireden.playerex.item

import com.mojang.serialization.Codec
import com.mojang.serialization.DataResult
import net.minecraft.nbt.NbtOps
import net.minecraft.world.item.ItemStack

// 1.20.1 saves per-stack data in the item's tag. Never replace unrelated keys.
class StackField<T : Any>(val key: String, val codec: Codec<T>) {
    fun get(stack: ItemStack): T? = stack.tag?.get(key)?.let { codec.parse(NbtOps.INSTANCE, it).result().orElse(null) }
    fun set(stack: ItemStack, value: T) {
        val encoded = codec.encodeStart(NbtOps.INSTANCE, value).getOrThrow(false) { error(it) }
        stack.orCreateTag.put(key, encoded)
    }
}
object PlayerExItemComponents {
    @JvmField val RELIC = StackField("playerex:relic", RelicState.CODEC)
    @JvmField val DRAGON_STONE_USERS = StackField("playerex:dragon_stone_users", DragonStoneUsers.CODEC)
    @JvmField val PROGRESSION = StackField("playerex:item_progression", ItemProgressionState.CODEC)
}
fun <T> Codec<T>.validate(test: (T) -> DataResult<T>): Codec<T> = flatXmap(test, test)
fun <T : Any> ItemStack.get(field: StackField<T>): T? = field.get(this)
fun <T : Any> ItemStack.has(field: StackField<T>) = get(field) != null
fun <T : Any> ItemStack.getOrDefault(field: StackField<T>, fallback: T) = get(field) ?: fallback
fun <T : Any> ItemStack.set(field: StackField<T>, value: T) = field.set(this, value)
