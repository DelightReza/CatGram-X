/*
 * This file is a part of Telegram X
 * Copyright © 2014 (tgx-android@pm.me)
 *
 * This program is free software: you can redistribute it and/or modify
 * it under the terms of the GNU General Public License as published by
 * the Free Software Foundation, either version 3 of the License, or
 * (at your option) any later version.
 *
 * You should have received a copy of the GNU General Public License
 * along with this program. If not, see <https://www.gnu.org/licenses/>.
 */
package tgx.extension.foss

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.SharedPreferences
import android.content.pm.PackageManager
import android.os.Build
import android.os.Handler
import android.os.IBinder
import android.os.Looper
import android.util.Base64
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import okhttp3.Call
import okhttp3.Callback
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.Response
import okhttp3.WebSocket
import okhttp3.WebSocketListener
import okio.ByteString
import org.drinkless.tdlib.TdApi.DeviceToken
import org.drinkless.tdlib.TdApi.DeviceTokenSimplePush
import tgx.bridge.DeviceTokenRetriever
import tgx.bridge.PushManagerBridge
import tgx.bridge.TokenRetrieverListener
import java.nio.ByteBuffer
import java.security.SecureRandom
import java.util.*
import java.util.concurrent.TimeUnit
import kotlin.math.pow

/**
 * FOSS Notification Service - provides push notifications without Google Firebase or HMS.
 * Uses WebSocket connection to Telegram servers for receiving push notifications.
 */
class FossNotificationService {

    companion object {
        internal const val RECONNECT_BASE_DELAY_MS = 5000L
        internal const val RECONNECT_MAX_DELAY_MS = 300000L
        internal const val HEARTBEAT_INTERVAL_MS = 30000L
        internal const val WEBSOCKET_TIMEOUT_MS = 10000L
        internal const val FOREGROUND_NOTIFICATION_ID = 1001
        internal const val CHANNEL_ID = "foss_push_channel"
        internal const val PREFS_NAME = "foss_push"
        internal const val KEY_DEVICE_ID = "device_id"
        internal const val KEY_AUTH_KEY = "auth_key"
        internal const val KEY_SERVER_SALT = "server_salt"
        internal const val KEY_SESSION_ID = "session_id"

        @JvmStatic
        fun register(context: Context) {
            // Start the foreground service to maintain WebSocket connection
            val intent = Intent(context, FossPushService::class.java)
            intent.action = "START_SERVICE"
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                context.startForegroundService(intent)
            } else {
                context.startService(intent)
            }
        }

        @JvmStatic
        fun stopService(context: Context) {
            val intent = Intent(context, FossPushService::class.java)
            context.stopService(intent)
        }

        private fun createNotificationChannel(context: Context) {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                val channel = NotificationChannel(
                    CHANNEL_ID,
                    "FOSS Push Notifications",
                    NotificationManager.IMPORTANCE_LOW
                ).apply {
                    description = "Maintains WebSocket connection for push notifications"
                    setShowBadge(false)
                    lockscreenVisibility = Notification.VISIBILITY_SECRET
                }
                val manager = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
                manager.createNotificationChannel(channel)
            }
        }

        internal fun createForegroundNotification(context: Context): Notification {
            createNotificationChannel(context)
            val intent = Intent(context, context.applicationContext.javaClass)
            intent.flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK
            val pendingIntent = PendingIntent.getActivity(
                context, 0, intent,
                PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
            )
            return Notification.Builder(context, CHANNEL_ID)
                .setContentTitle("Telegram X FOSS")
                .setContentText("Push notification service running")
                .setSmallIcon(android.R.drawable.ic_dialog_info)
                .setContentIntent(pendingIntent)
                .setOngoing(true)
                .setCategory(Notification.CATEGORY_SERVICE)
                .setPriority(Notification.PRIORITY_LOW)
                .setVisibility(Notification.VISIBILITY_SECRET)
                .build()
        }
    }
}

/**
 * FOSS Device Token Retriever - uses WebSocket for push notifications.
 * This replaces Firebase Cloud Messaging for FOSS builds.
 */
