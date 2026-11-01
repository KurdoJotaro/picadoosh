package io.github.kurdojotaro.picadoosh.core.storage

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import io.github.kurdojotaro.picadoosh.core.contracts.MediaPermissionSnapshot

class AndroidMediaPermissionReader(context: Context) {
    private val applicationContext = context.applicationContext

    fun readCurrent(): MediaPermissionSnapshot = MediaPermissionSnapshot(
        fullImageAccess = isGranted(Manifest.permission.READ_MEDIA_IMAGES),
        fullVideoAccess = isGranted(Manifest.permission.READ_MEDIA_VIDEO),
        selectedVisualAccess = isGranted(Manifest.permission.READ_MEDIA_VISUAL_USER_SELECTED),
    )

    private fun isGranted(permission: String): Boolean =
        applicationContext.checkSelfPermission(permission) == PackageManager.PERMISSION_GRANTED
}
