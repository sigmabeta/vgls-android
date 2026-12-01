package com.vgleadsheets.fixture

import com.vgleadsheets.fixture.FixtureConstants.CLOCK_MS
import com.vgleadsheets.fixture.FixtureConstants.COMPOSER_COUNT
import com.vgleadsheets.fixture.FixtureConstants.GAME_COUNT
import com.vgleadsheets.fixture.FixtureConstants.MOST_PLAYED_MINIMUM_AGE_DAYS
import com.vgleadsheets.fixture.FixtureConstants.MS_PER_DAY
import com.vgleadsheets.fixture.FixtureConstants.MS_PER_HOUR
import com.vgleadsheets.fixture.FixtureConstants.OLDEST_PLAY_DAYS
import com.vgleadsheets.fixture.FixtureConstants.SONG_COUNT
import kotlin.random.Random

/**
 * Builds the [FixtureCatalog] from a seed using only integer draws from a seeded [Random] and ordered
 * collections, so the result is identical on every JVM, locale and run.
 */
@Suppress("MagicNumber", "LargeClass", "TooManyFunctions")
object FixtureGenerator {
    // Cumulative weights out of 1000 for 1..6 pages: mean about 1.4.
    private val PAGE_CUMULATIVE = intArrayOf(720, 920, 970, 990, 997, 1000)

    // The biggest games, so that game detail has a long list to scroll.
    private val BIG_GAME_SONG_COUNTS = listOf(30, 26, 22, 20, 18, 16, 14, 12)

    private val TAGS = listOf(
        FixtureConstants.DIFFICULTY_TAG_KEY to listOf("0", "1", "2", "3", "4", "5"),
        "Genre" to listOf(
            "Adventure", "Battle", "Town", "Dungeon", "Boss", "Ambient", "Racing", "Puzzle", "Sports", "Credits",
            "Menu", "Overworld",
        ),
        "Era" to listOf("Early", "Classic", "Mid", "Modern", "Recent", "Retro"),
        "Mood" to listOf(
            "Upbeat", "Tense", "Calm", "Heroic", "Playful", "Somber", "Mysterious", "Triumphant", "Eerie", "Warm",
        ),
    )

    @Suppress("LongMethod")
    fun generate(seed: Long = FixtureConstants.SEED, clockMs: Long = CLOCK_MS): FixtureCatalog {
        val random = Random(seed)

        val (tagKeys, tagValues) = tags()
        val composerNames = HashSet<String>().let { taken ->
            List(COMPOSER_COUNT) { FixtureNames.composer(random, taken) }
        }
        val gameNames = HashSet<String>().let { taken -> List(GAME_COUNT) { FixtureNames.game(random, taken) } }

        val songGames = assignSongsToGames(random)
        val leadComposerIndexByGame = shuffledIndices(random, COMPOSER_COUNT).let { permutation ->
            List(GAME_COUNT) { game -> permutation[game % COMPOSER_COUNT] }
        }
        val songComposers = assignComposers(random, songGames, leadComposerIndexByGame)

        val songNames = HashSet<String>().let { taken -> List(SONG_COUNT) { FixtureNames.song(random, taken) } }
        val songs = List(SONG_COUNT) { index ->
            buildSong(random, index, songNames[index], songGames[index], songComposers[index], tagValues, clockMs)
        }

        val vocalGames = songs.filter { it.hasVocals }.map { it.gameId }.toSet()
        val vocalComposers = songs.filter { it.hasVocals }.flatMap { it.composerIds }.toSet()

        val games = List(GAME_COUNT) { index ->
            val id = index + 1L
            FixtureGame(
                id = id,
                name = gameNames[index],
                igdbImageId = if (random.nextInt(100) < 85) "co" + imageCode(random) else null,
                hasVocalSongs = id in vocalGames,
                aliases = if (random.nextInt(100) < 25) {
                    listOf(FixtureNames.gameAlias(gameNames[index], random))
                } else {
                    emptyList()
                },
            )
        }
        val composers = List(COMPOSER_COUNT) { index ->
            val id = index + 1L
            FixtureComposer(
                id = id,
                name = composerNames[index],
                metadataPhotoUrl = if (random.nextInt(100) < 40) "https://fixture.invalid/composer/$id.jpg" else null,
                hasVocalSongs = id in vocalComposers,
                aliases = if (random.nextInt(100) < 15) {
                    listOf(FixtureNames.composerAlias(composerNames[index]))
                } else {
                    emptyList()
                },
            )
        }
        val songsWithAliases = songs.map { song ->
            if (random.nextInt(100) < 10) {
                song.copy(aliases = listOf(FixtureNames.songAlias(song.name, random)))
            } else {
                song
            }
        }

        val plays = history(random, songsWithAliases, clockMs)
        return FixtureCatalog(
            seed = seed,
            clockMs = clockMs,
            games = games,
            composers = composers,
            songs = songsWithAliases,
            tagKeys = tagKeys,
            tagValues = tagValues,
            plays = plays,
            searches = searches(random, gameNames, clockMs),
            favoriteSongIds = pickIds(random, SONG_COUNT, 6),
            favoriteGameIds = pickIds(random, GAME_COUNT, 4),
            favoriteComposerIds = pickIds(random, COMPOSER_COUNT, 3),
        )
    }