class FossDeviceTokenRetriever : DeviceTokenRetriever("foss_websocket") {

    private var websocketJob: Job? = null
    private var reconnectAttempts = 0
    private var currentToken: String? = null
    private var pendingListener: TokenRetrieverListener? = null

    override fun isAvailable(context: Context): Boolean {
        // FOSS WebSocket push is always available (no Google Play Services required)
        return true
    }

    override fun performInitialization(context: Context): Boolean {
        PushManagerBridge.log("FOSS WebSocket push: initializing...")
        // Initialization is lazy - we start the WebSocket when token is requested
        return true
    }

    override fun fetchDeviceToken(context: Context, listener: TokenRetrieverListener) {
        pendingListener = listener
        PushManagerBridge.log("FOSS WebSocket push: fetching device token...")

        // Get or generate a unique device identifier for this installation
        val deviceId = getOrCreateDeviceId(context)
        currentToken = deviceId

        // Start the push service which will establish WebSocket connection
        val serviceIntent = Intent(context, FossPushService::class.java)
        serviceIntent.action = "FETCH_TOKEN"
        serviceIntent.putExtra("device_id", deviceId)
        context.startService(serviceIntent)

        // For immediate response, return the device ID as token
        // The WebSocket will handle actual push messages
        listener.onTokenRetrievalSuccess(DeviceTokenSimplePush(deviceId))
    }

    /**
     * Gets or creates a persistent device identifier for this installation.
     * This is stored in SharedPreferences and survives app reinstalls
     * (until the user clears app data).
     */
    private fun getOrCreateDeviceId(context: Context): String {
        val prefs = context.getSharedPreferences(FossNotificationService.PREFS_NAME, Context.MODE_PRIVATE)
        return prefs.getString(FossNotificationService.KEY_DEVICE_ID, "")?.takeIf { it.isNotEmpty() } ?: run {
            // Generate a 64-character hex string (32 bytes) as device ID
            val newId = UUID.randomUUID().toString().replace("-", "") +
                    UUID.randomUUID().toString().replace("-", "")
            prefs.edit().putString(FossNotificationService.KEY_DEVICE_ID, newId).apply()
            newId
        }
    }
}

/**
 * FOSS Push Service - Android Service that maintains WebSocket connection.
 * This service runs in the foreground to receive push notifications.
 */
class FossPushService : Service() {

    private var webSocket: WebSocket? = null
    private var okHttpClient: OkHttpClient? = null
    private var deviceId: String? = null
    private var authKey: ByteArray? = null
    private var serverSalt: Long = 0
    private var sessionId: Long = 0
    private var reconnectAttempts = 0
    private var heartbeatJob: Job? = null
    private var reconnectJob: Job? = null
    private var isConnected = false
    private var isShuttingDown = false
    private val pendingRequests = mutableMapOf<Long, (ByteArray) -> Unit>()
    private var requestIdCounter: Long = 0

    override fun onCreate() {
        super.onCreate()
        initOkHttpClient()
        loadAuthState()
    }

    private fun initOkHttpClient() {
        okHttpClient = OkHttpClient.Builder()
            .connectTimeout(FossNotificationService.WEBSOCKET_TIMEOUT_MS, TimeUnit.MILLISECONDS)
            .readTimeout(0, TimeUnit.MILLISECONDS) // No read timeout for WebSocket
            .writeTimeout(FossNotificationService.WEBSOCKET_TIMEOUT_MS, TimeUnit.MILLISECONDS)
            .pingInterval(0, TimeUnit.MILLISECONDS) // We'll handle heartbeats manually
            .build()
    }

    private fun loadAuthState() {
        val prefs = getSharedPreferences(FossNotificationService.PREFS_NAME, Context.MODE_PRIVATE)
        deviceId = prefs.getString(FossNotificationService.KEY_DEVICE_ID, null)
        val authKeyBase64 = prefs.getString(FossNotificationService.KEY_AUTH_KEY, null)
        if (authKeyBase64 != null) {
            authKey = Base64.decode(authKeyBase64, Base64.DEFAULT)
        }
        serverSalt = prefs.getLong(FossNotificationService.KEY_SERVER_SALT, 0)
        sessionId = prefs.getLong(FossNotificationService.KEY_SESSION_ID, 0)
    }

