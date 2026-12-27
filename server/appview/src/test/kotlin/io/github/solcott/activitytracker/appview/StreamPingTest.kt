package io.github.solcott.activitytracker.appview

import io.ktor.client.HttpClient
import io.ktor.client.engine.cio.CIO
import io.ktor.client.plugins.websocket.webSocket
import java.net.ServerSocket
import java.net.Socket
import java.security.MessageDigest
import java.util.Base64
import java.util.concurrent.CopyOnWriteArrayList
import kotlin.concurrent.thread
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.time.Duration.Companion.milliseconds
import kotlin.time.Duration.Companion.seconds
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.channels.consumeEach
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout

/** A stream whose peer stops answering without closing the connection ends, so its subscriber reconnects. */
class StreamPingTest {
    @Test
    fun `a stream whose peer goes silent ends`() = runBlocking {
        SilentWebSocketServer().use { server ->
            HttpClient(CIO) { streamWebSockets(pingInterval = 200.milliseconds) }
                .use { http ->
                    val ended = runCatching {
                        withTimeout(10.seconds) {
                            http.webSocket("ws://127.0.0.1:${server.port}/xrpc/stream") { incoming.consumeEach {} }
                        }
                    }
                    assertFalse(ended.exceptionOrNull() is TimeoutCancellationException, "the stream outlived its silent peer")
                }
            assertEquals(1, server.handshakes)
        }
    }

    /** Answers the websocket handshake, then never reads or writes again, as a peer that vanished behind a proxy does. */
    private class SilentWebSocketServer : AutoCloseable {
        private val socket = ServerSocket(0)
        private val clients = CopyOnWriteArrayList<Socket>()
        @Volatile var handshakes = 0
        val port: Int = socket.localPort

        init {
            thread(isDaemon = true) {
                while (!socket.isClosed) {
                    val client = runCatching { socket.accept() }.getOrNull() ?: break
                    clients += client
                    val reader = client.getInputStream().bufferedReader()
                    val key = generateSequence {
                        reader.readLine()
                    }
                        .takeWhile { it.isNotEmpty() }
                        .firstNotNullOfOrNull { line ->
                            line.takeIf { it.startsWith("Sec-WebSocket-Key:", ignoreCase = true) }?.substringAfter(':')?.trim()
                        }
                    val accept =
                        Base64.getEncoder().encodeToString(MessageDigest.getInstance("SHA-1").digest((key + WEBSOCKET_GUID).toByteArray()))
                    client
                        .getOutputStream()
                        .write(
                            ("HTTP/1.1 101 Switching Protocols\r\nUpgrade: websocket\r\nConnection: Upgrade\r\n" +
                                    "Sec-WebSocket-Accept: $accept\r\n\r\n")
                                .toByteArray(),
                        )
                    handshakes++
                }
            }
        }

        override fun close() {
            socket.close()
            clients.forEach { it.close() }
        }

        companion object {
            const val WEBSOCKET_GUID = "258EAFA5-E914-47DA-95CA-C5AB0DC85B11"
        }
    }
}
