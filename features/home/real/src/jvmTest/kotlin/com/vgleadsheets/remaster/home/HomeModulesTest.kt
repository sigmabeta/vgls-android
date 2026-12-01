package com.vgleadsheets.remaster.home

import com.vgleadsheets.database.dao.ComposerDataSource
import com.vgleadsheets.database.dao.GameDataSource
import com.vgleadsheets.database.dao.SongDataSource
import com.vgleadsheets.database.dao.TagValueDataSource
import com.vgleadsheets.database.source.ComposerPlayCountDataSource
import com.vgleadsheets.database.source.GamePlayCountDataSource
import com.vgleadsheets.database.source.SongHistoryDataSource
import com.vgleadsheets.database.source.SongPlayCountDataSource
import com.vgleadsheets.database.source.TagValuePlayCountDataSource
import com.vgleadsheets.model.Composer
import com.vgleadsheets.model.Game
import com.vgleadsheets.model.Song
import com.vgleadsheets.model.history.ComposerPlayCount
import com.vgleadsheets.model.history.GamePlayCount
import com.vgleadsheets.model.history.SongHistoryEntry
import com.vgleadsheets.model.history.SongPlayCount
import com.vgleadsheets.remaster.home.modules.MostPlaysComposerModule
import com.vgleadsheets.remaster.home.modules.MostPlaysGamesModule
import com.vgleadsheets.remaster.home.modules.MostPlaysSongsModule
import com.vgleadsheets.remaster.home.modules.MostSongsComposersModule
import com.vgleadsheets.remaster.home.modules.MostSongsGamesModule
import com.vgleadsheets.remaster.home.modules.NeverPlayedSongModule
import com.vgleadsheets.remaster.home.modules.RecentSongsModule
import com.vgleadsheets.repository.ComposerRepository
import com.vgleadsheets.repository.GameRepository
import com.vgleadsheets.repository.RandomRepository
import com.vgleadsheets.repository.history.SongHistoryRepository
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.toList
import kotlinx.coroutines.runBlocking
import kotlinx.datetime.LocalDate
import net.sigmabeta.sage.appcomm.LCE
import net.sigmabeta.sage.coroutines.SageDispatchers
import net.sigmabeta.sage.list.DelayManager
import net.sigmabeta.sage.logging.Hatchet
import net.sigmabeta.sage.time.TimeProvider
import net.sigmabeta.sage.ui.SageStringId
import net.sigmabeta.sage.ui.StringProvider
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.lang.reflect.Proxy
import kotlin.coroutines.EmptyCoroutineContext
import kotlin.random.Random
import kotlin.time.Duration.Companion.days
import kotlin.time.Duration.Companion.milliseconds
import kotlin.time.Instant

class HomeModulesTest {
    @Test
    fun sameDataClockAndRandomnessGiveTheSameLists() {
        assertEquals(combinedOutput(NOW, SeededRandomProvider(1)), combinedOutput(NOW, SeededRandomProvider(1)))
    }

    @Test
    fun differentRandomnessChangesTheOrder() {
        val first = combinedOutput(NOW, SeededRandomProvider(1))
        val second = combinedOutput(NOW, SeededRandomProvider(2))

        // Every shuffled module reorders, not just one of them.
        SHUFFLED_MODULES.forEach { name ->
            assertNotEquals(name, first.getValue(name), second.getValue(name))
        }
    }

    @Test
    fun listsDoNotDependOnTheOrderModulesDrawRandomness() {
        val provider = SeededRandomProvider(1)
        val expected = combinedOutput(NOW, provider)

        // A module that drew first (and often) must not shift what any other module gets.
        repeat(DRAWS) { provider.randomFor("MostSongsGamesModule").nextInt() }

        assertEquals(expected, combinedOutput(NOW, provider))
    }

    @Test
    fun clockDecidesWhichModulesAreOldEnoughToShow() {
        val recentlyPlayed = combinedOutput(PLAY_TIME + 1.days, SeededRandomProvider(1))
        val longAgo = combinedOutput(PLAY_TIME + 30.days, SeededRandomProvider(1))

        assertEquals(false, recentlyPlayed.getValue("MostPlaysSongsModule").shouldShow)
        assertEquals(true, longAgo.getValue("MostPlaysSongsModule").shouldShow)
    }

    @Test
    fun clockDayChangesTheNeverPlayedSelection() {
        val today = combinedOutput(NOW, SeededRandomProvider(1)).getValue("NeverPlayedSongModule")
        val laterDay = combinedOutput(NOW + 3.days, SeededRandomProvider(1)).getValue("NeverPlayedSongModule")

        assertNotEquals(today.items, laterDay.items)
    }

    @Test
    fun seededProviderGivesEachKeyItsOwnSequence() {
        val provider = SeededRandomProvider(7)

        assertEquals(provider.randomFor("a").nextLong(), provider.randomFor("a").nextLong())
        assertNotEquals(provider.randomFor("a").nextLong(), provider.randomFor("b").nextLong())
    }

