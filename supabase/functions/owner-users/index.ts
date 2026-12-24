import { createClient } from "https://esm.sh/@supabase/supabase-js@2";

const corsHeaders = {
  "Access-Control-Allow-Origin": "https://close-ai-owner.vercel.app",
  "Access-Control-Allow-Headers": "authorization, apikey, content-type, x-client-info",
  "Access-Control-Allow-Methods": "POST, OPTIONS",
  "Vary": "Origin",
};

// ✦ JA3FAR DEVELOPER ✦ حماية بيانات المستخدمين وعدم إظهارها إلا لحساب المالك.
const OWNER_USER_ID = "691d17fe-07cd-4178-a581-28f9f71592ed";

Deno.serve(async (req: Request) => {
  if (req.method === "OPTIONS") {
    return new Response("ok", { headers: corsHeaders });
  }
  if (req.method !== "POST") {
    return new Response(JSON.stringify({ error: "Method not allowed" }), {
      status: 405, headers: { ...corsHeaders, "Content-Type": "application/json" },
    });
  }

  try {
    const authHeader = req.headers.get("Authorization") || "";
    const token = authHeader.replace(/^Bearer\s+/i, "");
    if (!token) {
      return new Response(JSON.stringify({ error: "Unauthorized" }), {
        status: 401, headers: { ...corsHeaders, "Content-Type": "application/json" },
      });
    }

    const supabaseUrl = Deno.env.get("SUPABASE_URL")!;
    const serviceKey = Deno.env.get("SUPABASE_SERVICE_ROLE_KEY")!;
    const admin = createClient(supabaseUrl, serviceKey, {
      auth: { persistSession: false, autoRefreshToken: false },
    });

    const { data: authData, error: authError } = await admin.auth.getUser(token);
    if (authError || !authData.user || authData.user.id !== OWNER_USER_ID) {
      return new Response(JSON.stringify({ error: "Forbidden" }), {
        status: 403, headers: { ...corsHeaders, "Content-Type": "application/json" },
      });
    }

    const users: Array<Record<string, unknown>> = [];
    for (let page = 1; page <= 20; page++) {
      const { data, error } = await admin.auth.admin.listUsers({ page, perPage: 1000 });
      if (error) throw error;
      const batch = data.users || [];
      users.push(...batch);
      if (batch.length < 1000) break;
    }

    const ids = users.map((u) => u.id);
    const { data: profiles, error: profileError } = ids.length
      ? await admin.from("profiles").select("id,display_name,created_at").in("id", ids)
      : { data: [], error: null };
    if (profileError) throw profileError;

    const profileMap = new Map((profiles || []).map((p) => [p.id, p]));
    const result = users.map((u) => {
      const p = profileMap.get(u.id);
      return {
        id: u.id,
        email: u.email || "",
        display_name: p?.display_name || u.user_metadata?.full_name || u.user_metadata?.name || "",
        created_at: u.created_at,
        last_sign_in_at: u.last_sign_in_at,
        provider: u.app_metadata?.provider || (u.app_metadata?.providers || []).join(", ") || "email",
        email_confirmed: Boolean(u.email_confirmed_at),
      };
    });

    return new Response(JSON.stringify({ users: result, total: result.length }), {
      status: 200, headers: { ...corsHeaders, "Content-Type": "application/json" },
    });
  } catch (error) {
    return new Response(JSON.stringify({ error: error instanceof Error ? error.message : "Internal error" }), {
      status: 500, headers: { ...corsHeaders, "Content-Type": "application/json" },
    });
  }
});

// ✦ JA3FAR DEVELOPER ✦
// ⏤͟͟͞͞⸙ְ̻࠭🐤ᩙ 𝐉3𝐈𝐅𝐀𝐑 𑂘⃘۪〬🫐ᩙ⸙ְ̻࠭
// https://whatsapp.com/channel/0029Vb7s0xvGJP8DmjzHGb2L
