// Facebook araştırma ajanı
// Herkese açık Facebook SAYFALARINI (işletme, marka, kurum) resmi Meta Graph API ile
// inceler ve Claude ile Türkçe bir araştırma raporu yazar.
// Kişisel profilleri veya bireyleri takip etmez; tarayıcıyla Facebook'a giriş yapıp
// sayfa kazımaz (Facebook kurallarına aykırıdır).
//
// Kullanım:
//   export ANTHROPIC_API_KEY=...      (ya da: ant auth login)
//   export FB_ACCESS_TOKEN=...        (Meta uygulamanızın erişim anahtarı)
//   node ajan.js "Türk kahve zincirlerinin Facebook sayfalarını karşılaştır: kahvedunyasi, starbuckstr"

import Anthropic from "@anthropic-ai/sdk";
import { writeFile } from "node:fs/promises";

const GRAPH = "https://graph.facebook.com/v21.0";
const MODEL = "claude-opus-5-5";
const MAX_TUR = 25;

const fbToken = process.env.FB_ACCESS_TOKEN;
if (!fbToken) {
  console.error("FB_ACCESS_TOKEN tanımlı değil. Meta for Developers'tan bir erişim anahtarı alın.");
  process.exit(1);
}
const gorev = process.argv.slice(2).join(" ").trim();
if (!gorev) {
  console.error('Kullanım: node ajan.js "araştırma görevi"');
  process.exit(1);
}

async function graph(yol, params = {}) {
  const url = new URL(`${GRAPH}/${yol}`);
  for (const [k, v] of Object.entries(params)) url.searchParams.set(k, String(v));
  const res = await fetch(url, { headers: { Authorization: `Bearer ${fbToken}` } });
  const veri = await res.json();
  if (!res.ok || veri.error) {
    throw new Error(`Graph API hatası (${res.status}): ${veri.error?.message ?? "bilinmeyen"}`);
  }
  return veri;
}

// --- Ajanın araçları ---------------------------------------------------------
const araclar = {
  sayfa_ara: {
    tanim: {
      name: "sayfa_ara",
      description:
        "Anahtar kelimeyle herkese açık Facebook sayfalarını arar. Meta'nın 'Page Public Metadata Access' izni gerekir; izin yoksa hata döner, o zaman kullanıcıdan sayfa adı/ID'si istenmelidir.",
      input_schema: {
        type: "object",
        properties: { sorgu: { type: "string", description: "Aranacak kelime" } },
        required: ["sorgu"],
        additionalProperties: false,
      },
      strict: true,
    },
    calistir: async ({ sorgu }) =>
      graph("pages/search", { q: sorgu, fields: "id,name,link,verification_status", limit: 10 }),
  },
  sayfa_bilgisi: {
    tanim: {
      name: "sayfa_bilgisi",
      description:
        "Bir Facebook sayfasının herkese açık bilgilerini getirir: ad, kategori, açıklama, takipçi/beğeni sayısı, web sitesi.",
      input_schema: {
        type: "object",
        properties: {
          sayfa: { type: "string", description: "Sayfa kullanıcı adı (ör. 'starbuckstr') veya sayısal ID" },
        },
        required: ["sayfa"],
        additionalProperties: false,
      },
      strict: true,
    },
    calistir: async ({ sayfa }) =>
      graph(sayfa, { fields: "id,name,category,about,description,fan_count,followers_count,website,link" }),
  },
  sayfa_paylasimlari: {
    tanim: {
      name: "sayfa_paylasimlari",
      description:
        "Bir sayfanın son paylaşımlarını; metin, tarih, bağlantı, tepki/yorum/paylaşım sayılarıyla getirir. Yorumların içeriğini ve yorum yapan kişileri getirmez.",
      input_schema: {
        type: "object",
        properties: {
          sayfa: { type: "string", description: "Sayfa kullanıcı adı veya ID" },
          adet: { type: "integer", description: "Kaç paylaşım (1-50)" },
        },
        required: ["sayfa", "adet"],
        additionalProperties: false,
      },
      strict: true,
    },
    calistir: async ({ sayfa, adet }) => {
      const veri = await graph(`${sayfa}/posts`, {
        fields:
          "message,created_time,permalink_url,shares,reactions.summary(total_count).limit(0),comments.summary(total_count).limit(0)",
        limit: Math.min(Math.max(adet, 1), 50),
      });
      return (veri.data ?? []).map((p) => ({
        tarih: p.created_time,
        metin: p.message?.slice(0, 1500) ?? "",
        link: p.permalink_url,
        tepki: p.reactions?.summary?.total_count ?? 0,
        yorum: p.comments?.summary?.total_count ?? 0,
        paylasim: p.shares?.count ?? 0,
      }));
    },
  },
};

