package com.zion.flexmqtt.engine.paho

import com.zion.flexmqtt.core.FlexConnectionState
import com.zion.flexmqtt.core.FlexMqttMessage
import com.zion.flexmqtt.core.MqttEngine
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineName
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.channels.BufferOverflow
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import org.eclipse.paho.client.mqttv3.IMqttDeliveryToken
import org.eclipse.paho.client.mqttv3.MqttCallbackExtended
import org.eclipse.paho.client.mqttv3.MqttClient
import org.eclipse.paho.client.mqttv3.MqttConnectOptions
import org.eclipse.paho.client.mqttv3.MqttMessage
import org.eclipse.paho.client.mqttv3.persist.MemoryPersistence
import kotlin.coroutines.cancellation.CancellationException
import kotlin.coroutines.resume

class PahoEngineImpl : MqttEngine {

    @OptIn(ExperimentalCoroutinesApi::class)
    private val mqttDispatcher = Dispatchers.IO.limitedParallelism(1)

    // 1. 内部协程作用域：专门负责处理这个内核后台的异步线程切换
    private val engineScope = CoroutineScope(
        SupervisorJob() + mqttDispatcher + CoroutineName("flex-mqtt-paho")
    )

    // 防并发调用的协程互斥锁
    private val connectMutex = Mutex()

    // Paho 客户端实例（使用 @Volatile 保证可见性）
    @Volatile
    private var mqttClient: MqttClient? = null

    // 3. 状态与消息流：使用背板（Backing Property）机制保护数据不被外部篡改
    private val _connectionState =
        MutableStateFlow<FlexConnectionState>(FlexConnectionState.Disconnected)
    override val connectionState: StateFlow<FlexConnectionState> = _connectionState.asStateFlow()

    private val _messageFlow =
        MutableSharedFlow<FlexMqttMessage>(
            replay = 0,
            extraBufferCapacity = 128,
            onBufferOverflow = BufferOverflow.DROP_OLDEST
        )
    override val messageFlow: SharedFlow<FlexMqttMessage> = _messageFlow.asSharedFlow()

    override suspend fun connect(
        host: String,
        port: Int,
        clientId: String,
        username: String?,
        password: String?
    ): Result<Unit> = withContext(mqttDispatcher)
    {
        connectMutex.withLock {
            // 防御性编程：如果正在连接或已连接，不重复触发
            if (_connectionState.value == FlexConnectionState.Connected ||
                _connectionState.value == FlexConnectionState.Connecting
            ) {
                return@withLock Result.success(Unit)
            }

            _connectionState.value = FlexConnectionState.Connecting
            cleanupClientInternal()
            try {
                val serverUri = "tcp://$host:$port"
                // 使用内存持久化，防止 Android 5.0 因老旧磁盘 I/O 导致的连接死锁
                mqttClient = MqttClient(serverUri, clientId, MemoryPersistence())

                // 配置 Paho 参数
                val options = MqttConnectOptions().apply {
                    isAutomaticReconnect = false // 开启 Paho 自带的自动重连
                    isCleanSession = true
                    connectionTimeout = 15 // 针对 5.0 设备在弱网下的超时防御
                    keepAliveInterval = 60
                    if (!username.isNullOrBlank()) {
                        userName = username
                    }
                    if (!password.isNullOrEmpty()) {
                        this.password = password.toCharArray()
                    }
                }
                // 5. 核心桥接：将 Paho 的回调驯服，转换为我们的 Flow
                mqttClient?.setCallback(object : MqttCallbackExtended {
                    override fun connectComplete(reconnect: Boolean, serverURI: String?) {
                        _connectionState.value = FlexConnectionState.Connected
                    }

                    override fun connectionLost(cause: Throwable?) {
                        _connectionState.value = FlexConnectionState.Disconnected
                        cause?.let {
                            _connectionState.value = FlexConnectionState.Error(it)
                        }
                    }

                    override fun messageArrived(topic: String, message: MqttMessage) {
                        // 当底层高频收到 MQTT 消息时，直接用协程发射到 SharedFlow 中，供上层 UI 消费
                        engineScope.launch {
                            val flexMsg = FlexMqttMessage(
                                topic = topic,
                                payload = message.payload,
                                qos = message.qos,
                                retain = message.isRetained
                            )
                            _messageFlow.tryEmit(flexMsg)
                        }
                    }

                    override fun deliveryComplete(token: IMqttDeliveryToken?) {
                        // 发送成功的通知，按需实现
                    }
                })

                // 真正发起长连接（在协程的 Dispatchers.IO 线程中安全执行）
                mqttClient?.connect(options)
                Result.success(Unit)
            } catch (e: Throwable) {
                if (e is CancellationException) throw e

                _connectionState.value = FlexConnectionState.Error(e)
                _connectionState.value = FlexConnectionState.Disconnected
                Result.failure(e)
            }
        }
    }


    override suspend fun disconnect() = withContext(mqttDispatcher) {
        connectMutex.withLock {
            try {
                mqttClient?.disconnect()
                _connectionState.value = FlexConnectionState.Disconnected
            } catch (e: Exception) {
                e.printStackTrace()
            }
        }
    }


    override suspend fun subscribe(topic: String, qos: Int) = withContext(mqttDispatcher) {
        try {
            // 防御性编程：只有连上了才能订，否则直接无视或抛异常
            if (mqttClient?.isConnected == true) {
                mqttClient?.subscribe(topic, qos)
            }
        } catch (e: Exception) {
            e.printStackTrace()
        }
    }

    override suspend fun unsubscribe(topic: String) = withContext(mqttDispatcher) {
        try {
            if (mqttClient?.isConnected == true) {
                mqttClient?.unsubscribe(topic)
            }
        } catch (e: Exception) {
            e.printStackTrace()
        }
    }

    override suspend fun publish(message: FlexMqttMessage) = withContext(mqttDispatcher) {
        try {
            if (mqttClient?.isConnected == true) {
                val pahoMessage = MqttMessage(message.payload).apply {
                    qos = message.qos
                    isRetained = message.retain
                }
                mqttClient?.publish(message.topic, pahoMessage)
            }
        } catch (e: Exception) {
            e.printStackTrace()
        }
    }

    /**
     * 内部安全清理 Client 资源
     */
    private fun cleanupClientInternal() {
        runCatching {
            mqttClient?.let { client ->
                // 1. 先解绑回调，防止销毁过程中触发 connectionLost 乱改状态
                client.setCallback(null)

                // 2. 强切断开连接（带超时）
                if (client.isConnected) {
                    client.disconnectForcibly(500, 500) // 缩短超时时间到 500ms，极速释放
                }

                // 3. 关闭并释放 Socket
                client.close()
            }
        }.onFailure {
            it.printStackTrace()
        }
        mqttClient = null
    }

    /**
     * 引擎彻底销毁时调用
     */
    fun destroy() {
        engineScope.cancel()
        cleanupClientInternal()
    }
}