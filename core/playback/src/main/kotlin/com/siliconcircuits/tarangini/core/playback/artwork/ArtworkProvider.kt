/*
 * Copyright (C) Silicon Circuits and the Tarangini contributors. This file
 * is part of Tarangini, free software under the GNU General Public License,
 * version 3 only. See the LICENSE file. SPDX-License-Identifier: GPL-3.0-only
 */

package com.siliconcircuits.tarangini.core.playback.artwork

import android.content.ContentProvider
import android.content.ContentUris
import android.content.ContentValues
import android.content.pm.PackageManager
import android.database.Cursor
import android.graphics.Bitmap
import android.net.Uri
import android.os.Binder
import android.os.ParcelFileDescriptor
import android.os.Process
import android.provider.MediaStore
import android.util.Size
import androidx.annotation.VisibleForTesting
import com.siliconcircuits.tarangini.core.domain.storage.StorageAddress
import com.siliconcircuits.tarangini.core.playback.session.CertificateCallers
import com.siliconcircuits.tarangini.core.playback.session.KnownCallers
import dagger.hilt.EntryPoint
import dagger.hilt.InstallIn
import dagger.hilt.android.EntryPointAccessors
import dagger.hilt.components.SingletonComponent
import java.io.File
import java.io.FileNotFoundException

/**
 * Serves the cover pictures of songs and albums as small images, for the
 * car and for every screen. The car shows only pictures it can load from a `content://` address
 * of the app, and it has no access to the audio files of the phone.
 *
 * It does one thing: a read of `/song/<id>` or `/album/<id>` gives a JPEG of
 * [SIDE] pixels at most, and a read of `/storage/<source id>/<encoded path>`
 * gives the cover of a cloud song, at most 600 pixels, from [StorageCovers].
 * Every other path, every write and every other call is refused. A number
 * id is never used as a path, and the path of a cloud song only names a
 * file of the storage source, so no address can reach a file of the phone.
 * Only this app, Android Auto, the Google app and the
 * media panel of the system may read: a cover says what music a person has,
 * which is nothing for other apps.
 */
internal class ArtworkProvider : ContentProvider() {
    /** Who may read besides this app. A test puts its own in. */
    @VisibleForTesting
    var callers: KnownCallers? = null

    /** Reads the picture of a MediaStore address. A test puts its own in. */
    @VisibleForTesting
    var thumbnail: (Uri) -> Bitmap = { source ->
        requireNotNull(context).contentResolver.loadThumbnail(source, Size(SIDE, SIDE), null)
    }

    /** Finds the cover of a cloud song, waiting for the storage. A test puts its own in. */
    @VisibleForTesting
    var storageCover: (StorageAddress) -> File? = { address ->
        EntryPointAccessors.fromApplication(requireNotNull(context).applicationContext, Dependencies::class.java)
            .storageCovers()
            .coverBlocking(address)
    }

    /** What the provider takes from the app. The system makes a provider, so nothing can be handed to it. */
    @EntryPoint
    @InstallIn(SingletonComponent::class)
    interface Dependencies {
        fun storageCovers(): StorageCovers
    }

    override fun onCreate(): Boolean = true

    override fun getType(uri: Uri): String? = if (sourceOf(uri) != null || storageOf(uri) != null) JPEG else null

    override fun openFile(uri: Uri, mode: String): ParcelFileDescriptor {
        val cloud = storageOf(uri)
        if (cloud != null) return openStorageCover(cloud, mode)
        val source = sourceOf(uri)
        if (mode != "r" || source == null || !callerMayRead()) throw FileNotFoundException("No picture at this address")
        // A song with no picture, a file that is gone and a missing audio permission all end the same way.
        val picture = runCatching { thumbnail(source) }.getOrNull() ?: throw FileNotFoundException("No picture")
        return openPipeHelper(uri, JPEG, null, picture) { output, _, _, _, bitmap ->
            // The reader may close early. That ends the write and is no fault.
            runCatching {
                ParcelFileDescriptor.AutoCloseOutputStream(output).use { stream ->
                    bitmap?.compress(Bitmap.CompressFormat.JPEG, QUALITY, stream)
                }
            }
        }
    }

    private fun openStorageCover(address: StorageAddress, mode: String): ParcelFileDescriptor {
        if (mode != "r" || !callerMayRead()) throw FileNotFoundException("No picture at this address")
        // A cloud song with no picture, no network and a storage that fails all end the same way.
        val file = runCatching { storageCover(address) }.getOrNull() ?: throw FileNotFoundException("No picture")
        return ParcelFileDescriptor.open(file, ParcelFileDescriptor.MODE_READ_ONLY)
    }

    /** The MediaStore address the picture is read from, or null for an address this provider does not serve. */
    private fun sourceOf(uri: Uri): Uri? {
        val parts = uri.pathSegments
        val id = parts.getOrNull(1)?.takeIf { parts.size == 2 && it.length <= MOST_DIGITS && it.all(Char::isDigit) }
        val base = when (parts.firstOrNull()) {
            ArtworkAddress.SONG -> MediaStore.Audio.Media.EXTERNAL_CONTENT_URI
            ArtworkAddress.ALBUM -> MediaStore.Audio.Albums.EXTERNAL_CONTENT_URI
            else -> null
        }
        return if (id == null || base == null) null else ContentUris.withAppendedId(base, id.toLong())
    }

    private fun callerMayRead(): Boolean {
        val uid = Binder.getCallingUid()
        // The system refuses to name the package when the caller lies about it.
        val name = runCatching { callingPackage }.getOrNull()
        val app = requireNotNull(context)
        val known = callers ?: CertificateCallers(app.packageManager)
        // The media panel and the lock screen of the phone hold this permission. Only apps that are
        // part of the system can hold it.
        val ofTheSystem = app.checkCallingPermission(MEDIA_CONTROL) == PackageManager.PERMISSION_GRANTED
        return uid == Process.myUid() || ofTheSystem || (name != null && known.isKnown(name, uid))
    }

    // Nothing but a read of a picture is offered.
    override fun query(
        uri: Uri,
        columns: Array<out String>?,
        where: String?,
        args: Array<out String>?,
        order: String?,
    ): Cursor? = null

    override fun insert(uri: Uri, values: ContentValues?): Uri? = null

    override fun update(uri: Uri, values: ContentValues?, where: String?, args: Array<out String>?): Int = 0

    override fun delete(uri: Uri, where: String?, args: Array<out String>?): Int = 0

    private companion object {
        /** The longest side of a served picture, in pixels. A car list shows covers smaller than this. */
        const val SIDE = 320
        const val QUALITY = 85
        const val JPEG = "image/jpeg"
        const val MOST_DIGITS = 18
        const val MEDIA_CONTROL = "android.permission.MEDIA_CONTENT_CONTROL"
    }
}

/** The cloud song of an address `/storage/<source id>/<encoded path>`, or null for any other address. */
private fun storageOf(uri: Uri): StorageAddress? {
    val parts = uri.pathSegments
    val sourceId = parts.getOrNull(1)
    val path = parts.getOrNull(2)
    val fits = parts.size == STORAGE_PARTS && parts[0] == ArtworkAddress.STORAGE &&
        sourceId != null && StorageAddress.isSourceId(sourceId) &&
        path != null && path.isNotEmpty() && path.length <= StorageAddress.MAX_PATH && path.none(Char::isISOControl)
    return if (fits) StorageAddress(requireNotNull(sourceId), requireNotNull(path)) else null
}

/** The parts of a cloud cover address: the kind, the source id and the path. */
private const val STORAGE_PARTS = 3
