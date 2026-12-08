# Facebook Araştırma Ajanı

Herkese açık Facebook **sayfalarını** (işletme, marka, kurum) Meta'nın resmi Graph API'si ile inceleyip Claude ile Türkçe rapor yazan ajan.

- Bireysel profilleri izlemez, yorum yapanları profillemez.
- Facebook'a tarayıcıyla girip sayfa kazımaz (Facebook kurallarına aykırı, hesap kapatılabilir).
- Facebook **grupları** desteklenmez: Meta, Groups API'sini kaldırdı.

## Kurulum
```bash
cd tools/facebook-arastirma
npm install
ant auth login            # veya: export ANTHROPIC_API_KEY=...
export FB_ACCESS_TOKEN=...
```

### Facebook erişim anahtarı
1. https://developers.facebook.com adresinde bir uygulama (App) oluşturun.
2. Graph API Explorer'dan bir erişim anahtarı alın.
3. Başkalarına ait sayfaları okumak için uygulamanın **Page Public Content Access** / **Page Public Metadata Access** özellikleri için Meta incelemesinden geçmesi gerekir. Onay yoksa yalnızca kendi yönettiğiniz sayfalar okunabilir.

## Kullanım
```bash
node ajan.js "kahvedunyasi ve starbuckstr sayfalarını son 20 paylaşımına göre karşılaştır"
```
Rapor ekrana yazılır ve `rapor-<tarih>.md` dosyasına kaydedilir.

## Araçlar
| Araç | Ne yapar |
|---|---|
| `sayfa_ara` | Anahtar kelimeyle sayfa arar (ek izin gerekir) |
| `sayfa_bilgisi` | Ad, kategori, açıklama, takipçi sayısı |
| `sayfa_paylasimlari` | Son paylaşımlar ve tepki/yorum/paylaşım sayıları |

Model: `claude-opus-5-5`. Model bir talebi reddederse sunucu tarafında otomatik yedek modele geçilir (`fallbacks: "default"`).
