package com.llamatik.util

// Android-only conversion: the former commonMain `expect` declarations have been removed.
// All platform implementations now live in Platform.android.kt in this same package:
//   Lock, blockingDispatcher, secureRandomBytes, envVar, pathSeparator,
//   normalizeAbsolutePath, SendChannel.sendBlocking.

internal inline fun <T> Lock.withLock(block: () -> T): T {
    lock()
    try {
        return block()
    } finally {
        unlock()
    }
}
