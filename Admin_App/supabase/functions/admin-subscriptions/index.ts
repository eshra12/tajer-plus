import { createClient } from "https://esm.sh/@supabase/supabase-js@2";
const cors = { "Access-Control-Allow-Origin": "*", "Access-Control-Allow-Headers": "authorization, x-client-info, apikey, content-type", "Access-Control-Allow-Methods": "POST, OPTIONS" };
Deno.serve(async (req) => {
  if (req.method === "OPTIONS") return new Response("ok", { headers: cors });
  const json=(data:unknown,status=200)=>new Response(JSON.stringify(data),{status,headers:{...cors,"Content-Type":"application/json"}});
  try {
    if(req.method!=="POST") return json({error:"طريقة الطلب غير مدعومة"},405);
    const token=(req.headers.get("Authorization")||"").replace(/^Bearer\s+/i,""); if(!token)return json({error:"يلزم تسجيل الدخول"},401);
    const url=Deno.env.get("SUPABASE_URL"), anon=Deno.env.get("SUPABASE_ANON_KEY"), service=Deno.env.get("SUPABASE_SERVICE_ROLE_KEY");
    if(!url||!anon||!service)return json({error:"إعدادات الخادم غير مكتملة"},500);
    const caller=createClient(url,anon,{global:{headers:{Authorization:`Bearer ${token}`}}});
    const {data:ud,error:ue}=await caller.auth.getUser(token);
    if(ue||!ud.user||ud.user.app_metadata?.role!=="super_admin")return json({error:"غير مصرح: هذه اللوحة للمدير الأعلى فقط"},403);
    const db=createClient(url,service,{auth:{persistSession:false,autoRefreshToken:false}}), b=await req.json(), action=String(b.action||"");
    if(action==="list_users"){
      const page=Math.max(1,Number(b.page)||1); const {data,error}=await db.auth.admin.listUsers({page,perPage:100}); if(error)throw error;
      const ids=data.users.map(x=>x.id); const {data:subs,error:se}=ids.length?await db.from("user_subscriptions").select("id,user_id,plan_id,status,starts_at,ends_at").in("user_id",ids).order("created_at",{ascending:false}):{data:[],error:null}; if(se)throw se;
      return json({users:data.users.map(x=>({id:x.id,email:x.email,created_at:x.created_at})),subscriptions:subs||[],page,has_more:data.users.length===100});
    }
    if(action==="list_plans") { const {data,error}=await db.from("subscription_plans").select("id,name,duration_days,price,active,created_at").order("price");if(error)throw error;return json({plans:data||[]}); }
    if(action==="save_plan"){
      const name=String(b.name||"").trim(), days=Number(b.duration_days), price=Number(b.price); if(!name||name.length>100||!Number.isInteger(days)||days<1||days>36500||!Number.isFinite(price)||price<0)return json({error:"راجع اسم الباقة والسعر والمدة"},400);
      const row={name,duration_days:days,price,active:b.active!==false};
      const q=b.id?db.from("subscription_plans").update(row).eq("id",b.id):db.from("subscription_plans").insert(row);
      const {data,error}=await q.select("id,name,duration_days,price,active,created_at").single();if(error)throw error;return json({plan:data});
    }
    if(action==="delete_plan"){
      if(!b.id)return json({error:"معرّف الباقة مطلوب"},400);
      const {count,error:ce}=await db.from("user_subscriptions").select("id",{count:"exact",head:true}).eq("plan_id",b.id);if(ce)throw ce;
      if((count||0)>0)return json({error:"هذه الباقة مرتبطة باشتراكات سابقة. عطّلها بدل حذفها حتى لا تضيع سجلات العملاء."},409);
      const {error}=await db.from("subscription_plans").delete().eq("id",b.id);if(error)throw error;return json({ok:true});
    }
    if(action==="activate"){
      let userId=String(b.user_id||"");const email=String(b.email||"").trim().toLowerCase();
      if(email){let found=null;for(let p=1;p<=50&&!found;p++){const {data,error}=await db.auth.admin.listUsers({page:p,perPage:100});if(error)throw error;found=data.users.find(u=>(u.email||"").toLowerCase()===email)||null;if(found||data.users.length<100)break;}if(!found)return json({error:"لا يوجد حساب بهذا البريد الإلكتروني"},404);userId=found.id;}
      if(!userId||!b.plan_id)return json({error:"أدخل بريد المستخدم واختر الباقة"},400);
      const {data:plan,error:pe}=await db.from("subscription_plans").select("id,duration_days").eq("id",b.plan_id).eq("active",true).maybeSingle();if(pe)throw pe;if(!plan)return json({error:"الباقة غير موجودة أو غير مفعلة"},400);
      const start=new Date(),end=new Date(start.getTime()+plan.duration_days*86400000);
      const {data,error}=await db.from("user_subscriptions").insert({user_id:userId,plan_id:plan.id,starts_at:start.toISOString(),ends_at:end.toISOString(),status:"active"}).select().single();if(error)throw error;return json({subscription:data});
    }
    if(action==="cancel"){if(!b.subscription_id)return json({error:"رقم الاشتراك مطلوب"},400);const {error}=await db.from("user_subscriptions").update({status:"cancelled"}).eq("id",b.subscription_id);if(error)throw error;return json({ok:true});}
    if(action==="send_message"){
      const title=String(b.title||"").trim(),body=String(b.body||"").trim();let recipient=b.recipient_user_id?String(b.recipient_user_id):null;const email=String(b.recipient_email||"").trim().toLowerCase();
      if(email){let found=null;for(let p=1;p<=50&&!found;p++){const {data,error}=await db.auth.admin.listUsers({page:p,perPage:100});if(error)throw error;found=data.users.find(u=>(u.email||"").toLowerCase()===email)||null;if(found||data.users.length<100)break;}if(!found)return json({error:"لا يوجد حساب بهذا البريد الإلكتروني"},404);recipient=found.id;}
      if(!title||title.length>160||!body||body.length>5000)return json({error:"العنوان أو نص الرسالة غير صحيح"},400);
      const {data,error}=await db.from("app_messages").insert({recipient_user_id:recipient,title,body,message_type:"info",created_by:ud.user.id}).select().single();if(error)throw error;return json({message:data});
    }
    if(action==="list_messages"){const {data,error}=await db.from("app_messages").select("*").order("created_at",{ascending:false}).limit(200);if(error)throw error;return json({messages:data||[]});}
    return json({error:`إجراء غير معروف: ${action}`},400);
  }catch(e){console.error("admin-subscriptions",e);return json({error:e instanceof Error?e.message:"حدث خطأ في الخادم"},500);}
});
