package hr.bertlab.fluteassistant.ui.tuner

import android.Manifest
import android.app.Application
import androidx.activity.ComponentActivity
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import androidx.core.content.ContextCompat
import android.content.pm.PackageManager

@RunWith(AndroidJUnit4::class)
class DebugMicrophoneTest {
    @get:Rule
    val compose = createAndroidComposeRule<ComponentActivity>()

    @Test
    fun checkPermissionReset1() {
        org.robolectric.Shadows.shadowOf(ApplicationProvider.getApplicationContext<Application>()).grantPermissions(Manifest.permission.RECORD_AUDIO)
        println("TEST 1: " + (ContextCompat.checkSelfPermission(ApplicationProvider.getApplicationContext(), Manifest.permission.RECORD_AUDIO) == PackageManager.PERMISSION_GRANTED))
    }

    @Test
    fun checkPermissionReset2() {
        println("TEST 2: " + (ContextCompat.checkSelfPermission(ApplicationProvider.getApplicationContext(), Manifest.permission.RECORD_AUDIO) == PackageManager.PERMISSION_GRANTED))
    }
}
