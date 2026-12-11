package com.vgleadsheets.strings

import com.vgleadsheets.strings.generated.resources.Res
import com.vgleadsheets.strings.generated.resources.allStringResources
import net.sigmabeta.sage.ui.SageComponentStringId
import net.sigmabeta.sage.ui.SageStringId
import org.jetbrains.compose.resources.getString

/** Every id the provider must map: VGLS's own plus the ones SAGE's renderers read. */
internal val allStringIds: Map<SageStringId, String> =
    VglsStringId.entries.associate { it to it.name } +
        SageComponentStringId.entries.associate { it to it.name }

/**
 * Preload every [VglsStringId]'s and [SageComponentStringId]'s text from the Compose resources.
 * Call once at startup (it's `suspend`) and hand the result to `MapStringProvider`. Each id maps
 * to the resource whose name is the lowercased enum name (matching the `<string name=...>` keys
 * in the XML).
 */
suspend fun loadVglsStrings(): Map<SageStringId, String> {
    val strings = mutableMapOf<SageStringId, String>()
    for ((id, name) in allStringIds) {
        strings[id] = getString(Res.allStringResources.getValue(name.lowercase()))
    }
    return strings
}
