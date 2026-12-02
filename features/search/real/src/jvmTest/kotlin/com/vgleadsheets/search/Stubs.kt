package com.vgleadsheets.search

import java.lang.reflect.Proxy

/** A stand-in for the interface [T] whose every call fails the test; override what a test needs. */
@Suppress("UNCHECKED_CAST")
internal inline fun <reified T : Any> unused(): T =
    Proxy.newProxyInstance(T::class.java.classLoader, arrayOf(T::class.java)) { proxy, method, args ->
        when (method.name) {
            "toString" -> "unused<${T::class.simpleName}>"
            "hashCode" -> System.identityHashCode(proxy)
            "equals" -> proxy === args[0]
            else -> error("Unexpected call to ${T::class.simpleName}.${method.name}")
        }
    } as T
