package com.yimaide.app.build

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CompilerScreen(
    code: String,
    onBack: () -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val compiler = remember { KotlinCompiler(context) }

    var isCompiling by remember { mutableStateOf(false) }
    var compileResult by remember { mutableStateOf<CompileResult?>(null) }
    var showOutput by remember { mutableStateOf(false) }
    var outputTab by remember { mutableStateOf(0) } // 0=all, 1=compile, 2=run

    Column(modifier = Modifier.fillMaxSize()) {
        TopAppBar(
            title = { Text("编译运行") },
            navigationIcon = {
                IconButton(onClick = onBack) {
                    Icon(Icons.Default.ArrowBack, "返回")
                }
            },
            actions = {
                IconButton(
                    onClick = {
                        isCompiling = true
                        compileResult = null
                        showOutput = true
                        scope.launch {
                            val result = withContext(Dispatchers.Default) {
                                compiler.compileAndRun(code)
                            }
                            compileResult = result
                            isCompiling = false
                        }
                    },
                    enabled = !isCompiling
                ) {
                    Icon(Icons.Default.PlayArrow, "运行")
                }
                IconButton(
                    onClick = {
                        isCompiling = true
                        compileResult = null
                        showOutput = true
                        scope.launch {
                            val result = withContext(Dispatchers.Default) {
                                compiler.compileOnly(code)
                            }
                            compileResult = result
                            isCompiling = false
                        }
                    },
                    enabled = !isCompiling
                ) {
                    Icon(Icons.Default.Build, "编译")
                }
            },
            colors = TopAppBarDefaults.topAppBarColors(
                containerColor = MaterialTheme.colorScheme.primaryContainer
            )
        )

        // 代码预览
        Surface(
            modifier = Modifier
                .fillMaxWidth()
                .weight(if (showOutput) 0.35f else 1f),
            color = Color(0xFF1E1E1E)
        ) {
            SelectionContainer {
                Text(
                    text = code.ifBlank { "// 没有代码" },
                    modifier = Modifier
                        .padding(12.dp)
                        .verticalScroll(rememberScrollState()),
                    fontFamily = FontFamily.Monospace,
                    fontSize = 13.sp,
                    lineHeight = 18.sp,
                    color = Color(0xFFD4D4D4)
                )
            }
        }

        // 输出面板
        if (showOutput) {
            HorizontalDivider()
            Column(modifier = Modifier.weight(0.65f)) {
                // 选项卡
                TabRow(selectedTabIndex = outputTab) {
                    Tab(outputTab == 0, { outputTab = 0 }) {
                        Text("全部输出", modifier = Modifier.padding(12.dp))
                    }
                    Tab(outputTab == 1, { outputTab = 1 }) {
                        Text("编译日志", modifier = Modifier.padding(12.dp))
                    }
                    Tab(outputTab == 2, { outputTab = 2 }) {
                        Text("运行输出", modifier = Modifier.padding(12.dp))
                    }
                }

                // 输出内容
                Surface(
                    modifier = Modifier.fillMaxSize(),
                    color = Color(0xFF1E1E1E)
                ) {
                    if (isCompiling) {
                        Box(
                            modifier = Modifier.fillMaxSize(),
                            contentAlignment = Alignment.Center
                        ) {
                            CircularProgressIndicator()
                        }
                    } else {
                        val result = compileResult
                        if (result != null) {
                            val displayText = buildString {
                                if (result.success) {
                                    appendLine("✅ 编译成功\n")
                                } else {
                                    appendLine("❌ 编译失败\n")
                                }
                                when (outputTab) {
                                    0 -> {
                                        if (result.compileOutput.isNotBlank()) {
                                            appendLine("── 编译日志 ──")
                                            appendLine(result.compileOutput)
                                        }
                                        if (result.runOutput.isNotBlank()) {
                                            appendLine("\n── 运行输出 ──")
                                            appendLine(result.runOutput)
                                        }
                                    }
                                    1 -> append(result.compileOutput.ifBlank { "(无编译日志)" })
                                    2 -> append(result.runOutput.ifBlank { "(无运行输出)" })
                                }
                            }

                            SelectionContainer {
                                Text(
                                    text = displayText,
                                    modifier = Modifier
                                        .padding(12.dp)
                                        .verticalScroll(rememberScrollState()),
                                    fontFamily = FontFamily.Monospace,
                                    fontSize = 13.sp,
                                    lineHeight = 18.sp,
                                    color = if (result.success) Color(0xFF4EC9B0) else Color(0xFFF14C4C)
                                )
                            }
                        } else {
                            Box(
                                modifier = Modifier.fillMaxSize(),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    "点击 ▶️ 运行代码\n点击 🔧 仅编译检查语法",
                                    color = Color(0xFF808080),
                                    fontSize = 14.sp,
                                    lineHeight = 22.sp
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}