package com.waslayn.wallet.viewmodel

import androidx.lifecycle.ViewModel
import com.waslayn.wallet.data.SimRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject

@HiltViewModel
class DemoViewModel @Inject constructor(
    val simRepository: SimRepository,
) : ViewModel()
