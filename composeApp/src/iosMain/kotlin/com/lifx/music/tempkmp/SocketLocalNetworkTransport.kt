package com.lifx.music.tempkmp

import co.touchlab.kermit.Logger
import kotlinx.cinterop.ExperimentalForeignApi
import kotlinx.cinterop.IntVar
import kotlinx.cinterop.alloc
import kotlinx.cinterop.cValuesOf
import kotlinx.cinterop.convert
import kotlinx.cinterop.memScoped
import kotlinx.cinterop.ptr
import kotlinx.cinterop.refTo
import kotlinx.cinterop.reinterpret
import kotlinx.cinterop.sizeOf
import kotlinx.cinterop.toKString
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.IO
import kotlinx.coroutines.awaitCancellation
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.withContext
import platform.darwin.inet_pton
import platform.posix.AF_INET
import platform.posix.INADDR_ANY
import platform.posix.SOCK_DGRAM
import platform.posix.SOL_SOCKET
import platform.posix.SO_BROADCAST
import platform.posix.bind
import platform.posix.close
import platform.posix.errno
import platform.posix.sendto
import platform.posix.setsockopt
import platform.posix.sockaddr_in
import platform.posix.socket
import platform.posix.strerror

@OptIn(ExperimentalForeignApi::class)
actual class SocketLocalNetworkTransport actual constructor(val port: Int) {
    private val logger = Logger.withTag("IosLocalNetworkTransportImpl")

    private sealed class Errors : Exception() {
        data class SendError(override val message: String) : Errors()
        data class InvalidAddress(val ipAddress: String) : Errors()
    }

    private var socketFd: Int = -1

    actual suspend fun connect() {
        try {
            prepareSocket()
            awaitCancellation()
        } catch (e: Throwable) {
            logger.i("Socket error", e)
        } finally {
            disconnect()
        }
    }

    private suspend fun prepareSocket() {
        logger.i("Connecting ($port)")

        val success = withContext(Dispatchers.IO) {
            bind(port)
        }

        if (success) {
            logger.i("Connected ($port)")
        }
    }

    actual suspend fun sendData(data: ByteArray, ipAddress: String) {

        try {
            withContext(Dispatchers.IO) {
                send(data, ipAddress, OUTGOING_PORT)
            }
            logger.v("SENT")
        } catch (e: Throwable) {
            logger.w("Error sending ${e.message}", e)
        }
    }

    private fun bind(port: Int): Boolean {
        if (socketFd != -1) {
            logger.e("Socket already bound or in use.")
            return false
        }

        socketFd = socket(AF_INET, SOCK_DGRAM, 0)
        if (socketFd < 0) {
            logger.e("Socket creation failed")
            return false
        }

        memScoped {
            val serverAddr = alloc<sockaddr_in>()
            serverAddr.sin_family = AF_INET.convert()
            serverAddr.sin_port = port.toUShort().htons() // Convert port to network byte order
            serverAddr.sin_addr.s_addr = INADDR_ANY // Bind to any available interface

            if (bind(socketFd, serverAddr.ptr.reinterpret(), sizeOf<sockaddr_in>().convert()) < 0) {
                logger.e("Socket bind failed")
                disconnect() // Clean up created socket
                return false
            }

            setsockopt(socketFd, SOL_SOCKET, SO_BROADCAST, cValuesOf(1), sizeOf<IntVar>().convert())
        }
        logger.d("UDP Socket bound to port $port")
        return true
    }

    private fun send(data: ByteArray, address: String, port: Int) {
        memScoped {
            val destAddr = alloc<sockaddr_in>()
            destAddr.sin_family = AF_INET.convert()
            destAddr.sin_port = port.toUShort().htons()

            // Convert IP address string to network address structure
            if (inet_pton(AF_INET, address, destAddr.sin_addr.ptr) != 1) {
                throw Errors.InvalidAddress(address)
            }

            val sentBytes = sendto(
                socketFd,
                data.refTo(0), // Get a C pointer to the start of the ByteArray
                data.size.convert(),
                0, // Flags
                destAddr.ptr.reinterpret(),
                sizeOf<sockaddr_in>().convert(),
            )

            if (sentBytes < 0) {
                val currentErrno = errno // Capture errno immediately after the failing call
                throw Errors.SendError(strerror(currentErrno)?.toKString().orEmpty())
            }
            if (sentBytes.toInt() != data.size) {
                logger.w("Not all bytes were sent. Sent: $sentBytes, Expected: ${data.size}")
            }
        }
    }

    private fun disconnect() {
        if (socketFd != -1) {
            logger.d("Closing UDP socket ($socketFd)")
            if (close(socketFd) < 0) {
                logger.w("Failed to close socket")
            }
            socketFd = -1
        }
    }

    companion object {
        private const val OUTGOING_PORT = 56700
    }
}

fun UShort.htons(): UShort = ((toInt() and 0xFF) shl 8).toUShort() or ((toInt() and 0xFF00) shr 8).toUShort()