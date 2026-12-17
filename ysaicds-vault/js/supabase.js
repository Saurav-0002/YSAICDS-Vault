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

const ACCESS_TOKEN_REFRESH_BUFFER_MS = 60_000;

export async function getValidAccessToken(forceRefresh = false) {
  const client = await ensureSupabaseClient();
  const { data, error } = await client.auth.getSession();
  let session = data?.session || null;

  const expiresAtMs = session?.expires_at ? Number(session.expires_at) * 1000 : 0;
  const isNearExpiry = !expiresAtMs || (expiresAtMs - Date.now() < ACCESS_TOKEN_REFRESH_BUFFER_MS);

  if (forceRefresh || error || !session?.access_token || isNearExpiry) {
    try {
      const { data: refreshed, error: refreshErr } = await client.auth.refreshSession();
      if (!refreshErr && refreshed?.session?.access_token) {
        session = refreshed.session;
      } else if (forceRefresh) {
        return null;
      }
    } catch (_) {
      if (forceRefresh) return null;
    }
  }

  return session?.access_token || null;
}

export async function callEdgeFunction(functionName, payload = {}, accessToken = null) {
  const isPublicAuthCall = functionName === 'auth-username-login';
  const hasExplicitToken = Boolean(accessToken);

  let token = accessToken;
  if (!token && !isPublicAuthCall) {
    try {
      token = await getValidAccessToken(false);
    } catch (_) {
      token = null;
    }
    if (!token) {
      throw new Error('Your session has expired. Please sign in again.');
    }
  }

  const executePost = async (bearerToken) => {
    const headers = {
      'Content-Type': 'application/json',
      apikey: SUPABASE_PUBLISHABLE_KEY
    };
    if (bearerToken) {
      headers.Authorization = `Bearer ${bearerToken}`;
    }

    const res = await fetch(`${SUPABASE_URL}/functions/v1/${functionName}`, {
      method: 'POST',
      headers,
      body: JSON.stringify(payload || {})
    });
    const data = await res.json().catch(() => ({}));
    return { res, data };
  };

  let { res, data } = await executePost(token);

  if (res.status === 401 && !isPublicAuthCall && !hasExplicitToken) {
    try {
      const refreshedToken = await getValidAccessToken(true);
      if (refreshedToken) {
        ({ res, data } = await executePost(refreshedToken));
      }
    } catch (_) {}
  }

  if (!res.ok) {
    throw new Error(data?.error || data?.message || `Server request failed (${res.status})`);
  }
  return data;
}

export function setSupabaseClientForTesting(client) {
  _supabaseClient = client;
}

export { _supabaseClient as supabase };
