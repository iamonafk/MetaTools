package com.example

import android.app.Application
import android.content.Context
import androidx.lifecycle.ViewModelProvider
import androidx.test.core.app.ApplicationProvider
import com.example.viewmodel.MetaToolsViewModel
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class ExampleRobolectricTest {

  @Test
  fun `read string from context`() {
    val context = ApplicationProvider.getApplicationContext<Context>()
    val appName = context.getString(R.string.app_name)
    assertEquals("MetaTools", appName)
  }

  @Test
  fun `instantiate MetaToolsViewModel via AndroidViewModelFactory`() {
    val app = ApplicationProvider.getApplicationContext<Application>()
    val vm = ViewModelProvider.AndroidViewModelFactory.getInstance(app)
      .create(MetaToolsViewModel::class.java)
    assertNotNull(vm)
  }

  @Test
  fun `launch MainActivity without crashing`() {
    val controller = Robolectric.buildActivity(MainActivity::class.java).setup()
    val activity = controller.get()
    assertNotNull(activity)
  }
}
