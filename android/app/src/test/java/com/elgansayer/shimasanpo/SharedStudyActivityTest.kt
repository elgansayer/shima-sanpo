package com.elgansayer.shimasanpo

import android.app.Activity
import android.content.Intent
import android.content.pm.PackageManager
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class SharedStudyActivityTest {
    @Test fun onlyPlainTextShareResolvesToStudy() {
        val context = RuntimeEnvironment.getApplication()
        val pm = context.packageManager
        val share = Intent(Intent.ACTION_SEND).setPackage(context.packageName)
        val study = pm.resolveActivity(share.setType("text/plain"), PackageManager.MATCH_DEFAULT_ONLY)

        assertEquals(SharedStudyActivity::class.java.name, study?.activityInfo?.name)
        assertTrue(study?.activityInfo?.exported == true)
        assertNull(pm.resolveActivity(share.setType("image/png"), PackageManager.MATCH_DEFAULT_ONLY))
        assertNull(pm.resolveActivity(share.setType("text/html"), PackageManager.MATCH_DEFAULT_ONLY))
    }

    @Test fun backFromUnsupportedShareFinishesWithoutReturningText() {
        val share = Intent(Intent.ACTION_SEND)
            .setType("text/plain")
            .putExtra(Intent.EXTRA_TEXT, "https://example.com/article")
        Robolectric.buildActivity(SharedStudyActivity::class.java, share).setup().use { controller ->
            val activity = controller.get()
            assertFalse(activity.isFinishing)

            activity.onBackPressedDispatcher.onBackPressed()

            assertTrue(activity.isFinishing)
            assertEquals(Activity.RESULT_CANCELED, shadowOf(activity).resultCode)
            assertNull(shadowOf(activity).resultIntent)
        }
    }
}
