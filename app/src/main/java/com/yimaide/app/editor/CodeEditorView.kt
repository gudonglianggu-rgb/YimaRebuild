package com.yimaide.app.editor

import android.annotation.SuppressLint
import android.webkit.JavascriptInterface
import android.webkit.WebChromeClient
import android.webkit.WebView
import android.webkit.WebViewClient
import androidx.compose.foundation.layout.*
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView

/**
 * CodeMirror 6 代码编辑器
 * 对应原版 WebView 内嵌 CodeMirror
 */
@SuppressLint("SetJavaScriptEnabled")
@Composable
fun CodeEditorView(
    initialCode: String = "",
    language: String = "kotlin",
    onCodeChanged: (String) -> Unit = {},
    modifier: Modifier = Modifier
) {
    var webView by remember { mutableStateOf<WebView?>(null) }
    var currentLang by remember { mutableStateOf(language) }
    
    val escapedCode = initialCode
        .replace("\\", "\\\\")
        .replace("`", "\\`")
        .replace("\$", "\\$")
    
    val editorHtml = """
<!DOCTYPE html>
<html>
<head>
<meta charset="utf-8">
<meta name="viewport" content="width=device-width, initial-scale=1.0, maximum-scale=1.0, user-scalable=no">
<style>
* { margin: 0; padding: 0; box-sizing: border-box; }
body { background: #1e1e1e; overflow: hidden; }
#editor { height: 100vh; font-size: 14px; }
.cm-editor { height: 100vh; }
.cm-editor .cm-content { font-family: 'JetBrains Mono', 'Droid Sans Mono', monospace; padding: 8px 0; }
.cm-editor .cm-gutters { border-right: 1px solid #333; background: #1e1e1e; color: #858585; }
.cm-editor .cm-activeLineGutter { background: #2a2d2e; color: #c6c6c6; }
.cm-editor .cm-activeLine { background: #2a2d2e40; }
.cm-editor .cm-cursor { border-left-color: #528bff; }
.cm-editor .cm-selectionBackground { background: #264f7840 !important; }
.cm-editor .cm-matchingBracket { background: #3b514d; }
</style>
</head>
<body>
<div id="editor"></div>
<script type="module">
import {EditorView, basicSetup} from "https://esm.sh/codemirror@6.0.1"
import {keymap} from "https://esm.sh/@codemirror/view@6.0.0"
import {kotlin} from "https://esm.sh/@codemirror/lang-kotlin@0.19.0"
import {java} from "https://esm.sh/@codemirror/lang-java@6.0.0"
import {javascript} from "https://esm.sh/@codemirror/lang-javascript@6.0.0"
import {python} from "https://esm.sh/@codemirror/lang-python@6.0.0"
import {oneDark} from "https://esm.sh/@codemirror/theme-one-dark@6.0.0"

const langMap = {
    kotlin: kotlin(),
    java: java(),
    javascript: javascript(),
    js: javascript(),
    python: python(),
    py: python()
}

let currentLang = '${language}';
let view = new EditorView({
    doc: `$escapedCode`,
    extensions: [
        basicSetup,
        oneDark,
        langMap[currentLang] || kotlin(),
        keymap.of([{key: "Ctrl-s", run: () => { saveToApp(); return true; }}]),
        EditorView.updateListener.of(update => {
            if (update.docChanged) {
                Android.onCodeChanged(update.state.doc.toString());
            }
        })
    ],
    parent: document.getElementById("editor")
});

window.setLanguage = function(lang) {
    // Reconfigure language extension
    currentLang = lang;
};

window.getCode = function() {
    return view.state.doc.toString();
};

window.setCode = function(code) {
    view.dispatch({
        changes: {from: 0, to: view.state.doc.length, insert: code}
    });
};

window.insertAtCursor = function(text) {
    view.dispatch(view.state.replaceSelection(text));
};

function saveToApp() {
    Android.onSave(view.state.doc.toString());
}
</script>
</body>
</html>
    """.trimIndent()
    
    Column(modifier = modifier) {
        // 语言选择工具栏
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 4.dp),
            horizontalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            val languages = listOf("kotlin" to "Kotlin", "java" to "Java", "javascript" to "JS", "python" to "Python")
            languages.forEach { (lang, label) ->
                FilterChip(
                    selected = currentLang == lang,
                    onClick = {
                        currentLang = lang
                        webView?.evaluateJavascript("setLanguage('$lang')", null)
                    },
                    label = { Text(label, style = MaterialTheme.typography.labelSmall) },
                    modifier = Modifier.height(28.dp)
                )
            }
        }
        
        // WebView 编辑器
        AndroidView(
            factory = { context ->
                WebView(context).apply {
                    settings.javaScriptEnabled = true
                    settings.domStorageEnabled = true
                    settings.allowFileAccess = true
                    webViewClient = WebViewClient()
                    webChromeClient = WebChromeClient()
                    addJavascriptInterface(EditorJsInterface(onCodeChanged), "Android")
                    loadDataWithBaseURL(null, editorHtml, "text/html", "UTF-8", null)
                    webView = this
                }
            },
            modifier = Modifier.fillMaxSize()
        )
    }
}

class EditorJsInterface(
    private val onCodeChanged: (String) -> Unit
) {
    @JavascriptInterface
    fun onCodeChanged(code: String) {
        onCodeChanged(code)
    }
    
    @JavascriptInterface
    fun onSave(code: String) {
        onCodeChanged(code)
    }
}