package com.lumina.reader.data.repository

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.os.Build
import android.os.Environment
import androidx.core.content.ContextCompat
import java.io.File

object EpubAutoScanner {

    private val skippedDirNames = setOf(
        "android",
        "lost.dir",
        "dcim",
        "alarms",
        "notifications",
        "ringtones",
        "podcasts",
        "pictures",
        "movies",
        "music"
    )

    fun hasAllFilesPermission(context: Context): Boolean {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            Environment.isExternalStorageManager()
        } else {
            ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.READ_EXTERNAL_STORAGE
            ) == PackageManager.PERMISSION_GRANTED
        }
    }

    fun scanDeviceForEpubFiles(context: Context): List<File> {
        if (!hasAllFilesPermission(context)) return emptyList()

        val roots = linkedSetOf<File>()
        Environment.getExternalStorageDirectory()
            ?.takeIf { it.exists() && it.canRead() }
            ?.let { roots += it }

        // Cek juga volume penyimpanan eksternal / SD card jika ada
        context.getExternalFilesDirs(null).forEach { appDir ->
            val path = appDir?.absolutePath ?: return@forEach
            val idx = path.indexOf("/Android/")
            if (idx > 0) {
                val volRoot = File(path.substring(0, idx))
                if (volRoot.exists() && volRoot.canRead()) {
                    roots += volRoot
                }
            }
        }

        val found = mutableListOf<File>()
        val visited = HashSet<String>()

        fun walk(dir: File, depth: Int) {
            if (depth > 8) return
            val canonical = runCatching { dir.canonicalPath }.getOrDefault(dir.absolutePath)
            if (!visited.add(canonical)) return

            val children = dir.listFiles() ?: return
            for (child in children) {
                val name = child.name
                if (name.startsWith(".")) continue
                if (child.isDirectory) {
                    if (depth == 0 && name.lowercase() in skippedDirNames) continue
                    walk(child, depth + 1)
                } else if (child.isFile && name.endsWith(".epub", ignoreCase = true) && child.length() > 0L) {
                    found += child
                }
            }
        }

        roots.forEach { walk(it, depth = 0) }
        return found
    }
}
