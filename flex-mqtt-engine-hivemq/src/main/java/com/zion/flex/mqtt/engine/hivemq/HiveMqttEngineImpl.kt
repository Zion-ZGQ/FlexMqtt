package com.zion.flex.mqtt.engine.hivemq

import com.hivemq.client.mqtt.MqttClient
import com.hivemq.client.mqtt.MqttGlobalPublishFilter
import com.hivemq.client.mqtt.datatypes.MqttQos
import com.hivemq.client.mqtt.mqtt3.Mqtt3BlockingClient
import com.hivemq.client.mqtt.mqtt3.exceptions.Mqtt3ConnAckException
import com.hivemq.client.mqtt.mqtt3.message.connect.connack.Mqtt3ConnAckReturnCode
import com.zion.flexmqtt.core.FlexConnectionState
import com.zion.flexmqtt.core.FlexMqttMessage
import com.zion.flexmqtt.core.MqttEngine
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.cancel
import kotlinx.coroutines.channels.BufferOverflow
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import java.nio.charset.StandardCharsets
import java.util.concurrent.Executors

class HiveMqttEngineImpl : MqttEngine {

    private val mqttExecutor = Executors.newSingleThreadExecutor { runnable ->
        Thread(runnable, "flex-mqtt-worker-thread")
    }

    @OptIn(ExperimentalCoroutinesApi::class)
    private val mqttDispatcher = Dispatchers.IO.limitedParallelism(1)

    private val engineScope = CoroutineScope(mqttDispatcher)

    // 防并发并发调用的互斥锁
    private val connectMutex = Mutex()

    // HiveMq 异步客户端实例
    @Volatile
    private var hiveClient: Mqtt3BlockingClient? = null

    private val _connectionState =
        MutableStateFlow<FlexConnectionState>(FlexConnectionState.Disconnected)
    override val connectionState: StateFlow<FlexConnectionState> = _connectionState.asStateFlow()
    private val _messageFlow =
        MutableSharedFlow<FlexMqttMessage>(
            replay = 0,
            extraBufferCapacity = 64,
            onBufferOverflow = BufferOverflow.DROP_OLDEST
        )
    override val messageFlow: SharedFlow<FlexMqttMessage> = _messageFlow.asSharedFlow()


    override suspend fun connect(
        host: String, port: Int, clientId: String, username: String?, password: String?
    ): Result<Unit> = withContext(mqttDispatcher) {

        connectMutex.withLock {
            if (_connectionState.value == FlexConnectionState.Connected ||
                _connectionState.value == FlexConnectionState.Connecting
            ) {
                return@withContext Result.success(Unit)
            }

            _connectionState.value = FlexConnectionState.Connecting

            try {
                // 1. 使用 HiveMQ 流式构建器创建客户端
                val builder = MqttClient.builder()
                    .useMqttVersion3() // 指定 MQTT v3.1.1 协议，兼容老旧 Broker
                    .identifier(clientId)
                    .serverHost(host)
                    .serverPort(port)
                    .addDisconnectedListener { context ->
                        val cause = context.cause
                        println("🚨 [HiveMqttEngine] 侦测到底层网络断开！原因: ${cause.message}")

                        // 异步切回我们的状态机，强制把状态降级，通知核心层去开启指数退避重连泵
                        _connectionState.value = FlexConnectionState.Disconnected
                    }
//                    .buildBlocking()
                // 注入 Auth
                if (!username.isNullOrBlank()) {
                    builder.simpleAuth()
                        .username(username)
                        .run {
                            if (!password.isNullOrEmpty()) {
                                password(password.toByteArray(StandardCharsets.UTF_8))
                            } else {
                                this
                            }
                        }
                        .applySimpleAuth()
                }
                hiveClient = builder.buildBlocking()

                // 发起同步阻塞式连接，握手不成功会直接抛出 Exception
                val connAck = hiveClient?.connectWith()
                    ?.cleanSession(true)
                    ?.keepAlive(30)
                    ?.send()
                println("✅ [Auth Test] 身份验证成功！Broker 确认 Code: ${connAck?.returnCode}")
                // 执行到这里代表握手成功了
                _connectionState.value = FlexConnectionState.Connected

                // 🎯 3. 启动后台消息泵监听器（连接成功后只需启动一次）
                startMessagePump()

                Result.success(Unit)

            } catch (e: Mqtt3ConnAckException) {
                // 🎯 拦截 MQTT 协议层拒绝连接的异常
                val returnCode = e.mqttMessage.returnCode
                when (returnCode) {
                    Mqtt3ConnAckReturnCode.BAD_USER_NAME_OR_PASSWORD -> {
                        println("❌ [Auth Test] 鉴权失败：用户名或密码错误！(Code: $returnCode)")
                    }

                    Mqtt3ConnAckReturnCode.NOT_AUTHORIZED -> {
                        println("❌ [Auth Test] 鉴权失败：该用户无权限连接此 Broker！(Code: $returnCode)")
                    }

                    else -> {
                        println("❌ [Auth Test] 连接被 Broker 拒绝：$returnCode")
                    }
                }
                _connectionState.value = FlexConnectionState.Error(e)
                Result.failure(e)
            } catch (e: Exception) {
                _connectionState.value = FlexConnectionState.Error(e)
                _connectionState.value = FlexConnectionState.Disconnected
                Result.failure(e)
            }
        }
    }

