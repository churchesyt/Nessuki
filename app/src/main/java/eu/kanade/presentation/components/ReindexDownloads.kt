package eu.kanade.presentation.components

import android.content.Context
import eu.kanade.tachiyomi.data.download.DownloadCache
import eu.kanade.tachiyomi.util.system.toast
import tachiyomi.i18n.MR
import uy.kohesive.injekt.Injekt
import uy.kohesive.injekt.api.get

// ANZ -->
internal fun Context.reindexDownloads() {
    Injekt.get<DownloadCache>().invalidateCache()
    toast(MR.strings.download_cache_invalidated)
}
// ANZ <--
