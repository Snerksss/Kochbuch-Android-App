package com.snerksss.kochbuch.ui

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.snerksss.kochbuch.data.ApiClient
import com.snerksss.kochbuch.data.SessionStore

class KochbuchViewModel(application: Application) : AndroidViewModel(application) {
    private val store = SessionStore(application.applicationContext)
    private val api = ApiClient(application.applicationContext, store)
    val appState = AppState(api, viewModelScope)
}
