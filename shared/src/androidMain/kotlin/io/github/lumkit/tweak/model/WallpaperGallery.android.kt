package io.github.lumkit.tweak.model

import android.Manifest
import android.app.Activity
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.Composable
import androidx.compose.runtime.rememberCoroutineScope
import androidx.core.content.ContextCompat
import io.github.lumkit.tweak.application
import io.github.lumkit.tweak.common.shell.ReusableShells
import kotlinx.coroutines.launch

internal actual fun hasFullGalleryAccess(): Boolean {
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
        if (granted(Manifest.permission.READ_MEDIA_IMAGES)) return true
    } else if (granted(Manifest.permission.READ_EXTERNAL_STORAGE)) {
        return true
    }
    return Build.VERSION.SDK_INT >= Build.VERSION_CODES.R && Environment.isExternalStorageManager()
}

internal actual suspend fun grantGalleryAccessPrivileged(): Boolean {
    val pkg = application.packageName
    val commands = buildList {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            add("pm grant $pkg ${Manifest.permission.READ_MEDIA_IMAGES}")
            add("appops set $pkg READ_MEDIA_IMAGES allow")
        } else {
            add("pm grant $pkg ${Manifest.permission.READ_EXTERNAL_STORAGE}")
        }
        add("appops set $pkg MANAGE_EXTERNAL_STORAGE allow")
        add("appops set $pkg READ_EXTERNAL_STORAGE allow")
        add("appops set $pkg WRITE_EXTERNAL_STORAGE allow")
    }
    runCatching { ReusableShells.execSync(commands) }
    return hasFullGalleryAccess()
}

@Composable
internal actual fun rememberOpenGallery(onPicked: (String) -> Unit): () -> Unit {
    val scope = rememberCoroutineScope()
    val pickLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.StartActivityForResult(),
    ) { result ->
        if (result.resultCode != Activity.RESULT_OK) return@rememberLauncherForActivityResult
        val uri = result.data?.data ?: return@rememberLauncherForActivityResult
        onPicked(uri.toString())
    }
    val permissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission(),
    ) {
        scope.launch {
            if (!hasFullGalleryAccess()) {
                grantGalleryAccessPrivileged()
            }
            pickLauncher.launch(galleryPickIntent())
        }
    }
    return {
        if (hasFullGalleryAccess()) {
            pickLauncher.launch(galleryPickIntent())
        } else {
            permissionLauncher.launch(galleryReadPermission())
        }
    }
}

private fun galleryReadPermission(): String {
    return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
        Manifest.permission.READ_MEDIA_IMAGES
    } else {
        Manifest.permission.READ_EXTERNAL_STORAGE
    }
}

private fun galleryPickIntent(): Intent {
    return Intent(Intent.ACTION_PICK, MediaStore.Images.Media.EXTERNAL_CONTENT_URI).apply {
        type = "image/*"
    }
}

private fun granted(permission: String): Boolean {
    return ContextCompat.checkSelfPermission(application, permission) == PackageManager.PERMISSION_GRANTED
}
