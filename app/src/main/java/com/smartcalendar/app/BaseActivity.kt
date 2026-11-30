
package com.smartcalendar.app

import android.os.Bundle
import androidx.appcompat.app.AppCompatActivity
import com.smartcalendar.app.utils.ThemeColorManager

abstract class BaseActivity : AppCompatActivity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        // Apply selected theme before Activity creates its views.
        setTheme(ThemeColorManager.getThemeRes(this))

        super.onCreate(savedInstanceState)
    }
}
