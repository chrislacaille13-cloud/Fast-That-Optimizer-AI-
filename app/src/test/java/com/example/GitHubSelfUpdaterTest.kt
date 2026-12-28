package com.example

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import com.example.core.update.GitHubSelfUpdater
import com.example.core.update.HealthStatus
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class GitHubSelfUpdaterTest {

  @Test
  fun `app health self check returns valid report structure`() = runBlocking {
    val context = ApplicationProvider.getApplicationContext<Context>()
    val updater = GitHubSelfUpdater(context)
    val report = updater.runSelfCheck()

    assertNotNull(report)
    assertNotNull(report.overallStatus)
    assertNotNull(report.checks)
    assertEquals(true, report.checks.isNotEmpty())
  }
}
