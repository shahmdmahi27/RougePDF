package com.shahmdmahi.rougepdf.di

import android.content.Context
import androidx.room.Room
import com.shahmdmahi.rougepdf.BuildConfig
import com.shahmdmahi.rougepdf.ads.ConsentManager
import com.shahmdmahi.rougepdf.ads.InterstitialAdController
import com.shahmdmahi.rougepdf.billing.BillingRepository
import com.shahmdmahi.rougepdf.billing.FakeBillingRepository
import com.shahmdmahi.rougepdf.billing.PlayBillingRepository
import com.shahmdmahi.rougepdf.data.RecentFileDao
import com.shahmdmahi.rougepdf.data.RougeDatabase
import com.shahmdmahi.rougepdf.engine.PdfBoxEngine
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.android.qualifiers.ApplicationContext
import dagger.hilt.components.SingletonComponent
import javax.inject.Singleton

@Module
@InstallIn(SingletonComponent::class)
object AppModule {

    @Provides
    @Singleton
    fun provideDatabase(@ApplicationContext context: Context): RougeDatabase = Room.databaseBuilder(context, RougeDatabase::class.java, "rougepdf.db").build()

    @Provides
    fun provideRecentFileDao(db: RougeDatabase): RecentFileDao = db.recentFileDao()

    @Provides
    @Singleton
    fun providePdfEngine(@ApplicationContext context: Context): PdfBoxEngine = PdfBoxEngine(context)

    @Provides
    @Singleton
    fun provideConsentManager(@ApplicationContext context: Context): ConsentManager = ConsentManager(context)

    @Provides
    @Singleton
    fun provideInterstitialController(@ApplicationContext context: Context): InterstitialAdController = InterstitialAdController(
        context = context,
        adUnitId = BuildConfig.ADMOB_INTERSTITIAL_ID,
    )

    @Provides
    @Singleton
    fun provideBillingRepository(@ApplicationContext context: Context): BillingRepository = if (BuildConfig.BILLING_UI_ENABLED) {
        PlayBillingRepository(context)
    } else {
        FakeBillingRepository()
    }
}
