package com.vgleadsheets.fixture.real

import com.vgleadsheets.fixture.FixtureCatalog
import java.io.File

/** The small JSON file stored beside the databases: the hash, seed and fixed clock results are keyed by. */
object FixtureManifest {
    fun render(catalog: FixtureCatalog): String = """
        {
          "fixtureHash": "${catalog.hash}",
          "seed": ${catalog.seed},
          "clockMs": ${catalog.clockMs},
          "catalogSchemaVersion": ${FixtureDatabaseWriter.CATALOG_SCHEMA_VERSION},
          "userContentSchemaVersion": ${FixtureDatabaseWriter.USER_CONTENT_SCHEMA_VERSION},
          "games": ${catalog.games.size},
          "composers": ${catalog.composers.size},
          "songs": ${catalog.songs.size}
        }
    """.trimIndent() + "\n"

    fun write(catalog: FixtureCatalog, file: File) = file.writeText(render(catalog))
}
