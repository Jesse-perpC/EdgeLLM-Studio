package com.llamatik.sdk.agent.memory

import java.util.UUID

internal fun generateId(): String = UUID.randomUUID().toString().take(8)
internal fun currentTimeMs(): Long = System.currentTimeMillis()
