package edu.shoolini.ysaicds.vault

import android.app.Application
import edu.shoolini.ysaicds.vault.core.supabase.SupabaseClientProvider

class YsaicdsVaultApplication : Application() {
    override fun onCreate() {
        super.onCreate()
        // Initialize singleton Supabase client cleanly on startup
        SupabaseClientProvider.client
    }
}
