package za.co.stratatrace.mobile.notifications

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class FirebaseRuntimeConfigTest {
    @Test
    fun completeConfigurationIsAccepted() {
        assertTrue(
            FirebaseRuntimeConfig(
                applicationId = "1:123:android:abc",
                apiKey = "api-key",
                projectId = "stratatrace",
                senderId = "123"
            ).isComplete()
        )
    }

    @Test
    fun missingConfigurationIsRejected() {
        assertFalse(
            FirebaseRuntimeConfig(
                applicationId = "",
                apiKey = "api-key",
                projectId = "stratatrace",
                senderId = "123"
            ).isComplete()
        )
    }
}
