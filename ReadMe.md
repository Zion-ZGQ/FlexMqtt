通过 Gemini，尝试写了一个 mqtt 的工具库，方便自己使用。

---

# FlexMqttCore
这个库是工具库核心包含三个文件：

1. FlexMqttModels：约定了 Mqtt 的连接状态 FlexConnectionState 和 Mqtt 消息类 FlexMqttMessage。
2. MqttEngine：约定了引擎需要实现的方法和属性。
3. FlexMqttManager：对外暴露使用的管理类，完成连接，订阅，发布，接收消息，断线重连等功能。

# FlexMqttEngineHivemq
使用 hivemq 实现的 Mqtt 引擎。实现 FlexMqttCore 中的 MqttEngine 接口。对外不暴露任何 hivemq 的操作，内部实现需要的操作。

## 特点
1. 自己维护一个线程，实现协程分发器。
2. 实现 MqttEngine 中的流对外暴露连接状态和接收的消息。
3. 使用 Mqtt3BlockingClient 作为连接客户端。使用同步阻塞式连接，连接失败会抛出异常。

## FlexMqttEnginePaho
使用 eclipse paho 实现 mqtt 连接。使用 MqttClient 作为客户端进行连接。同样实现 MqttEngine 接口。
# 使用方式
1. 引入核心库
```
implementation("io.github.zion-zgq:flex-mqtt-core:1.0.0")
```
2. 引入引擎库
```
implementation("io.github.zion-zgq:flex-mqtt-engine-hivemq:1.0.0")
```
3. 初始化
```
FlexMqttManager.initialize(HiveMqttEngineImpl())
```
4. 连接，订阅，发布等操作
````
// 连接
FlexMqttManager.connect(host,port,clientId)
// 订阅
FlexMqttManager.subscribe(topic)
// 取消订阅
FlexMqttManager.unsubscribe(topic)
// 断开
FlexMqttManager.disconnect()
// 发布
FlexMqttManager.publish(topic, message)
// 清空订阅
FlexMqttManager.clearRegistry()

// 状态监听
// 将底层 StateFlow 转换为 Compose 能识别的响应式 State
val connectionState by FlexMqttManager.connectionState.collectAsState()
when (connectionState) {
    is FlexConnectionState.Disconnected -> "❌ 状态：已断开"
    is FlexConnectionState.Connecting -> "⏳ 状态：正在连接..."
    is FlexConnectionState.Connected -> "🟢 状态：已连接成功！"
    is FlexConnectionState.Error -> "⚠️ 错误：${(connectionState as FlexConnectionState.Error).throwable.message}"
    is FlexConnectionState.Reconnecting -> {
        val secs =
            (connectionState as FlexConnectionState.Reconnecting).remainingSeconds
        "⏳ 状态：网络异常，正在等待重连... (${secs}s 后尝试)"
}

// 接收消息
FlexMqttManager.messageFlow.collectLatest { message ->
    Log.d(TAG, "MqttMessage: $message")
}