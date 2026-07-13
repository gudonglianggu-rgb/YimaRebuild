package com.yimaide.app.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Send
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.yimaide.app.ai.AiConfigManager
import com.yimaide.app.ai.DeepSeekModel
import com.yimaide.app.ai.DeepSeekModel.ChatMessage
import kotlinx.coroutines.launch

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AiChatScreen(
    currentCode: String = "",
    onInsertCode: (String) -> Unit = {},
    onSettingsClick: () -> Unit = {}
) {
    val model = remember { DeepSeekModel() }
    val scope = rememberCoroutineScope()
    val listState = rememberLazyListState()
    
    var messages by remember { mutableStateOf(listOf<ChatMessage>()) }
    var inputText by remember { mutableStateOf("") }
    var isLoading by remember { mutableStateOf(false) }
    var errorMsg by remember { mutableStateOf<String?>(null) }
    
    // 系统提示词
    val systemPrompt = """你是一个 Android Kotlin 编程助手，集成在手机端 IDE（Yima IDE）中。
你帮助用户编写、修改和解释 Kotlin/Java 代码。
回答要专业严谨、简洁直接。
如果用户提供了代码，直接给出修改后的完整代码。
代码使用 ```kotlin 标记。"""

    // 自动滚动到底部
    LaunchedEffect(messages.size) {
        if (messages.isNotEmpty()) {
            listState.animateScrollToItem(messages.size - 1)
        }
    }
    
    Column(modifier = Modifier.fillMaxSize()) {
        // 顶部栏
        TopAppBar(
            title = { Text("AI 编程助手") },
            actions = {
                // 设置按钮
                IconButton(onClick = onSettingsClick) {
                    Icon(Icons.Default.Settings, contentDescription = "设置")
                }
            },
            colors = TopAppBarDefaults.topAppBarColors(
                containerColor = MaterialTheme.colorScheme.primaryContainer
            )
        )
        
        // 错误提示
        errorMsg?.let { msg ->
            Surface(
                color = MaterialTheme.colorScheme.errorContainer,
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier.padding(12.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = msg,
                        color = MaterialTheme.colorScheme.onErrorContainer,
                        fontSize = 13.sp,
                        modifier = Modifier.weight(1f)
                    )
                    TextButton(onClick = { errorMsg = null }) {
                        Text("关闭")
                    }
                }
            }
        }
        
        // 没有 API Key 时显示配置提示
        if (!AiConfigManager.hasApiKey()) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(16.dp),
                contentAlignment = Alignment.Center
            ) {
                Card(
                    colors = CardDefaults.cardColors(
                        containerColor = MaterialTheme.colorScheme.secondaryContainer
                    )
                ) {
                    Column(
                        modifier = Modifier.padding(24.dp),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Text(
                            "⚙️ 请先配置 API",
                            style = MaterialTheme.typography.titleMedium
                        )
                        Spacer(modifier = Modifier.height(8.dp))
                        Text(
                            "点击右上角设置按钮，\n输入你的 API Key 和 Endpoint",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSecondaryContainer
                        )
                    }
                }
            }
        }
        
        // 消息列表
        LazyColumn(
            state = listState,
            modifier = Modifier.weight(1f),
            contentPadding = PaddingValues(horizontal = 8.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            if (messages.isEmpty()) {
                item {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(32.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            "💡 向 AI 提问，让它帮你写代码\n\n例如：「写一个登录页面」\n「帮我优化这段代码的性能」\n「解释这段代码的作用」",
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            fontSize = 14.sp,
                            lineHeight = 22.sp
                        )
                    }
                }
            }
            items(messages) { msg ->
                ChatBubble(message = msg)
            }
            if (isLoading) {
                item {
                    Row(
                        modifier = Modifier.padding(12.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text("✦", fontSize = 16.sp)
                        Spacer(modifier = Modifier.width(8.dp))
                        Text("AI 正在思考...", color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
            }
        }
        
        // 输入栏
        Surface(
            shadowElevation = 8.dp,
            modifier = Modifier.fillMaxWidth()
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                OutlinedTextField(
                    value = inputText,
                    onValueChange = { inputText = it },
                    placeholder = { Text("输入代码问题...") },
                    modifier = Modifier.weight(1f),
                    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Send),
                    keyboardActions = KeyboardActions(
                        onSend = {
                            if (inputText.isNotBlank() && !isLoading && AiConfigManager.hasApiKey()) {
                                val userMsg = ChatMessage("user", inputText)
                                messages = messages + userMsg
                                inputText = ""
                                isLoading = true
                                errorMsg = null
                                
                                // 构建发送给 AI 的消息（包含代码上下文）
                                val aiMessages = if (currentCode.isNotBlank()) {
                                    listOf(
                                        ChatMessage("user", "当前编辑器中的代码：\n```kotlin\n$currentCode\n```\n\n用户问题：${userMsg.content}")
                                    )
                                } else {
                                    messages
                                }
                                
                                scope.launch {
                                    val result = model.chat(aiMessages, systemPrompt)
                                    result.onSuccess { reply ->
                                        messages = messages + ChatMessage("assistant", reply)
                                        // 检测是否包含代码块，自动提示插入
                                    }.onFailure { e ->
                                        errorMsg = e.message ?: "请求失败"
                                    }
                                    isLoading = false
                                }
                            }
                        }
                    ),
                    maxLines = 4,
                    enabled = !isLoading
                )
                IconButton(
                    onClick = {
                        if (inputText.isNotBlank() && !isLoading && AiConfigManager.hasApiKey()) {
                            val userMsg = ChatMessage("user", inputText)
                            messages = messages + userMsg
                            inputText = ""
                            isLoading = true
                            errorMsg = null
                            
                            val aiMessages = if (currentCode.isNotBlank()) {
                                listOf(
                                    ChatMessage("user", "当前编辑器中的代码：\n```kotlin\n$currentCode\n```\n\n用户问题：${userMsg.content}")
                                )
                            } else {
                                messages
                            }
                            
                            scope.launch {
                                val result = model.chat(aiMessages, systemPrompt)
                                result.onSuccess { reply ->
                                    messages = messages + ChatMessage("assistant", reply)
                                }.onFailure { e ->
                                    errorMsg = e.message ?: "请求失败"
                                }
                                isLoading = false
                            }
                        }
                    },
                    enabled = inputText.isNotBlank() && !isLoading && AiConfigManager.hasApiKey()
                ) {
                    Icon(Icons.Default.Send, contentDescription = "发送")
                }
            }
        }
    }
}

@Composable
fun ChatBubble(message: ChatMessage) {
    val isUser = message.role == "user"
    val alignment = if (isUser) Alignment.End else Alignment.Start
    val bgColor = if (isUser) 
        MaterialTheme.colorScheme.primaryContainer 
    else 
        MaterialTheme.colorScheme.surfaceVariant
    val shape = RoundedCornerShape(
        topStart = 16.dp,
        topEnd = 16.dp,
        bottomStart = if (isUser) 16.dp else 4.dp,
        bottomEnd = if (isUser) 4.dp else 16.dp
    )
    
    Column(
        horizontalAlignment = alignment,
        modifier = Modifier.fillMaxWidth()
    ) {
        Box(
            modifier = Modifier
                .widthIn(max = 320.dp)
                .clip(shape)
                .background(bgColor)
                .padding(12.dp)
        ) {
            Text(
                text = message.content,
                fontSize = 14.sp,
                fontFamily = FontFamily.Default,
                lineHeight = 20.sp
            )
        }
    }
}