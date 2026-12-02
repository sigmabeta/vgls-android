package com.vgleadsheets.notif

import com.vgleadsheets.strings.VglsStringId
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flow
import net.sigmabeta.sage.logging.BluntHatchet
import net.sigmabeta.sage.storage.common.Storage

/** The key VGLS has always stored its notifications under. Written out so a change shows up here. */
const val STORED_KEY = "NotifManager.NotifState"

fun notif(id: Long, isOneTime: Boolean = false) = Notif(
    id = id,
    title = VglsStringId.ERROR_DB_UPDATE,
    description = "n$id",
    actionLabel = "Try again",
    category = NotifCategory.ERROR,
    isOneTime = isOneTime,
)

val testHatchet = BluntHatchet()

/** The one seam the tests drive the manager through. */
fun createManager(storage: Storage, scope: CoroutineScope): NotifManager =
    createNotifManager(storage, scope, testHatchet)

/** An in-memory [Storage] whose first read can be held back. Records every save. */
class FakeStorage(initial: String? = null) : Storage {
    private val strings = mutableMapOf<String, MutableStateFlow<String?>>()
    private val readGate = CompletableDeferred<Unit>()

    var holdFirstRead = false

    val saves = mutableListOf<String>()

    init {
        if (initial != null) flowFor(STORED_KEY).value = initial
    }

    val stored: String? get() = flowFor(STORED_KEY).value

    fun releaseFirstRead() = readGate.complete(Unit)

    override fun saveString(key: String, value: String) {
        if (key == STORED_KEY) saves += value
        flowFor(key).value = value
    }

    override fun savedStringFlow(key: String): Flow<String?> = flow {
        if (holdFirstRead) readGate.await()
        emitAll(flowFor(key).asStateFlow())
    }

    override fun saveInt(key: String, value: Int) = error("not used")

    override fun savedIntFlow(key: String): Flow<Int?> = error("not used")

    private fun flowFor(key: String) = strings.getOrPut(key) { MutableStateFlow(null) }
}
