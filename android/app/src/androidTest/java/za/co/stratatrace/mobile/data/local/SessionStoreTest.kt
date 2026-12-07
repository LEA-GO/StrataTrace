package za.co.stratatrace.mobile.data.local

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith

// SessionStore keeps the login token in SharedPreferences, so these tests
// need a device or emulator and can't run as normal unit tests.
@RunWith(AndroidJUnit4::class)
class SessionStoreTest {

    private lateinit var context: Context
    private var originalToken: String? = null

    @Before
    fun captureExistingSession() {
        context = ApplicationProvider.getApplicationContext<Context>()
        // Remember the token that was already saved so it can be put back after.
        originalToken = SessionStore(context).currentToken()
    }

    @After
    fun restoreExistingSession() {
        // These tests write to the real prefs file. Put the old token back,
        // otherwise running them logs the device out.
        val store = SessionStore(context)
        val original = originalToken
        if (original == null) {
            store.clear()
        } else {
            store.saveToken(original)
        }
    }

    @Test
    fun savedToken_isVisibleToANewStore() {
        SessionStore(context).saveToken(TEST_TOKEN)

        // A new store is basically what the app creates when it's reopened.
        val reopenedStore = SessionStore(context)

        assertEquals(TEST_TOKEN, reopenedStore.currentToken())
        assertEquals(TEST_TOKEN, reopenedStore.token.value)
    }

    @Test
    fun clear_removesTokenForLaterStores() {
        val store = SessionStore(context)
        store.saveToken(TEST_TOKEN)

        store.clear()

        // After clear(), neither this store nor a fresh one should have a token.
        assertNull(store.currentToken())
        assertNull(SessionStore(context).currentToken())
    }

    @Test
    fun tokenFlow_followsSaveAndClear() {
        val store = SessionStore(context)

        // The UI watches this flow, so it has to update straight away.
        store.saveToken(TEST_TOKEN)
        assertEquals(TEST_TOKEN, store.token.value)

        store.clear()
        assertNull(store.token.value)
    }

    private companion object {
        const val TEST_TOKEN = "instrumented-test-token"
    }
}
