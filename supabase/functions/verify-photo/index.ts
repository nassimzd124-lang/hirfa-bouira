// Optional Supabase Edge Function: verify-photo
// Deploy with: supabase functions deploy verify-photo
// No third-party secret keys are ever shipped inside the Android APK.
// Returns: { status: "verified" | "needs_review" | "rejected_ai", reason: string, confidence: number }

import { serve } from "https://deno.land/std@0.224.0/http/server.ts";

interface VerifyRequest {
  imageUrl?: string;
  width?: number;
  height?: number;
  exifSoftware?: string;
  hasCameraMetadata?: boolean;
  localEdgeVariance?: number;
  localSmoothingRatio?: number;
}

const AI_SOFTWARE_PATTERNS = [
  "midjourney",
  "dall-e",
  "dalle",
  "stable diffusion",
  "automatic1111",
  "comfyui",
  "firefly",
  "flux",
  "leonardo",
  "ideogram",
  "bing image creator",
  "imagen",
  "generative",
];

serve(async (req) => {
  if (req.method === "OPTIONS") {
    return new Response("ok", {
      headers: {
        "Access-Control-Allow-Origin": "*",
        "Access-Control-Allow-Headers": "authorization, x-client-info, apikey, content-type",
      },
    });
  }

  try {
    const body: VerifyRequest = await req.json();
    const software = (body.exifSoftware ?? "").toLowerCase();

    if (AI_SOFTWARE_PATTERNS.some((tag) => software.includes(tag))) {
      return json({
        status: "rejected_ai",
        reason: "تم رصد وسم برنامج توليد صور بالذكاء الاصطناعي في بيانات الصورة.",
        confidence: 0.96,
      });
    }

    // Optional future server-side provider hook via Deno.env.get("VISION_API_KEY")
    // Keep external API keys strictly server-side here.
    const variance = body.localEdgeVariance ?? 0.5;
    const smoothing = body.localSmoothingRatio ?? 0.2;

    if (smoothing > 0.82 && variance < 0.14 && !body.hasCameraMetadata) {
      return json({
        status: "needs_review",
        reason: "تبدو الصورة ناعمة بشكل غير اعتيادي دون بيانات كاميرا؛ ستظهر للمراجعة بدل الحظر المباشر.",
        confidence: 0.62,
      });
    }

    if (body.hasCameraMetadata && variance >= 0.12) {
      return json({
        status: "verified",
        reason: "صورة حقيقية موثقة ببيانات الكاميرا والحدة الطبيعية.",
        confidence: 0.91,
      });
    }

    return json({
      status: "needs_review",
      reason: "تم قبول الصورة مؤقتاً بحالة مراجعة (قد تكون معدلة أو مرسلة عبر تطبيق مراسلة).",
      confidence: 0.55,
    });
  } catch (_err) {
    return json({ status: "needs_review", reason: "تعذر إكمال الفحص الخادمي الآن.", confidence: 0.0 }, 200);
  }
});

function json(payload: unknown, status = 200) {
  return new Response(JSON.stringify(payload), {
    status,
    headers: {
      "Content-Type": "application/json",
      "Access-Control-Allow-Origin": "*",
    },
  });
}
