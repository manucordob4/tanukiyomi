package mihon.baselineprofile

import androidx.benchmark.macro.junit4.BaselineProfileRule
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.filters.LargeTest
import androidx.test.uiautomator.By
import androidx.test.uiautomator.BySelector
import androidx.test.uiautomator.UiDevice
import androidx.test.uiautomator.Until
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
@LargeTest
class BaselineProfileGenerator {

    @get:Rule
    val rule = BaselineProfileRule()

    @Test
    fun generate() {
        rule.collect(TARGET_PACKAGE_NAME) {
            pressHome()
            startActivityAndWait()

            // TNK -->
            // Opens on Today, the first tab
            device.clickTab("Library")
            device.clickTab("Updates")

            device.clickTab("Browse")
            device.waitAndClick(By.text("Extensions"))
            device.waitForIdle()

            device.clickTab("Files")
            device.clickTab("More")
            device.clickTab("Today")
            // TNK <--
        }
    }
}

private fun UiDevice.waitAndClick(by: BySelector) {
    wait(Until.findObject(by), 60_000).click()
}

// TNK -->
/** A screen title can repeat a tab's label, so only the clickable tab matches; icon-only tabs carry it as description. */
private fun UiDevice.clickTab(label: String) {
    val tab = wait(Until.findObject(By.clickable(true).text(label)), 10_000)
        ?: wait(Until.findObject(By.clickable(true).desc(label)), 60_000)
    tab.click()
    waitForIdle()
}
// TNK <--
