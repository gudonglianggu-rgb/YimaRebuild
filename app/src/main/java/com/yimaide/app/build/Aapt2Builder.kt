package com.yimaide.app.build

import android.content.Context
import android.util.Log
import kotlinx.coroutines.*
import java.io.*

/**
 * AAPT2 构建器 —— 通过 Runtime.exec() 调用 libaapt2.so (EXEC 类型可执行文件)
 * 基于逆向分析原版 Yima IDE 的 ck.smali / hk.smali 调用方式
 */
class Aapt2Builder(private val context: Context) {
    companion object {
        private const val TAG = "Aapt2Builder"
    }

    /**
     * 获取 libaapt2.so 的可执行路径
     * 对应原版 hk.e() 方法
     */
    fun getAapt2Path(): File {
        val nativeLibDir = context.applicationInfo.nativeLibraryDir
        return File(nativeLibDir, "libaapt2.so")
    }

    /**
     * 编译单个资源文件
     * 对应原版: aapt2 compile -o compiled_dir input_file
     */
    suspend fun compile(
        inputFile: File,
        outputDir: File,
        extraArgs: List<String> = emptyList()
    ): BuildResult = withContext(Dispatchers.IO) {
        val aapt2 = getAapt2Path()
        if (!aapt2.canExecute()) {
            return@withContext BuildResult(
                -1, "",
                "aapt2 不可执行: ${aapt2.absolutePath} (检查 extractNativeLibs / ABI 是否带了 libaapt2.so)"
            )
        }

        val args = mutableListOf(aapt2.absolutePath, "compile")
        args.addAll(extraArgs)
        args.add("-o")
        args.add(outputDir.absolutePath)
        args.add(inputFile.absolutePath)

        runCommand(args, "aapt2 compile: ${inputFile.name}")
    }

    /**
     * 批量编译资源文件
     */
    suspend fun compileAll(
        inputFiles: List<File>,
        outputDir: File,
        extraArgs: List<String> = emptyList()
    ): BuildResult = withContext(Dispatchers.IO) {
        outputDir.mkdirs()

        val aapt2 = getAapt2Path()
        if (!aapt2.canExecute()) {
            return@withContext BuildResult(
                -1, "",
                "aapt2 不可执行: ${aapt2.absolutePath}"
            )
        }

        val logBuilder = StringBuilder()
        for ((i, file) in inputFiles.withIndex()) {
            Log.d(TAG, "aapt2 compile(库资源 #$i): ${file.name}")
            val args = mutableListOf(aapt2.absolutePath, "compile")
            args.addAll(extraArgs)
            args.add("-o")
            args.add(outputDir.absolutePath)
            args.add(file.absolutePath)

            val result = runCommandSync(args)
            logBuilder.appendLine(result.output)
            logBuilder.appendLine(result.error)
            if (result.exitCode != 0) {
                return@withContext BuildResult(
                    result.exitCode,
                    result.output,
                    "aapt2 compile(项目资源)失败:\n${result.error}\n${result.output}"
                )
            }
        }
        BuildResult(0, logBuilder.toString(), "")
    }

    /**
     * 链接生成 APK (未签名)
     * 对应原版: aapt2 link -I android.jar --manifest AndroidManifest.xml \
     *            -R compiled/*.flat --auto-add-overlay -o out.ap_
     *
     * @param compiledDir 编译后的 .flat 文件目录
     * @param manifest AndroidManifest.xml
     * @param androidJar android.jar 路径
     * @param outputApk 输出 APK 路径
     * @param extraArgs 额外参数 (如 -R 资源目录列表)
     */
    suspend fun link(
        compiledDir: File,
        manifest: File,
        androidJar: File,
        outputApk: File,
        extraArgs: List<String> = emptyList(),
        packageId: String? = null
    ): BuildResult = withContext(Dispatchers.IO) {
        val aapt2 = getAapt2Path()
        if (!aapt2.canExecute()) {
            return@withContext BuildResult(-1, "", "aapt2 不可执行")
        }

        val args = mutableListOf(aapt2.absolutePath, "link")
        args.addAll(extraArgs)
        args.add("-I")
        args.add(androidJar.absolutePath)
        args.add("--manifest")
        args.add(manifest.absolutePath)

        // 收集所有 .flat 文件
        val flatFiles = compiledDir.listFiles { f -> f.extension == "flat" } ?: emptyArray()
        for (flat in flatFiles) {
            args.add("-R")
            args.add(flat.absolutePath)
        }

        args.add("--auto-add-overlay")
        if (packageId != null) {
            args.add("--package-id")
            args.add(packageId)
        }
        args.add("-o")
        args.add(outputApk.absolutePath)

        runCommand(args, "aapt2 link")
    }

    private suspend fun runCommand(args: List<String>, tag: String): BuildResult =
        withContext(Dispatchers.IO) {
            Log.d(TAG, "$tag: ${args.joinToString(" ")}")
            runCommandSync(args)
        }

    private fun runCommandSync(args: List<String>): BuildResult {
        return try {
            val pb = ProcessBuilder(args)
            pb.redirectErrorStream(false)
            val process = pb.start()

            val stdout = process.inputStream.bufferedReader().readText()
            val stderr = process.errorStream.bufferedReader().readText()
            val exitCode = process.waitFor()

            val output = if (stdout.isNotBlank()) stdout else ""
            val error = if (stderr.isNotBlank()) stderr else ""

            if (exitCode == 0) {
                Log.d(TAG, "aapt2 link OK -> $output")
            } else {
                Log.e(TAG, "aapt2 失败: $error")
            }

            BuildResult(exitCode, output, error)
        } catch (e: Exception) {
            Log.e(TAG, "aapt2 执行异常", e)
            BuildResult(-1, "", e.message ?: "Unknown error")
        }
    }

    data class BuildResult(
        val exitCode: Int,
        val output: String,
        val error: String
    ) {
        val isSuccess: Boolean get() = exitCode == 0
    }
}