    private fun tags(): Pair<List<FixtureTagKey>, List<FixtureTagValue>> {
        var valueId = 1L
        val keys = TAGS.mapIndexed { index, (name, _) -> FixtureTagKey(index + 1L, name) }
        val values = TAGS.flatMapIndexed { keyIndex, (_, names) ->
            names.map { name -> FixtureTagValue(valueId++, keyIndex + 1L, name) }
        }
        return keys to values
    }

    /** Game id (1-based) for each song, grouped by game in ascending order. */
    private fun assignSongsToGames(random: Random): List<Long> {
        val counts = IntArray(GAME_COUNT) { 1 }
        var remaining = SONG_COUNT - GAME_COUNT
        BIG_GAME_SONG_COUNTS.forEachIndexed { index, size ->
            counts[index] = size
            remaining -= size - 1
        }
        val firstOrdinary = BIG_GAME_SONG_COUNTS.size
        val ordinaryCount = GAME_COUNT - firstOrdinary
        repeat(remaining) {
            // Min of three uniform draws favours low indices without any floating point.
            val pick = minOf(
                random.nextInt(ordinaryCount),
                random.nextInt(ordinaryCount),
                random.nextInt(ordinaryCount),
            )
            counts[firstOrdinary + pick]++
        }
        return counts.flatMapIndexed { index, count -> List(count) { index + 1L } }
    }

    private fun assignComposers(random: Random, songGames: List<Long>, leadByGame: List<Int>): List<List<Long>> {
        val composers = songGames.map { gameId ->
            val ids = mutableListOf<Long>()
            val lead = if (random.nextInt(100) < 80) {
                leadByGame[(gameId - 1).toInt()]
            } else {
                minOf(random.nextInt(COMPOSER_COUNT), random.nextInt(COMPOSER_COUNT))
            }
            ids += lead + 1L
            if (random.nextInt(100) < 20) {
                val second = random.nextInt(COMPOSER_COUNT) + 1L
                if (second !in ids) ids += second
            }
            ids
        }
        // Every composer needs at least one song.
        val used = composers.flatten().toMutableSet()
        for (composerId in 1L..COMPOSER_COUNT) {
            if (composerId in used) continue
            val song = composers[((composerId * 3) % SONG_COUNT).toInt()]
            song += composerId
            used += composerId
        }
        return composers
    }

    @Suppress("LongParameterList")
    private fun buildSong(
        random: Random,
        index: Int,
        name: String,
        gameId: Long,
        composerIds: List<Long>,
        tagValues: List<FixtureTagValue>,
        clockMs: Long,
    ): FixtureSong {
        val pageCount = pageCount(random)
        val hasVocals = random.nextInt(100) < 20
        val hasAlt = random.nextInt(100) < 15
        val byKey = tagValues.groupBy { it.tagKeyId }
        val chosenTags = mutableListOf<Long>()
        byKey.entries.sortedBy { it.key }.forEach { (keyId, values) ->
            // Difficulty, genre and era always; moods only sometimes, so tag lists differ in size.
            val count = if (keyId == 4L) random.nextInt(3) else 1
            repeat(count) {
                val value = values[random.nextInt(values.size)].id
                if (value !in chosenTags) chosenTags += value
            }
        }
        return FixtureSong(
            id = index + 1L,
            name = name,
            filename = "Fixture-" + (index + 1).toString().padStart(4, '0'),
            gameId = gameId,
            composerIds = composerIds.sorted(),
            tagValueIds = chosenTags.sorted(),
            pageCount = pageCount,
            altPageCount = if (hasAlt) pageCount(random) else 0,
            lyricPageCount = if (hasVocals) 1 + random.nextInt(2) else 0,
            hasVocals = hasVocals,
            lastModifiedMs = clockMs - (30 + random.nextInt(300)) * MS_PER_DAY,
            aliases = emptyList(),
        )
    }

