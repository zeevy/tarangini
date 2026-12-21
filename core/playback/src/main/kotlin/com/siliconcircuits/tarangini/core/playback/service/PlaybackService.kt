/*
 * Copyright (C) Silicon Circuits and the Tarangini contributors. This file
 * is part of Tarangini, free software under the GNU General Public License,
 * version 3 only. See the LICENSE file. SPDX-License-Identifier: GPL-3.0-only
 */

package com.siliconcircuits.tarangini.core.playback.service

import android.app.PendingIntent
import android.content.Context
import android.os.Process
import androidx.annotation.OptIn
import androidx.media3.common.Player
import androidx.media3.common.util.UnstableApi
import androidx.media3.session.MediaLibraryService
import androidx.media3.session.MediaSession
import androidx.media3.session.SessionError
import com.siliconcircuits.tarangini.core.domain.audio.CarLoudnessSettings
import com.siliconcircuits.tarangini.core.domain.audio.FadeSettings
import com.siliconcircuits.tarangini.core.domain.diagnostics.UsageLog
import com.siliconcircuits.tarangini.core.domain.download.SongDownloads
import com.siliconcircuits.tarangini.core.domain.hook.CrashReporter
import com.siliconcircuits.tarangini.core.domain.hook.CrossfadeLength
import com.siliconcircuits.tarangini.core.domain.hook.EqualizerBands
import com.siliconcircuits.tarangini.core.domain.library.AudioAccess
import com.siliconcircuits.tarangini.core.domain.library.LibraryLetters
import com.siliconcircuits.tarangini.core.domain.library.SongAddresses
import com.siliconcircuits.tarangini.core.domain.library.SongLookup
import com.siliconcircuits.tarangini.core.domain.model.Page
import com.siliconcircuits.tarangini.core.domain.model.PlaybackError
import com.siliconcircuits.tarangini.core.domain.model.SongSort
import com.siliconcircuits.tarangini.core.domain.playback.NowPlayingCards
import com.siliconcircuits.tarangini.core.domain.playback.PlayCountSettings
import com.siliconcircuits.tarangini.core.domain.playback.ResumeStore
import com.siliconcircuits.tarangini.core.domain.repository.EqualizerRepository
import com.siliconcircuits.tarangini.core.domain.repository.FavouriteRepository
import com.siliconcircuits.tarangini.core.domain.repository.GenreRepository
import com.siliconcircuits.tarangini.core.domain.repository.LibraryRepository
import com.siliconcircuits.tarangini.core.domain.repository.PlayHistory
import com.siliconcircuits.tarangini.core.domain.repository.PlaylistRepository
import com.siliconcircuits.tarangini.core.domain.repository.SearchRepository
import com.siliconcircuits.tarangini.core.domain.station.StationStreams
import com.siliconcircuits.tarangini.core.domain.stats.DataCounter
import com.siliconcircuits.tarangini.core.domain.storage.StorageSources
import com.siliconcircuits.tarangini.core.playback.R
import com.siliconcircuits.tarangini.core.playback.audio.genrePresetsApply
import com.siliconcircuits.tarangini.core.playback.browse.AccessReturn
import com.siliconcircuits.tarangini.core.playback.browse.BrowseItems
import com.siliconcircuits.tarangini.core.playback.browse.BrowseTree
import com.siliconcircuits.tarangini.core.playback.browse.CarSearch
import com.siliconcircuits.tarangini.core.playback.browse.LibraryChangeNotices
import com.siliconcircuits.tarangini.core.playback.browse.PersonalLists
import com.siliconcircuits.tarangini.core.playback.browse.browseLabels
import com.siliconcircuits.tarangini.core.playback.card.NowPlayingFeed
import com.siliconcircuits.tarangini.core.playback.di.PlaybackCoroutineScope
import com.siliconcircuits.tarangini.core.playback.di.StreamIoDispatcher
import com.siliconcircuits.tarangini.core.playback.diagnostics.logged
import com.siliconcircuits.tarangini.core.playback.download.DownloadCache
import com.siliconcircuits.tarangini.core.playback.download.doneIn
import com.siliconcircuits.tarangini.core.playback.kept.DefaultKeptSongs
import com.siliconcircuits.tarangini.core.playback.kept.KeptReading
import com.siliconcircuits.tarangini.core.playback.mapper.LibraryTexts
import com.siliconcircuits.tarangini.core.playback.mapper.genreKeys
import com.siliconcircuits.tarangini.core.playback.player.CrossfadePlan
import com.siliconcircuits.tarangini.core.playback.player.FadingPlayer
import com.siliconcircuits.tarangini.core.playback.player.LastSound
import com.siliconcircuits.tarangini.core.playback.player.ReportPlayerErrors
import com.siliconcircuits.tarangini.core.playback.player.ResetSpeed
import com.siliconcircuits.tarangini.core.playback.player.createPlayer
import com.siliconcircuits.tarangini.core.playback.queue.QueueCommands
import com.siliconcircuits.tarangini.core.playback.queue.QueueWindow
import com.siliconcircuits.tarangini.core.playback.queue.QueueWindowLink
import com.siliconcircuits.tarangini.core.playback.queue.SharedQueue
import com.siliconcircuits.tarangini.core.playback.resume.PlaybackResume
import com.siliconcircuits.tarangini.core.playback.session.ANDROID_AUTO_PACKAGE
import com.siliconcircuits.tarangini.core.playback.session.CallerAccess
import com.siliconcircuits.tarangini.core.playback.session.CallerPolicy
import com.siliconcircuits.tarangini.core.playback.session.CarLibrary
import com.siliconcircuits.tarangini.core.playback.session.CarPlay
import com.siliconcircuits.tarangini.core.playback.session.CarProblems
import com.siliconcircuits.tarangini.core.playback.session.CarWithController
import com.siliconcircuits.tarangini.core.playback.session.CertificateCallers
import com.siliconcircuits.tarangini.core.playback.session.LikeGesture
import com.siliconcircuits.tarangini.core.playback.session.LikeGesturePlayer
import com.siliconcircuits.tarangini.core.playback.session.NothingToPlay
import com.siliconcircuits.tarangini.core.playback.session.NothingToPlayText
import com.siliconcircuits.tarangini.core.playback.session.PlaybackSessionCallback
import com.siliconcircuits.tarangini.core.playback.session.ReadableErrorPlayer
import com.siliconcircuits.tarangini.core.playback.session.addNothingToPlayText
import com.siliconcircuits.tarangini.core.playback.session.androidAutoOn
import com.siliconcircuits.tarangini.core.playback.session.favouriteButton
import com.siliconcircuits.tarangini.core.playback.session.showButtons
import com.siliconcircuits.tarangini.core.playback.sleep.DefaultSleepTimer
import com.siliconcircuits.tarangini.core.playback.storage.storageDataSourceFactory
import dagger.hilt.EntryPoint
import dagger.hilt.InstallIn
import dagger.hilt.android.EntryPointAccessors
import dagger.hilt.components.SingletonComponent
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import okhttp3.OkHttpClient

