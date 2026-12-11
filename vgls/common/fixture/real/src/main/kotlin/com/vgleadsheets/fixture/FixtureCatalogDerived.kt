package com.vgleadsheets.fixture

/** Hash of the logical content; unaffected by how it is stored. */
val FixtureCatalog.hash: String
    get() = derived.getOrPut("hash") { FixtureHash.of(this) } as String

/** The sheet and image files the catalog's requests resolve to; derived, so never stored. */
val FixtureCatalog.files: FixtureFiles
    get() = derived.getOrPut("files") { FixtureFiles.of(this) } as FixtureFiles
