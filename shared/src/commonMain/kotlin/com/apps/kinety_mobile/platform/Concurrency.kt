package com.apps.kinety_mobile.platform

import kotlinx.atomicfu.atomic
import kotlinx.atomicfu.locks.reentrantLock
import kotlinx.atomicfu.locks.withLock

/** Mismo uso que `java.util.concurrent.atomic.AtomicBoolean`. */
class AtomicBoolean(initial: Boolean) {
    private val value = atomic(initial)
    fun get(): Boolean = value.value
    fun set(newValue: Boolean) { value.value = newValue }
    fun compareAndSet(expect: Boolean, update: Boolean): Boolean = value.compareAndSet(expect, update)
    fun getAndSet(newValue: Boolean): Boolean = value.getAndSet(newValue)
}

/** Mapa seguro entre hilos, con lo que la app usaba de `ConcurrentHashMap`. */
class ConcurrentHashMap<K, V> {
    private val lock = reentrantLock()
    private val map = HashMap<K, V>()

    operator fun get(key: K): V? = lock.withLock { map[key] }
    operator fun set(key: K, value: V) { lock.withLock { map[key] = value } }
    fun remove(key: K): V? = lock.withLock { map.remove(key) }
    fun clear() { lock.withLock { map.clear() } }
    fun containsKey(key: K): Boolean = lock.withLock { map.containsKey(key) }
    val size: Int get() = lock.withLock { map.size }
}
