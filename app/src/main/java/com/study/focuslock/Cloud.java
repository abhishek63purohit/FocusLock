package com.study.focuslock;

import android.content.Context;
import android.content.SharedPreferences;
import android.os.Handler;
import android.os.Looper;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.net.URLEncoder;
import java.security.SecureRandom;
import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Calendar;
import java.util.Date;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

/**
 * Groups, over Firebase's web API (anonymous sign-in and Firestore). The only things ever sent are
 * a nickname, an avatar number and focus minutes. Methods that use the network run on {@link #IO}.
 */
final class Cloud {
    static final String NICK = "[A-Za-z][A-Za-z ]{0,10}[A-Za-z]";
    static final String GROUP_NAME = "(?!.*[0-9]{4})[A-Za-z0-9][A-Za-z0-9 ]{1,18}[A-Za-z0-9]";
    static final ExecutorService IO = Executors.newSingleThreadExecutor();
    private static final String LETTERS = "ABCDEFGHJKLMNPQRSTUVWXYZ23456789";

    private static String token;
    private static long tokenUntil;

    static final class Failure extends IOException {
        final int status;
        Failure(int status, String message) {
            super(message);
            this.status = status;
        }
    }

    static final class Group {
        String code, name;
        boolean mine, open;
    }

    static final class Member {
        String uid, nick;
        int avatar, today, total;
    }

    interface Job<T> { T run() throws Exception; }

    interface Done<T> { void done(T result, String error); }

    /** Runs network work in the background and reports back on the screen's thread. */
    static <T> void run(Job<T> job, Done<T> done) {
        IO.execute(() -> {
            T result = null;
            String error = null;
            try {
                result = job.run();
            } catch (Failure f) {
                error = f.getMessage();   // says what the server refused, which helps when setting up
            } catch (IOException e) {
                error = "No internet. Your focus time is saved and will be sent later.";
            } catch (Exception e) {
                error = "Something went wrong. Please try again.";
            }
            final T r = result;
            final String why = error;
            new Handler(Looper.getMainLooper()).post(() -> done.done(r, why));
        });
    }

    static boolean ready(Context c) {
        return !c.getString(R.string.fb_api_key).isEmpty() && !c.getString(R.string.fb_project).isEmpty();
    }

    private static SharedPreferences prefs(Context c) { return Store.prefs(c); }

    static String nick(Context c) { return prefs(c).getString("g_nick", ""); }

    static int avatar(Context c) { return prefs(c).getInt("g_avatar", 0); }

    static String uid(Context c) { return prefs(c).getString("g_uid", ""); }

    static void profile(Context c, String nick, int avatar) {
        prefs(c).edit().putString("g_nick", nick).putInt("g_avatar", avatar).remove("g_sent").apply();
    }

    static List<Group> groups(Context c) {
        List<Group> list = new ArrayList<>();
        for (String s : prefs(c).getStringSet("g_groups", new HashSet<String>())) {
            String[] p = s.split("\t");
            if (p.length != 4) continue;
            Group g = new Group();
            g.code = p[0];
            g.name = p[1];
            g.mine = p[2].equals("1");
            g.open = p[3].equals("1");
            list.add(g);
        }
        java.util.Collections.sort(list, (a, b) -> a.name.compareToIgnoreCase(b.name));
        return list;
    }

    private static void remember(Context c, String code, Group add) {
        Set<String> set = new HashSet<>();
        for (Group g : groups(c)) if (!g.code.equals(code)) set.add(line(g));
        if (add != null) set.add(line(add));
        prefs(c).edit().putStringSet("g_groups", set).remove("g_sent").apply();
    }

    private static String line(Group g) {
        return g.code + "\t" + g.name + "\t" + (g.mine ? "1" : "0") + "\t" + (g.open ? "1" : "0");
    }

    // ---------------- web requests ----------------

    private static String http(String method, String url, String body, String type, String auth)
            throws IOException {
        HttpURLConnection h = (HttpURLConnection) new URL(url).openConnection();
        try {
            h.setRequestMethod(method);
            h.setConnectTimeout(10000);
            h.setReadTimeout(15000);
            if (auth != null) h.setRequestProperty("Authorization", "Bearer " + auth);
            if (body != null) {
                h.setDoOutput(true);
                h.setRequestProperty("Content-Type", type);
                try (OutputStream out = h.getOutputStream()) {
                    out.write(body.getBytes("UTF-8"));
                }
            }
            int status = h.getResponseCode();
            InputStream in = status < 300 ? h.getInputStream() : h.getErrorStream();
            java.io.ByteArrayOutputStream all = new java.io.ByteArrayOutputStream();
            if (in != null) {
                byte[] buffer = new byte[4096];
                for (int n; (n = in.read(buffer)) > 0; ) all.write(buffer, 0, n);
                in.close();
            }
            String text = all.toString("UTF-8");
            if (status >= 300) {
                String message = "Server error " + status;
                try {
                    message += ": " + new JSONObject(text).getJSONObject("error").getString("message");
                } catch (JSONException ignored) {
                    // keep the number
                }
                throw new Failure(status, message);
            }
            return text;
        } finally {
            h.disconnect();
        }
    }

