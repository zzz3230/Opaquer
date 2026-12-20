package com.opaquer_app.opaquer

import com.opaquer_app.opaquerlib.archive.Archive
import kotlinx.coroutines.sync.Mutex

object ArchiveSession {
    internal val operations = Mutex()
    @Volatile var archive: Archive? = null
}
