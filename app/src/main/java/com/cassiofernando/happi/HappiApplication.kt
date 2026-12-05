package com.cassiofernando.happi

import android.app.Application
import android.content.Context
import androidx.datastore.preferences.preferencesDataStore
import com.cassiofernando.happi.data.BirthdayRepository

private val Context.happiDataStore by preferencesDataStore(name = "happi")

class AppContainer(context: Context) {
    val repository: BirthdayRepository = BirthdayRepository(context.happiDataStore)
}

class HappiApplication : Application() {
    val container: AppContainer by lazy { AppContainer(this) }
}
