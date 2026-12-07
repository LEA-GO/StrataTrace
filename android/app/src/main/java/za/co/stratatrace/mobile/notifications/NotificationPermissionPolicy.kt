package za.co.stratatrace.mobile.notifications

object NotificationPermissionPolicy {
    fun shouldRequest(
        sdkInt: Int,
        permissionGranted: Boolean
    ): Boolean = sdkInt >= 33 && !permissionGranted
}
