package io.github.boardsfam.vakantieplanner;

import android.app.AlarmManager;
import android.app.Notification;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.PendingIntent;
import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import org.json.JSONArray;
import org.json.JSONObject;

/** Bewaart de geplande meldingen. Er staat steeds één wekker: die van de eerstvolgende melding. */
public class Notify extends BroadcastReceiver {
    private static final String CHANNEL = "vakantie";
    private static final long HALF_DAY = 12 * 3600_000L;

    @Override public void onReceive(Context c, Intent i) { next(c); }

    static synchronized void plan(Context c, String json) {
        try { new JSONArray(json); } catch (Exception e) { return; }
        c.getSharedPreferences("meldingen", 0).edit().putString("lijst", json).apply();
        next(c);
    }

    /** Toont wat nu aan de beurt is en zet de wekker voor wat daarna komt. */
    private static synchronized void next(Context c) {
        JSONArray keep = new JSONArray();
        long now = System.currentTimeMillis(), first = Long.MAX_VALUE;
        try {
            JSONArray all = new JSONArray(c.getSharedPreferences("meldingen", 0).getString("lijst", "[]"));
            for (int n = 0; n < all.length(); n++) {
                JSONObject o = all.getJSONObject(n);
                long at = o.getLong("at");
                if (at > now) { keep.put(o); first = Math.min(first, at); }
                else if (now - at < HALF_DAY) show(c, o.optString("title"), o.optString("text"), (int) (at / 1000) * 31 + o.optString("title").hashCode());
            }
        } catch (Exception e) { return; }
        c.getSharedPreferences("meldingen", 0).edit().putString("lijst", keep.toString()).apply();
        AlarmManager a = c.getSystemService(AlarmManager.class);
        PendingIntent p = PendingIntent.getBroadcast(c, 0, new Intent(c, Notify.class), PendingIntent.FLAG_IMMUTABLE | PendingIntent.FLAG_UPDATE_CURRENT);
        if (first == Long.MAX_VALUE) a.cancel(p); else a.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, first, p);
    }

    private static void show(Context c, String title, String text, int id) {
        NotificationManager m = c.getSystemService(NotificationManager.class);
        m.createNotificationChannel(new NotificationChannel(CHANNEL, "Herinneringen", NotificationManager.IMPORTANCE_DEFAULT));
        PendingIntent open = PendingIntent.getActivity(c, 0, new Intent(c, MainActivity.class).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK), PendingIntent.FLAG_IMMUTABLE);
        m.notify(id, new Notification.Builder(c, CHANNEL).setSmallIcon(R.drawable.melding).setColor(c.getColor(R.color.blue)).setContentTitle(title).setContentText(text)
            .setVisibility(Notification.VISIBILITY_PRIVATE).setContentIntent(open).setAutoCancel(true).build());
    }
}
