package com.zion.flexmqtt.core

import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import java.util.concurrent.ConcurrentHashMap
import kotlin.math.pow
import kotlin.time.Duration.Companion.milliseconds

object FlexMqttManager {
    // 1. 管理器自身的全局协程作用域，使用 SupervisorJob 确保单个任务失败不崩溃整个管理器
    private val managerScope = CoroutineScope(SupervisorJob() + Dispatchers.Main)

    // 2. 核心：面向接口编程！当前激活的 MQTT 引擎
    // 🎯 核心改变：不在这里写死具体实现，而是定义一个可空的引擎变量
    private var currentEngine: MqttEngine? = null

    // 🎯 1. 核心武器：大厂商用级高并发安全散列表（记忆墙）
    // 用来在内存中死死记住当前 App 订阅了哪些主题以及对应的 QoS，断开连接也不会丢失！
    private val subscribedTopicsRegistry = ConcurrentHashMap<String, Int>()

    // 🎯 1. 核心武器：重连参数记忆库
    private var lastHost: String? = null
    private var lastPort: Int? = null
    private var lastClientId: String? = null

    // 是否是用户主动点击的“断开连接”（如果是主动断开，则绝对不触发自动重连）
    private var isUserIntentionDisconnect = false

    // 当前连续重连失败的次数（用来计算延迟时间，防止把服务器连爆）
    private var reconnectAttempts = 0

    // 状态流与消息流：转为内部托管，防止引擎未注入时外部监听抛空指针
    private val _connectionState =
        MutableStateFlow<FlexConnectionState>(FlexConnectionState.Disconnected)
    val connectionState: StateFlow<FlexConnectionState> = _connectionState.asStateFlow()

    private val _messageFlow =
        MutableSharedFlow<FlexMqttMessage>(replay = 0, extraBufferCapacity = 64)
    val messageFlow: SharedFlow<FlexMqttMessage> = _messageFlow.asSharedFlow()

    fun initialize(engine: MqttEngine) {
        this.currentEngine = engine

        // 自动桥接：把注入进来的底层引擎的管道，无缝接到管理器的全局公开管道上
        managerScope.launch {
            engine.connectionState.collect { state ->
                _connectionState.value = state
                when (state) {
                    is FlexConnectionState.Connected -> {
                        // 🟢 连接成功：清空重连计数器，并触发全自动补订阅
                        reconnectAttempts = 0
                        executeAutoResubscribe()
                    }

                    is FlexConnectionState.Disconnected -> {
                        // 🔴 意外断开：如果【不是】用户主动断开的，且有历史连接记录，立刻激活全自动重连泵！
                        if (!isUserIntentionDisconnect && lastHost != null) {
                            triggerAutoReconnect()
                        }
                    }

                    is FlexConnectionState.Error -> {
                        // ⚠️ 报错：打印错误日志，底层通常会紧接着变为 Disconnected，交由上面处理
                        println("⚠️ [FlexMqttManager] 底层引发异常: ${state.throwable.message}")
                    }

                    is FlexConnectionState.Connecting -> {
                        // ⏳ 正在连接中，静观其变
                    }

                    is FlexConnectionState.Reconnecting -> {

                    }
                }
            }
        }
        managerScope.launch {
            engine.messageFlow.collect { _messageFlow.emit(it) }
        }
    }

