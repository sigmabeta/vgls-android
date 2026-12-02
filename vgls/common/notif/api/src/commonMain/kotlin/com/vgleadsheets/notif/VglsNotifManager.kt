package com.vgleadsheets.notif

import com.vgleadsheets.strings.VglsStringId
import kotlinx.coroutines.CoroutineScope
import net.sigmabeta.sage.logging.Hatchet
import net.sigmabeta.sage.notif.StorageNotifManager
import net.sigmabeta.sage.storage.common.Storage

/**
 * The key VGLS stores its notifications under. Part of users' stored data: it must not change.
 */
const val NOTIF_STORAGE_KEY = "NotifManager.NotifState"

/** Builds the app's [NotifManager], persisted in [storage]. [scope] must outlive it. */
fun createNotifManager(
    storage: Storage,
    scope: CoroutineScope,
    hatchet: Hatchet,
): NotifManager = StorageNotifManager(
    storage = storage,
    scope = scope,
    hatchet = hatchet,
    storageKey = NOTIF_STORAGE_KEY,
    titleSerializer = VglsStringId.serializer(),
    categorySerializer = NotifCategory.serializer(),
)
