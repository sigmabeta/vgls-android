package com.vgleadsheets.fixture.real

import com.vgleadsheets.fixture.FixtureGenerator
import java.io.File

/** Entry point of the `generateFixtureFiles` task: the single argument is the output directory. */
fun main(args: Array<String>) {
    require(args.size == 1) { "usage: GenerateFixtureFiles <output directory>" }
    System.setProperty("java.awt.headless", "true")
    FixtureFileWriter.write(FixtureGenerator.generate(), File(args[0]))
}
