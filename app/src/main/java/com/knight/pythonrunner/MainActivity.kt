package com.knight.pythonrunner

import android.annotation.SuppressLint
import android.app.Activity
import android.content.ComponentName
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.Color
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.webkit.*
import androidx.activity.OnBackPressedCallback
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AppCompatActivity
import androidx.core.content.ContextCompat
import androidx.core.view.WindowCompat
import org.json.JSONObject

class MainActivity : AppCompatActivity() {

    private lateinit var webView: WebView
    private var filePathCallback: ValueCallback<Array<Uri>>? = null
    private var pendingSaveContent: String = ""

    private val importLauncher = registerForActivityResult(ActivityResultContracts.StartActivityForResult()) { result ->
        val uris = if (result.resultCode == Activity.RESULT_OK && result.data?.data != null) {
            arrayOf(result.data!!.data!!)
        } else null
        filePathCallback?.onReceiveValue(uris)
        filePathCallback = null
    }

    private val exportLauncher = registerForActivityResult(ActivityResultContracts.StartActivityForResult()) { result ->
        if (result.resultCode == Activity.RESULT_OK) {
            result.data?.data?.let { uri ->
                contentResolver.openOutputStream(uri)?.use { out ->
                    out.write(pendingSaveContent.toByteArray(Charsets.UTF_8))
                }
            }
        }
        pendingSaveContent = ""
    }

    @SuppressLint("SetJavaScriptEnabled")
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        applySystemBarColors("#18181b", "#18181b")

        webView = WebView(this).apply {
            setBackgroundColor(Color.parseColor("#121212"))
            settings.javaScriptEnabled = true
            settings.textZoom = 100
            settings.domStorageEnabled = true
            settings.allowFileAccess = true
            settings.useWideViewPort = true
            settings.loadWithOverviewMode = false

            addJavascriptInterface(AndroidBridge(), "AndroidApp")

            webViewClient = object : WebViewClient() {
                override fun shouldOverrideUrlLoading(view: WebView?, request: WebResourceRequest?): Boolean {
                    val url = request?.url?.toString() ?: return false
                    if (url.startsWith("file://")) return false
                    return try {
                        startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url)))
                        true
                    } catch (_: Exception) {
                        false
                    }
                }
            }

            webChromeClient = object : WebChromeClient() {
                override fun onShowFileChooser(
                    webView: WebView?,
                    filePathCallback: ValueCallback<Array<Uri>>?,
                    fileChooserParams: FileChooserParams?
                ): Boolean {
                    this@MainActivity.filePathCallback?.onReceiveValue(null)
                    this@MainActivity.filePathCallback = filePathCallback
                    val intent = Intent(Intent.ACTION_GET_CONTENT).apply {
                        addCategory(Intent.CATEGORY_OPENABLE)
                        type = "*/*"
                    }
                    importLauncher.launch(Intent.createChooser(intent, "Import Python File"))
                    return true
                }
            }
        }

        setContentView(webView)
        webView.loadUrl("file:///android_asset/index.html")

        onBackPressedDispatcher.addCallback(this, object : OnBackPressedCallback(true) {
            override fun handleOnBackPressed() {
                webView.evaluateJavascript("(function(){return window.closeMobileDrawers ? window.closeMobileDrawers() : false;})()") { res ->
                    if (res != "true") {
                        if (webView.canGoBack()) webView.goBack() else finish()
                    }
                }
            }
        })
    }

    private fun applySystemBarColors(statusHex: String, navHex: String) {
        try {
            window.statusBarColor = Color.parseColor(statusHex)
            window.navigationBarColor = Color.parseColor(navHex)
            val controller = WindowCompat.getInsetsController(window, window.decorView)
            controller.isAppearanceLightStatusBars = false
            controller.isAppearanceLightNavigationBars = false
        } catch (_: Exception) {}
    }

    inner class AndroidBridge {
        @JavascriptInterface
        fun setBarColors(statusHex: String, navHex: String) {
            runOnUiThread { applySystemBarColors(statusHex, navHex) }
        }

        @JavascriptInterface
        fun setAppIcon(useMaterialYou: Boolean) {
            runOnUiThread {
                try {
                    val pm = applicationContext.packageManager
                    val defaultComp = ComponentName(packageName, "$packageName.LauncherDefault")
                    val youComp = ComponentName(packageName, "$packageName.LauncherMaterialYou")
                    val enableComp = if (useMaterialYou) youComp else defaultComp
                    val disableComp = if (useMaterialYou) defaultComp else youComp

                    val state = pm.getComponentEnabledSetting(enableComp)
                    val alreadyActive = if (useMaterialYou) {
                        state == PackageManager.COMPONENT_ENABLED_STATE_ENABLED
                    } else {
                        state == PackageManager.COMPONENT_ENABLED_STATE_ENABLED ||
                            state == PackageManager.COMPONENT_ENABLED_STATE_DEFAULT
                    }

                    if (!alreadyActive) {
                        pm.setComponentEnabledSetting(
                            enableComp,
                            PackageManager.COMPONENT_ENABLED_STATE_ENABLED,
                            PackageManager.DONT_KILL_APP
                        )
                        pm.setComponentEnabledSetting(
                            disableComp,
                            PackageManager.COMPONENT_ENABLED_STATE_DISABLED,
                            PackageManager.DONT_KILL_APP
                        )
                    }
                } catch (_: Exception) {}
            }
        }

        @JavascriptInterface
        fun saveFile(content: String, fileName: String, mimeType: String) {
            pendingSaveContent = content
            val intent = Intent(Intent.ACTION_CREATE_DOCUMENT).apply {
                addCategory(Intent.CATEGORY_OPENABLE)
                type = mimeType
                putExtra(Intent.EXTRA_TITLE, fileName)
            }
            runOnUiThread { exportLauncher.launch(intent) }
        }

        @JavascriptInterface
        fun getMaterialYouColors(): String {
            if (Build.VERSION.SDK_INT < Build.VERSION_CODES.S) return "{}"
            fun hex(id: Int): String = String.format("#%06X", 0xFFFFFF and ContextCompat.getColor(this@MainActivity, id))
            return JSONObject().apply {
                put("bgDark", hex(android.R.color.system_neutral1_900))
                put("bgPanel", hex(android.R.color.system_neutral1_800))
                put("bgCard", hex(android.R.color.system_neutral2_800))
                put("border", hex(android.R.color.system_neutral2_700))
                put("borderFocus", hex(android.R.color.system_accent1_200))
                put("text", hex(android.R.color.system_neutral1_50))
                put("textMuted", hex(android.R.color.system_neutral2_200))
                put("primary", hex(android.R.color.system_accent1_700))
                put("primaryHover", hex(android.R.color.system_accent1_600))
                put("accent", hex(android.R.color.system_accent1_200))
            }.toString()
        }
    }
}
