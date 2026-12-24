package com.example.sync

import android.content.Context
import android.net.nsd.NsdManager
import android.net.nsd.NsdServiceInfo
import android.net.wifi.WifiManager
import android.os.Build
import android.util.Log
import com.example.model.Corner
import com.example.model.TechniqueType
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.io.BufferedReader
import java.io.BufferedWriter
import java.io.InputStreamReader
import java.io.OutputStreamWriter
import java.net.DatagramPacket
import java.net.DatagramSocket
import java.net.Inet4Address
import java.net.InetSocketAddress
import java.net.ServerSocket
import java.net.Socket
import java.net.SocketTimeoutException
import java.util.UUID
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.ConcurrentLinkedQueue
import java.util.concurrent.atomic.AtomicBoolean

data class LanHostStartInfo(
    val ringCode: String,
    val hostId: String,
    val localIp: String?,
    val port: Int,
)

class LanRingSyncEngine(
    context: Context,
    private val onHostMembersChanged: (List<RingMember>) -> Unit,
    private val onHostVoteReceived: (JudgeVote) -> String,
    private val onClientSessionUpdated: (RingSession) -> Unit,
    private val onClientDisconnected: (String) -> Unit,
    private val onDiscoveredRingsChanged: (List<DiscoveredLanRing>) -> Unit,
    private val onDiscoveryStatusChanged: (String?) -> Unit,
    private val onHostError: (String) -> Unit,
    private val onClientVoteAck: (voteId: String, status: String) -> Unit = { _, _ -> },
) {
    private val appContext = context.applicationContext
    private val nsdManager = appContext.getSystemService(Context.NSD_SERVICE) as? NsdManager
    private val wifiManager = appContext.getSystemService(Context.WIFI_SERVICE) as? WifiManager

    private val engineScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    // Host state
    private var serverSocket: ServerSocket? = null
    private var hostAcceptJob: Job? = null
    private var hostBeaconJob: Job? = null
    private var activeHostCode: String? = null
    private var activeHostId: String = "lan_host_${UUID.randomUUID().toString().replace("-", "").take(10)}"
    @Volatile
    private var latestHostSession: RingSession? = null
    private val connectedClients = ConcurrentHashMap<String, ClientConnection>()
    private var registrationListener: NsdManager.RegistrationListener? = null
    private var hostMulticastLock: WifiManager.MulticastLock? = null
    private var hostWifiLock: WifiManager.WifiLock? = null

    // Client state
    private var clientSocket: Socket? = null
    private var clientWriter: BufferedWriter? = null
    private var clientReadJob: Job? = null
    private val clientWriteLock = Any()
    private val clientClosingIntentionally = AtomicBoolean(false)
    val localClientId: String = "lan_${UUID.randomUUID().toString().replace("-", "").take(12)}"

    // Discovery state
    private var discoveryListener: NsdManager.DiscoveryListener? = null
    private var discoveryMulticastLock: WifiManager.MulticastLock? = null
    private var udpDiscoverySocket: DatagramSocket? = null
    private var udpDiscoveryJob: Job? = null
    private val nsdDiscoveryActive = AtomicBoolean(false)
    private val discoveredMap = ConcurrentHashMap<String, DiscoveredLanRing>()
    private val discoveredLastSeenMs = ConcurrentHashMap<String, Long>()
    private val resolveQueue = ConcurrentLinkedQueue<NsdServiceInfo>()
    private val isResolving = AtomicBoolean(false)

    private class ClientConnection(
        val clientId: String,
        val socket: Socket,
        val writer: BufferedWriter,
        val member: RingMember,
        val writeLock: Any = Any(),
    )

    // --- HOST ---

    suspend fun startHost(
        ringCode: String,
        initialSessionBuilder: (hostId: String, memberIds: List<String>) -> RingSession,
    ): Result<LanHostStartInfo> = withContext(Dispatchers.IO) {
        stopHost()
        disconnectClient(notifyListener = false)

        return@withContext try {
            val socket = try {
                ServerSocket().apply {
                    reuseAddress = true
                    bind(InetSocketAddress(LanSyncProtocol.DEFAULT_PORT), 50)
                }
            } catch (_: Exception) {
                ServerSocket().apply {
                    reuseAddress = true
                    bind(InetSocketAddress(0), 50)
                }
            }

            val port = socket.localPort
            val localIp = LanSyncProtocol.getLocalIpv4Address()
            val hostId = activeHostId
            serverSocket = socket
            activeHostCode = ringCode
            latestHostSession = initialSessionBuilder(hostId, listOf(hostId))

            hostWifiLock = acquireWifiLock("TkdScoreHostWifi")
            emitCurrentHostMembers()
            registerNsdService(ringCode, port)
            startUdpBeacon(ringCode, port)

            hostAcceptJob = engineScope.launch {
                while (isActive && !socket.isClosed) {
                    try {
                        val incoming = socket.accept()
                        engineScope.launch { handleIncomingClient(incoming, ringCode, hostId) }
                    } catch (_: Exception) {
                        if (!socket.isClosed) {
                            onHostError("LAN host stopped unexpectedly.")
                        }
                        break
                    }
                }
            }

            Result.success(
                LanHostStartInfo(
                    ringCode = ringCode,
                    hostId = hostId,
                    localIp = localIp,
                    port = port,
                ),
            )
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            stopHost()
            Result.failure(IllegalStateException("Could not start LAN server: ${e.localizedMessage ?: "Port error"}"))
        }
    }

    private fun handleIncomingClient(socket: Socket, expectedRingCode: String, hostId: String) {
        var registeredClientId: String? = null
        try {
            socket.tcpNoDelay = true
            socket.keepAlive = true
            socket.soTimeout = 10_000 // timeout strictly for initial HELLO handshake

            val reader = BufferedReader(InputStreamReader(socket.getInputStream(), Charsets.UTF_8))
            val writer = BufferedWriter(OutputStreamWriter(socket.getOutputStream(), Charsets.UTF_8))

            val helloLine = readBoundedLine(reader) ?: return
            val hello = JSONObject(helloLine)
            if (hello.optString("type") != "HELLO") {
                sendLine(writer, Any(), LanSyncProtocol.encodeError("Invalid handshake."))
                return
            }

            val providedCode = hello.optString("ringCode").trim().uppercase()
            if (providedCode != expectedRingCode) {
                sendLine(writer, Any(), LanSyncProtocol.encodeError("Invalid Ring Code ($providedCode)."))
                return
            }

            if (connectedClients.size >= LanSyncProtocol.MAX_CLIENTS - 1) {
                sendLine(writer, Any(), LanSyncProtocol.encodeError("Ring is full (max 10 devices)."))
                return
            }

            val clientId = LanSyncProtocol.sanitizeText(
                hello.optString("clientId"),
                "c_${UUID.randomUUID().toString().take(8)}",
                64,
            )
            val roleStr = hello.optString("role")
            val role = if (roleStr == RingRole.JUDGE.label) RingRole.JUDGE else RingRole.DISPLAY
            val seatNumber = if (role == RingRole.JUDGE) hello.optInt("seatNumber", 1).coerceIn(1, 4) else 0
            val label = LanSyncProtocol.sanitizeText(
                hello.optString("label"),
                if (role == RingRole.JUDGE) "Judge $seatNumber" else "Coach Display",
                40,
            )

            // Replace existing stale connection from the same client ID if reconnecting
            connectedClients.remove(clientId)?.let { old ->
                runCatching { old.socket.close() }
            }

            val member = RingMember(
                id = clientId,
                memberUid = clientId,
                hostUid = hostId,
                displayLabel = label,
                role = role.label,
                seatNumber = seatNumber.toLong(),
            )
            val conn = ClientConnection(clientId = clientId, socket = socket, writer = writer, member = member)
            connectedClients[clientId] = conn
            registeredClientId = clientId

            // Clear read timeout once authenticated so idle displays stay connected indefinitely
            socket.soTimeout = 0

            val snapshot = latestHostSession?.copy(
                memberUids = listOf(hostId) + connectedClients.keys,
            )
            if (snapshot != null) {
                latestHostSession = snapshot
                sendLine(conn.writer, conn.writeLock, LanSyncProtocol.encodeWelcome(snapshot))
            }
            emitCurrentHostMembers()

            // Message loop
            while (engineScope.isActive && !socket.isClosed) {
                val line = readBoundedLine(reader) ?: break
                val msg = runCatching { JSONObject(line) }.getOrNull() ?: continue
                when (msg.optString("type")) {
                    "BYE" -> break
                    "VOTE" -> {
                        if (role != RingRole.JUDGE) continue
                        val cornerName = msg.optString("corner")
                        val techName = msg.optString("technique")
                        val validCorner = enumValues<Corner>().any { it.name == cornerName }
                        val validTech = enumValues<TechniqueType>().any { it.name == techName }
                        if (!validCorner || !validTech) continue

                        val voteId = LanSyncProtocol.sanitizeText(
                            msg.optString("voteId"),
                            "lv_${UUID.randomUUID().toString().replace("-", "").take(12)}",
                            64,
                        )
                        val judgeLabel = LanSyncProtocol.sanitizeText(
                            msg.optString("judgeLabel"),
                            "J$seatNumber",
                            30,
                        )
                        val vote = JudgeVote(
                            id = voteId,
                            judgeUid = clientId,
                            hostUid = hostId,
                            judgeLabel = judgeLabel,
                            corner = cornerName,
                            technique = techName,
                            roundNumber = msg.optLong("roundNumber", 1L).coerceIn(1L, 5L),
                            clientEpochMs = msg.optLong("clientEpochMs", System.currentTimeMillis()),
                            status = "PENDING",
                        )
                        val initialStatus = onHostVoteReceived(vote)
                        sendLine(conn.writer, conn.writeLock, LanSyncProtocol.encodeVoteAck(voteId, initialStatus))
                    }
                }
            }
        } catch (e: Exception) {
            Log.w(TAG, "LAN client disconnected: ${e.message}")
        } finally {
            if (registeredClientId != null) {
                connectedClients.remove(registeredClientId)
                emitCurrentHostMembers()
            }
            runCatching { socket.close() }
        }
    }

    fun broadcastHostState(session: RingSession) {
        val withMembers = session.copy(
            hostUid = activeHostId,
            memberUids = listOf(activeHostId) + connectedClients.keys,
        )
        latestHostSession = withMembers
        val payload = LanSyncProtocol.encodeState(withMembers)
        engineScope.launch {
            val deadIds = mutableListOf<String>()
            connectedClients.forEach { (id, conn) ->
                val ok = sendLine(conn.writer, conn.writeLock, payload)
                if (!ok) deadIds.add(id)
            }
            if (deadIds.isNotEmpty()) {
                deadIds.forEach { id ->
                    connectedClients.remove(id)?.let { runCatching { it.socket.close() } }
                }
                emitCurrentHostMembers()
            }
        }
    }

    fun sendVoteStatusToClient(clientId: String, voteId: String, status: String) {
        val conn = connectedClients[clientId] ?: return
        val payload = LanSyncProtocol.encodeVoteAck(voteId, status)
        engineScope.launch {
            sendLine(conn.writer, conn.writeLock, payload)
        }
    }

    private fun emitCurrentHostMembers() {
        val hostMember = RingMember(
            id = activeHostId,
            memberUid = activeHostId,
            hostUid = activeHostId,
            displayLabel = "Center Host (LAN)",
            role = RingRole.HOST.label,
            seatNumber = 0L,
        )
        val sorted = connectedClients.values
            .map { it.member }
            .sortedWith(compareBy<RingMember> { it.seatNumber }.thenBy { it.displayLabel })
        onHostMembersChanged(listOf(hostMember) + sorted)
    }

    fun stopHost() {
        val closeMsg = LanSyncProtocol.encodeClosed()
        connectedClients.values.forEach { conn ->
            runCatching { sendLine(conn.writer, conn.writeLock, closeMsg) }
            runCatching { conn.socket.close() }
        }
        connectedClients.clear()

        hostBeaconJob?.cancel()
        hostBeaconJob = null
        hostAcceptJob?.cancel()
        hostAcceptJob = null
        runCatching { serverSocket?.close() }
        serverSocket = null
        activeHostCode = null
        latestHostSession = null

        unregisterNsdService()
        releaseMulticastLock(hostMulticastLock)
        hostMulticastLock = null
        releaseWifiLock(hostWifiLock)
        hostWifiLock = null
    }

    // --- CLIENT ---

    suspend fun connectAsClient(
        hostIp: String,
        port: Int,
        ringCode: String,
        role: RingRole,
        seatNumber: Int,
        label: String,
    ): Result<RingSession> = withContext(Dispatchers.IO) {
        disconnectClient(notifyListener = false)
        stopHost()
        clientClosingIntentionally.set(false)

        val cleanIp = hostIp.trim()
        val normalizedCode = ringCode.trim().uppercase()
        if (cleanIp.isBlank()) {
            return@withContext Result.failure(IllegalArgumentException("Enter the Host IP address or select a discovered ring."))
        }
        if (!LanSyncProtocol.isValidRingCode(normalizedCode)) {
            return@withContext Result.failure(IllegalArgumentException("Enter a valid 6-character Ring Code."))
        }
        if (port !in 1..65535) {
            return@withContext Result.failure(IllegalArgumentException("Invalid port number."))
        }

        val socket = Socket()
        return@withContext try {
            socket.tcpNoDelay = true
            socket.keepAlive = true
            socket.connect(InetSocketAddress(cleanIp, port), LanSyncProtocol.CONNECT_TIMEOUT_MS)
            socket.soTimeout = 6_000

            val writer = BufferedWriter(OutputStreamWriter(socket.getOutputStream(), Charsets.UTF_8))
            val reader = BufferedReader(InputStreamReader(socket.getInputStream(), Charsets.UTF_8))

            val hello = LanSyncProtocol.encodeHello(
                ringCode = normalizedCode,
                clientId = localClientId,
                role = role,
                seatNumber = seatNumber,
                label = label,
            )
            if (!sendLine(writer, clientWriteLock, hello)) {
                runCatching { socket.close() }
                return@withContext Result.failure(IllegalStateException("Could not send handshake to $cleanIp:$port."))
            }

            val replyLine = readBoundedLine(reader)
                ?: run {
                    runCatching { socket.close() }
                    return@withContext Result.failure(IllegalStateException("Host closed the connection."))
                }
            val reply = JSONObject(replyLine)
            when (reply.optString("type")) {
                "ERROR" -> {
                    val msg = reply.optString("message", "Rejected by host.")
                    runCatching { socket.close() }
                    Result.failure(IllegalStateException(msg))
                }
                "WELCOME" -> {
                    val sessionJson = reply.optJSONObject("session")
                        ?: run {
                            runCatching { socket.close() }
                            return@withContext Result.failure(IllegalStateException("Malformed welcome payload."))
                        }
                    val session = LanSyncProtocol.sessionFromJson(sessionJson)
                    socket.soTimeout = 0
                    clientSocket = socket
                    clientWriter = writer
                    startClientReadLoop(socket, reader)
                    Result.success(session)
                }
                else -> {
                    runCatching { socket.close() }
                    Result.failure(IllegalStateException("Unexpected response from host."))
                }
            }
        } catch (e: CancellationException) {
            runCatching { socket.close() }
            throw e
        } catch (e: Exception) {
            runCatching { socket.close() }
            Result.failure(
                IllegalStateException(
                    "Could not reach $cleanIp:$port on LAN. Make sure both devices share the same Wi-Fi or hotspot.",
                ),
            )
        }
    }

    private fun startClientReadLoop(socket: Socket, reader: BufferedReader) {
        clientReadJob?.cancel()
        clientReadJob = engineScope.launch {
            var reason = "Lost LAN connection to host."
            try {
                while (isActive && !socket.isClosed) {
                    val line = readBoundedLine(reader) ?: break
                    val msg = runCatching { JSONObject(line) }.getOrNull() ?: continue
                    when (msg.optString("type")) {
                        "STATE" -> {
                            msg.optJSONObject("session")?.let { obj ->
                                onClientSessionUpdated(LanSyncProtocol.sessionFromJson(obj))
                            }
                        }
                        "VOTE_ACK" -> {
                            val voteId = msg.optString("voteId")
                            val status = msg.optString("status")
                            if (voteId.isNotBlank() && status.isNotBlank()) {
                                onClientVoteAck(voteId, status)
                            }
                        }
                        "CLOSED" -> {
                            reason = "Host closed the ring."
                            break
                        }
                    }
                }
            } catch (_: Exception) {
                // Socket closed / EOF
            } finally {
                val intentional = clientClosingIntentionally.get()
                runCatching { socket.close() }
                if (clientSocket === socket) {
                    clientSocket = null
                    clientWriter = null
                }
                if (!intentional) {
                    onClientDisconnected(reason)
                }
            }
        }
    }

    suspend fun sendClientVote(
        judgeLabel: String,
        corner: Corner,
        technique: TechniqueType,
        roundNumber: Int,
    ): Result<String> = withContext(Dispatchers.IO) {
        val writer = clientWriter ?: return@withContext Result.failure(IllegalStateException("Not connected to LAN host."))
        val voteId = "lv_${UUID.randomUUID().toString().replace("-", "").take(12)}"
        val payload = LanSyncProtocol.encodeVote(
            voteId = voteId,
            judgeLabel = judgeLabel,
            corner = corner,
            technique = technique,
            roundNumber = roundNumber,
            clientEpochMs = System.currentTimeMillis(),
        )
        val ok = sendLine(writer, clientWriteLock, payload)
        if (ok) Result.success(voteId)
        else Result.failure(IllegalStateException("Failed to send vote over LAN."))
    }

    fun disconnectClient(notifyListener: Boolean = false) {
        clientClosingIntentionally.set(true)
        val writer = clientWriter
        val socket = clientSocket
        clientReadJob?.cancel()
        clientReadJob = null
        clientWriter = null
        clientSocket = null

        if (writer != null || socket != null) {
            engineScope.launch {
                if (writer != null) {
                    runCatching { sendLine(writer, clientWriteLock, LanSyncProtocol.encodeBye()) }
                }
                runCatching { socket?.close() }
            }
        }
        if (notifyListener) {
            onClientDisconnected("Disconnected from LAN ring.")
        }
    }

    // --- NSD (mDNS) + UDP BEACON DISCOVERY & BROADCAST ---

    private fun acquireMulticastLock(tag: String): WifiManager.MulticastLock? = runCatching {
        wifiManager?.createMulticastLock(tag)?.apply {
            setReferenceCounted(false)
            acquire()
        }
    }.getOrNull()

    private fun releaseMulticastLock(lock: WifiManager.MulticastLock?) {
        runCatching {
            if (lock?.isHeld == true) lock.release()
        }
    }

    @Suppress("DEPRECATION")
    private fun acquireWifiLock(tag: String): WifiManager.WifiLock? = runCatching {
        val mode = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            WifiManager.WIFI_MODE_FULL_LOW_LATENCY
        } else {
            WifiManager.WIFI_MODE_FULL_HIGH_PERF
        }
        wifiManager?.createWifiLock(mode, tag)?.apply {
            setReferenceCounted(false)
            acquire()
        }
    }.getOrNull()

    private fun releaseWifiLock(lock: WifiManager.WifiLock?) {
        runCatching {
            if (lock?.isHeld == true) lock.release()
        }
    }

    private fun startUdpBeacon(ringCode: String, tcpPort: Int) {
        hostBeaconJob?.cancel()
        hostBeaconJob = engineScope.launch {
            var socket: DatagramSocket? = null
            try {
                socket = DatagramSocket().apply {
                    broadcast = true
                    reuseAddress = true
                }
                while (isActive && activeHostCode == ringCode) {
                    val currentIp = LanSyncProtocol.getLocalIpv4Address()
                    val payload = LanSyncProtocol.encodeBeacon(ringCode, tcpPort, currentIp)
                        .toByteArray(Charsets.UTF_8)
                    val targets = LanSyncProtocol.getSubnetBroadcastAddresses()
                    targets.forEach { target ->
                        runCatching {
                            val packet = DatagramPacket(
                                payload,
                                payload.size,
                                target,
                                LanSyncProtocol.DEFAULT_BEACON_PORT,
                            )
                            socket.send(packet)
                        }
                    }
                    delay(LanSyncProtocol.BEACON_INTERVAL_MS)
                }
            } catch (_: CancellationException) {
                // Normal stop
            } catch (e: Exception) {
                Log.w(TAG, "UDP beacon stopped: ${e.message}")
            } finally {
                runCatching { socket?.close() }
            }
        }
    }

    private fun registerNsdService(ringCode: String, port: Int) {
        val nsd = nsdManager ?: run {
            onDiscoveryStatusChanged("Broadcasting over local UDP beacon (port ${LanSyncProtocol.DEFAULT_BEACON_PORT}).")
            return
        }
        hostMulticastLock = acquireMulticastLock("TkdScoreHostNsd")
        val serviceInfo = NsdServiceInfo().apply {
            serviceName = "${LanSyncProtocol.NSD_NAME_PREFIX}$ringCode"
            serviceType = LanSyncProtocol.NSD_SERVICE_TYPE
            setPort(port)
        }
        val listener = object : NsdManager.RegistrationListener {
            override fun onServiceRegistered(info: NsdServiceInfo) {
                onDiscoveryStatusChanged("Broadcasting on Wi-Fi / Hotspot (${info.serviceName})")
            }

            override fun onRegistrationFailed(serviceInfo: NsdServiceInfo, errorCode: Int) {
                onDiscoveryStatusChanged("mDNS unavailable (code $errorCode) — still broadcasting via UDP & QR code.")
            }

            override fun onServiceUnregistered(serviceInfo: NsdServiceInfo) {}

            override fun onUnregistrationFailed(serviceInfo: NsdServiceInfo, errorCode: Int) {}
        }
        registrationListener = listener
        runCatching {
            nsd.registerService(serviceInfo, NsdManager.PROTOCOL_DNS_SD, listener)
        }.onFailure {
            onDiscoveryStatusChanged("mDNS unavailable — broadcasting via UDP & QR code.")
        }
    }

    private fun unregisterNsdService() {
        val listener = registrationListener ?: return
        registrationListener = null
        runCatching { nsdManager?.unregisterService(listener) }
    }

    private fun recordDiscoveredRing(ring: DiscoveredLanRing) {
        discoveredMap[ring.ringCode] = ring
        discoveredLastSeenMs[ring.ringCode] = System.currentTimeMillis()
        onDiscoveredRingsChanged(discoveredMap.values.sortedBy { it.ringCode })
    }

    private fun pruneStaleRings() {
        val now = System.currentTimeMillis()
        var removed = false
        discoveredLastSeenMs.entries.removeIf { (code, lastSeen) ->
            val stale = (now - lastSeen) > LanSyncProtocol.BEACON_STALE_MS
            if (stale) {
                discoveredMap.remove(code)
                removed = true
            }
            stale
        }
        if (removed) {
            onDiscoveredRingsChanged(discoveredMap.values.sortedBy { it.ringCode })
        }
    }

    private fun startUdpDiscoveryListener() {
        udpDiscoveryJob?.cancel()
        runCatching { udpDiscoverySocket?.close() }
        udpDiscoveryJob = engineScope.launch {
            var socket: DatagramSocket? = null
            try {
                socket = DatagramSocket(null).apply {
                    reuseAddress = true
                    broadcast = true
                    soTimeout = 1500
                    bind(InetSocketAddress(LanSyncProtocol.DEFAULT_BEACON_PORT))
                }
                udpDiscoverySocket = socket
                val buffer = ByteArray(1024)
                while (isActive && !socket.isClosed) {
                    try {
                        val packet = DatagramPacket(buffer, buffer.size)
                        socket.receive(packet)
                        val raw = String(packet.data, packet.offset, packet.length, Charsets.UTF_8)
                        val senderIp = (packet.address as? Inet4Address)?.hostAddress
                        val ring = LanSyncProtocol.parseBeacon(raw, senderIp)
                        if (ring != null) {
                            recordDiscoveredRing(ring)
                        }
                    } catch (_: SocketTimeoutException) {
                        pruneStaleRings()
                    }
                }
            } catch (_: CancellationException) {
                // Normal stop
            } catch (e: Exception) {
                Log.w(TAG, "UDP discovery listener ended: ${e.message}")
            } finally {
                if (udpDiscoverySocket === socket) udpDiscoverySocket = null
                runCatching { socket?.close() }
            }
        }
    }

    fun startDiscovery() {
        stopDiscovery()
        discoveredMap.clear()
        discoveredLastSeenMs.clear()
        onDiscoveredRingsChanged(emptyList())

        discoveryMulticastLock = acquireMulticastLock("TkdScoreDiscoverNsd")
        startUdpDiscoveryListener()
        onDiscoveryStatusChanged("Scanning Wi-Fi & Hotspot for active rings...")

        val nsd = nsdManager ?: return
        val listener = object : NsdManager.DiscoveryListener {
            override fun onDiscoveryStarted(regType: String) {
                nsdDiscoveryActive.set(true)
                onDiscoveryStatusChanged("Scanning Wi-Fi & Hotspot for active rings...")
            }

            override fun onServiceFound(service: NsdServiceInfo) {
                if (!LanSyncProtocol.isMatchingServiceType(service.serviceType)) return
                val name = service.serviceName ?: return
                if (!name.uppercase().startsWith(LanSyncProtocol.NSD_NAME_PREFIX)) return
                resolveQueue.offer(service)
                processNextResolve()
            }

            override fun onServiceLost(service: NsdServiceInfo) {
                val code = LanSyncProtocol.extractRingCodeFromServiceName(service.serviceName ?: return) ?: return
                discoveredMap.remove(code)
                discoveredLastSeenMs.remove(code)
                onDiscoveredRingsChanged(discoveredMap.values.sortedBy { it.ringCode })
            }

            override fun onDiscoveryStopped(serviceType: String) {
                nsdDiscoveryActive.set(false)
            }

            override fun onStartDiscoveryFailed(serviceType: String, errorCode: Int) {
                nsdDiscoveryActive.set(false)
                discoveryListener = null
                // Keep UDP beacon discovery running even when mDNS fails (e.g., errorCode 3 / hotspot)
                onDiscoveryStatusChanged("Scanning via UDP beacon (mDNS code $errorCode).")
            }

            override fun onStopDiscoveryFailed(serviceType: String, errorCode: Int) {
                nsdDiscoveryActive.set(false)
            }
        }
        discoveryListener = listener
        runCatching {
            nsd.discoverServices(LanSyncProtocol.NSD_SERVICE_TYPE, NsdManager.PROTOCOL_DNS_SD, listener)
        }.onFailure {
            discoveryListener = null
            onDiscoveryStatusChanged("Scanning via UDP beacon (mDNS unavailable).")
        }
    }

    @Suppress("DEPRECATION")
    private fun extractIpv4FromServiceInfo(serviceInfo: NsdServiceInfo): String? {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
            val v4 = serviceInfo.hostAddresses.firstOrNull { addr ->
                addr is Inet4Address && !addr.isLoopbackAddress && !addr.isLinkLocalAddress
            }?.hostAddress
            if (!v4.isNullOrBlank() && LanSyncProtocol.isValidIpv4(v4)) return v4
        }
        val legacy = serviceInfo.host
        if (legacy is Inet4Address && !legacy.isLoopbackAddress && !legacy.isLinkLocalAddress) {
            val ip = legacy.hostAddress
            if (!ip.isNullOrBlank() && LanSyncProtocol.isValidIpv4(ip)) return ip
        }
        return null
    }

    @Suppress("DEPRECATION")
    private fun processNextResolve() {
        val nsd = nsdManager ?: return
        if (!isResolving.compareAndSet(false, true)) return
        val next = resolveQueue.poll() ?: run {
            isResolving.set(false)
            return
        }
        val resolveListener = object : NsdManager.ResolveListener {
            override fun onResolveFailed(serviceInfo: NsdServiceInfo, errorCode: Int) {
                isResolving.set(false)
                processNextResolve()
            }

            override fun onServiceResolved(serviceInfo: NsdServiceInfo) {
                val name = serviceInfo.serviceName ?: ""
                val hostIp = extractIpv4FromServiceInfo(serviceInfo)
                val ringCode = LanSyncProtocol.extractRingCodeFromServiceName(name)
                if (!hostIp.isNullOrBlank() && ringCode != null && serviceInfo.port in 1..65535) {
                    recordDiscoveredRing(
                        DiscoveredLanRing(
                            serviceName = name,
                            ringCode = ringCode,
                            hostIp = hostIp,
                            port = serviceInfo.port,
                        ),
                    )
                }
                isResolving.set(false)
                processNextResolve()
            }
        }
        runCatching {
            nsd.resolveService(next, resolveListener)
        }.onFailure {
            isResolving.set(false)
            processNextResolve()
        }
    }

    fun stopDiscovery() {
        udpDiscoveryJob?.cancel()
        udpDiscoveryJob = null
        runCatching { udpDiscoverySocket?.close() }
        udpDiscoverySocket = null

        val listener = discoveryListener
        discoveryListener = null
        resolveQueue.clear()
        isResolving.set(false)
        if (listener != null) {
            nsdDiscoveryActive.set(false)
            runCatching { nsdManager?.stopServiceDiscovery(listener) }
        }
        releaseMulticastLock(discoveryMulticastLock)
        discoveryMulticastLock = null
    }

    fun shutdown() {
        stopDiscovery()
        stopHost()
        disconnectClient(notifyListener = false)
    }

    // --- I/O HELPERS ---

    private fun readBoundedLine(reader: BufferedReader): String? {
        val sb = StringBuilder()
        while (sb.length < LanSyncProtocol.MAX_LINE_BYTES) {
            val ch = reader.read()
            if (ch == -1) return if (sb.isEmpty()) null else sb.toString()
            if (ch == '\n'.code) return sb.toString()
            if (ch != '\r'.code) sb.append(ch.toChar())
        }
        return null // Line exceeded safe limit
    }

    private fun sendLine(writer: BufferedWriter, lock: Any, line: String): Boolean {
        return try {
            synchronized(lock) {
                writer.write(line)
                writer.write("\n")
                writer.flush()
            }
            true
        } catch (_: Exception) {
            false
        }
    }

    companion object {
        private const val TAG = "LanRingSync"
    }
}
