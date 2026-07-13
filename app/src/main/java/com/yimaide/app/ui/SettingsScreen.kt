package com.yimaide.app.ui

import androidx.compose.foundation.layout.*
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowBack
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.yimaide.app.ai.AiConfigManager

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SettingsScreen(onBack: () -> Unit) {
    var apiKey by remember { mutableStateOf(AiConfigManager.apiKey) }
    var endpoint by remember { mutableStateOf(AiConfigManager.endpoint) }
    var model by remember { mutableStateOf(AiConfigManager.model) }
    var saved by remember { mutableStateOf(false) }
    
    Column(modifier = Modifier.fillMaxSize()) {
        TopAppBar(
            title = { Text("API 设置") },
            navigationIcon = {
                IconButton(onClick = onBack) {
                    Icon(Icons.Default.ArrowBack, contentDescription = "返回")
                }
            },
            colors = TopAppBarDefaults.topAppBarColors(
                containerColor = MaterialTheme.colorScheme.primaryContainer
            )
        )
        
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            Text(
                "配置 AI 服务",
                style = MaterialTheme.typography.titleMedium
            )
            
            OutlinedTextField(
                value = apiKey,
                onValueChange = { 
                    apiKey = it
                    saved = false
                },
                label = { Text("API Key") },
                placeholder = { Text("sk-...") },
                modifier = Modifier.fillMaxWidth(),
                singleLine = true
            )
            
            OutlinedTextField(
                value = endpoint,
                onValueChange = { 
                    endpoint = it
                    saved = false
                },
                label = { Text("Endpoint") },
                placeholder = { Text("https://api.deepseek.com") },
                modifier = Modifier.fillMaxWidth(),
                singleLine = true
            )
            
            OutlinedTextField(
                value = model,
                onValueChange = { 
                    model = it
                    saved = false
                },
                label = { Text("模型") },
                placeholder = { Text("deepseek-chat") },
                modifier = Modifier.fillMaxWidth(),
                singleLine = true
            )
            
            Spacer(modifier = Modifier.height(8.dp))
            
            Button(
                onClick = {
                    AiConfigManager.apiKey = apiKey
                    AiConfigManager.endpoint = endpoint
                    AiConfigManager.model = model
                    saved = true
                },
                modifier = Modifier.fillMaxWidth()
            ) {
                Text("保存配置")
            }
            
            if (saved) {
                Text(
                    "✅ 配置已保存",
                    color = MaterialTheme.colorScheme.primary
                )
            }
            
            Divider()
            
            Text(
                "支持的 API 格式",
                style = MaterialTheme.typography.titleSmall
            )
            
            Text(
                """• OpenAI 兼容接口均可使用
• 默认兼容 DeepSeek API
• 也支持其他兼容 /v1/chat/completions 的服务
• API Key 使用 Android Keystore 加密存储""",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                lineHeight = androidx.compose.ui.unit.TextUnit(20f, androidx.compose.ui.unit.TextUnitType.Sp)
            )
        }
    }
}
