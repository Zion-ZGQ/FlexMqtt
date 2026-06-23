package com.zion.flexmqtt.core

class FlexMqttModels {
}
sealed interface FlexConnectionState {
    object Disconnected : FlexConnectionState
    object Connecting: FlexConnectionState
    object Connected: FlexConnectionState

    data class Reconnecting(val remainingSeconds: Int) : FlexConnectionState
    data class Error(val throwable: Throwable): FlexConnectionState
}

data class FlexMqttMessage(
    val topic: String,
    val payload: ByteArray,
    val qos: Int=1,
    val retain: Boolean = false
){
    fun payloadAsString(): String = payload.decodeToString()
}