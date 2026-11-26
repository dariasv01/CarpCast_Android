package com.david.carpcast

import java.io.File
import org.robolectric.annotation.Implementation
import org.robolectric.annotation.Implements

/** FileProvider assumes Android '/' paths. Preserve its descendant-only check
 * using native separators when running the real provider under Windows tests. */
@Implements(className = "androidx.core.content.FileProvider\$SimplePathStrategy", isInAndroidSdk = false)
class WindowsFileProviderPathsShadow {
    @Implementation
    fun belongsToRoot(filePath: String, rootPath: String): Boolean {
        val file = File(filePath).canonicalFile.toPath()
        val root = File(rootPath).canonicalFile.toPath()
        return file != root && file.startsWith(root)
    }
}
