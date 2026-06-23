package com.zion.flexmqttdemo

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.wrapContentSize
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.zion.flex.mqtt.engine.hivemq.HiveMqttEngineImpl
import com.zion.flexmqtt.core.FlexConnectionState
import com.zion.flexmqtt.core.FlexMqttManager
import com.zion.flexmqtt.engine.paho.PahoEngineImpl
import com.zion.flexmqttdemo.ui.theme.FlexMqttDemoTheme
import kotlinx.coroutines.flow.collectLatest

var num = 0

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        FlexMqttManager.initialize(HiveMqttEngineImpl())

        enableEdgeToEdge()
        setContent {
            FlexMqttDemoTheme {
                Scaffold(modifier = Modifier.fillMaxSize()) { innerPadding ->
                    Box(modifier = Modifier.padding(innerPadding)) {
                        MqttTestScreen()
                    }
                }
            }
        }

    }
}

@Composable
fun MqttTestScreen() {
    // 1. 核心：将底层 StateFlow 转换为 Compose 能识别的响应式 State
    val connectionState by FlexMqttManager.connectionState.collectAsState()

    var host by remember { mutableStateOf("broker.hivemq.com") }
    var port by remember { mutableStateOf("1883") }
    var topic by remember { mutableStateOf("flexmqtt/test/topic") }
    var num by remember { mutableStateOf(1) }
    var publishContent by remember { mutableStateOf("Hello Android 5.0!") }

    // 🎯 1. 核心：定义一个控制高级参数抽屉“生死与动画”的状态值
    var isAdvancedModeVisible by remember { mutableStateOf(false) }
    // 高级参数本地状态（给控件绑定用）
    var isCleanSession by remember { mutableStateOf(true) }
    var willTopic by remember { mutableStateOf("") }
    var willPayload by remember { mutableStateOf("") }

    // 用列表展示收到的历史消息
    val receivedMessages = remember { mutableStateListOf<String>() }
    val scope = rememberCoroutineScope()

    LaunchedEffect(Unit) {
        FlexMqttManager.messageFlow.collectLatest { message ->
            // 🎯 策略一：控制数量。如果已经满 10 条了，就把最老的那条（末尾的）删掉
            if (receivedMessages.size >= 10) {
//                receivedMessages.removeLast()
                receivedMessages.removeAt(receivedMessages.lastIndex)
            }
            // 将最新收到的消息顶到第一条
            receivedMessages.add(0, "[${message.topic}]: ${message.payloadAsString()}")
        }
    }

    // 1. 全局 ScrollView 的控制器
    val mainScrollState = rememberScrollState()

    // 2. 🎯 局部日志 ScrollView 的独立控制器！这就是实现滚动嵌套的核心
    val logScrollState = rememberScrollState()

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(16.dp)
            .verticalScroll(mainScrollState)
    ) {
        Text(
            text = when (connectionState) {
                is FlexConnectionState.Disconnected -> "❌ 状态：已断开"
                is FlexConnectionState.Connecting -> "⏳ 状态：正在连接..."
                is FlexConnectionState.Connected -> "🟢 状态：已连接成功！"
                is FlexConnectionState.Error -> "⚠️ 错误：${(connectionState as FlexConnectionState.Error).throwable.message}"
                is FlexConnectionState.Reconnecting -> {
                    val secs =
                        (connectionState as FlexConnectionState.Reconnecting).remainingSeconds
                    "⏳ 状态：网络异常，正在等待重连... (${secs}s 后尝试)"
                }
            },
            style = MaterialTheme.typography.titleMedium
        )
        Spacer(modifier = Modifier.height(16.dp))

        // --- 输入配置区 ---
        OutlinedTextField(
            value = host,
            onValueChange = { host = it },
            label = { Text("Broker Host") },
            modifier = Modifier.fillMaxWidth()
        )
        OutlinedTextField(
            value = port,
            onValueChange = { port = it },
            label = { Text("Port") },
            modifier = Modifier.fillMaxWidth()
        )
        OutlinedTextField(
            value = topic,
            onValueChange = { topic = it },
            label = { Text("Topic") },
            modifier = Modifier.fillMaxWidth()
        )

        Spacer(modifier = Modifier.height(16.dp))
// 🎯 2. 开关按钮：点击反转状态，直接控制底下抽屉的展开与折叠！
        TextButton(
            onClick = { isAdvancedModeVisible = !isAdvancedModeVisible },
            modifier = Modifier.align(Alignment.End)
        ) {
            Text(if (isAdvancedModeVisible) "🔼 收起高级配置" else "🔽 展开高级配置")
        }

        // 🎯 3. 高级配置抽屉核心：动画可见性包裹器
        AnimatedVisibility(visible = isAdvancedModeVisible) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(Color(0xFFFAFAFA), shape = MaterialTheme.shapes.small)
                    .padding(12.dp)
            ) {
                Text(
                    "高级连接参数：",
                    style = MaterialTheme.typography.labelLarge,
                    color = Color.Gray
                )
                Spacer(modifier = Modifier.height(8.dp))

                // 开关组件：Clean Session
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("清除会话 (Clean Session)")
                    Switch(checked = isCleanSession, onCheckedChange = { isCleanSession = it })
                }

                Spacer(modifier = Modifier.height(8.dp))
                // 输入框：遗嘱消息
                OutlinedTextField(
                    value = willTopic,
                    onValueChange = { willTopic = it },
                    label = { Text("遗嘱主题 (Will Topic)") },
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = willPayload,
                    onValueChange = { willPayload = it },
                    label = { Text("遗嘱内容 (Will Message)") },
                    modifier = Modifier.fillMaxWidth()
                )
            }
        }

        Spacer(modifier = Modifier.height(16.dp))

        // --- 动作按钮区 ---
        Row(modifier = Modifier.fillMaxSize(), horizontalArrangement = Arrangement.SpaceBetween) {
            Button(
                onClick = {
                    FlexMqttManager.connect(
                        host,
                        port.toIntOrNull() ?: 1883,
                        "Android50_Client_${System.currentTimeMillis() % 1000}"
                    )
                },
                enabled = connectionState is FlexConnectionState.Disconnected || connectionState is FlexConnectionState.Reconnecting,
                shape = RoundedCornerShape(8.dp),
                modifier = Modifier.wrapContentSize(),
                contentPadding = PaddingValues(horizontal = 50.dp, vertical = 25.dp)
            ) {
                Text("连接", fontSize = 20.sp)
            }

            Button(
                onClick = { FlexMqttManager.subscribe(topic) },
                enabled = connectionState is FlexConnectionState.Connected
            ) {
                Text("订阅主题")
            }

            Button(
                onClick = { FlexMqttManager.disconnect() },
                enabled = connectionState is FlexConnectionState.Connected
            ) {
                Text("断开")
            }
        }
        Spacer(modifier = Modifier.height(24.dp))

        // --- 发送消息区 ---
        OutlinedTextField(
            value = publishContent,
            onValueChange = { publishContent = it },
            label = { Text("发送内容") },
            modifier = Modifier.fillMaxWidth()
        )
        Spacer(modifier = Modifier.height(8.dp))
        Button(
            onClick = {
                val message = "$publishContent - 流水号：$num"
                FlexMqttManager.publish(topic, message)
                num++
            },
            enabled = connectionState is FlexConnectionState.Connected,
            modifier = Modifier.fillMaxWidth()
        ) {
            Text("发布（Publish）[当前编号：$num]")
        }

        Spacer(modifier = Modifier.height(24.dp))
        Text(text = "📥 收到的消息日志列表：", style = MaterialTheme.typography.titleSmall)
        Spacer(modifier = Modifier.height(8.dp))

        // --- 消息展示列表 ---
