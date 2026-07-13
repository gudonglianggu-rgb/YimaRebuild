package com.yimaide.app.build

import android.content.Context
import android.util.Log
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.PrintStream
import java.net.URLClassLoader

class KotlinCompiler(private val context: Context) {
    companion object {
        private const val TAG = "KotlinCompiler"
    }

    fun compileAndRun(code: String, className: String = "MainKt"): CompileResult {
        val result = CompileResult()
        try {
            val compiler = loadKotlinCompiler() ?: run {
                result.success = false
                result.compileOutput = "Kotlin compiler not loaded."
                return result
            }
            val compileBaos = ByteArrayOutputStream()
            val runBaos = ByteArrayOutputStream()
            val oldOut = System.out; val oldErr = System.err
            try {
                System.setOut(PrintStream(compileBaos)); System.setErr(PrintStream(compileBaos))
                compiler.javaClass.getMethod("compile", String::class.java).invoke(compiler, code)
                System.setOut(oldOut); System.setErr(oldErr)
                result.compileOutput = compileBaos.toString()
                System.setOut(PrintStream(runBaos)); System.setErr(PrintStream(runBaos))
                compiler.javaClass.getMethod("eval", String::class.java).invoke(compiler, code)
                System.setOut(oldOut); System.setErr(oldErr)
                result.runOutput = runBaos.toString()
                result.success = true
            } catch (e: Exception) {
                System.setOut(oldOut); System.setErr(oldErr)
                result.compileOutput = compileBaos.toString()
                result.runOutput = runBaos.toString()
                result.success = false
                result.compileOutput += "\n" + e.javaClass.simpleName + ": " + e.message
            }
        } catch (e: Exception) {
            result.success = false; result.compileOutput = e.javaClass.name + ": " + e.message
        }
        return result
    }

    fun compileOnly(code: String): CompileResult {
        val result = CompileResult()
        try {
            val compiler = loadKotlinCompiler() ?: run {
                result.success = false; result.compileOutput = "Kotlin compiler unavailable"; return result
            }
            val baos = ByteArrayOutputStream()
            val oldOut = System.out; val oldErr = System.err
            try {
                System.setOut(PrintStream(baos)); System.setErr(PrintStream(baos))
                compiler.javaClass.getMethod("compile", String::class.java).invoke(compiler, code)
                System.setOut(oldOut); System.setErr(oldErr)
                result.compileOutput = baos.toString(); result.success = true
            } catch (e: Exception) {
                System.setOut(oldOut); System.setErr(oldErr)
                result.compileOutput = baos.toString() + "\n" + e.message; result.success = false
            }
        } catch (e: Exception) {
            result.success = false; result.compileOutput = e.message ?: "Compile failed"
        }
        return result
    }

    @Volatile private var kotlinCompiler: Any? = null
    private var initAttempted = false

    /**
     * 三级降级加载 Kotlin 脚本引擎
     * 1) 直接通过 javax.script（JSR-223）
     * 2) 从本地 jar 手动 classloader 加载
     * 3) 扫描已加载的工厂
     */
    private fun loadKotlinCompiler(): Any? {
        if (initAttempted) return kotlinCompiler
        initAttempted = true
        try {
            // 方式1: 标准 JSR-223
            val mgrClass = Class.forName("javax.script.ScriptEngineManager")
            val manager = mgrClass.getDeclaredConstructor().newInstance()
            val getEngine = { ext: String ->
                try { mgrClass.getMethod("getEngineByExtension", String::class.java).invoke(manager, ext) } catch (_: Exception) { null }
            }
            kotlinCompiler = getEngine("kts") ?: getEngine("kotlin")
            if (kotlinCompiler != null) { Log.i(TAG, "Engine via JSR-223 extension"); return kotlinCompiler }

            // 方式2: 手动从 jar 加载
            val jarFile = File(context.filesDir, "compiler/kotlin-compiler-embeddable.jar")
            if (jarFile.exists()) {
                Log.i(TAG, "Loading from ${jarFile.length()} bytes jar")
                val cl = URLClassLoader(arrayOf(jarFile.toURI().toURL()), context.classLoader)
                val factoryClass = cl.loadClass("org.jetbrains.kotlin.script.jsr223.KotlinJsr223JvmLocalScriptEngineFactory")
                val factory = factoryClass.getDeclaredConstructor().newInstance()
                kotlinCompiler = factoryClass.getMethod("getScriptEngine").invoke(factory)
                if (kotlinCompiler != null) { Log.i(TAG, "Engine via manual classloader"); return kotlinCompiler }
            }

            // 方式3: 扫描
            kotlinCompiler = getEngine("kts") ?: getEngine("kotlin")
            if (kotlinCompiler == null) {
                try {
                    val factories = mgrClass.getMethod("getEngineFactories").invoke(manager) as? Iterable<*>
                    factories?.forEach { f ->
                        val fObj = f ?: return@forEach
                        val name = fObj.javaClass.name
                        if (name.contains("Kotlin")) {
                            kotlinCompiler = fObj.javaClass.getMethod("getScriptEngine").invoke(fObj)
                            return@forEach
                        }
                    }
                } catch (_: Exception) {}
            }
        } catch (e: Exception) { Log.e(TAG, "Compiler init failed", e) }
        return kotlinCompiler
    }

}

data class CompileResult(
    var success: Boolean = false,
    var compileOutput: String = "",
    var runOutput: String = ""
)
)