/**
 * The one playback service of the app. It owns the one player and the one
 * media session. The phone UI, the notification, the lock screen, Bluetooth
 * and the car all reach playback through this session.
 */
internal class PlaybackService : MediaLibraryService() {
    private var session: MediaLibrarySession? = null
    private var resume: PlaybackResume? = null
    private var buttons: Job? = null
    private var notices: LibraryChangeNotices? = null
    private var scope: CoroutineScope? = null
    private var sleep: DefaultSleepTimer? = null
    private var feed: NowPlayingFeed? = null
    private var soundSettings: Job? = null
    private var crossfade: CrossfadePlan? = null
    private var queue: SharedQueue? = null
    private var nothingToPlay: NothingToPlayText<MediaSession.ControllerInfo>? = null

    /** Who may connect to the session, and how far. Made once the service has its package manager. */
    private val callers by lazy { CallerPolicy(packageName, Process.myUid(), CertificateCallers(packageManager)) }

    // The Like gesture counts only while an Android Auto controller is on the session and the car is projecting.
    private val carForGesture = CarWithController { androidAutoOn(session, callers) }

    /** The usage log, which keeps events only in the debug build. */
    interface DiagnosticsDependencies {
        fun usageLog(): UsageLog
    }

    /** What the service needs for the lists the car shows. */
    interface CarDependencies {
        fun libraryLetters(): LibraryLetters

