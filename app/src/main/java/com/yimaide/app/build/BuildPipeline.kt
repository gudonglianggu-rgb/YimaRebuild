package com.yimaide.app.build

import android.content.Context
import android.util.Log
import kotlinx.coroutines.*
import java.io.File

/**
 * 构建流水线 —— 编排完整的 APK 构建流程
 * 
 * 流程 (对齐原版 Yima IDE 的 ECJ + kotlinc + aapt2 + D8):
 * 1. Kotlin 编译 (KotlinCompiler)
 * 2. AAPT2 compile (资源编译)
 * 3. AAPT2 link   (资源链接 → .ap_)
 * 4. D8/R8 (dex 转换) [暂用外部 D8]
 * 5. APK 签名 + 对齐
 * 6. 通过 DebugHost 运行
 */
class BuildPipeline(
    private val context: Context,
    private val kotlinCompiler: KotlinCompiler,
    private val aapt2Builder: Aapt2Builder,
    private val debugHostManager: DebugHostManager
) {
    companion object {
        private const val TAG = "BuildPipeline"
    }

    /**
     * 完整构建流程
     */
    suspend fun fullBuild(request: BuildRequest): BuildPipelineResult =
        withContext(Dispatchers.IO) {
            val log = StringBuilder()
            log.appendLine("========== 开始构建 ==========")

            // Step 0: 准备构建目录
            val buildDir = File(request.projectDir, "build")
            buildDir.mkdirs()
            val genDir = File(buildDir, "generated")
            genDir.mkdirs()

            // Step 1: Kotlin 编译
            log.appendLine("[1/4] Kotlin 编译...")
            val compileResult = kotlinCompiler.compileOnly(request.sourceCode)
            if (!compileResult.success) {
                log.appendLine("编译失败:\n${compileResult.compileOutput}")
                return@withContext BuildPipelineResult(false, log.toString(), null)
            }
            log.appendLine("  ✓ 编译成功")

            // Step 2: AAPT2 资源编译
            log.appendLine("[2/4] AAPT2 资源处理...")
            val resDir = File(request.projectDir, "res")
            val compiledDir = File(buildDir, "aapt2/compiled")
            compiledDir.mkdirs()

            if (resDir.exists() && resDir.listFiles()?.isNotEmpty() == true) {
                val resFiles = collectResFiles(resDir)
                val aaptCompileResult = aapt2Builder.compileAll(resFiles, compiledDir)
                if (!aaptCompileResult.isSuccess) {
                    log.appendLine("AAPT2 compile 失败:\n${aaptCompileResult.error}")
                    return@withContext BuildPipelineResult(false, log.toString(), null)
                }
                log.appendLine("  ✓ 资源编译完成 (${resFiles.size} 个文件)")

                // AAPT2 link
                val manifest = File(request.projectDir, "AndroidManifest.xml")
                val androidJar = findAndroidJar()
                val outputApk = File(buildDir, "out.ap_")

                val linkResult = aapt2Builder.link(
                    compiledDir = compiledDir,
                    manifest = manifest,
                    androidJar = androidJar,
                    outputApk = outputApk,
                    packageId = request.packageId
                )
                if (!linkResult.isSuccess) {
                    log.appendLine("AAPT2 link 失败:\n${linkResult.error}")
                    return@withContext BuildPipelineResult(false, log.toString(), null)
                }
                log.appendLine("  ✓ AAPT2 link 完成 → ${outputApk.name}")
            } else {
                log.appendLine("  ⊘ 无资源文件，跳过 AAPT2")
            }

            // Step 3: D8 (暂跳过，返回中间产物)
            log.appendLine("[3/4] DEX 转换...")
            log.appendLine("  ⊘ D8 暂未集成，输出中间产物 (需手动用 d8/dx 处理)")

            // Step 4: 签名
            log.appendLine("[4/4] 签名...")
            log.appendLine("  ⊘ 签名暂未集成，输出未签名 APK")

            log.appendLine("========== 构建完成 ==========")
            log.appendLine("中间产物目录: ${buildDir.absolutePath}")

            BuildPipelineResult(true, log.toString(), buildDir.absolutePath)
        }

    /**
     * 构建并运行 (通过 DebugHost)
     */
    suspend fun buildAndRun(request: BuildRequest): BuildPipelineResult =
        withContext(Dispatchers.IO) {
            val result = fullBuild(request)
            if (result.success) {
                // 尝试通过 DebugHost 运行
                withContext(Dispatchers.Main) {
                    val launchResult = debugHostManager.launchRunner(result.outputApkPath)
                    if (!launchResult.success) {
                        Log.w(TAG, "启动 DebugHost 失败: ${launchResult.message}")
                    }
                }
            }
            result
        }

    /**
     * 收集资源文件
     */
    private fun collectResFiles(resDir: File): List<File> {
        val files = mutableListOf<File>()
        resDir.walkTopDown().forEach { file ->
            if (file.isFile && !file.name.startsWith(".")) {
                files.add(file)
            }
        }
        return files
    }

    /**
     * 查找 android.jar
     */
    private fun findAndroidJar(): File {
        // 尝试多个常见路径
        val candidates = listOf(
            "/system/framework/framework.jar",
            "/sdcard/android.jar",
            context.getExternalFilesDir(null)?.resolve("android.jar")
        ).mapNotNull { path ->
            if (path != null) File(path) else null
        }.filter { it.exists() }

        return candidates.firstOrNull()
            ?: File("/system/framework/framework.jar") // fallback
    }

    /**
     * 构建请求
     */
    data class BuildRequest(
        val projectDir: File,          // 项目根目录
        val sourceCode: String,        // Kotlin 源代码
        val packageId: String? = null, // 包名
        val minSdk: Int = 26,
        val targetSdk: Int = 34
    )

    data class BuildPipelineResult(
        val success: Boolean,
        val log: String,
        val outputApkPath: String?
    )
}