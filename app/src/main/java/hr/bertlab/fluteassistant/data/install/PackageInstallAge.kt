// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 Bertlab d.o.o. Additional terms: see NOTICE.

package hr.bertlab.fluteassistant.data.install

import android.content.Context
import android.content.pm.PackageManager
import dagger.hilt.android.qualifiers.ApplicationContext
import hr.bertlab.fluteassistant.domain.flute.InstallAge
import javax.inject.Inject

/** Android's own dates of the package: installed and last updated at one time means never updated. */
class PackageInstallAge @Inject constructor(@param:ApplicationContext private val context: Context) : InstallAge {
    override fun neverUpdated(): Boolean = try {
        context.packageManager.getPackageInfo(context.packageName, 0).let { it.firstInstallTime == it.lastUpdateTime }
    } catch (_: PackageManager.NameNotFoundException) {
        false // never for the app's own package; no tune is the safe answer
    }
}
