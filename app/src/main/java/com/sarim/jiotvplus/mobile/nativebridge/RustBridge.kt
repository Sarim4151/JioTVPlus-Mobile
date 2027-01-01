package com.sarim.jiotvplus.mobile.nativebridge

object RustBridge {
    private val available: Boolean = try {
        System.loadLibrary("streamcore")
        true
    } catch (_: UnsatisfiedLinkError) {
        false
    }

    external fun nativeAdd(a: Int, b: Int): Int

    fun isAvailable(): Boolean = available

    fun add(a: Int, b: Int): Int =
        if (available) nativeAdd(a, b) else a + b
}