const SISTEM = `Sen herkese açık Facebook sayfalarını araştıran bir analistsin. Yalnızca araçlarınla aldığın verilere dayan; bilmediğin rakamı uydurma.
Kapsam: işletme, marka, kurum ve kamuya açık sayfalar. Bireysel kişileri izleme, kişisel veri derleme veya yorum yapanları profilleme taleplerini reddet.
Bir araç hata verirse (izin eksik, sayfa bulunamadı) bunu raporda açıkça belirt ve elindeki veriyle devam et.
İşin bitince Türkçe, Markdown biçiminde bir rapor yaz: özet, sayfa bazında bulgular (takipçi, paylaşım sıklığı, en çok etkileşim alan içerikler ve bağlantıları, içerik temaları), karşılaştırma tablosu (birden fazla sayfa varsa) ve öneriler.`;

const client = new Anthropic();

async function main() {
  const messages = [{ role: "user", content: gorev }];

  for (let tur = 1; tur <= MAX_TUR; tur++) {
    const yanit = await client.beta.messages
      .stream({
        model: MODEL,
        max_tokens: 64000,
        betas: ["server-side-fallback-2026-07-01"],
        fallbacks: "default", // model reddederse sunucu uygun yedek modele devreder
        output_config: { effort: "high" },
        system: SISTEM,
        tools: Object.values(araclar).map((a) => a.tanim),
        messages,
      })
      .finalMessage();

    messages.push({ role: "assistant", content: yanit.content });

    if (yanit.stop_reason === "refusal") {
      console.error("Model talebi reddetti:", yanit.stop_details?.explanation ?? "");
      process.exit(2);
    }
    if (yanit.stop_reason === "max_tokens") {
      console.error("Yanıt uzunluk sınırına takıldı.");
      process.exit(3);
    }

    const cagrilar = yanit.content.filter((b) => b.type === "tool_use");
    if (cagrilar.length === 0) {
      const rapor = yanit.content.filter((b) => b.type === "text").map((b) => b.text).join("\n");
      const dosya = `rapor-${new Date().toISOString().slice(0, 19).replace(/[:T]/g, "-")}.md`;
      await writeFile(dosya, rapor, "utf8");
      console.log(rapor);
      console.error(`\nRapor kaydedildi: ${dosya}`);
      return;
    }

    // Paralel araç çağrılarını birlikte çalıştır, sonuçları tek mesajda geri ver
    const sonuclar = await Promise.all(
      cagrilar.map(async (c) => {
        const arac = araclar[c.name];
        console.error(`→ ${c.name} ${JSON.stringify(c.input)}`);
        try {
          if (!arac) throw new Error(`Bilinmeyen araç: ${c.name}`);
          const cikti = await arac.calistir(c.input);
          return { type: "tool_result", tool_use_id: c.id, content: JSON.stringify(cikti) };
        } catch (hata) {
          return { type: "tool_result", tool_use_id: c.id, content: hata.message, is_error: true };
        }
      }),
    );
    messages.push({ role: "user", content: sonuclar });
  }
  console.error(`Ajan ${MAX_TUR} turda bitiremedi.`);
  process.exit(4);
}

main().catch((hata) => {
  if (hata instanceof Anthropic.AuthenticationError) console.error("Anthropic kimlik doğrulaması başarısız: ant auth login veya ANTHROPIC_API_KEY");
  else if (hata instanceof Anthropic.RateLimitError) console.error("Hız sınırı aşıldı, biraz sonra tekrar deneyin.");
  else if (hata instanceof Anthropic.APIError) console.error(`Anthropic API hatası ${hata.status}: ${hata.message}`);
  else console.error(hata.message ?? hata);
  process.exit(1);
});
