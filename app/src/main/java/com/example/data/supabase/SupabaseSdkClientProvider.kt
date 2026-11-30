package com.example.data.supabase

import io.github.jan.supabase.SupabaseClient
import io.github.jan.supabase.auth.Auth
import io.github.jan.supabase.createSupabaseClient
import io.github.jan.supabase.postgrest.Postgrest
import io.github.jan.supabase.realtime.Realtime

/**
 * Lazy, configuration-guarded provider for the official Supabase Kotlin SDK (`supabase-kt`).
 *
 * Returns `null` safely when [SupabaseConfig] is not yet configured (e.g., placeholders in
 * `.env.example` or rejected `service_role` / `sb_secret_` keys) so the app never crashes
 * on startup before Owner populates `SUPABASE_URL` and `SUPABASE_ANON_KEY` in AI Studio Secrets.
 */
object SupabaseSdkClientProvider {

    @Volatile
    private var cachedClient: SupabaseClient? = null

    @Volatile
    private var cachedEndpointKey: String? = null

    fun getOrNull(config: SupabaseConfig = SupabaseConfig.fromBuildConfig()): SupabaseClient? {
        if (!config.isConfigured) return null
        val key = "${config.normalizedBaseUrl}|${config.anonKey.hashCode()}"
        cachedClient?.let { existing ->
            if (cachedEndpointKey == key) return existing
        }
        return synchronized(this) {
            cachedClient?.let { existing ->
                if (cachedEndpointKey == key) return@synchronized existing
            }
            createSupabaseClient(
                supabaseUrl = config.normalizedBaseUrl,
                supabaseKey = config.anonKey
            ) {
                install(Postgrest)
                install(Auth)
                install(Realtime)
            }.also { created ->
                cachedClient = created
                cachedEndpointKey = key
            }
        }
    }

    fun reset() {
        synchronized(this) {
            cachedClient = null
            cachedEndpointKey = null
        }
    }
}
