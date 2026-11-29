package com.example

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.example.data.local.ChlhlDatabase
import com.example.data.local.FavoriteTeamEntity
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class ExampleRobolectricTest {

  @Test
  fun `read string from context`() {
    val context = ApplicationProvider.getApplicationContext<Context>()
    val appName = context.getString(R.string.app_name)
    assertEquals("ЧЛХЛ", appName)
  }

  @Test
  fun `room favorites table stores and removes favorite teams`() = runTest {
    val context = ApplicationProvider.getApplicationContext<Context>()
    val db = Room.inMemoryDatabaseBuilder(context, ChlhlDatabase::class.java)
      .allowMainThreadQueries()
      .build()
    try {
      val dao = db.chlhlDao()
      dao.insertFavoriteTeam(
        FavoriteTeamEntity(
          teamId = "team_traktor",
          teamName = "Трактор-Л",
          teamLogoUrl = null,
          divisionId = "div_premier",
          divisionName = "Премьер",
          addedAtMillis = 1_760_000_000_000L
        )
      )

      assertTrue(dao.isFavoriteTeam("team_traktor"))
      val saved = dao.observeFavoriteTeams().first()
      assertEquals(1, saved.size)
      assertEquals("Трактор-Л", saved.first().teamName)

      dao.deleteFavoriteTeam("team_traktor")
      assertFalse(dao.isFavoriteTeam("team_traktor"))
      assertTrue(dao.observeFavoriteTeams().first().isEmpty())
    } finally {
      db.close()
    }
  }

  @Test
  fun `datastore persists light and dark theme preference`() = runTest {
    val context = ApplicationProvider.getApplicationContext<Context>()
    val prefsRepo = com.example.data.local.UserPreferencesRepository(context)

    prefsRepo.setThemeMode(com.example.data.model.ThemeMode.DARK)
    prefsRepo.setUseDynamicColor(true)
    val darkPrefs = prefsRepo.currentPreferences()
    assertEquals(com.example.data.model.ThemeMode.DARK, darkPrefs.themeMode)
    assertTrue(darkPrefs.useDynamicColor)

    prefsRepo.setThemeMode(com.example.data.model.ThemeMode.LIGHT)
    prefsRepo.setUseDynamicColor(false)
    val lightPrefs = prefsRepo.currentPreferences()
    assertEquals(com.example.data.model.ThemeMode.LIGHT, lightPrefs.themeMode)
    assertFalse(lightPrefs.useDynamicColor)
  }
}