        fun searchRepository(): SearchRepository

        fun audioAccess(): AudioAccess

        fun favouriteRepository(): FavouriteRepository

        fun playHistory(): PlayHistory

        fun playlistRepository(): PlaylistRepository

        fun genreRepository(): GenreRepository

        fun songAddresses(): SongAddresses
    }

    /** What the service needs for the sound. */
    interface SoundDependencies {
        fun equalizerRepository(): EqualizerRepository

        fun equalizerBands(): EqualizerBands

        fun crossfadeLength(): CrossfadeLength

        fun fadeSettings(): FadeSettings

        fun carLoudnessSettings(): CarLoudnessSettings

        fun playCountSettings(): PlayCountSettings
    }

    /** What the service needs to play the files of the storage sources, such as a cloud storage. */
    interface StorageDependencies {
        fun storageSources(): StorageSources

        fun downloadCache(): DownloadCache

        fun songDownloads(): SongDownloads

        fun keptReading(): KeptReading

        fun keptSongs(): DefaultKeptSongs

        fun dataCounter(): DataCounter
    }

    /** What the service needs to share its queue with the phone UI. */
    interface QueueDependencies {
        fun queueWindowLink(): QueueWindowLink
    }

    /** What the service takes from the app. The system makes a service, so nothing can be handed to its constructor. */
    @EntryPoint
    @InstallIn(SingletonComponent::class)
    interface Dependencies :
        DiagnosticsDependencies,
        CarDependencies,
        SoundDependencies,
        StorageDependencies,
        QueueDependencies {
        fun resumeStore(): ResumeStore

        fun songLookup(): SongLookup

        fun libraryRepository(): LibraryRepository

        fun httpClient(): OkHttpClient

        fun stationStreams(): StationStreams

        fun crashReporter(): CrashReporter

        fun sleepTimer(): DefaultSleepTimer

        /** The views of the playback outside the app, such as the home screen widget. The set can be empty. */
        fun nowPlayingCards(): Set<@JvmSuppressWildcards NowPlayingCards>

        @PlaybackCoroutineScope
        fun playbackScope(): CoroutineScope

        /** The dispatcher for work that reads or writes the disk. */
        @StreamIoDispatcher
        fun ioDispatcher(): CoroutineDispatcher
    }

    override fun onCreate() {
        super.onCreate()
        val app = EntryPointAccessors.fromApplication(applicationContext, Dependencies::class.java)
        val sound = LastSound()
        val sounds = SoundProcessors()
        val fade = CrossfadePlan(app.crossfadeLength())
        val player = createPlayer(
            this,
            sound,
            sounds.inOrder,
            { item, gain -> sounds.equalizer.songStarts(item.genreKeys(), gain) },
            fade::fadeUs,
            app.cloudSongs(),
            app::httpClient,
        )
        soundSettings = sounds.follow(app, this, carForGesture)
        crossfade = fade.also { it.follow(player, app.playbackScope()) }
        app.sessionListeners(player, sound, carForGesture).forEach(player::addListener)
        listOf(ReportPlayerErrors(app.crashReporter()), ResetSpeed(player)).forEach(player::addListener)
        feed = app.nowPlayingFeed(player)
        val fading = fadingPlayer(app, player)
        sleep = app.sleepTimer().also { timer -> timer.attach(player) { fading.volume = it } }
        val texts = libraryTexts(app)
        val window = app.shareQueue(fading, player, texts).also { queue = it }.window
        val resume = PlaybackResume(window, app.resumeStore(), app.playbackScope(), texts::addTo)
        scope = app.playbackScope()
        val items = BrowseItems(browseLabels(this), app.songDownloads().doneIn(app.playbackScope()))
        val tree = carTree(app, items)
        val search = CarSearch(app.searchRepository(), app.libraryRepository(), items, app.usageLog())
        val callback = PlaybackSessionCallback(
            callers = callers,
            scope = app.playbackScope(),
            car = CarLibrary(
                tree,
                search,
                CarPlay(app.playbackScope(), tree, search, app.songAddresses(), app.songLookup(), resume::resumption),
                carProblems(app.audioAccess(), app.libraryRepository()),
            ),
            spokenDone = ::spokenDone,
            texts = texts::addTo,
            resumption = resume::resumption,
        )
        val sessionPlayer = likeGesturePlayer(window, callback, carForGesture).readable(applicationContext)
        val builder = MediaLibrarySession.Builder(this, sessionPlayer, app.logged(callback)).showLibraryErrorsInTheCar()
        val session = builder.apply { openAppIntent()?.let(::setSessionActivity) }.build()
        this.session = session.also { nothingToPlay = it.addNothingToPlayText(player, app.playbackScope()) }
        this.resume = resume.also { it.start() }
        val heart = favouriteButton(this, app.playbackScope(), app.favouriteRepository(), app.songLookup())
        buttons = session.showButtons(this, callback, heart)
        // Int.MAX_VALUE as the number of rows means "not known": the car reads the list again and counts itself.
        notices = LibraryChangeNotices(
            app.libraryRepository(),
            PersonalLists(app.favouriteRepository(), app.playHistory(), app.playlistRepository()),
            app.playbackScope(),
            callback.opened::all,
            { listId -> session.notifyChildrenChanged(listId, Int.MAX_VALUE, null) },
            session.accessReturn(app.audioAccess()),
        ).also(LibraryChangeNotices::start)
    }

