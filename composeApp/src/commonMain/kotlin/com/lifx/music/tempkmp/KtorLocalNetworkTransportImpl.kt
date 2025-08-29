package com.lifx.music.tempkmp

import co.touchlab.kermit.Logger
import io.ktor.network.selector.SelectorManager
import io.ktor.network.sockets.BoundDatagramSocket
import io.ktor.network.sockets.Datagram
import io.ktor.network.sockets.InetSocketAddress
import io.ktor.network.sockets.aSocket
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.IO
import kotlinx.coroutines.awaitCancellation
import kotlinx.io.Buffer
import kotlinx.io.InternalIoApi


class KtorLocalNetworkTransportImpl(val port: Int = 0) {
    private val logger = Logger.withTag("KtorLocalNetworkTransportImpl")

    private var socket: BoundDatagramSocket? = null

    private val selector = SelectorManager(Dispatchers.IO)

    @OptIn(InternalIoApi::class)
    suspend fun connect() {
        try {
            socket = aSocket(selector).udp().bind(port = port, configure = {
                broadcast = true
            })
            awaitCancellation()
        } catch (e: Throwable) {
            logger.i("Restarting socket after error", e)
        } finally {
            disconnect()
        }
    }

    fun disconnect() {
        socket?.dispose()
        socket = null
    }

    suspend fun sendData(data: ByteArray, ipAddress: String) {
        try {
            val source = Buffer().apply { write(data) }
            val datagram = Datagram(source, InetSocketAddress(ipAddress, 56700))
            socket?.send(datagram)
            logger.v("SENT")
        } catch (e: Throwable) {
            logger.w("Error sending ${e.message}", e)
            throw e
        }
    }
}