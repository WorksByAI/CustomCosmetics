package com.customcosmetics.dungeon.api.events.core

/**
 * A single registration of a handler for [Event]s
 *
 * Created via the [on], [until], [once], or [repeated] extensions
 *
 * @param listener the owner of this subscription; gates dispatch via [EventListener.running] or [EventListener.shouldHandle]
 * @param eventClass the runtime [Class] o the event being listened to
 * @param priority the execution order priority (see [Priority]). higher values run first
 * @param acceptCancelled accepts cancelled [CancellableEvent]s
 * @param callback the handler invoked with the event instance as its receiver
 */
class Subscription<T : Event>(
    val listener: EventListener,
    val eventClass: Class<*>,
    val priority: Int,
    val acceptCancelled: Boolean = false,
    val callback: T.() -> Unit,
) {
    private var lastFailureLog = 0L

    internal fun shouldLogFailure(now: Long): Boolean {
        if (lastFailureLog != 0L && now - lastFailureLog < 30_000_000_000L) return false
        lastFailureLog = now
        return true
    }

    /**
     * Removes this subscription so it no longer receives events
     */
    fun unregister() {
        EventManager.unregister(this)
    }
}
