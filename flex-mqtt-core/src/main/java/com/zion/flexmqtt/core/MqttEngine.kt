package com.zion.flexmqtt.core

import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow

interface MqttEngine {
    // 只读流，向上层暴露连接状态
    val connectionState: StateFlow<FlexConnectionState>

    // 只读流，向上暴露高频推送消息
    val messageFlow: SharedFlow<FlexMqttMessage>

    suspend fun connect(
        host: String,
        port: Int,
        clientId: String,
        username: String? = null,
        password: String? = null
    ): Result<Unit>

    suspend fun disconnect()
    suspend fun subscribe(topic: String, qos: Int = 1)
    suspend fun unsubscribe(topic: String)
    suspend fun publish(message: FlexMqttMessage)
}