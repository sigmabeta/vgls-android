package com.vgleadsheets.remaster.home

/**
 * Breaks ties between Home sections of equal [Priority]. Modules load concurrently, so without a policy
 * the order of equal-priority sections is whichever module happened to report first.
 */
interface HomeSectionOrder {
    /** Lower ranks come first among sections of the same priority; equal ranks keep their arrival order. */
    fun rankOf(module: ModuleDetails): Int
}

/** Today's behaviour: equal-priority sections stay in the order their modules first reported. */
object ArrivalHomeSectionOrder : HomeSectionOrder {
    override fun rankOf(module: ModuleDetails): Int = 0
}

/** Equal-priority sections follow [moduleNames], whatever order their modules finish loading in. */
data class ProviderHomeSectionOrder(private val moduleNames: List<String>) : HomeSectionOrder {
    override fun rankOf(module: ModuleDetails): Int {
        val index = moduleNames.indexOf(module.name)
        return if (index >= 0) index else moduleNames.size
    }

    companion object {
        fun of(provider: HomeModuleProvider) = ProviderHomeSectionOrder(
            provider.modules.map { it.javaClass.simpleName }
        )
    }
}
