import { createClient } from "https://esm.sh/@supabase/supabase-js@2";
const cors = { "Access-Control-Allow-Origin": "*", "Access-Control-Allow-Headers": "authorization, x-client-info, apikey, content-type", "Access-Control-Allow-Methods": "POST, OPTIONS" };
Deno.serve(async (req) => {
  if (req.method === "OPTIONS") return new Response("ok", { headers: cors });
  const json = (data: unknown, status=200) => new Response(JSON.stringify(data), { status, headers: { ...cors, "Content-Type": "application/json" } });
  try {
    const authHeader = req.headers.get("Authorization") || "";
    const token = authHeader.replace(/^Bearer\s+/i, "");
    if (!token) return json({ error: "يلزم تسجيل الدخول" }, 401);
    const url = Deno.env.get("SUPABASE_URL")!;
    const anon = Deno.env.get("SUPABASE_ANON_KEY")!;
    const service = Deno.env.get("SUPABASE_SERVICE_ROLE_KEY")!;
    const caller = createClient(url, anon, { global: { headers: { Authorization: `Bearer ${token}` } } });
    const { data: userData, error: userError } = await caller.auth.getUser(token);
    if (userError || !userData.user || userData.user.app_metadata?.role !== "super_admin") return json({ error: "غير مصرح: هذه اللوحة للمدير الأعلى فقط" }, 403);
    const admin = createClient(url, service, { auth: { persistSession: false } });
    const body = await req.json();
    if (body.action === "list_users") {
      const { data, error } = await admin.auth.admin.listUsers({ page: 1, perPage: 1000 });
      if (error) throw error;
      const users = data.users.map(u => ({ id: u.id, email: u.email, created_at: u.created_at }));
      const { data: subs, error: subError } = await admin.from("subscriptions").select("id,user_id,plan_code,status,starts_at,ends_at,note").order("created_at", { ascending: false });
      if (subError) throw subError;
      return json({ users, subscriptions: subs });
    }
    if (body.action === "activate") {
      const { user_id, plan_code, duration_days, note } = body;
      if (!user_id || !plan_code || !Number.isInteger(duration_days) || duration_days < 1 || duration_days > 3660) return json({ error: "بيانات الاشتراك غير صحيحة" }, 400);
      const { data: plan, error: planError } = await admin.from("subscription_plans").select("code").eq("code", plan_code).eq("active", true).maybeSingle();
      if (planError || !plan) return json({ error: "الباقة غير موجودة أو غير مفعلة" }, 400);
      const start = new Date(); const end = new Date(start.getTime() + duration_days * 86400000);
      const { data, error } = await admin.from("subscriptions").insert({ user_id, plan_code, starts_at: start.toISOString(), ends_at: end.toISOString(), status: "active", note: String(note || "").slice(0,500), created_by: userData.user.id }).select().single();
      if (error) throw error;
      return json({ subscription: data });
    }
    if (body.action === "cancel") {
      if (!body.subscription_id) return json({ error: "رقم الاشتراك مطلوب" }, 400);
      const { error } = await admin.from("subscriptions").update({ status: "cancelled" }).eq("id", body.subscription_id);
      if (error) throw error;
      return json({ ok: true });
    }
    return json({ error: "إجراء غير معروف" }, 400);
  } catch (e) { return json({ error: e?.message || "حدث خطأ بالخادم" }, 500); }
});
