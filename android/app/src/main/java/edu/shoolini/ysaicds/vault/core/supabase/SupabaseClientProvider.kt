package edu.shoolini.ysaicds.vault.core.supabase

import edu.shoolini.ysaicds.vault.BuildConfig
import io.github.jan.supabase.SupabaseClient
import io.github.jan.supabase.auth.Auth
import io.github.jan.supabase.createSupabaseClient
import io.github.jan.supabase.postgrest.Postgrest
import io.github.jan.supabase.storage.Storage
import io.ktor.client.engine.android.Android

/**
 * Provides the single shared Supabase client connected to the existing YSAICDS Vault backend.
 * Uses only the public project URL and publishable client key injected via BuildConfig.
 */
object SupabaseClientProvider {

    val storageBucketName: String
        get() = BuildConfig.STORAGE_BUCKET

    val client: SupabaseClient by lazy {
        createSupabaseClient(
            supabaseUrl = BuildConfig.SUPABASE_URL,
            supabaseKey = BuildConfig.SUPABASE_PUBLISHABLE_KEY
        ) {
            httpEngine = Android.create()
            install(Auth) {
                alwaysAutoRefresh = true
                autoLoadFromStorage = true
                autoSaveToStorage = true
                enableLifecycleCallbacks = true
            }
            install(Postgrest)
            install(Storage)
        }
    }
}
