package com.yimaide.app.build

import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.util.Log
import androidx.core.content.FileProvider
import kotlinx.coroutines.*
import java.io.File

/**
 * DebugHost 管理器 —— 管理 debughost.apk 的安装和启动
 * 
 * 基于逆向分析:
 * - 包名: com.example.yimaide.debughost
 * - Application: com.example.yimaide.debughost.HostApp
 * - 入口: com.example.yimaide.debughost.RunnerActivity (exported=true)
 * - 含 JVMTI Agent: libjvmti_agent.so (Agent_OnAttach)
 * - 版本: 1.3 (versionCode=4), minSdk=33, targetSdk=36
 */
class DebugHostManager(private val context: Context) {
    companion object {
        private const val TAG = "DebugHostManager"
        const val DEBUGAHOST_PACKAGE = "com.example.yimaide.debughost"
        const val RUNNER_ACTIVITY = "com.example.yimaide.debughost.RunnerActivity"
        const val DEBUGAHOST_APK_NAME = "debughost.apk"
    }

    /**
     * 检查 debughost 是否已安装
     */
    fun isInstalled(): Boolean {
        return try {
            context.packageManager.getPackageInfo(DEBUGAHOST_PACKAGE, 0)
            true
        } catch (_: PackageManager.NameNotFoundException) {
            false
        }
    }

    /**
     * 获取 debughost 版本号
     */
    fun getInstalledVersion(): Int? {
        return try {
            val info = context.packageManager.getPackageInfo(DEBUGAHOST_PACKAGE, 0)
            info.versionCode
        } catch (_: PackageManager.NameNotFoundException) {
            null
        }
    }

    /**
     * 从 assets 安装 debughost.apk
     * 使用 FileProvider 或直接 intent
     */
    suspend fun install(): InstallResult = withContext(Dispatchers.IO) {
        try {
            // 复制 APK 到外部存储 (因为 PackageInstaller 需要)
            val destDir = context.externalCacheDir ?: context.cacheDir
            val apkFile = File(destDir, DEBUGAHOST_APK_NAME)

            // 从 assets 复制
            context.assets.open(DEBUGAHOST_APK_NAME).use { input ->
                apkFile.outputStream().use { output ->
                    input.copyTo(output)
                }
            }

            Log.d(TAG, "debughost.apk copied to ${apkFile.absolutePath} (${apkFile.length()} bytes)")

            // 构造安装 Intent
            val uri = FileProvider.getUriForFile(
                context,
                "${context.packageName}.fileprovider",
                apkFile
            )

            val intent = Intent(Intent.ACTION_VIEW).apply {
                setDataAndType(uri, "application/vnd.android.package-archive")
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }

            context.startActivity(intent)
            InstallResult(true, "已发起安装请求，请在弹出窗口中确认安装")
        } catch (e: Exception) {
            Log.e(TAG, "安装 debughost 失败", e)
            InstallResult(false, "安装失败: ${e.message}")
        }
    }

    /**
     * 启动 debughost 的 RunnerActivity
     * 用于运行/调试用户编写的 Kotlin 代码
     *
     * @param apkPath 要运行的 APK 路径 (可选)
     */
    suspend fun launchRunner(apkPath: String? = null): LaunchResult =
        withContext(Dispatchers.Main) {
            try {
                if (!isInstalled()) {
                    return@withContext LaunchResult(false, "debughost 未安装，请先安装")
                }

                val intent = Intent().apply {
                    setClassName(DEBUGAHOST_PACKAGE, RUNNER_ACTIVITY)
                    addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                    if (apkPath != null) {
                        putExtra("apk_path", apkPath)
                    }
                }

                context.startActivity(intent)
                LaunchResult(true, "已启动调试宿主")
            } catch (e: Exception) {
                Log.e(TAG, "启动 debughost 失败", e)
                LaunchResult(false, "启动失败: ${e.message}")
            }
        }

    data class InstallResult(
        val success: Boolean,
        val message: String
    )

    data class LaunchResult(
        val success: Boolean,
        val message: String
    )
}
