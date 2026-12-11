package com.obdinspector.app

import android.os.Bundle
import android.view.WindowManager
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import com.obdinspector.app.i18n.AppLanguage
import com.obdinspector.app.ui.App
import com.obdinspector.app.ui.AppTheme

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        AppLanguage.load(this)
        // Pantalla siempre encendida mientras la app está delante (uso como panel del coche)
        window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        setContent { AppTheme { App() } }
    }
}
