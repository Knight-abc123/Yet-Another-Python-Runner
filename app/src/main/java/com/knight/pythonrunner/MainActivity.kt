package com.knight.pythonrunner

import android.annotation.SuppressLint
import android.content.ComponentName
import android.content.pm.PackageManager
import android.graphics.Color
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.webkit.*
import androidx.activity.OnBackPressedCallback
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AppCompatActivity
import androidx.core.view.WindowCompat
import org.json.JSONObject

class MainActivity : AppCompatActivity() {

    private lateinit var webView: WebView
    private var filePathCallback: ValueCallback<Array<Uri>>? = null

    private val filePickerLauncher = registerForActivityResult(
        ActivityResultContracts.GetMultipleContents()
    ) { uris ->
        filePathCallback?.onReceiveValue(uris.toTypedArray())
        filePathCallback = null
    }

    inner class AndroidBridge {
        @JavascriptInterface
        fun getMaterialYouColors(): String {
            val json = JSONObject()
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                try {
                    val accentColor = resources.getColor(android.R.color.system_accent1_200, theme)
                    val primaryColor = resources.getColor(android.R.color.system_accent1_700, theme)
                    val bgColor = resources.getColor(android.R.color.system_neutral1_900, theme)

                    json.put("accent", String.format("#%06X", 0xFFFFFF and accentColor))
                    json.put("primary", String.format("#%06X", 0xFFFFFF and primaryColor))
                    json.put("background", String.format("#%06X", 0xFFFFFF and bgColor))
                    return json.toString()
                } catch (e: Exception) {}
            }
            json.put("accent", "#7dd3fc")
            json.put("primary", "#0369a1")
            json.put("background", "#0c0c0e")
            return json.toString()
        }

        @JavascriptInterface
        fun syncSystemBars(hexColor: String) {
            runOnUiThread {
                try {
                    val color = Color.parseColor(hexColor)
                    window.statusBarColor = color
                    window.navigationBarColor = color
                    val insets = WindowCompat.getInsetsController(window, window.decorView)
                    insets.isAppearanceLightStatusBars = false
                    insets.isAppearanceLightNavigationBars = false
                } catch (e: Exception) {}
            }
        }

        @JavascriptInterface
        fun setMaterialYouIcon(enable: Boolean) {
            runOnUiThread {
                try {
                    val pm = packageManager
                    val defName = ComponentName(packageName, "$packageName.MainActivityDefault")
                    val youName = ComponentName(packageName, "$packageName.MainActivityYou")
                    pm.setComponentEnabledSetting(
                        if (enable) youName else defName,
                        PackageManager.COMPONENT_ENABLED_STATE_ENABLED,
                        PackageManager.DONT_KILL_APP
                    )
                    pm.setComponentEnabledSetting(
                        if (enable) defName else youName,
                        PackageManager.COMPONENT_ENABLED_STATE_DISABLED,
                        PackageManager.DONT_KILL_APP
                    )
                } catch (e: Exception) {}
            }
        }
    }

    @SuppressLint("SetJavaScriptEnabled")
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        window.statusBarColor = Color.parseColor("#0c0c0e")
        window.navigationBarColor = Color.parseColor("#0c0c0e")

        webView = WebView(this)
        setContentView(webView)

        webView.settings.apply {
            javaScriptEnabled = true
            domStorageEnabled = true
            allowFileAccess = true
            useWideViewPort = true
            databaseEnabled = true
        }

        webView.addJavascriptInterface(AndroidBridge(), "AndroidBridge")

        webView.webChromeClient = object : WebChromeClient() {
            override fun onShowFileChooser(
                webView: WebView?,
                filePathCallback: ValueCallback<Array<Uri>>?,
                fileChooserParams: FileChooserParams?
            ): Boolean {
                this@MainActivity.filePathCallback?.onReceiveValue(null)
                this@MainActivity.filePathCallback = filePathCallback
                filePickerLauncher.launch("*/*")
                return true
            }
        }

        webView.webViewClient = object : WebViewClient() {
            override fun onPageFinished(view: WebView?, url: String?) {
                super.onPageFinished(view, url)
                view?.evaluateJavascript("if (typeof initAppEnvironment === 'function') initAppEnvironment();", null)
            }
        }

        webView.loadUrl("file:///android_asset/index.html")

        onBackPressedDispatcher.addCallback(this, object : OnBackPressedCallback(true) {
            override fun handleOnBackPressed() {
                if (webView.canGoBack()) {
                    webView.goBack()
                } else {
                    finish()
                }
            }
        })
    }
}
