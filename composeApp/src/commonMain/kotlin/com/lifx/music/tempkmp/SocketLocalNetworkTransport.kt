package com.lifx.music.tempkmp

expect class SocketLocalNetworkTransport(port: Int = 0) {
    suspend fun connect()
    suspend fun sendData(data: ByteArray, ipAddress: String)
}