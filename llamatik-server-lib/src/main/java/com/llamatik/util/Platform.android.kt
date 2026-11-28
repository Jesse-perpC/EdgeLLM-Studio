package com.llamatik.util

import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.channels.SendChannel
import kotlinx.coroutines.channels.trySendBlocking
import java.io.File
import java.security.SecureRandom
import java.util.concurrent.locks.ReentrantLock

internal class Lock {
    private val delegate = ReentrantLock()

    fun lock() = delegate.lock()
    fun unlock() = delegate.unlock()
}

private val random = SecureRandom()

internal val blockingDispatcher: CoroutineDispatcher = Dispatchers.IO

internal fun secureRandomBytes(size: Int): ByteArray = ByteArray(size).also(random::nextBytes)

internal fun envVar(name: String): String? = System.getenv(name)

internal val pathSeparator: String = File.separator

/**
 * Absolute, normalized path. The KMP/JVM implementation used java.nio.file.Path,
 * which is only available from Android API 26; this Android implementation uses
 * java.io.File so it works down to minSdk 24. Invalid paths (including NUL bytes)
 * still produce IllegalArgumentException, which callers map to HTTP 400.
 */
internal fun normalizeAbsolutePath(raw: String): String {
    if (raw.contains('\u0000')) throw IllegalArgumentException("Invalid path")
    return try {
        File(raw).canonicalFile.absolutePath
    } catch (e: Exception) {
        throw IllegalArgumentException("Invalid path", e)
    }
}

internal fun <E> SendChannel<E>.sendBlocking(element: E): Boolean = trySendBlocking(element).isSuccess