    /** Signs in anonymously the first time, then keeps the same identity. */
    private static synchronized String token(Context c) throws IOException, JSONException {
        if (token != null && Engine.now() < tokenUntil) return token;
        String key = c.getString(R.string.fb_api_key), refresh = prefs(c).getString("g_refresh", null);
        if (refresh == null) {
            JSONObject r = new JSONObject(http("POST",
                    "https://identitytoolkit.googleapis.com/v1/accounts:signUp?key=" + key,
                    "{\"returnSecureToken\":true}", "application/json", null));
            token = r.getString("idToken");
            prefs(c).edit().putString("g_refresh", r.getString("refreshToken"))
                    .putString("g_uid", r.getString("localId")).apply();
        } else {
            JSONObject r = new JSONObject(http("POST", "https://securetoken.googleapis.com/v1/token?key=" + key,
                    "grant_type=refresh_token&refresh_token=" + URLEncoder.encode(refresh, "UTF-8"),
                    "application/x-www-form-urlencoded", null));
            token = r.getString("id_token");
            prefs(c).edit().putString("g_refresh", r.getString("refresh_token")).apply();
        }
        tokenUntil = Engine.now() + 50 * Session.MINUTE;
        return token;
    }

    private static String base(Context c) {
        return "https://firestore.googleapis.com/v1/projects/" + c.getString(R.string.fb_project)
                + "/databases/(default)/documents";
    }

    private static String call(Context c, String method, String path, JSONObject body)
            throws IOException, JSONException {
        String auth = token(c);
        return http(method, base(c) + path, body == null ? null : body.toString(), "application/json", auth);
    }

    private static JSONObject str(String v) throws JSONException { return new JSONObject().put("stringValue", v); }

    private static JSONObject num(long v) throws JSONException {
        return new JSONObject().put("integerValue", String.valueOf(v));
    }

    private static String get(JSONObject fields, String name) {
        JSONObject v = fields.optJSONObject(name);
        return v == null ? "" : v.optString("stringValue", v.optString("integerValue", ""));
    }

    private static int number(JSONObject fields, String name) {
        try {
            return Integer.parseInt(get(fields, name));
        } catch (NumberFormatException e) {
            return 0;
        }
    }

    // ---------------- focus time ----------------

    private static String day(Calendar cal) {
        return new SimpleDateFormat("yyyyMMdd", Locale.US).format(new Date(cal.getTimeInMillis()));
    }

    private static Calendar monday() {
        Calendar cal = Calendar.getInstance();
        cal.set(Calendar.HOUR_OF_DAY, 12);
        cal.add(Calendar.DAY_OF_MONTH, -((cal.get(Calendar.DAY_OF_WEEK) + 5) % 7));
        return cal;
    }

    /** My entry, worked out from the focus time already saved on the phone, so nothing gets lost offline. */
    private static JSONObject mine(Context c) throws JSONException {
        Calendar now = Calendar.getInstance(), at = monday();
        long today = 0, total = 0;
        for (int i = 0; i < 7; i++) {
            long minutes = Math.min(960, Store.stat(c, "focus", at.getTimeInMillis()) / Session.MINUTE);
            total += minutes;
            if (day(at).equals(day(now))) {
                today = minutes;
                break;
            }
            at.add(Calendar.DAY_OF_MONTH, 1);
        }
        return new JSONObject().put("fields", new JSONObject().put("nick", str(nick(c)))
                .put("avatar", num(avatar(c))).put("day", str(day(now))).put("today", num(today))
                .put("week", str(day(monday()))).put("total", num(Math.min(6720, total))));
    }

    /** Sends my latest time to every group I am in. Does nothing if it has not changed. */
    static boolean sync(Context c) throws IOException, JSONException {
        if (!ready(c) || nick(c).isEmpty() || groups(c).isEmpty()) return false;
        JSONObject entry = mine(c);
        if (entry.toString().equals(prefs(c).getString("g_sent", ""))) return false;
        token(c);
        for (Group g : groups(c)) {
            try {
                call(c, "PATCH", "/groups/" + g.code + "/members/" + uid(c) + "?currentDocument.exists=true", entry);
            } catch (Failure f) {
                if (f.status != 404 && f.status != 403) throw f;
                remember(c, g.code, null);   // removed, or the group was deleted
            }
        }
        prefs(c).edit().putString("g_sent", entry.toString()).apply();
        return true;
    }

    // ---------------- groups ----------------

    private static void enter(Context c, String code) throws IOException, JSONException {
        token(c);
        call(c, "PATCH", "/groups/" + code + "/members/" + uid(c), mine(c));
    }

    private static void onlyOne(Context c) throws Failure {
        if (!groups(c).isEmpty()) throw new Failure(409, "Exit your group first. One group at a time.");
    }

