package io.github.dotaziz.netblockr

import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri

object Browsers {
    // A browser opens links to any host over both http and https. Requiring both
    // skips apps with a catch-all https filter, such as AppAuth sign-in redirects.
    private val schemes = listOf("http", "https")

    private fun webIntent(scheme: String) =
        Intent(Intent.ACTION_VIEW, Uri.parse("$scheme://netblockr-probe.invalid/"))
            .addCategory(Intent.CATEGORY_BROWSABLE)

    private fun browserIntent() = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_APP_BROWSER)

    @Suppress("DEPRECATION")
    private fun PackageManager.packagesFor(intent: Intent): Set<String> =
        queryIntentActivities(intent, PackageManager.MATCH_ALL).map { it.activityInfo.packageName }.toSet()

    private fun PackageManager.webBrowsers(pkg: String? = null): Set<String> =
        schemes.map { packagesFor(webIntent(it).setPackage(pkg)) }.reduce { a, b -> a intersect b }

    fun isBrowser(pm: PackageManager, pkg: String): Boolean =
        pkg != BuildConfig.APPLICATION_ID &&
            (pm.webBrowsers(pkg).isNotEmpty() || pm.packagesFor(browserIntent().setPackage(pkg)).isNotEmpty())

    fun installed(pm: PackageManager): Set<String> =
        (pm.webBrowsers() + pm.packagesFor(browserIntent())) - BuildConfig.APPLICATION_ID
}
