package com.janushan.icecream.data

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.preferencesDataStoreFile
import androidx.datastore.preferences.core.PreferenceDataStoreFactory

private const val CART_DATASTORE_NAME = "janushan_cart.preferences_pb"

private val dataStoreCache = mutableMapOf<String, DataStore<Preferences>>()
private val dataStoreLock = Any()

internal val Context.jicCartDataStore: DataStore<Preferences>
    get() = synchronized(dataStoreLock) {
        dataStoreCache.getOrPut(applicationContext.packageName) {
            PreferenceDataStoreFactory.create {
                applicationContext.preferencesDataStoreFile(CART_DATASTORE_NAME)
            }
        }
    }
