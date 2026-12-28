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

/** Mismo uso que `java.util.concurrent.atomic.AtomicInteger`. */
class AtomicInt(initial: Int) {
    private val value = atomic(initial)
    fun get(): Int = value.value
    fun set(newValue: Int) { value.value = newValue }
    fun incrementAndGet(): Int = value.incrementAndGet()
    fun decrementAndGet(): Int = value.decrementAndGet()
}

/** Mismo uso que `java.util.concurrent.atomic.AtomicLong`. */
class AtomicLong(initial: Long) {
    private val value = atomic(initial)
    fun get(): Long = value.value
    fun set(newValue: Long) { value.value = newValue }
    fun incrementAndGet(): Long = value.incrementAndGet()
}

/** Mapa seguro entre hilos, con lo que la app usaba de `ConcurrentHashMap`. */
class ConcurrentHashMap<K, V> {
    private val lock = reentrantLock()
    private val map = HashMap<K, V>()

    operator fun get(key: K): V? = lock.withLock { map[key] }
    operator fun set(key: K, value: V) { lock.withLock { map[key] = value } }
    fun putIfAbsent(key: K, value: V): V? = lock.withLock {
        val existing = map[key]
        if (existing == null) {
            map[key] = value
            null
        } else {
            existing
        }
    }
    fun remove(key: K): V? = lock.withLock { map.remove(key) }
    fun remove(key: K, expectedValue: V): Boolean = lock.withLock {
        if (map[key] == expectedValue) {
            map.remove(key)
            true
        } else {
            false
        }
    }
    fun clear() { lock.withLock { map.clear() } }
    fun containsKey(key: K): Boolean = lock.withLock { map.containsKey(key) }
    val size: Int get() = lock.withLock { map.size }
}
