package com.vgleadsheets.remaster.difficulty.list

import java.lang.reflect.Proxy

/**
 * A stand-in for the interface [T]: each call is answered by the handler registered for its method name,
 * or by [fallback].
 */
@Suppress("UNCHECKED_CAST")
internal inline fun <reified T : Any> stub(
    vararg handlers: Pair<String, (Array<Any?>) -> Any?>,
    noinline fallback: (String) -> Any?,
): T {
    val byName = handlers.toMap()
    return Proxy.newProxyInstance(T::class.java.classLoader, arrayOf(T::class.java)) { proxy, method, args ->
        val handler = byName[method.name]
        when {
            handler != null -> handler(args ?: emptyArray())
            method.name == "toString" -> "stub<${T::class.simpleName}>"
            method.name == "hashCode" -> System.identityHashCode(proxy)
            method.name == "equals" -> proxy === args[0]
            else -> fallback(method.name)
        }
    } as T
}
