package dev.local.balloons.lobby

import kotlin.random.Random

/** A complete shuffle per round, without a repeat at the boundary. */
internal class ShuffleBag<T : Any>(private val items: List<T>, private val random: Random = Random.Default) {
    private val remaining = mutableListOf<T>()
    private var last: T? = null

    init { require(items.isNotEmpty()) }

    fun next(): T {
        if (remaining.isEmpty()) remaining.addAll(items)
        val choices = if (remaining.size > 1) remaining.filterNot { it == last } else remaining
        return choices.random(random).also {
            remaining.remove(it)
            last = it
        }
    }
}
