package com.cercapuzzle.app

object SearchState {
    @Volatile var running = false
    @Volatile var count = 0L
    @Volatile var rate = 0.0
    @Volatile var lastKey = ""
    @Volatile var startKey = ""
    @Volatile var curKey = ""
    @Volatile var foundHex: String? = null
    @Volatile var bits = 71
}
