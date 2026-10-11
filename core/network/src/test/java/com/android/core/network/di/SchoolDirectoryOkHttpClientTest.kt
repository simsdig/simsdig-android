package com.android.core.network.di

import com.android.core.network.UserAgentInterceptor
import okhttp3.Dns
import okhttp3.Request
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.net.InetAddress
import java.net.InetSocketAddress
import java.net.Proxy
import java.net.ServerSocket
import java.net.Socket
import java.net.SocketAddress
import java.net.SocketTimeoutException
import javax.net.SocketFactory
import kotlin.concurrent.thread

/**
 * The central host answers its name with four Cloudflare addresses, and OkHttp 4 tries them one
 * after the other with the whole connect timeout each (SG-223). A network that cannot reach the
 * first one used to hold the school picker on its spinner for 30 seconds.
 *
 * The directory client is run here against a name that resolves to an address that never answers
 * and then to a server on this machine. The address that never answers is not actually waited on:
 * the socket notes the connect timeout OkHttp handed it and fails the way the kernel would once that
 * time ran out, so the test is quick and needs no network.
 */
class SchoolDirectoryOkHttpClientTest {

    private val server = ServerSocket(0, 1, InetAddress.getLoopbackAddress())
    private val connectTimeouts = mutableListOf<Int>()

    @After
    fun closeServer() {
        server.close()
    }

    @Test
    fun `an unreachable address costs at most five seconds before the next one is tried`() {
        answerOnce("[]")
        val client = schoolDirectoryOkHttpClient(UserAgentInterceptor("SIMSDIG-test"))
            .newBuilder()
            .dns(object : Dns {
                override fun lookup(hostname: String) = listOf(UNREACHABLE, InetAddress.getLoopbackAddress())
            })
            .socketFactory(UnreachableFirstSocketFactory())
            // Straight to the fake addresses, whatever proxy the test JVM was started with.
            .proxy(Proxy.NO_PROXY)
            .build()

        val code = client.newCall(
            Request.Builder().url("http://$HOST:${server.localPort}/schools").build()
        ).execute().use { it.code }

        assertEquals("the list comes from the second address", 200, code)
        assertEquals("the address that never answers is tried once", 1, connectTimeouts.size)
        assertTrue(
            "it may hold the picker for ${connectTimeouts.single()} ms, at most 5000",
            connectTimeouts.single() in 1..5_000,
        )
    }

    /** Serves one plain HTTP response on [server], to whichever connection arrives first. */
    private fun answerOnce(body: String) {
        thread(isDaemon = true) {
            server.accept().use { socket ->
                val reader = socket.getInputStream().bufferedReader()
                while (reader.readLine().orEmpty().isNotEmpty()) Unit
                val bytes = body.toByteArray()
                socket.getOutputStream().apply {
                    write("HTTP/1.1 200 OK\r\nContent-Length: ${bytes.size}\r\nConnection: close\r\n\r\n".toByteArray())
                    write(bytes)
                }
            }
        }
    }

    /** Sockets that time out at once on [UNREACHABLE], noting the timeout, and connect elsewhere. */
    private inner class UnreachableFirstSocketFactory : SocketFactory() {

        override fun createSocket(): Socket = object : Socket() {
            override fun connect(endpoint: SocketAddress, timeout: Int) {
                if ((endpoint as InetSocketAddress).address == UNREACHABLE) {
                    connectTimeouts += timeout
                    throw SocketTimeoutException("connect timed out")
                }
                super.connect(endpoint, timeout)
            }
        }

        override fun createSocket(host: String, port: Int): Socket = unused()
        override fun createSocket(host: String, port: Int, localHost: InetAddress, localPort: Int): Socket =
            unused()
        override fun createSocket(host: InetAddress, port: Int): Socket = unused()
        override fun createSocket(address: InetAddress, port: Int, localAddress: InetAddress, localPort: Int): Socket =
            unused()

        private fun unused(): Nothing = throw UnsupportedOperationException("OkHttp only calls createSocket()")
    }

    private companion object {
        const val HOST = "simsdig.test"

        /** TEST-NET-1 (RFC 5737): reserved for documentation, so nothing ever answers on it. */
        val UNREACHABLE: InetAddress = InetAddress.getByAddress(byteArrayOf(192.toByte(), 0, 2, 1))
    }
}