    /**
     * 🎯 3. 核心机制：全自动智能指数退避重连泵
     */
    private fun triggerAutoReconnect() {
        managerScope.launch {
            // 防抖与安全判定：确保参数齐全
            val host = lastHost ?: return@launch
            val port = lastPort ?: return@launch
            val clientId = lastClientId ?: return@launch

            reconnectAttempts++

            // 🌟 商业级算法：指数退避延迟（Exponential Backoff）
            // 第一次断开延时 2s，第二次 4s，第三次 8s... 最高卡在 30 秒，防止频繁握手导致被服务器防火墙拉黑
            val delayMillis = (2.0.pow(reconnectAttempts.toDouble()))
                .toInt()
                .coerceAtMost(30) // 最大延时 30 秒

            println("🔄 [FlexMqttManager] 侦测到非正常断线！准备进行第 $reconnectAttempts 次全自动重连，将在 ${delayMillis / 1000} 秒后开始尝试...")
            for (sec in delayMillis downTo 1) {
                // 二次确认：在数秒期间，如果用户突然点了“断开”，立刻终止数秒并退出
                if (isUserIntentionDisconnect || _connectionState.value is FlexConnectionState.Connected || _connectionState.value is FlexConnectionState.Connecting) return@launch

                // 实时发射当前剩余秒数给 Compose 界面！
                _connectionState.value = FlexConnectionState.Reconnecting(remainingSeconds = sec)

                // 精准死等 1 秒
                delay(1000.milliseconds)
            }

            // 二次确认：在等待期间，如果用户突然手动点了断开，或者已经连上了，则放弃本次任务
            if (isUserIntentionDisconnect || _connectionState.value is FlexConnectionState.Connected) return@launch

            println("🚀 [FlexMqttManager] 延时结束，正在发起物理重连: $host:$port")
            try {
                currentEngine?.connect(host, port, clientId)
            } catch (e: Exception) {
                println("❌ [FlexMqttManager] 物理重连尝试失败: ${e.message}")
                // 这里失败不用担心，因为底层状态会保持或变回 Disconnected，从而再次触发此重连泵，形成闭环！
            }
        }
    }

    /**
     * 🎯 3. 自动重订阅核心执行体
     */
    private fun executeAutoResubscribe() {
        if (subscribedTopicsRegistry.isEmpty()) return

        // 在后台携程中启动补订阅流水线，不干扰主线程
        managerScope.launch(Dispatchers.IO) {
            println("🔄 [FlexMqttManager] 侦测到网络重新连通，开始全自动重订阅列表中的 ${subscribedTopicsRegistry.size} 个主题...")

            // 遍历记忆墙里所有的主题，全自动无感补票
            subscribedTopicsRegistry.forEach { (topic, qos) ->
                try {
                    currentEngine?.subscribe(topic, qos)
                    println("🟢 [FlexMqttManager] 自动重订阅成功: Topic='$topic', QoS=$qos")
                } catch (e: Exception) {
                    println("❌ [FlexMqttManager] 自动重订阅失败: Topic='$topic', 原因: ${e.message}")
                }
            }
        }
    }

    /**
     * 一键连接
     */
    fun connect(host: String, port: Int, clientId: String) {
        val engine = currentEngine
            ?: throw IllegalStateException("🚨 建立连接失败：请先调用 FlexMqttManager.initialize() 注入你的 MQTT 驱动引擎！")

        // 备案当前的连接信息，做为重连的“导航坐标”
        this.lastHost = host
        this.lastPort = port
        this.lastClientId = clientId
        this.isUserIntentionDisconnect = false // 重置用户意图

        managerScope.launch {
            engine.connect(host, port, clientId)
        }
    }

    /**
     * 一键断开
     */
    fun disconnect() {
        this.isUserIntentionDisconnect = true // 锁定用户意图，关闭重连泵
        managerScope.launch { currentEngine?.disconnect() }
    }

    /**
     * 一键订阅
     */
    fun subscribe(topic: String, qos: Int = 1) {
        val engine = currentEngine ?: return
        // 备案登记
        subscribedTopicsRegistry[topic] = qos
        managerScope.launch { engine.subscribe(topic, qos) }
    }

    /**
     * 🎯 5. 接管取消订阅动作：如果业务主动不要了，必须从“记忆墙”中抹除
     */
    fun unsubscribe(topic: String) {
        val engine = currentEngine ?: return

        // 撤销登记
        subscribedTopicsRegistry.remove(topic)

        // 执行物理退订
        managerScope.launch {
            engine.unsubscribe(topic)
        }
    }

    /**
     * 一键发送
     */
    fun publish(topic: String, content: String, qos: Int = 1) {
        val engine = currentEngine ?: return
        managerScope.launch {
            val message =
                FlexMqttMessage(topic = topic, payload = content.encodeToByteArray(), qos = qos)
            engine.publish(message)
        }
    }

    /**
     * 提供给上层清空配置的后门（比如注销账号切换设备时使用）
     */
    fun clearRegistry() {
        subscribedTopicsRegistry.clear()
        lastHost = null
        lastPort = null
        lastClientId = null
    }
}