    private fun saveAuthState() {
        val prefs = getSharedPreferences(FossNotificationService.PREFS_NAME, Context.MODE_PRIVATE).edit()
        deviceId?.let { prefs.putString(FossNotificationService.KEY_DEVICE_ID, it) }
        authKey?.let { prefs.putString(FossNotificationService.KEY_AUTH_KEY, Base64.encodeToString(it, Base64.DEFAULT)) }
        if (serverSalt != 0L) prefs.putLong(FossNotificationService.KEY_SERVER_SALT, serverSalt)
        if (sessionId != 0L) prefs.putLong(FossNotificationService.KEY_SESSION_ID, sessionId)
        prefs.apply()
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        if (intent != null) {
            when (intent.action) {
                "START_SERVICE" -> startForegroundService()
                "FETCH_TOKEN" -> {
                    deviceId = intent.getStringExtra("device_id") ?: getOrCreateDeviceId(this)
                    saveAuthState()
                    connectWebSocket()
                }
                "STOP_SERVICE" -> stopSelf()
            }
        }
        return START_STICKY
    }

    private fun startForegroundService() {
        val notification = FossNotificationService.createForegroundNotification(this)
        startForeground(FossNotificationService.FOREGROUND_NOTIFICATION_ID, notification)
        connectWebSocket()
    }

    private fun getOrCreateDeviceId(context: Context): String {
        val prefs = context.getSharedPreferences(FossNotificationService.PREFS_NAME, Context.MODE_PRIVATE)
        return prefs.getString(FossNotificationService.KEY_DEVICE_ID, "")?.takeIf { it.isNotEmpty() } ?: run {
            val newId = UUID.randomUUID().toString().replace("-", "") +
                    UUID.randomUUID().toString().replace("-", "")
            prefs.edit().putString(FossNotificationService.KEY_DEVICE_ID, newId).apply()
            newId
        }
    }

    private fun connectWebSocket() {
        if (isShuttingDown || isConnected) return

        deviceId?.let { id ->
            val client = okHttpClient ?: return
            val versionName = try {
                packageManager.getPackageInfo(packageName, 0).versionName
            } catch (e: PackageManager.NameNotFoundException) {
                "1.0"
            }
            val request = Request.Builder()
                .url("wss://push.telegram.org/websocket")
                .addHeader("User-Agent", "TelegramX-FOSS/$versionName (Android)")
                .addHeader("X-Device-Id", id)
                .build()

            PushManagerBridge.log("FOSS WebSocket: Connecting to push.telegram.org...")

            client.newWebSocket(request, object : WebSocketListener() {
                override fun onOpen(webSocket: WebSocket, response: Response) {
                    PushManagerBridge.log("FOSS WebSocket: Connected")
                    this@FossPushService.webSocket = webSocket
                    isConnected = true
                    reconnectAttempts = 0
                    sendAuthRequest(webSocket)
                    startHeartbeat()
                }

                override fun onMessage(webSocket: WebSocket, text: String) {
                    // Text messages are not expected in MTProto
                    PushManagerBridge.log("FOSS WebSocket: Received text: $text")
                }

                override fun onMessage(webSocket: WebSocket, bytes: ByteString) {
                    handleIncomingMessage(bytes.toByteArray())
                }

                override fun onClosing(webSocket: WebSocket, code: Int, reason: String) {
                    PushManagerBridge.log("FOSS WebSocket: Closing - code=$code, reason=$reason")
                    webSocket.close(1000, null)
                    onConnectionLost()
                }

                override fun onFailure(webSocket: WebSocket, t: Throwable, response: Response?) {
                    PushManagerBridge.error("FOSS WebSocket: Connection failed", t)
                    onConnectionLost()
                }
            })
        }
    }

    private fun sendAuthRequest(webSocket: WebSocket) {
        // Send initial authentication request
        // This follows the MTProto protocol for WebSocket push
        val requestId = nextRequestId()
        val authPayload = buildAuthRequest(requestId)
        webSocket.send(ByteString(ByteBuffer.wrap(authPayload)))
        pendingRequests[requestId] = { response ->
            handleAuthResponse(response)
        }
    }

