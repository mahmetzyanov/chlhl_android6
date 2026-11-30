package com.example.di

import android.content.Context
import com.example.data.local.ChlhlDatabase
import com.example.data.local.UserPreferencesRepository
import com.example.data.remote.ChlhlHtmlParser
import com.example.data.remote.ChlhlJsoupService
import com.example.data.remote.ChlhlScraperService
import com.example.data.repository.LeagueRepository
import com.example.notification.MatchNotificationHelper
import com.example.worker.MatchNotificationScheduler
import com.example.worker.SyncScheduler

class AppContainer(context: Context) {
    private val appContext = context.applicationContext

    val database: ChlhlDatabase by lazy { ChlhlDatabase.build(appContext) }
    val preferencesRepository: UserPreferencesRepository by lazy { UserPreferencesRepository(appContext) }
    val htmlParser: ChlhlHtmlParser by lazy { ChlhlHtmlParser() }
    val scraperService: ChlhlScraperService by lazy { ChlhlJsoupService(htmlParser) }
    val leagueRepository: LeagueRepository by lazy {
        LeagueRepository(
            dao = database.chlhlDao(),
            scraperService = scraperService,
            preferencesRepository = preferencesRepository
        )
    }
    val syncScheduler: SyncScheduler by lazy { SyncScheduler(appContext) }
    val matchNotificationHelper: MatchNotificationHelper by lazy { MatchNotificationHelper(appContext) }
    val matchNotificationScheduler: MatchNotificationScheduler by lazy { MatchNotificationScheduler(appContext) }
}
