import { createClient } from "https://esm.sh/@supabase/supabase-js@2";
const cors = { "Access-Control-Allow-Origin": "*", "Access-Control-Allow-Headers": "authorization, x-client-info, apikey, content-type", "Access-Control-Allow-Methods": "POST, OPTIONS" };
Deno.serve(async (req) => {
  if (req.method === "OPTIONS") return new Response("ok", { headers: cors });
  const json = (data: unknown, status=200) => new Response(JSON.stringify(data), { status, headers: { ...cors, "Content-Type": "application/json" } });
  try {
    if (req.method !== "POST") return json({ error: "طريقة الطلب غير مدعومة" }, 405);
    const token = (req.headers.get("Authorization") || "").replace(/^Bearer\s+/i, "");
    if (!token) return json({ error: "يلزم تسجيل الدخول" }, 401);
    const url = Deno.env.get("SUPABASE_URL");
    const anon = Deno.env.get("SUPABASE_ANON_KEY");
    const service = Deno.env.get("SUPABASE_SERVICE_ROLE_KEY");
    if (!url || !anon || !service) return json({ error: "إعدادات الخادم غير مكتملة" }, 500);
    const caller = createClient(url, anon, { global: { headers: { Authorization: `Bearer ${token}` } } });
    const { data: userData, error: userError } = await caller.auth.getUser(token);
    if (userError || !userData.user || userData.user.app_metadata?.role !== "super_admin") return json({ error: "غير مصرح: هذه اللوحة للمدير الأعلى فقط" }, 403);
    const admin = createClient(url, service, { auth: { persistSession: false, autoRefreshToken: false } });
    const body = await req.json();
    const action = String(body.action || "");

    if (action === "list_users") {
      const page = Math.max(1, Math.min(1000, Number.isInteger(body.page) ? body.page : 1));
      const { data, error } = await admin.auth.admin.listUsers({ page, perPage: 100 });
      if (error) throw error;
      const users = data.users.map(u => ({ id: u.id, email: u.email, created_at: u.created_at }));
      const ids = users.map(u => u.id);
      const { data: subs, error: subError } = ids.length ? await admin.from("subscriptions").select("id,user_id,plan_code,status,starts_at,ends_at,note").in("user_id", ids).order("created_at", { ascending: false }) : { data: [], error: null };
      if (subError) throw subError;
      return json({ users, subscriptions: subs || [], page, has_more: users.length === 100 });
    }
    if (action === "list_plans") {
      const { data, error } = await admin.from("subscription_plans").select("code,name_ar,name_en,duration_days,price,active").order("price");
      if (error) throw error; return json({ plans: data });
    }
    if (action === "upsert_plan") {
      const code = String(body.code || "").trim().toLowerCase();
      const duration = Number(body.duration_days); const price = Number(body.price);
      if (!/^[a-z0-9_-]{2,40}$/.test(code) || !String(body.name_ar || "").trim() || !String(body.name_en || "").trim() || !Number.isInteger(duration) || duration < 1 || duration > 3660 || !Number.isFinite(price) || price < 0) return json({ error: "بيانات الباقة غير صحيحة" }, 400);
      const { data, error } = await admin.from("subscription_plans").upsert({ code, name_ar: String(body.name_ar).slice(0,100), name_en: String(body.name_en).slice(0,100), duration_days: duration, price, active: body.active !== false }, { onConflict: "code" }).select().single();
      if (error) throw error; return json({ plan: data });
    }
    if (action === "activate") {
      const { plan_code, note } = body;
      let userId = String(body.user_id || "");
      const email = String(body.email || "").trim().toLowerCase();
      if (!plan_code || (!userId && !email)) return json({ error: "أدخل بريد المستخدم واختر الباقة" }, 400);
      if (email) {
        let found = null;
        for (let page = 1; page <= 20 && !found; page++) {
          const { data: pageData, error: pageError } = await admin.auth.admin.listUsers({ page, perPage: 100 });
          if (pageError) throw pageError;
          found = pageData.users.find(u => (u.email || "").toLowerCase() === email) || null;
          if (found || pageData.users.length < 100) break;
        }
        if (!found) return json({ error: "لا يوجد حساب بهذا البريد الإلكتروني" }, 404);
        userId = found.id;
      }
      const { data: plan, error: planError } = await admin.from("subscription_plans").select("code,duration_days").eq("code", plan_code).eq("active", true).maybeSingle();
      if (planError || !plan) return json({ error: "الباقة غير موجودة أو غير مفعلة" }, 400);
      const start = new Date(); const end = new Date(start.getTime() + plan.duration_days * 86400000);
      const { data, error } = await admin.from("subscriptions").insert({ user_id: userId, plan_code, starts_at: start.toISOString(), ends_at: end.toISOString(), status: "active", note: String(note || "").slice(0,500), created_by: userData.user.id }).select().single();
      if (error) throw error; return json({ subscription: data });
    }
    if (action === "cancel") {
      if (!body.subscription_id) return json({ error: "رقم الاشتراك مطلوب" }, 400);
      const { error } = await admin.from("subscriptions").update({ status: "cancelled" }).eq("id", body.subscription_id);
      if (error) throw error; return json({ ok: true });
    }
    if (action === "send_message") {
      const title = String(body.title || "").trim(), message = String(body.body || "").trim();
      let recipient = body.recipient_user_id ? String(body.recipient_user_id) : null;
      const recipientEmail = String(body.recipient_email || "").trim().toLowerCase();
      if (recipientEmail) {
        let found = null;
        for (let page = 1; page <= 20 && !found; page++) {
          const { data: pageData, error: pageError } = await admin.auth.admin.listUsers({ page, perPage: 100 });
          if (pageError) throw pageError;
          found = pageData.users.find(u => (u.email || "").toLowerCase() === recipientEmail) || null;
          if (found || pageData.users.length < 100) break;
        }
        if (!found) return json({ error: "لا يوجد حساب بهذا البريد الإلكتروني" }, 404);
        recipient = found.id;
      }
      const type = ["info","success","warning","important"].includes(body.message_type) ? body.message_type : "info";
      if (!title || title.length > 160 || !message || message.length > 5000) return json({ error: "العنوان أو نص الرسالة غير صحيح" }, 400);
      if (recipient) { const { data: u, error } = await admin.auth.admin.getUserById(recipient); if (error || !u.user) return json({ error: "المستخدم غير موجود" }, 404); }
      const { data, error } = await admin.from("app_messages").insert({ recipient_user_id: recipient, title, body: message, message_type: type, created_by: userData.user.id }).select().single();
      if (error) throw error; return json({ message: data });
    }
    if (action === "list_messages") {
      const { data, error } = await admin.from("app_messages").select("*").order("created_at", { ascending: false }).limit(200);
      if (error) throw error; return json({ messages: data });
    }
    if (action === "publish_release") {
      const version = Number(body.version_code); const name = String(body.version_name || "").trim(); const apk = String(body.apk_url || "").trim();
      if (!Number.isInteger(version) || version < 1 || !name || !/^https:\/\//i.test(apk)) return json({ error: "بيانات الإصدار أو رابط APK غير صحيح" }, 400);
      const { data, error } = await admin.from("app_releases").upsert({ version_code: version, version_name: name.slice(0,40), apk_url: apk, release_notes: String(body.release_notes || "").slice(0,5000), force_update: body.force_update === true, active: body.active !== false }, { onConflict: "version_code" }).select().single();
      if (error) throw error; return json({ release: data });
    }
    if (action === "list_releases") {
      const { data, error } = await admin.from("app_releases").select("*").order("version_code", { ascending: false }).limit(100);
      if (error) throw error; return json({ releases: data });
    }
    return json({ error: "إجراء غير معروف" }, 400);
  } catch (e) {
    console.error("admin-subscriptions error", e);
    return json({ error: "حدث خطأ أثناء تنفيذ العملية. راجع سجلات Edge Function." }, 500);
  }
});