    @Test
    fun systemProviderVariesBetweenCalls() {
        val provider = SystemRandomProvider()

        assertNotEquals(provider.randomFor("a").nextLong(), provider.randomFor("a").nextLong())
    }

    @Test
    fun recentSongsHideWhenEveryPlayIsJustOutsideTheLastFourDays() {
        val state = recentSongsState(NOW, listOf(NOW - FOUR_DAYS - 1.milliseconds, NOW - FOUR_DAYS - 1.days))

        assertFalse(state.shouldShow)
    }

    @Test
    fun recentSongsShowWhenAPlayIsJustInsideTheLastFourDays() {
        val state = recentSongsState(NOW, listOf(NOW - FOUR_DAYS + 1.milliseconds, NOW - FOUR_DAYS + 2.milliseconds))

        assertTrue(state.shouldShow)
    }

    @Test
    fun recentSongsShowWhenTheNewestPlayIsExactlyFourDaysOldAsWithinIncludesTheBoundary() {
        val state = recentSongsState(NOW, listOf(NOW - FOUR_DAYS, NOW - FOUR_DAYS - 1.days))

        assertTrue(state.shouldShow)
    }

    @Test
    fun recentSongsHideWhenNoSongWasEverPlayed() {
        assertFalse(recentSongsState(NOW, emptyList()).shouldShow)
    }

    @Test
    fun recentSongsShowWhenOnlyOneOfSeveralPlaysFallsInsideTheLastFourDays() {
        val state = recentSongsState(
            NOW,
            listOf(NOW - 1.days, NOW - FOUR_DAYS - 1.milliseconds, NOW - 30.days),
        )

        assertTrue(state.shouldShow)
    }

    @Test
    fun recentSongsShowWhenAPlayHasAFutureTimestampFromClockSkew() {
        assertTrue(recentSongsState(NOW, listOf(NOW + 1.days, NOW + 2.days)).shouldShow)
    }

    private fun recentSongsState(now: Instant, playTimes: List<Instant>): HomeModuleState {
        val songs = SONGS.associateBy { it.id }
        val history = SongHistoryRepository(
            songHistoryDataSource = stub<SongHistoryDataSource>(
                "getRecentSongs" to {
                    flowOf(
                        playTimes.mapIndexed { index, playTime ->
                            val song = SONGS[index % SONGS.size]
                            SongHistoryEntry(song.id, playTime.ms(), index.toLong())
                        }
                    )
                },
            ),
            gamePlayCountDataSource = stub(),
            composerPlayCountDataSource = stub(),
            songPlayCountDataSource = stub(),
            tagValuePlayCountDataSource = stub(),
            gameDataSource = stub(),
            composerDataSource = stub(),
            tagValueDataSource = stub(),
            songDataSource = stub("getOneByIdSync" to { args -> songs.getValue(args[0] as Long) }),
            coroutineScope = CoroutineScope(EmptyCoroutineContext),
            dispatchers = SageDispatchers(Dispatchers.Unconfined, Dispatchers.Unconfined, Dispatchers.Unconfined, Dispatchers.Unconfined),
            hatchet = stub(fallback = { null }),
        )
        val module = RecentSongsModule(
            history,
            stub<StringProvider>("getString" to { args -> (args[0] as SageStringId).toString() }),
            FakeTime(now),
            stub<DelayManager>("shouldDelay" to { false }),
        )

        return runBlocking {
            (module.setup().toList().last() as LCE.Content).data
        }
    }

