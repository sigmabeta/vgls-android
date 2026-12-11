package com.vgleadsheets.remaster.home

import kotlin.random.Random

/**
 * Source of randomness for Home's modules. Each module asks for its own [Random] by key, so the order
 * in which concurrently-loading modules draw numbers can't change what any one of them produces.
 */
interface RandomProvider {
    fun randomFor(key: String): Random
}

/** Fresh, unseeded randomness on every call, so Home varies between visits. */
class SystemRandomProvider : RandomProvider {
    override fun randomFor(key: String): Random = Random(Random.nextLong())
}

/** Every call for the same [key] yields an identical sequence, whatever else has been asked for. */
class SeededRandomProvider(private val seed: Long) : RandomProvider {
    override fun randomFor(key: String): Random = Random(seed * SEED_MIX + key.hashCode())

    private companion object {
        private const val SEED_MIX = 31L
    }
}