    private fun pageCount(random: Random): Int {
        val draw = random.nextInt(1000)
        return PAGE_CUMULATIVE.indexOfFirst { draw < it } + 1
    }

    /**
     * Two kinds of plays, both relative to the clock: a few single plays inside the recent window, and
     * repeated plays all older than the most-played minimum age. The songs behind the recent plays
     * share no game or composer with the repeated ones, so the most-played lists never contain an item
     * that was played recently.
     */
    private fun history(random: Random, songs: List<FixtureSong>, clockMs: Long): List<FixturePlay> {
        val songsByGame = songs.groupBy { it.gameId }
        val heavyGames = songsByGame.filterValues { it.size >= 2 }.keys.toList()
            .let { ids -> shuffled(random, ids) }
            .take(HEAVY_GAME_COUNT)
            .toSet()
        val repeated = heavyGames.sorted().flatMap { game ->
            shuffled(random, songsByGame.getValue(game)).take(2)
        }
        val heavyComposers = repeated.flatMap { it.composerIds }.toSet()

        val repeatedIds = repeated.map { it.id }.toSet()
        val recent = shuffled(random, songs)
            .filter { song ->
                song.gameId !in heavyGames && song.id !in repeatedIds && song.composerIds.none { it in heavyComposers }
            }
            .take(RECENT_SINGLE_COUNT)

        val minimumAgeMs = (MOST_PLAYED_MINIMUM_AGE_DAYS + 1) * MS_PER_DAY
        val oldPlays = repeated.flatMap { song ->
            List(2 + random.nextInt(5)) {
                val age = minimumAgeMs + random.nextLong((OLDEST_PLAY_DAYS - MOST_PLAYED_MINIMUM_AGE_DAYS) * MS_PER_DAY)
                FixturePlay(song.id, clockMs - age)
            }
        }
        val recentPlays = recent.mapIndexed { index, song ->
            FixturePlay(song.id, clockMs - (index + 1) * 3 * MS_PER_HOUR - random.nextLong(MS_PER_HOUR))
        }
        return (oldPlays + recentPlays).sortedWith(compareBy({ it.timeMs }, { it.songId }))
    }

    private fun searches(random: Random, gameNames: List<String>, clockMs: Long): List<FixtureSearch> =
        List(SEARCH_COUNT) { index ->
            val name = gameNames[random.nextInt(gameNames.size)]
            val query = name.substringBefore(' ').lowercase(java.util.Locale.ROOT)
            FixtureSearch(query, clockMs - (index + 1) * 5 * MS_PER_HOUR)
        }.reversed()

    private fun pickIds(random: Random, count: Int, wanted: Int): List<Long> =
        shuffled(random, (1L..count).toList()).take(wanted).sorted()

    private fun imageCode(random: Random): String {
        val alphabet = "0123456789abcdefghijklmnopqrstuvwxyz"
        return String(CharArray(5) { alphabet[random.nextInt(alphabet.length)] })
    }

    private fun shuffledIndices(random: Random, size: Int): List<Int> = shuffled(random, (0 until size).toList())

    /** Fisher-Yates driven by [random], so the order depends only on the seed. */
    private fun <T> shuffled(random: Random, items: List<T>): List<T> {
        val result = items.toMutableList()
        for (i in result.indices.reversed()) {
            val j = random.nextInt(i + 1)
            val swap = result[i]
            result[i] = result[j]
            result[j] = swap
        }
        return result
    }

    private const val HEAVY_GAME_COUNT = 20
    private const val RECENT_SINGLE_COUNT = 12
    private const val SEARCH_COUNT = 5
}
