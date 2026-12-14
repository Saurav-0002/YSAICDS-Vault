// YSAICDS Vault - Supabase Client Configuration
export const SUPABASE_URL = 'https://xtgoexpjjsgdxksmqwzs.supabase.co';
export const SUPABASE_PUBLISHABLE_KEY = 'sb_publishable_N2BSC33dh3Pksd3xbG_Mog_FYOtjqCM';

let _supabaseClient = null;

function buildClientFromGlobal() {
  if (globalThis.supabase && typeof globalThis.supabase.createClient === 'function') {
    return globalThis.supabase.createClient(SUPABASE_URL, SUPABASE_PUBLISHABLE_KEY, {
      auth: {
        persistSession: true,
        autoRefreshToken: true,
        detectSessionInUrl: true
      }
    });
  }
  return null;
}

// Initialize singleton immediately if UMD script is already loaded
_supabaseClient = buildClientFromGlobal();

export async function ensureSupabaseClient() {
  if (_supabaseClient) return _supabaseClient;

  _supabaseClient = buildClientFromGlobal();
  if (_supabaseClient) return _supabaseClient;

  // Browser fallback if UMD tag failed or wasn't loaded first
  try {
    const mod = await import('https://cdn.jsdelivr.net/npm/@supabase/supabase-js@2/+esm');
    if (mod && typeof mod.createClient === 'function') {
      _supabaseClient = mod.createClient(SUPABASE_URL, SUPABASE_PUBLISHABLE_KEY, {
        auth: {
          persistSession: true,
          autoRefreshToken: true,
          detectSessionInUrl: true
        }
      });
      return _supabaseClient;
    }
  } catch (err) {
    console.error('Failed to load Supabase JS client:', err);
  }

  throw new Error('Authentication service could not be initialized. Please check your internet connection and reload.');
}

export async function callEdgeFunction(functionName, payload = {}, accessToken = null) {
  let token = accessToken;
  if (!token) {
    try {
      const client = await ensureSupabaseClient();
      const { data } = await client.auth.getSession();
      token = data?.session?.access_token || null;
    } catch (_) {}
  }

  const headers = {
    'Content-Type': 'application/json',
    apikey: SUPABASE_PUBLISHABLE_KEY
  };
  if (token) {
    headers.Authorization = `Bearer ${token}`;
  }

  const res = await fetch(`${SUPABASE_URL}/functions/v1/${functionName}`, {
    method: 'POST',
    headers,
    body: JSON.stringify(payload || {})
  });

  const data = await res.json().catch(() => ({}));
  if (!res.ok) {
    throw new Error(data?.error || data?.message || `Server request failed (${res.status})`);
  }
  return data;
}

export function setSupabaseClientForTesting(client) {
  _supabaseClient = client;
}

export { _supabaseClient as supabase };