    private fun combinedOutput(now: Instant, randomProvider: RandomProvider): Map<String, HomeModuleState> {
        val clock = FakeTime(now)
        val delays = stub<DelayManager>("shouldDelay" to { false })
        val strings = stub<StringProvider>("getString" to { args -> (args[0] as SageStringId).toString() })
        val songs = SONGS.associateBy { it.id }

        val songSource = stub<SongDataSource>(
            "getHighestId" to { flowOf(SONGS.size.toLong()) },
            "getOneById" to { args -> flowOf(songs.getValue(args[0] as Long)) },
            "getOneByIdSync" to { args -> songs.getValue(args[0] as Long) },
        )
        val gameSource = stub<GameDataSource>(
            "getMostSongsGames" to { flowOf(GAMES) },
            "getOneByIdSync" to { args -> GAMES.first { it.id == args[0] as Long } },
        )
        val composerSource = stub<ComposerDataSource>(
            "getMostSongsComposers" to { flowOf(COMPOSERS) },
            "getOneByIdSync" to { args -> COMPOSERS.first { it.id == args[0] as Long } },
        )
        val hatchet = stub<Hatchet>(fallback = { null })

        val history = SongHistoryRepository(
            songHistoryDataSource = stub<SongHistoryDataSource>(
                "getRecentSongs" to { flowOf(SONGS.take(3).map { SongHistoryEntry(it.id, PLAY_TIME.ms(), it.id) }) },
            ),
            gamePlayCountDataSource = stub<GamePlayCountDataSource>(
                "getMostPlays" to { flowOf(GAMES.map { GamePlayCount(it.id, 3, PLAY_TIME.ms()) }) },
            ),
            composerPlayCountDataSource = stub<ComposerPlayCountDataSource>(
                "getMostPlays" to { flowOf(COMPOSERS.map { ComposerPlayCount(it.id, 3, PLAY_TIME.ms()) }) },
            ),
            songPlayCountDataSource = stub<SongPlayCountDataSource>(
                "getMostPlays" to { flowOf(SONGS.take(8).map { SongPlayCount(it.id, 3, PLAY_TIME.ms()) }) },
                "getPlayCount" to { args ->
                    // Only the even-numbered songs have ever been played.
                    val id = args[0] as Long
                    flowOf(if (id % 2 == 0L) SongPlayCount(id, 1, PLAY_TIME.ms()) else null)
                },
            ),
            tagValuePlayCountDataSource = stub<TagValuePlayCountDataSource>(),
            gameDataSource = gameSource,
            composerDataSource = composerSource,
            tagValueDataSource = stub<TagValueDataSource>(),
            songDataSource = songSource,
            coroutineScope = CoroutineScope(EmptyCoroutineContext),
            dispatchers = SageDispatchers(Dispatchers.Unconfined, Dispatchers.Unconfined, Dispatchers.Unconfined, Dispatchers.Unconfined),
            hatchet = hatchet,
        )
        val randomRepository = RandomRepository(songSource, composerSource, gameSource, hatchet)

        val modules = listOf(
            RecentSongsModule(history, strings, clock, delays),
            MostPlaysSongsModule(history, strings, randomProvider, clock, delays),
            MostPlaysGamesModule(history, strings, randomProvider, clock, delays),
            MostPlaysComposerModule(history, strings, randomProvider, clock, delays),
            MostSongsGamesModule(GameRepository(gameSource), strings, randomProvider, delays),
            MostSongsComposersModule(ComposerRepository(composerSource), strings, randomProvider, delays),
            NeverPlayedSongModule(randomRepository, history, strings, clock, randomProvider, delays),
        )

        return runBlocking {
            modules.associate { module ->
                val last = module.setup().toList().last() as LCE.Content
                last.data.moduleName to last.data
            }
        }
    }

    private fun Instant.ms() = toEpochMilliseconds()

    private class FakeTime(private val now: Instant) : TimeProvider {
        override fun now() = now

        override fun localDateFromString(date: String): LocalDate? = null

        override fun longDateTextFromMillis(timestamp: Long): String? =
            java.time.Instant.ofEpochMilli(timestamp).atZone(java.time.ZoneOffset.UTC).toLocalDate().toString()

        override fun longDateTimeText(instant: Instant) = instant.toString()
    }

    @Suppress("UNCHECKED_CAST")
    private inline fun <reified T : Any> stub(
        vararg handlers: Pair<String, (Array<Any?>) -> Any?>,
        noinline fallback: ((String) -> Any?)? = null,
    ): T {
        val byName = handlers.toMap()
        return Proxy.newProxyInstance(T::class.java.classLoader, arrayOf(T::class.java)) { proxy, method, args ->
            val handler = byName[method.name]
            when {
                handler != null -> handler(args ?: emptyArray())
                method.name == "toString" -> "stub<${T::class.simpleName}>"
                method.name == "hashCode" -> System.identityHashCode(proxy)
                method.name == "equals" -> proxy === args[0]
                fallback != null -> fallback(method.name)
                else -> error("Unexpected call to ${T::class.simpleName}.${method.name}")
            }
        } as T
    }

    private companion object {
        private const val DRAWS = 5
        private const val CATALOG_SIZE = 30

        private val NOW = Instant.parse("2026-06-15T12:00:00Z")
        private val PLAY_TIME = Instant.parse("2026-06-14T12:00:00Z")
        private val FOUR_DAYS = 4.days

        private val SHUFFLED_MODULES = listOf(
            "MostPlaysSongsModule",
            "MostPlaysGamesModule",
            "MostPlaysComposerModule",
            "MostSongsGamesModule",
            "MostSongsComposersModule",
            "NeverPlayedSongModule",
        )

        private val GAMES = (1L..CATALOG_SIZE).map { id ->
            Game(id, "Game $id", null, false, 1, null, 0, false, false)
        }

        private val COMPOSERS = (1L..CATALOG_SIZE).map { id ->
            Composer(id, "Composer $id", null, 1, null, false, 0, false, false)
        }

        private val SONGS = (1L..CATALOG_SIZE).map { id ->
            Song(id, "Song $id", "song$id", id, "Game $id", null, false, 1, 0, 0, null, 0, false, false, false, id, 0)
        }
    }
}
