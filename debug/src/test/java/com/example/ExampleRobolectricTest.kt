package com.example

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import com.example.domain.AppLanguage
import com.example.ui.i18n.LocalizedContextHelper
import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class ExampleRobolectricTest {

  @Test
  fun `read localized app name from context resources`() {
    val context = ApplicationProvider.getApplicationContext<Context>()
    val zhCnContext = LocalizedContextHelper.createLocalizedContext(context, AppLanguage.ZH_CN)
    val enContext = LocalizedContextHelper.createLocalizedContext(context, AppLanguage.EN)
    assertEquals("随手记", zhCnContext.getString(R.string.app_name))
    assertEquals("SnapLedger", enContext.getString(R.string.app_name))
  }
}
