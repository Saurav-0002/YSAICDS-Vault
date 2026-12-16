import { createClient } from 'npm:@supabase/supabase-js@2';

const corsHeaders = {
  'Access-Control-Allow-Origin': '*',
  'Access-Control-Allow-Headers': 'authorization, x-client-info, apikey, content-type',
  'Access-Control-Allow-Methods': 'POST, OPTIONS',
};

function jsonResponse(body: Record<string, unknown>, status = 200): Response {
  return new Response(JSON.stringify(body), {
    status,
    headers: {
      ...corsHeaders,
      'Content-Type': 'application/json',
    },
  });
}

function getEnvClients() {
  const supabaseUrl = Deno.env.get('SUPABASE_URL') ?? '';
  const anonKey = Deno.env.get('SUPABASE_ANON_KEY') ?? '';
  const serviceRoleKey = Deno.env.get('SUPABASE_SERVICE_ROLE_KEY') ?? '';

  if (!supabaseUrl || !anonKey || !serviceRoleKey) {
    throw new Error('Server authentication environment is not configured.');
  }

  const adminClient = createClient(supabaseUrl, serviceRoleKey, {
    auth: { autoRefreshToken: false, persistSession: false },
  });
  const anonClient = createClient(supabaseUrl, anonKey, {
    auth: { autoRefreshToken: false, persistSession: false },
  });

  return { adminClient, anonClient };
}

Deno.serve(async (req: Request) => {
  if (req.method === 'OPTIONS') {
    return new Response('ok', { headers: corsHeaders });
  }

  if (req.method !== 'POST') {
    return jsonResponse({ error: 'Method not allowed.' }, 405);
  }

  try {
    const body = await req.json().catch(() => ({}));
    const action = String(body?.action || 'login').trim();
    const { adminClient, anonClient } = getEnvClients();

    if (action === 'request_password_reset') {
      const identifier = String(body?.identifier || '').trim();
      const redirectTo = typeof body?.redirectTo === 'string' && body.redirectTo.trim()
        ? body.redirectTo.trim()
        : undefined;

      if (!identifier) {
        return jsonResponse({ error: 'Please enter your Username, Employee ID, Registration Number, or Email.' }, 400);
      }

      const { data: rows } = await adminClient.rpc('resolve_auth_profile', {
        p_identifier: identifier,
      });
      const resolved = Array.isArray(rows) && rows.length > 0 ? rows[0] : null;

      if (resolved && resolved.status === 'active' && resolved.email) {
        try {
          await anonClient.auth.resetPasswordForEmail(
            resolved.email,
            redirectTo ? { redirectTo } : undefined,
          );
        } catch (resetEx) {
          console.warn('Password reset mail dispatch warning:', resetEx instanceof Error ? resetEx.message : String(resetEx));
        }
      }

      // Always return the same neutral message to prevent username or email enumeration.
      return jsonResponse({
        success: true,
        message: 'If an active account matches that identifier, password reset instructions have been sent to its registered official email address.',
      });
    }

    if (action !== 'login') {
      return jsonResponse({ error: 'Unsupported action.' }, 400);
    }

    const identifier = String(body?.identifier || '').trim();
    const password = typeof body?.password === 'string' ? body.password : '';

    if (!identifier || !password) {
      return jsonResponse({ error: 'Username / ID and password are required.' }, 400);
    }

    const { data: rows, error: resolveErr } = await adminClient.rpc('resolve_auth_profile', {
      p_identifier: identifier,
    });

    if (resolveErr) {
      console.error('resolve_auth_profile failed:', resolveErr.message);
      return jsonResponse({ error: 'Authentication service is temporarily unavailable.' }, 500);
    }

    const resolved = Array.isArray(rows) && rows.length > 0 ? rows[0] : null;
    if (!resolved || !resolved.email) {
      return jsonResponse({ error: 'Invalid username/ID or password.' }, 401);
    }

    const { data: authData, error: signInErr } = await anonClient.auth.signInWithPassword({
      email: resolved.email,
      password,
    });

    if (signInErr || !authData?.session || !authData?.user) {
      // Return identical error for wrong password or unknown account to prevent enumeration.
      return jsonResponse({ error: 'Invalid username/ID or password.' }, 401);
    }

    if (resolved.status !== 'active') {
      return jsonResponse({
        error: 'Your account is inactive. Please contact the Super Admin.',
      }, 403);
    }

    const { data: fullProfile, error: profErr } = await adminClient
      .from('profiles')
      .select('id, email, full_name, role, status, username, employee_id, linked_faculty_id, linked_staff_id, linked_student_reg_no, department, designation, mobile, qualification, faculty_type, specialization, invited_at, last_password_reset_at, created_at, updated_at')
      .eq('id', authData.user.id)
      .maybeSingle();

    if (profErr || !fullProfile) {
      return jsonResponse({
        error: 'Access denied: No matching user profile found. Contact the Super Admin.',
      }, 403);
    }

    if (fullProfile.status !== 'active') {
      return jsonResponse({
        error: 'Your account is inactive. Please contact the Super Admin.',
      }, 403);
    }

    return jsonResponse({
      session: {
        access_token: authData.session.access_token,
        refresh_token: authData.session.refresh_token,
        expires_in: authData.session.expires_in,
        expires_at: authData.session.expires_at,
        token_type: authData.session.token_type,
      },
      user: authData.user,
      profile: fullProfile,
    });
  } catch (err) {
    console.error('auth-username-login unexpected error:', err);
    return jsonResponse({ error: 'Authentication service encountered an unexpected error. Please try again.' }, 500);
  }
});
