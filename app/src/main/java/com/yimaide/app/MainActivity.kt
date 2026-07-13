package com.yimaide.app

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.layout.*
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.yimaide.app.ai.AiConfigManager
import com.yimaide.app.build.CompilerScreen
import com.yimaide.app.editor.CodeEditorView
import com.yimaide.app.ui.AiChatScreen
import com.yimaide.app.ui.SettingsScreen

/**
 * 主 Activity — Yima IDE 入口
 * 对应原版 MainActivity
 */
class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        
        // 初始化加密配置
        AiConfigManager.init(this)
        
        setContent {
            MaterialTheme(
                colorScheme = darkColorScheme()
            ) {
                MainApp()
            }
        }
    }
}

@Composable
fun MainApp() {
    var currentTab by remember { mutableStateOf(0) }
    var showSettings by remember { mutableStateOf(false) }
    var showCompiler by remember { mutableStateOf(false) }
    var currentCode by remember { mutableStateOf("// 欢迎使用 Yima IDE\n// 在手机上编写 Kotlin 代码\n\nfun main() {\n    println(\"Hello, World!\")\n}\n") }
    
    if (showSettings) {
        SettingsScreen(onBack = { showSettings = false })
        return
    }
    
    if (showCompiler) {
        CompilerScreen(
            code = currentCode,
            onBack = { showCompiler = false }
        )
        return
    }
    
    Scaffold(
        bottomBar = {
            NavigationBar {
                NavigationBarItem(
                    icon = { Icon(Icons.Default.Code, contentDescription = null) },
                    label = { Text("编辑器") },
                    selected = currentTab == 0,
                    onClick = { currentTab = 0 }
                )
                NavigationBarItem(
                    icon = { Icon(Icons.Default.Chat, contentDescription = null) },
                    label = { Text("AI 助手") },
                    selected = currentTab == 1,
                    onClick = { currentTab = 1 }
                )
                NavigationBarItem(
                    icon = { Icon(Icons.Default.Folder, contentDescription = null) },
                    label = { Text("项目") },
                    selected = currentTab == 2,
                    onClick = { currentTab = 2 }
                )
            }
        },
        floatingActionButton = {
            // 只在编辑器Tab显示编译按钮
            if (currentTab == 0) {
                FloatingActionButton(
                    onClick = { showCompiler = true },
                    containerColor = MaterialTheme.colorScheme.primary
                ) {
                    Icon(Icons.Default.PlayArrow, "编译运行")
                }
            }
        }
    ) { paddingValues ->
        Box(modifier = Modifier.padding(paddingValues)) {
            when (currentTab) {
                0 -> CodeEditorView(
                    initialCode = currentCode,
                    language = "kotlin",
                    onCodeChanged = { currentCode = it }
                )
                1 -> AiChatScreen(
                    currentCode = currentCode,
                    onInsertCode = { code ->
                        currentCode = code
                        currentTab = 0 // 切回编辑器
                    },
                    onSettingsClick = { showSettings = true }
                )
                2 -> ProjectListScreen(
                    onOpenProject = { code ->
                        currentCode = code
                        currentTab = 0
                    }
                )
            }
        }
    }
}

@Composable
fun ProjectListScreen(onOpenProject: (String) -> Unit) {
    Column(modifier = Modifier.fillMaxSize().padding(16.dp)) {
        Text(
            "我的项目",
            style = MaterialTheme.typography.titleLarge,
            modifier = Modifier.padding(bottom = 16.dp)
        )
        
        // 示例项目列表
        Card(
            onClick = { onOpenProject("package com.example.demopackage com.example.demo\n\nimport androidx.compose.foundation.layout.*\nimport androidx.compose.material3.*\nimport androidx.compose.runtime.*\n\n@Composable\nfun LoginScreen() {\n    var username by remember { mutableStateOf(\"\") }\n    var password by remember { mutableStateOf(\"\") }\n    \n    Column(\n        modifier = Modifier.fillMaxSize().padding(32.dp),\n        verticalArrangement = Arrangement.Center\n    ) {\n        Text(\"登录\", style = MaterialTheme.typography.headlineMedium)\n        Spacer(Modifier.height(16.dp))\n        OutlinedTextField(username, { username = it }, label = { Text(\"用户名\") })\n        Spacer(Modifier.height(8.dp))\n        OutlinedTextField(password, { password = it }, label = { Text(\"密码\") })\n        Spacer(Modifier.height(16.dp))\n        Button({ /* login */ }, Modifier.fillMaxWidth()) { Text(\"登录\") }\n    }\n}\n") },
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(modifier = Modifier.padding(16.dp)) {
                Text("📱 登录页面示例", style = MaterialTheme.typography.titleSmall)
                Text("com.example.demo", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
        
        Spacer(Modifier.height(8.dp))
        
        Card(
            onClick = { onOpenProject("// 算法练习\nfun quickSort(arr: IntArray, low: Int, high: Int) {\n    if (low < high) {\n        val pi = partition(arr, low, high)\n        quickSort(arr, low, pi - 1)\n        quickSort(arr, pi + 1, high)\n    }\n}\n\nfun partition(arr: IntArray, low: Int, high: Int): Int {\n    val pivot = arr[high]\n    var i = low - 1\n    for (j in low until high) {\n        if (arr[j] <= pivot) {\n            i++\n            val temp = arr[i]\n            arr[i] = arr[j]\n            arr[j] = temp\n        }\n    }\n    val temp = arr[i + 1]\n    arr[i + 1] = arr[high]\n    arr[high] = temp\n    return i + 1\n}\n") },
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(modifier = Modifier.padding(16.dp)) {
                Text("🔢 快速排序算法", style = MaterialTheme.typography.titleSmall)
                Text("com.example.algorithm", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
        
        Spacer(Modifier.height(8.dp))
        
        // 新建项目按钮
        OutlinedButton(
            onClick = { onOpenProject("// 新项目\n// 开始写你的代码吧 🚀\n") },
            modifier = Modifier.fillMaxWidth()
        ) {
            Icon(Icons.Default.Add, contentDescription = null)
            Spacer(Modifier.width(8.dp))
            Text("新建项目")
        }
    }
}