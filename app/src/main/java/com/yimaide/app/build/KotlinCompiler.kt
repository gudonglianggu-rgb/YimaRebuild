package com.yimaide.app.build

import android.content.Context
import android.util.Log
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.PrintStream
import java.net.URLClassLoader
import javax.script.ScriptEngine
import javax.script.ScriptEngineManager

class KotlinCompiler(private val context: Context) {
    companion object {
        private const val TAG = "KotlinCompiler"
    }

    fun compileAndRun(code: String, className: String = "MainKt"): CompileResult {
        val result = CompileResult()
        try {
            val engine = getKotlinScriptEngine() ?: run {
                result.success = false
                result.compileOutput = "Kotlin compiler not loaded. Ensure kotlin-compiler-embeddable.jar is in assets/ or build.gradle."
                return result
            }
            val compileBaos = ByteArrayOutputStream()
            val runBaos = ByteArrayOutputStream()
            val oldOut = System.out; val oldErr = System.err
            try {
                System.setOut(PrintStream(compileBaos)); System.setErr(PrintStream(compileBaos))
                engine.compile(code)
                System.setOut(oldOut); System.setErr(oldErr)
                result.compileOutput = compileBaos.toString()
                System.setOut(PrintStream(runBaos)); System.setErr(PrintStream(runBaos))
                engine.eval(code)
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
            val engine = getKotlinScriptEngine() ?: run {
                result.success = false; result.compileOutput = "Kotlin compiler unavailable"; return result
            }
            val baos = ByteArrayOutputStream()
            val oldOut = System.out; val oldErr = System.err
            try {
                System.setOut(PrintStream(baos)); System.setErr(PrintStream(baos))
                engine.compile(code)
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

    @Volatile private var kotlinEngine: ScriptEngine? = null
    private var engineInitAttempted = false

    private fun getKotlinScriptEngine(): ScriptEngine? {
        if (engineInitAttempted) return kotlinEngine
        engineInitAttempted = true
        try {
            val manager = ScriptEngineManager()
            kotlinEngine = manager.getEngineByExtension("kts")
            if (kotlinEngine != null) { Log.i(TAG, "Kotlin engine via kts extension"); return kotlinEngine }
            kotlinEngine = manager.getEngineByName("kotlin")
            if (kotlinEngine != null) { Log.i(TAG, "Kotlin engine via name"); return kotlinEngine }

            val jarFile = File(context.filesDir, "compiler/kotlin-compiler-embeddable.jar")
            if (jarFile.exists()) {
                Log.i(TAG, "Loading kotlin compiler from ${jarFile.length()} bytes")
                val cl = URLClassLoader(arrayOf(jarFile.toURI().toURL()), context.classLoader)
                val factoryClass = cl.loadClass("org.jetbrains.kotlin.script.jsr223.KotlinJsr223JvmLocalScriptEngineFactory")
                val factory = factoryClass.getDeclaredConstructor().newInstance()
                kotlinEngine = factoryClass.getMethod("getScriptEngine").invoke(factory) as? ScriptEngine
                if (kotlinEngine != null) { Log.i(TAG, "Kotlin engine via manual classloader"); return kotlinEngine }
            }

            try {
                Class.forName("org.jetbrains.kotlin.cli.jvm.K2JVMCompiler")
                for (f in manager.engineFactories) {
                    if (f.javaClass.name.contains("Kotlin")) {
                        kotlinEngine = f.scriptEngine; break
                    }
                }
            } catch (_: ClassNotFoundException) { Log.w(TAG, "Kotlin compiler not in classpath") }
        } catch (e: Exception) { Log.e(TAG, "Engine init failed", e) }
        return kotlinEngine
    }
}

data class CompileResult(
    var success: Boolean = false,
    var compileOutput: String = "",
    var runOutput: String = ""
)
