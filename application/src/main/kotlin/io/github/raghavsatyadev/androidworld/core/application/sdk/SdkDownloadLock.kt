package io.github.raghavsatyadev.androidworld.core.application.sdk

import java.util.concurrent.atomic.AtomicBoolean

/**
 * Shared lock for SDK downloads (system image installs and AVD creation that may download an image),
 * so cancelling one never sweeps files belonging to another in-progress download.
 */
object SdkDownloadLock {
    private val busy = AtomicBoolean(false)

    fun tryAcquire(): Boolean = busy.compareAndSet(false, true)

    fun release() {
        busy.set(false)
    }
}
