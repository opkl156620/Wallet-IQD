package com.waslayn.wallet.viewmodel

import androidx.lifecycle.ViewModel
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject

/**
 * Cold-start only: the ViewModel is created once per process (MainActivity
 * scope). Rotation and back-stack restores reuse it, so the opening and its
 * sound never replay.
 */
@HiltViewModel
class SplashViewModel @Inject constructor() : ViewModel() {
    private var played = false

    fun shouldPlayOpening(): Boolean {
        if (played) return false
        played = true
        return true
    }
}