    /**
     * 核心：启动一个长连不断的异步消息订阅接收泵
     */
    private fun startMessagePump() {
        try {
            // 将阻塞客户端桥接到流接收器上，全自动抽取 Broker 吐过来的所有消息
            hiveClient?.toAsync()?.publishes(MqttGlobalPublishFilter.ALL) { publish ->
                val flexMsg = FlexMqttMessage(
                    topic = publish.topic.toString(),
                    payload = publish.payloadAsBytes,
                    qos = publish.qos.code,
                    retain = publish.isRetain
                )

                // 优化 3：采用 tryEmit 或在专有协程中按序 emit，绝对避免频繁 launch 创建成百上千个协程
                if (!_messageFlow.tryEmit(flexMsg)) {
                    engineScope.launch {
                        _messageFlow.emit(flexMsg)
                    }
                }
            }
        } catch (e: Exception) {
            e.printStackTrace()
        }
    }

    override suspend fun disconnect() = withContext(mqttDispatcher) {
        connectMutex.withLock {
            try {
                // 🎯 优雅释放：如果底层 Socket 挂了，直接断开可能被阻塞。我们优先重置状态
                _connectionState.value = FlexConnectionState.Disconnected
                hiveClient?.disconnect()
                hiveClient = null
            } catch (e: Exception) {
                e.printStackTrace()
            }

        }
    }


    override suspend fun subscribe(topic: String, qos: Int) = withContext(mqttDispatcher) {
        try {
            val qosEnum = MqttQos.fromCode(qos) ?: MqttQos.AT_MOST_ONCE
            if (hiveClient?.state?.isConnected == true) {
                hiveClient?.subscribeWith()
                    ?.topicFilter(topic)
                    ?.qos(qosEnum)
                    ?.send()
            }
        } catch (e: Exception) {
            e.printStackTrace()
        }
    }

    override suspend fun unsubscribe(topic: String) = withContext(mqttDispatcher) {
        try {
            if (hiveClient?.state?.isConnected == true) {
                hiveClient?.unsubscribeWith()
                    ?.topicFilter(topic)
                    ?.send()
            }
        } catch (e: Exception) {
            e.printStackTrace()
        }
    }

    override suspend fun publish(message: FlexMqttMessage) = withContext(mqttDispatcher) {
        try {
            val qosEnum = MqttQos.fromCode(message.qos) ?: MqttQos.AT_MOST_ONCE
            if (hiveClient?.state?.isConnected == true) {
                hiveClient?.publishWith()
                    ?.topic(message.topic)
                    ?.payload(message.payload)
                    ?.qos(qosEnum)
                    ?.retain(message.retain)
                    ?.send()
            }
        } catch (e: Exception) {
            e.printStackTrace()
        }
    }

    fun destroy() {
        engineScope.cancel()
    }
}