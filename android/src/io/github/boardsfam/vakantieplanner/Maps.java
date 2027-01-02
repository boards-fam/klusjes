package io.github.boardsfam.vakantieplanner;

import android.net.Uri;
import java.net.HttpURLConnection;
import java.net.URL;

/** Volgt een korte deellink van Google Maps tot de volledige link, waar naam en adres in staan. */
final class Maps {
    private Maps() {}

    static boolean google(Uri u) {
        String h = u.getHost();
        return "https".equals(u.getScheme()) && h != null && (h.equals("goo.gl") || h.endsWith(".goo.gl") || h.matches("([a-z-]+\\.)*google\\.[a-z]{2,3}(\\.[a-z]{2})?"));
    }

    static boolean done(Uri u) {
        String p = u.getPath() == null ? "" : u.getPath();
        return !u.getHost().endsWith("goo.gl") && (p.startsWith("/maps/place/") || p.startsWith("/maps/search/") || u.isHierarchical() && u.getQueryParameter("q") != null);
    }

    static String follow(String link) {
        Uri u = Uri.parse(link);
        for (int n = 0; n < 6 && google(u) && !done(u); n++) {
            if (u.getHost().startsWith("consent.")) {
                String to = u.getQueryParameter("continue");
                if (to == null || !google(Uri.parse(to))) break;
                u = Uri.parse(to);
                continue;
            }
            HttpURLConnection c = null;
            try {
                c = (HttpURLConnection) new URL(u.toString()).openConnection();
                c.setInstanceFollowRedirects(false);
                c.setConnectTimeout(5000);
                c.setReadTimeout(5000);
                c.setRequestProperty("User-Agent", "Mozilla/5.0");
                String to = c.getHeaderField("Location");
                if (c.getResponseCode() / 100 != 3 || to == null) break;
                Uri next = Uri.parse(new URL(new URL(u.toString()), to).toString());
                if (!google(next)) break;
                u = next;
            } catch (Exception e) { break; } finally { if (c != null) c.disconnect(); }
        }
        return u.toString();
    }
}