    private fun carTree(app: Dependencies, items: BrowseItems) = BrowseTree(
        app.libraryRepository(),
        app.libraryLetters(),
        items,
        app.favouriteRepository(),
        app.playHistory(),
        app.playlistRepository(),
        app.genreRepository(),
    )

    /**
     * A list that cannot be shown because the audio permission is missing stops the car screen with its
     * text. Media3 passes on only that kind of error, and takes it away after the next good answer.
     */
    // How a library error reaches the car is API of Media3 that may still change.
    @OptIn(UnstableApi::class)
    private fun MediaLibrarySession.Builder.showLibraryErrorsInTheCar() =
        setLibraryErrorReplicationMode(MediaLibrarySession.LIBRARY_ERROR_REPLICATION_MODE_FATAL)

    /**
     * The texts the car shows while it has nothing to list. A problem that needs the phone says so,
     * and says to do it when it is safe.
     */
    // The error of a session is API of Media3 that may still change.
    @OptIn(UnstableApi::class)
    private fun carProblems(access: AudioAccess, library: LibraryRepository) = CarProblems(
        noAccess = {
            val text = getString(R.string.car_allow_audio)
            // This is the one kind of error Media3 shows in the car for a list.
            SessionError(SessionError.ERROR_SESSION_AUTHENTICATION_EXPIRED, text).takeUnless { access.isAllowed() }
                // The car asks again only when it is told, so the lists are told once the permission is back.
                ?.also { notices?.accessRefused() }
        },
        noSongs = {
            val none = library.songs(SongSort.TITLE, Page(1)).isEmpty()
            SessionError(SessionError.INFO_CANCELLED, getString(R.string.car_no_songs)).takeIf { none }
        },
    )

    /**
     * Ends a spoken request. With a queue found, playback starts here, once the queue is in the player:
     * a caller that sends "play" itself would also start the old queue when nothing was found. With
     * nothing found, the caller that asked gets the reason as text through [NothingToPlayText], so the
     * driver reads it and does not wait in silence.
     */
    private fun spokenDone(session: MediaSession, caller: MediaSession.ControllerInfo, missing: NothingToPlay?) {
        val text = when (missing) {
            null -> null
            NothingToPlay.NOTHING_FOUND -> R.string.car_nothing_found
            NothingToPlay.NO_SONGS -> R.string.car_no_songs
        }
        if (text == null) {
            // Started as its own piece of work, so it runs after Media3 has put the queue into the player.
            scope?.launch {
                session.player.prepare()
                session.player.play()
            }
        } else {
            nothingToPlay?.show(caller, getString(text))
        }
    }

    /** What a tap on the notification or the lock screen card opens: this app. */
    private fun openAppIntent(): PendingIntent? = packageManager.getLaunchIntentForPackage(packageName)?.let { launch ->
        PendingIntent.getActivity(this, 0, launch, PendingIntent.FLAG_IMMUTABLE)
    }

