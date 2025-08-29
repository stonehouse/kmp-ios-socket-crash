package com.lifx.music.tempkmp

actual class SocketLocalNetworkTransport actual constructor(val port: Int) {
    actual suspend fun connect() {
    }
    actual suspend fun sendData(data: ByteArray, ipAddress: String) {
    }
}