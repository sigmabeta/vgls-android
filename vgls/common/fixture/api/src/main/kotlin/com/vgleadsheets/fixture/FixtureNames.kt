package com.vgleadsheets.fixture

import kotlin.random.Random

/** Invented names assembled from syllables and word lists; nothing here is a real title or person. */
@Suppress("MagicNumber")
internal object FixtureNames {
    private val SYLLABLES = listOf(
        "ka", "lo", "mi", "ren", "tar", "vo", "zun", "bel", "dra", "fen", "gor", "hy", "il", "jo", "ku",
        "la", "mor", "nel", "or", "pax", "quin", "rho", "sol", "tir", "um", "vex", "wyn", "xa", "yor", "zel",
    )

    private val GAME_SUFFIXES = listOf(
        "Quest", "Legends", "Tactics", "Odyssey", "Rising", "Frontier", "Chronicles", "Kingdom", "Racers",
        "Blast", "Saga", "Tales", "Island", "Heroes", "Arena", "Dungeon", "Skies", "Tide", "Forge", "Wanderers",
    )

    private val SURNAME_ENDINGS = listOf("son", "ner", "vik", "ley", "stad", "hart", "ford", "mont")

    private val ADJECTIVES = listOf(
        "Windswept", "Crimson", "Hollow", "Silent", "Golden", "Distant", "Frozen", "Restless", "Verdant",
        "Hidden", "Burning", "Gentle", "Forgotten", "Rolling", "Sunken", "Brittle", "Lantern-lit", "Quiet",
        "Stormy", "Ancient", "Wandering", "Bright", "Midnight", "Dusty", "Fading", "Rusted", "Narrow",
        "Hopeful", "Shattered", "Glassy", "Humble", "Tangled", "Pale", "Radiant", "Drifting", "Secret",
        "Final", "Opening", "Lonely", "Merry",
    )

    private val NOUNS = listOf(
        "Harbor", "Meadow", "Citadel", "Canyon", "Orchard", "Lighthouse", "Bridge", "Marsh", "Summit",
        "Garden", "Foundry", "Caravan", "Temple", "Lagoon", "Plateau", "Bazaar", "Observatory", "Tunnel",
        "Fortress", "Village", "Reef", "Glacier", "Market", "Steeple", "Highway", "Workshop", "Quarry",
        "Aqueduct", "Carnival", "Archive", "Station", "Vineyard", "Canal", "Lookout", "Greenhouse",
        "Monastery", "Skyway", "Delta", "Pier", "Crossing",
    )

    private const val NUMBERED_VARIANTS = 2

    private val ALIAS_TAILS = listOf("Remix", "Reprise", "Short Version", "Alt", "Extended")

    fun game(random: Random, taken: MutableSet<String>): String = unique(taken) {
        "${coined(random, 2 + random.nextInt(2))} ${GAME_SUFFIXES[random.nextInt(GAME_SUFFIXES.size)]}"
    }

    fun composer(random: Random, taken: MutableSet<String>): String = unique(taken) {
        val surname = coined(random, 2) + SURNAME_ENDINGS[random.nextInt(SURNAME_ENDINGS.size)]
        "${coined(random, 2)} ${surname.replaceFirstChar { it.uppercaseChar() }}"
    }

    fun song(random: Random, taken: MutableSet<String>): String = unique(taken) {
        val first = ADJECTIVES[random.nextInt(ADJECTIVES.size)]
        val second = NOUNS[random.nextInt(NOUNS.size)]
        when (random.nextInt(3)) {
            0 -> "$first $second"
            1 -> "$second of ${ADJECTIVES[random.nextInt(ADJECTIVES.size)]} ${NOUNS[random.nextInt(NOUNS.size)]}"
            else -> "$first $second ${random.nextInt(NUMBERED_VARIANTS) + 1}"
        }
    }

    fun songAlias(base: String, random: Random) = "$base (${ALIAS_TAILS[random.nextInt(ALIAS_TAILS.size)]})"

    fun gameAlias(base: String, random: Random): String {
        val head = base.substringBefore(' ')
        return if (random.nextBoolean()) head else base.uppercase(java.util.Locale.ROOT)
    }

    fun composerAlias(base: String) = base.substringAfter(' ')

    private fun coined(random: Random, syllables: Int): String =
        (0 until syllables).joinToString("") { SYLLABLES[random.nextInt(SYLLABLES.size)] }
            .replaceFirstChar { it.uppercaseChar() }

    private inline fun unique(taken: MutableSet<String>, make: () -> String): String {
        while (true) {
            val candidate = make()
            if (taken.add(candidate)) return candidate
        }
    }
}