    override fun onGetSession(controllerInfo: MediaSession.ControllerInfo): MediaLibrarySession? = session

    override fun onDestroy() {
        soundSettings?.cancel()
        soundSettings = null
        crossfade?.end()
        crossfade = null
        buttons?.cancel()
        buttons = null
        notices?.end()
        notices = null
        resume?.end()
        resume = null
        sleep?.detach()
        sleep = null
        feed?.end()
        feed = null
        queue?.end()
        queue = null
        nothingToPlay = null
        session?.run {
            player.release()
            release()
        }
        session = null
        super.onDestroy()
    }
}

/**
 * Cloud songs for the player: from the phone when they are downloaded, then from the copy of a song
 * kept after it was heard, else through their storage source.
 */
private fun PlaybackService.StorageDependencies.cloudSongs() = downloadCache().readingThrough(
    keptReading().readingThrough(storageDataSourceFactory(dataCounter(), sources = ::storageSources)),
)

/** Tells the views outside the app, such as the home screen widget, what the player plays. */
private fun PlaybackService.Dependencies.nowPlayingFeed(player: Player) =
    NowPlayingFeed(player, nowPlayingCards(), playbackScope(), ioDispatcher()).also(player::addListener)

/**
 * The player of the session, so every controller gets the fade before a pause or a song change:
 * the one player, with the fade time from the settings.
 */
private fun PlaybackService.libraryTexts(app: PlaybackService.Dependencies) = LibraryTexts(
    app.songLookup(),
    app.stationStreams(),
    app.genreRepository(),
    unknownArtist = getString(R.string.car_unknown_artist),
) {
    genrePresetsApply(app.equalizerRepository().settings().first())
}

/**
 * The whole queue around the fading player: the player of the session holds a window of a long queue,
 * and the phone UI reaches the whole queue through the link.
 */
private fun PlaybackService.Dependencies.shareQueue(fading: Player, player: Player, texts: LibraryTexts) = SharedQueue(
    queueWindowLink(),
    QueueCommands(QueueWindow(fading, player), playbackScope(), texts::addTo),
)

private fun fadingPlayer(app: PlaybackService.Dependencies, player: Player): FadingPlayer {
    val fadeMs = app.fadeSettings().fadeMs()
        .stateIn(app.playbackScope(), SharingStarted.Eagerly, FadeSettings.DEFAULT_FADE_MS)
    return FadingPlayer(player, app.playbackScope()) { fadeMs.value }
}

/**
 * The player of the session with the car gesture that adds the song that plays to the favourites,
 * around [player]. The gesture counts only while [car] says the car is connected.
 */
private fun likeGesturePlayer(player: Player, callback: PlaybackSessionCallback, car: CarWithController) =
    LikeGesturePlayer(player, LikeGesture(inCar = car::isInCar, like = { mediaId -> callback.favourite?.add(mediaId) }))

/**
 * Once the audio permission is back, the error the car was shown goes away at once, also on its player
 * screen. Media3 would clear it only with the next list the car reads.
 */
// Clearing the error of a session is API of Media3 that may still change.
@OptIn(UnstableApi::class)
private fun MediaLibraryService.MediaLibrarySession.accessReturn(access: AudioAccess) =
    AccessReturn(isAllowed = access::isAllowed, back = ::clearReplicatedLibraryError)

/**
 * This player with error texts of the app for the callers of the session, see [ReadableErrorPlayer].
 * [context] is the one of the application, as the session player must not keep the service.
 */
private fun Player.readable(context: Context) = ReadableErrorPlayer(this) { kind ->
    context.getString(
        when (kind) {
            PlaybackError.FILE_NOT_AVAILABLE -> R.string.car_error_file
            PlaybackError.NETWORK -> R.string.car_error_network
            PlaybackError.CANNOT_PLAY -> R.string.car_error_cannot_play
            PlaybackError.SIGN_IN_NEEDED -> R.string.car_error_sign_in
            PlaybackError.NOT_ALLOWED -> R.string.car_error_not_allowed
            PlaybackError.UNKNOWN -> R.string.car_error_unknown
        },
    )
}
