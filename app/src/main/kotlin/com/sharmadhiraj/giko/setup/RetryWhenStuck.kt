package com.sharmadhiraj.giko.setup

import java.io.IOException
import java.util.concurrent.Callable
import java.util.concurrent.ExecutionException
import java.util.concurrent.Executors
import java.util.concurrent.TimeUnit
import java.util.concurrent.TimeoutException

private val workers = Executors.newCachedThreadPool { Thread(it, "retry-when-stuck").apply { isDaemon = true } }

/** Interrupts a call that does not come back and makes it again, with twice the patience each time. */
fun <T> retryWhenStuck(tries: Int, firstMillis: Long, call: () -> T): T {
    repeat(tries) { attempt ->
        val answer = workers.submit(Callable(call))
        try {
            return answer.get(firstMillis shl attempt, TimeUnit.MILLISECONDS)
        } catch (error: ExecutionException) {
            throw error.cause ?: error
        } catch (_: TimeoutException) {
            answer.cancel(true)
        }
    }
    throw IOException("No answer after $tries tries")
}
