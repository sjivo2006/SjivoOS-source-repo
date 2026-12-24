package com.example.data

object VolumeKeyBridge {
    @Volatile
    var handler: ((up: Boolean, down: Boolean) -> Unit)? = null
}
