package com.vgleadsheets.remaster.home

import java.lang.reflect.Proxy

/**
 * A stand-in for the interface [T]: each call is answered by the handler registered for its method name,
 * or by [fallback], and anything else fails the test.
 */
@Suppress("UNCHECKED_CAST")
internal inline fun <reified T : Any> stub(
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