//        LazyColumn(
//            modifier = Modifier
//                .fillMaxWidth()
//                .weight(1f)
//                .padding(top = 8.dp)
//        ) {
//            items(receivedMessages) { msg ->
//                Card(
//                    modifier = Modifier
//                        .fillMaxWidth()
//                        .padding(vertical = 4.dp)
//                ) {
//                    Text(text = msg, modifier = Modifier.padding(8.dp), style = MaterialTheme.typography.bodyMedium)
//                }
//            }
//        }

//        receivedMessages.forEach { msg ->
//            Card(
//                modifier = Modifier
//                    .fillMaxWidth()
//                    .padding(vertical = 4.dp)
//            ) {
//                Text(text = msg, modifier = Modifier.padding(8.dp), style = MaterialTheme.typography.bodyMedium)
//            }
//        }

        // --- 🎯 嵌套滚动核心区域：独立的日志视窗 ---
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .height(200.dp) // 🛠️ 必须给一个固定高度，系统才知道这里是一个“有边界的视窗”
                .background(Color(0xFFF5F5F5), shape = MaterialTheme.shapes.small) // 浅灰色背景方便辨认
                .padding(8.dp)
                .verticalScroll(logScrollState) // 🎯 绑定独立的滚动控制器！实现嵌套滚动
        ) {
            if (receivedMessages.isEmpty()) {
                Text(
                    text = "暂无消息...",
                    color = Color.Gray,
                    modifier = Modifier.padding(8.dp),
                    style = MaterialTheme.typography.bodyMedium
                )
            } else {
                receivedMessages.forEach { msg ->
                    Card(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 4.dp),
                        colors = CardDefaults.cardColors(containerColor = Color.White)
                    ) {
                        Text(
                            text = msg,
                            modifier = Modifier.padding(8.dp),
                            style = MaterialTheme.typography.bodyMedium
                        )
                    }
                }
            }
        }
    }
}