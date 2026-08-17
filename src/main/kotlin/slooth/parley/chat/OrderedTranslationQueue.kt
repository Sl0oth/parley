package slooth.parley.chat

import net.minecraft.client.Minecraft
import net.minecraft.network.chat.Component
import slooth.parley.translation.providers.TranslationProvider
import java.util.ArrayDeque
import java.util.concurrent.Executors
import java.util.concurrent.TimeUnit

/**
 * Keeps translated chat readable: messages are released in arrival order as one translated
 * replacement line. A short timeout always releases the original.
 */
object OrderedTranslationQueue {
    private data class Pending(
        val id: Long,
        val original: Component,
        val originalText: String,
        val senderName: String,
        val translatedMessage: ((TranslationProvider.TranslationResult) -> Component)? = null,
        var complete: Boolean = false,
        var result: TranslationProvider.TranslationResult? = null
    )

    private val pending = ArrayDeque<Pending>()
    private var nextId = 0L
    private val timeoutExecutor = Executors.newSingleThreadScheduledExecutor { runnable ->
        Thread(runnable, "Parley translation display").apply { isDaemon = true }
    }

    /** Returns null rather than delaying more chat when the API is already backed up. */
    fun enqueue(
        original: Component,
        originalText: String,
        senderName: String,
        translatedMessage: ((TranslationProvider.TranslationResult) -> Component)? = null
    ): Long? {
        if (pending.size >= MAX_PENDING) return null
        val id = ++nextId
        pending.addLast(Pending(id, original, originalText, senderName, translatedMessage))
        timeoutExecutor.schedule({
            Minecraft.getInstance().execute { complete(id, null) }
        }, HOLD_TIMEOUT_MS, TimeUnit.MILLISECONDS)
        return id
    }

    fun complete(id: Long, result: TranslationProvider.TranslationResult?) {
        val entry = pending.firstOrNull { it.id == id } ?: return
        if (entry.complete) return
        entry.complete = true
        entry.result = result
        flush()
    }

    fun cancel(id: Long) {
        val iterator = pending.iterator()
        while (iterator.hasNext()) {
            if (iterator.next().id == id) {
                iterator.remove()
                break
            }
        }
    }

    private fun flush() {
        while (pending.firstOrNull()?.complete == true) {
            val entry = pending.removeFirst()
            val result = entry.result
            if (result == null) {
                Minecraft.getInstance().gui.getChat().addClientSystemMessage(entry.original)
            } else {
                val message = entry.translatedMessage?.invoke(result)
                    ?: TranslationRenderer.translatedMessage(entry.original, entry.originalText, result)
                Minecraft.getInstance().gui.getChat().addClientSystemMessage(message)
            }
        }
    }

    private const val HOLD_TIMEOUT_MS = 1_250L
    private const val MAX_PENDING = 30
}