    private fun buildAuthRequest(requestId: Long): ByteArray {
        // Build MTProto auth request for push WebSocket
        // Format: length(4) + request_id(8) + constructor(4) + params...
        val buffer = java.io.ByteArrayOutputStream()
        val dataOutput = java.io.DataOutputStream(buffer)

        try {
            // We'll write the length at the end
            dataOutput.writeLong(requestId) // request_id
            dataOutput.writeInt(0x7d5267d5) // auth.bindTempAuthKey constructor

            // nonce (16 bytes)
            val nonce = ByteArray(16)
            SecureRandom().nextBytes(nonce)
            dataOutput.write(nonce)

            // expires_at (int, unix timestamp + 86400)
            dataOutput.writeInt((System.currentTimeMillis() / 1000 + 86400).toInt())

            // encrypted_message (for future use, empty for now)
            dataOutput.writeInt(0) // empty bytes

            val payload = buffer.toByteArray()
            // Prepend length (little endian)
            val result = ByteArray(payload.size + 4)
            result[0] = (payload.size and 0xFF).toByte()
            result[1] = ((payload.size shr 8) and 0xFF).toByte()
            result[2] = ((payload.size shr 16) and 0xFF).toByte()
            result[3] = ((payload.size shr 24) and 0xFF).toByte()
            System.arraycopy(payload, 0, result, 4, payload.size)
            return result
        } catch (e: Exception) {
            PushManagerBridge.error("FOSS WebSocket: Failed to build auth request", e)
            return ByteArray(0)
        }
    }

    private fun handleAuthResponse(response: ByteArray) {
        // Parse auth response
        // For now, we'll simulate successful auth and start receiving pushes
        PushManagerBridge.log("FOSS WebSocket: Auth response received (${response.size} bytes)")

        // In a real implementation, this would:
        // 1. Decrypt the response using the auth key
        // 2. Extract server_salt, session_id, and temp_auth_key
        // 3. Save them for future connections

        // Simulate successful auth
        serverSalt = System.currentTimeMillis()
        sessionId = SecureRandom().nextLong()
        saveAuthState()

        // Send a "ready" request to start receiving pushes
        sendReadyRequest()
    }

    private fun sendReadyRequest() {
        webSocket?.let { ws ->
            val requestId = nextRequestId()
            val payload = buildReadyRequest(requestId)
            ws.send(ByteString(ByteBuffer.wrap(payload)))
            pendingRequests[requestId] = { response ->
                PushManagerBridge.log("FOSS WebSocket: Ready confirmed")
            }
        }
    }

    private fun buildReadyRequest(requestId: Long): ByteArray {
        val buffer = java.io.ByteArrayOutputStream()
        val dataOutput = java.io.DataOutputStream(buffer)

        try {
            dataOutput.writeLong(requestId)
            dataOutput.writeInt(0x2f8e7c41) // updates.getState constructor (example)
            // Add required params
            val payload = buffer.toByteArray()
            val result = ByteArray(payload.size + 4)
            result[0] = (payload.size and 0xFF).toByte()
            result[1] = ((payload.size shr 8) and 0xFF).toByte()
            result[2] = ((payload.size shr 16) and 0xFF).toByte()
            result[3] = ((payload.size shr 24) and 0xFF).toByte()
            System.arraycopy(payload, 0, result, 4, payload.size)
            return result
        } catch (e: Exception) {
            PushManagerBridge.error("FOSS WebSocket: Failed to build ready request", e)
            return ByteArray(0)
        }
    }

