package com.vgleadsheets.remaster.home

import net.sigmabeta.sage.appcomm.LCE
import net.sigmabeta.sage.components.SectionHeaderListModel
import net.sigmabeta.sage.ui.StringProvider
import org.junit.Assert.assertEquals
import org.junit.Test
import java.lang.reflect.Proxy

class HomeSectionOrderTest {
    private val names = listOf("Alpha", "Bravo", "Charlie", "Delta")

    @Test
    fun providerOrderGivesTheSameListForEveryArrivalOrder() {
        val order = ProviderHomeSectionOrder(names)

        permutations(names).forEach { arrival ->
            assertEquals(arrival.toString(), names, titles(stateArriving(arrival, order)))
        }
    }

    @Test
    fun providerOrderStillSortsByPriorityFirst() {
        val order = ProviderHomeSectionOrder(listOf("Late", "Early"))
        val state = State(
            sectionOrder = order,
            moduleStatesByPriority = linkedMapOf(
                entry("Late", Priority.LOW),
                entry("Early", Priority.HIGH),
            ),
        )

        assertEquals(listOf("Early", "Late"), titles(state))
    }

    @Test
    fun arrivalOrderKeepsEqualPrioritySectionsInTheOrderTheyArrived() {
        permutations(names).forEach { arrival ->
            assertEquals(arrival.toString(), arrival, titles(stateArriving(arrival, ArrivalHomeSectionOrder)))
        }
    }

    @Test
    fun stateUsesArrivalOrderUnlessToldOtherwise() {
        val arrival = listOf("Delta", "Alpha")
        val state = State(moduleStatesByPriority = linkedMapOf(*arrival.map { entry(it) }.toTypedArray()))

        assertEquals(arrival, titles(state))
    }

    private fun stateArriving(arrival: List<String>, order: HomeSectionOrder) = State(
        sectionOrder = order,
        moduleStatesByPriority = linkedMapOf(*arrival.map { entry(it) }.toTypedArray()),
    )

    private fun entry(name: String, priority: Priority = Priority.MID): Pair<ModuleDetails, LCE<HomeModuleState>> =
        ModuleDetails(name, priority) to LCE.Content(HomeModuleState(name, shouldShow = true, title = name))

    private fun titles(state: State): List<String> {
        val strings = Proxy.newProxyInstance(
            StringProvider::class.java.classLoader,
            arrayOf(StringProvider::class.java)
        ) { _, _, _ -> error("unused") } as StringProvider

        return state.toListItems(strings).filterIsInstance<SectionHeaderListModel>().map { it.title }
    }

    private fun <T> permutations(items: List<T>): List<List<T>> =
        if (items.size <= 1) {
            listOf(items)
        } else {
            items.flatMap { head -> permutations(items - head).map { listOf(head) + it } }
        }
}
