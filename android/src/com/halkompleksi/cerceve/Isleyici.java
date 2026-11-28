package com.halkompleksi.cerceve;

import android.app.Notification;
import android.app.NotificationManager;
import android.app.PendingIntent;
import android.app.Service;
import android.content.Context;
import android.content.Intent;
import android.os.IBinder;
import android.os.PowerManager;

/**
 * Video işlenirken uygulama arka plana alınsa da süreç kapanmasın diye çalışan ön plan servisi.
 * Bildirimde yüzde ilerlemeyi gösterir; iş bitince ayrı bir "hazır" bildirimi gönderir.
 */
public class Isleyici extends Service {
  static final int ILERLEME = 1;
  private static int bitisNo = 100;
  private PowerManager.WakeLock kilit;

  static void ilerleme(Context c, String ad, int yuzde, int no, int toplam) {
    c.startService(new Intent(c, Isleyici.class).putExtra("ad", ad).putExtra("yuzde", yuzde)
        .putExtra("no", no).putExtra("toplam", toplam));
  }

  static void bitti(Context c, String ad, String hata, int kalan) {
    NotificationManager nm = (NotificationManager) c.getSystemService(NOTIFICATION_SERVICE);
    boolean ok = hata == null || hata.isEmpty();
    nm.notify(bitisNo++, temel(c)
        .setContentTitle(ok ? "Video hazır ✅" : "Video işlenemedi")
        .setContentText(ok ? ad + " paylaşılmaya hazır. Dokunup paylaşın." : hata)
        .setAutoCancel(true).setDefaults(Notification.DEFAULT_ALL)
        .setPriority(Notification.PRIORITY_HIGH).build());
    if (kalan == 0) c.stopService(new Intent(c, Isleyici.class));
  }

  private static Notification.Builder temel(Context c) {
    Intent ac = new Intent(c, Ana.class).setFlags(Intent.FLAG_ACTIVITY_SINGLE_TOP | Intent.FLAG_ACTIVITY_REORDER_TO_FRONT);
    return new Notification.Builder(c).setSmallIcon(android.R.drawable.ic_menu_slideshow)
        .setContentIntent(PendingIntent.getActivity(c, 0, ac, PendingIntent.FLAG_UPDATE_CURRENT | 0x04000000 /* IMMUTABLE */));
  }

  @Override public int onStartCommand(Intent i, int f, int id) {
    if (kilit == null) {
      kilit = ((PowerManager) getSystemService(POWER_SERVICE)).newWakeLock(PowerManager.PARTIAL_WAKE_LOCK, "halkompleksi:isleme");
      kilit.acquire(3 * 60 * 60 * 1000L);
    }
    int y = i == null ? 0 : i.getIntExtra("yuzde", 0), no = i == null ? 1 : i.getIntExtra("no", 1), top = i == null ? 1 : i.getIntExtra("toplam", 1);
    String ad = i == null ? "" : i.getStringExtra("ad");
    Notification n = temel(this)
        .setContentTitle("Video işleniyor %" + y + (top > 1 ? "  (" + no + "/" + top + ")" : ""))
        .setContentText(ad).setProgress(100, y, false).setOngoing(true).setOnlyAlertOnce(true).build();
    startForeground(ILERLEME, n);
    return START_NOT_STICKY;
  }

  @Override public void onDestroy() { if (kilit != null && kilit.isHeld()) kilit.release(); stopForeground(true); super.onDestroy(); }
  @Override public IBinder onBind(Intent i) { return null; }
}