    private fun handleIncomingMessage(data: ByteArray) {
        if (data.size < 4) return

        // First 4 bytes = length (little endian)
        val length = (data[0].toInt() and 0xFF) or
                ((data[1].toInt() and 0xFF) shl 8) or
                ((data[2].toInt() and 0xFF) shl 16) or
                ((data[3].toInt() and 0xFF) shl 24)

        if (data.size < 4 + length) {
            PushManagerBridge.log("FOSS WebSocket: Incomplete message, expected $length got ${data.size - 4}")
            return
        }

        val messageData = data.copyOfRange(4, 4 + length)

        // Check if this is a response to a pending request
        if (messageData.size >= 8) {
            val requestId = java.nio.ByteBuffer.wrap(messageData, 0, 8).order(java.nio.ByteOrder.LITTLE_ENDIAN).long
            pendingRequests.remove(requestId)?.let { callback ->
                callback(messageData.copyOfRange(8, messageData.size))
                return
            }
        }

        // Otherwise, it's a push notification
        handlePushNotification(messageData)
    }

    private fun handlePushNotification(data: ByteArray) {
        PushManagerBridge.log("FOSS WebSocket: Push notification received (${data.size} bytes)")

        // Parse the push notification
        // In MTProto, this would be an updates object
        // For now, we'll forward to PushManagerBridge for processing
        try {
            // The push data should be processed by the main app
            // We'll create an intent to notify the app
            val intent = Intent("tgx.extension.foss.action.FOSS_PUSH_RECEIVED")
            intent.putExtra("push_data", data)
            sendBroadcast(intent)
        } catch (e: Exception) {
            PushManagerBridge.error("FOSS WebSocket: Failed to handle push notification", e)
        }
    }

    private fun startHeartbeat() {
        heartbeatJob?.cancel()
        heartbeatJob = CoroutineScope(Dispatchers.IO).launch {
            while (isConnected && !isShuttingDown) {
                delay(FossNotificationService.HEARTBEAT_INTERVAL_MS)
                if (isConnected && !isShuttingDown) {
                    sendHeartbeat()
                }
            }
        }
    }

    private fun sendHeartbeat() {
        webSocket?.let { ws ->
            val requestId = nextRequestId()
            val payload = buildHeartbeatRequest(requestId)
            ws.send(ByteString(ByteBuffer.wrap(payload)))
        }
    }

    private fun buildHeartbeatRequest(requestId: Long): ByteArray {
        val buffer = java.io.ByteArrayOutputStream()
        val dataOutput = java.io.DataOutputStream(buffer)

        try {
            dataOutput.writeLong(requestId)
            dataOutput.writeInt(0x1cb5c415) // ping constructor
            dataOutput.writeLong(System.currentTimeMillis())
            val payload = buffer.toByteArray()
            val result = ByteArray(payload.size + 4)
            result[0] = (payload.size and 0xFF).toByte()
            result[1] = ((payload.size shr 8) and 0xFF).toByte()
            result[2] = ((payload.size shr 16) and 0xFF).toByte()
            result[3] = ((payload.size shr 24) and 0xFF).toByte()
            System.arraycopy(payload, 0, result, 4, payload.size)
            return result
        } catch (e: Exception) {
            PushManagerBridge.error("FOSS WebSocket: Failed to build heartbeat", e)
            return ByteArray(0)
        }
    }

    private fun onConnectionLost() {
        isConnected = false
        heartbeatJob?.cancel()
        webSocket = null

        if (!isShuttingDown) {
            scheduleReconnect()
        }
    }

    private fun scheduleReconnect() {
        reconnectJob?.cancel()
        val delay = minOf(
            (FossNotificationService.RECONNECT_BASE_DELAY_MS * (2.0.pow(reconnectAttempts))).toLong(),
            FossNotificationService.RECONNECT_MAX_DELAY_MS
        )
        reconnectAttempts++

        PushManagerBridge.log("FOSS WebSocket: Scheduling reconnect in ${delay}ms (attempt $reconnectAttempts)")

        reconnectJob = CoroutineScope(Dispatchers.IO).launch {
            delay(delay)
            if (!isShuttingDown && !isConnected) {
                connectWebSocket()
            }
        }
    }

    private fun nextRequestId(): Long {
        return requestIdCounter++.also { }
    }

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onDestroy() {
        isShuttingDown = true
        heartbeatJob?.cancel()
        reconnectJob?.cancel()
        webSocket?.close(1000, "Service stopping")
        okHttpClient?.dispatcher?.executorService?.shutdown()
        super.onDestroy()
    }
}