    static String create(Context c, String name, boolean open) throws IOException, JSONException {
        onlyOne(c);
        SecureRandom random = new SecureRandom();
        StringBuilder code = new StringBuilder();
        for (int i = 0; i < 6; i++) code.append(LETTERS.charAt(random.nextInt(LETTERS.length())));
        token(c);
        call(c, "POST", "/groups?documentId=" + code, new JSONObject().put("fields", new JSONObject()
                .put("name", str(name)).put("public", new JSONObject().put("booleanValue", open))
                .put("owner", str(uid(c)))));
        Group g = new Group();
        g.code = code.toString();
        g.name = name;
        g.mine = true;
        g.open = open;
        remember(c, g.code, g);
        enter(c, g.code);
        return g.code;
    }

    static String join(Context c, String code) throws IOException, JSONException {
        onlyOne(c);
        JSONObject fields;
        try {
            fields = new JSONObject(call(c, "GET", "/groups/" + code, null)).getJSONObject("fields");
        } catch (Failure f) {
            if (f.status == 404) throw new Failure(404, "No group has that code.");
            throw f;
        }
        enter(c, code);
        Group g = new Group();
        g.code = code;
        g.name = get(fields, "name");
        g.mine = get(fields, "owner").equals(uid(c));
        g.open = fields.optJSONObject("public") != null && fields.optJSONObject("public").optBoolean("booleanValue");
        remember(c, code, g);
        return code;
    }

    static List<Group> browse(Context c) throws IOException, JSONException {
        JSONObject filter = new JSONObject().put("fieldFilter", new JSONObject()
                .put("field", new JSONObject().put("fieldPath", "public")).put("op", "EQUAL")
                .put("value", new JSONObject().put("booleanValue", true)));
        JSONObject query = new JSONObject().put("structuredQuery", new JSONObject()
                .put("from", new JSONArray().put(new JSONObject().put("collectionId", "groups")))
                .put("where", filter).put("limit", 30));
        JSONArray found = new JSONArray(call(c, "POST", ":runQuery", query));
        List<Group> list = new ArrayList<>();
        for (int i = 0; i < found.length(); i++) {
            JSONObject doc = found.getJSONObject(i).optJSONObject("document");
            if (doc == null) continue;
            Group g = new Group();
            g.code = doc.getString("name").substring(doc.getString("name").lastIndexOf('/') + 1);
            g.name = get(doc.getJSONObject("fields"), "name");
            list.add(g);
        }
        return list;
    }

    static List<Member> members(Context c, String code) throws IOException, JSONException {
        JSONArray docs;
        try {
            call(c, "GET", "/groups/" + code, null);   // gone if its creator left
        } catch (Failure f) {
            if (f.status != 404) throw f;
            remember(c, code, null);
            throw new Failure(404, "This group was deleted by its creator.");
        }
        try {
            docs = new JSONObject(call(c, "GET", "/groups/" + code + "/members?pageSize=100", null))
                    .optJSONArray("documents");
        } catch (Failure f) {
            if (f.status == 403) remember(c, code, null);
            throw f;
        }
        String today = day(Calendar.getInstance()), week = day(monday());
        List<Member> list = new ArrayList<>();
        for (int i = 0; docs != null && i < docs.length(); i++) {
            JSONObject doc = docs.getJSONObject(i), f = doc.getJSONObject("fields");
            Member m = new Member();
            m.uid = doc.getString("name").substring(doc.getString("name").lastIndexOf('/') + 1);
            m.nick = get(f, "nick");
            m.avatar = Math.max(0, number(f, "avatar"));
            m.today = get(f, "day").equals(today) ? number(f, "today") : 0;
            m.total = get(f, "week").equals(week) ? number(f, "total") : 0;
            list.add(m);
        }
        return list;
    }

    static void remove(Context c, String code, String who) throws IOException, JSONException {
        call(c, "DELETE", "/groups/" + code + "/members/" + who, null);
    }

    /** Leaving a group you own deletes it, so no group is left without someone in charge. */
    static void leave(Context c, Group g) throws IOException, JSONException {
        try {
            remove(c, g.code, uid(c));
            if (g.mine) call(c, "DELETE", "/groups/" + g.code, null);
        } catch (Failure f) {
            if (f.status != 404 && f.status != 403) throw f;
        }
        remember(c, g.code, null);
    }

    static void deleteEverything(Context c) throws IOException, JSONException {
        for (Group g : groups(c)) leave(c, g);
        if (prefs(c).getString("g_refresh", null) != null) {
            http("POST", "https://identitytoolkit.googleapis.com/v1/accounts:delete?key="
                    + c.getString(R.string.fb_api_key), new JSONObject().put("idToken", token(c)).toString(),
                    "application/json", null);
        }
        token = null;
        prefs(c).edit().remove("g_nick").remove("g_avatar").remove("g_uid").remove("g_refresh")
                .remove("g_groups").remove("g_sent").apply();
    }
}
