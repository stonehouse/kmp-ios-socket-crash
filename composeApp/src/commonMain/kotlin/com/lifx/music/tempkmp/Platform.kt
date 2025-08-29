package com.lifx.music.tempkmp

interface Platform {
    val name: String
}

expect fun getPlatform(): Platform