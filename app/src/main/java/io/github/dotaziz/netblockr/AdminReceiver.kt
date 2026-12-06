package io.github.dotaziz.netblockr

import android.app.admin.DeviceAdminReceiver

// Being an active device admin is what makes Android refuse to uninstall the app.
class AdminReceiver : DeviceAdminReceiver()
