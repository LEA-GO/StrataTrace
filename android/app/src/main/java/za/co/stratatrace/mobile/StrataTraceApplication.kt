package za.co.stratatrace.mobile

import android.app.Application
import android.util.Log
import za.co.stratatrace.mobile.core.di.AppContainer
import za.co.stratatrace.mobile.notifications.FirebaseBootstrap

class StrataTraceApplication : Application() {
    lateinit var container: AppContainer
        private set

    override fun onCreate() {
        super.onCreate()
        Log.i(TAG, "Application process started")
        FirebaseBootstrap.initialize(this)
        container = AppContainer(this)
        Log.i(TAG, "Application dependencies initialized")
    }

    private companion object {
        const val TAG = "StrataTraceLifecycle"
    }
}
