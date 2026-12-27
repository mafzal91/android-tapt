package com.linute.linute.AnonChat

import android.content.ComponentName
import android.content.pm.ActivityInfo
import android.os.Bundle
import androidx.fragment.app.Fragment
import androidx.test.core.app.ApplicationProvider
import com.linute.linute.R
import com.linute.linute.UtilsAndHelpers.BaseTaptActivity
import org.junit.rules.ExternalResource
import org.robolectric.Shadows.shadowOf

/** Holds one fragment, as MainActivity does, without everything else MainActivity starts. */
class InboxHost : BaseTaptActivity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        setTheme(R.style.AppTheme)
        super.onCreate(savedInstanceState)
    }

    override fun addFragmentToContainer(fragment: Fragment) = addFragmentToContainer(fragment, "")

    override fun addFragmentToContainer(fragment: Fragment, tag: String?) {
        supportFragmentManager.beginTransaction().replace(android.R.id.content, fragment, tag).addToBackStack(null).commit()
    }

    override fun replaceContainerWithFragment(fragment: Fragment) = addFragmentToContainer(fragment)

    override fun addFragmentOnTop(fragment: Fragment, tag: String?) = addFragmentToContainer(fragment, tag)

    override fun setSocketErrorResponse(error: SocketErrorResponse?) = Unit

    /** Makes the activity known, since it isn't in the manifest. */
    class Known : ExternalResource() {
        override fun before() {
            val app = ApplicationProvider.getApplicationContext<android.app.Application>()
            shadowOf(app.packageManager).addOrUpdateActivity(
                ActivityInfo().apply {
                    packageName = app.packageName
                    name = ComponentName(app, InboxHost::class.java).className
                },
            )
        }
    }
}
