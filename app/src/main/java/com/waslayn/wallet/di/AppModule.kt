package com.waslayn.wallet.di

import dagger.Module
import dagger.hilt.HiltComponent
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent

// Data / domain classes are constructor-injected directly; no bindings needed yet.
// This module exists so the Hilt graph has an explicit extension point for Phase 2.
@Module
@InstallIn(SingletonComponent::class)
class AppModule
