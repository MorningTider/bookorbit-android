package com.bookorbit.feature.player

import androidx.annotation.OptIn
import androidx.media3.common.util.UnstableApi
import com.bookorbit.core.db.BookOrbitDatabase
import dagger.hilt.EntryPoint
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent

/** Instrumentation fixtures must write through the same Room instance observed by the service. */
@EntryPoint
@InstallIn(SingletonComponent::class)
@OptIn(UnstableApi::class)
interface AutoTestDependencies {
    fun personalRatings(): com.bookorbit.feature.bookdetail.PersonalRatingRepository

    fun detailRepository(): com.bookorbit.feature.bookdetail.BookDetailRepository

    fun api(): com.bookorbit.core.network.ApiService

    fun browse(): com.bookorbit.feature.browse.BrowseRepository

    fun session(): com.bookorbit.core.auth.SessionManager

    fun settings(): com.bookorbit.core.settings.AppSettingsStore

    fun downloads(): com.bookorbit.feature.downloads.DownloadsRepository

    fun database(): BookOrbitDatabase

    fun playerManager(): PlayerManager

    fun activeBookPlayer(): ActiveBookPlayer
}
