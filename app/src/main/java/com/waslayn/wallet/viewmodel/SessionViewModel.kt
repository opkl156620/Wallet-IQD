package com.waslayn.wallet.viewmodel

import androidx.lifecycle.ViewModel
import com.waslayn.wallet.data.SessionStore
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject

@HiltViewModel
class SessionViewModel @Inject constructor(
    val sessionStore: SessionStore,
) : ViewModel() {
    fun clear() = sessionStore.clear()
}
