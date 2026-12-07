package za.co.stratatrace.mobile.notifications

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class NotificationPermissionPolicyTest {
    @Test
    fun requestsPermissionOnAndroid13WhenMissing() {
        assertTrue(
            NotificationPermissionPolicy.shouldRequest(
                sdkInt = 33,
                permissionGranted = false
            )
        )
    }

    @Test
    fun doesNotRequestWhenAlreadyGranted() {
        assertFalse(
            NotificationPermissionPolicy.shouldRequest(
                sdkInt = 36,
                permissionGranted = true
            )
        )
    }

    @Test
    fun doesNotRequestBeforeAndroid13() {
        assertFalse(
            NotificationPermissionPolicy.shouldRequest(
                sdkInt = 32,
                permissionGranted = false
            )
        )
    }
}
