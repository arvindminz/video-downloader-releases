// Unified Cloudflare Worker — deploy identically to app-telemetry/src/index.js and src/index.js
// Deploy: npx wrangler deploy
// Optional admin lock: npx wrangler secret put ADMIN_KEY

export default {
  async fetch(request, env) {
    const url = new URL(request.url);

    const PUBLIC_CORS = {
      "Access-Control-Allow-Origin": "*",
      "Access-Control-Allow-Methods": "POST, GET, OPTIONS",
      "Access-Control-Allow-Headers": "Content-Type"
    };

    function jsonResponse(payload, status = 200, cors = true) {
      const headers = { "Content-Type": "application/json; charset=UTF-8" };
      if (cors) Object.assign(headers, PUBLIC_CORS);
      return new Response(JSON.stringify(payload), { status, headers });
    }

    function escapeHtml(str) {
      if (str === null || str === undefined) return "";
      return String(str)
        .replace(/&/g, "&amp;")
        .replace(/</g, "&lt;")
        .replace(/>/g, "&gt;")
        .replace(/"/g, "&quot;")
        .replace(/'/g, "&#039;");
    }

    function safeHttpUrl(urlStr) {
      if (!urlStr) return "";
      const str = String(urlStr).trim();
      if (!str.startsWith("http://") && !str.startsWith("https://")) return "";
      return str;
    }

    function getDynamicDownloadUrl(versionName, rawUrl) {
      const cleanVer = versionName ? (versionName.startsWith("v") ? versionName : "v" + versionName) : "v1.2.0";
      const validated = safeHttpUrl(rawUrl);
      if (validated) return validated;
      return "https://github.com/arvindminz/video-downloader-releases/releases/download/" + cleanVer + "/VideoDownloader." + cleanVer + ".apk";
    }

    // ── Optional ADMIN_KEY Auth Helpers (Web Crypto HMAC-SHA256) ──
    const ADMIN_COOKIE = "vd_admin_session";

    function constantTimeEqual(a, b) {
      const enc = new TextEncoder();
      const bufA = enc.encode(String(a || ""));
      const bufB = enc.encode(String(b || ""));
      if (bufA.length !== bufB.length) return false;
      let diff = 0;
      for (let i = 0; i < bufA.length; i++) diff |= bufA[i] ^ bufB[i];
      return diff === 0;
    }

    async function signSessionToken(secret) {
      const enc = new TextEncoder();
      const key = await crypto.subtle.importKey(
        "raw", enc.encode(secret), { name: "HMAC", hash: "SHA-256" }, false, ["sign"]
      );
      const sig = await crypto.subtle.sign("HMAC", key, enc.encode("vd-admin-v1"));
      return Array.from(new Uint8Array(sig)).map(b => b.toString(16).padStart(2, "0")).join("");
    }

    function getCookieValue(cookieHeader, name) {
      if (!cookieHeader) return "";
      const parts = cookieHeader.split(";");
      for (const p of parts) {
        const idx = p.indexOf("=");
        if (idx === -1) continue;
        if (p.slice(0, idx).trim() === name) return decodeURIComponent(p.slice(idx + 1).trim());
      }
      return "";
    }

    async function isAdminAuthorized(req) {
      const adminKey = (env.ADMIN_KEY || "").trim();
      if (!adminKey) return true; // Open mode when ADMIN_KEY secret is not configured
      const authHeader = req.headers.get("Authorization") || "";
      if (authHeader.startsWith("Bearer ")) {
        const token = authHeader.slice(7).trim();
        if (constantTimeEqual(token, adminKey)) return true;
      }
      const cookieToken = getCookieValue(req.headers.get("Cookie") || "", ADMIN_COOKIE);
      if (!cookieToken) return false;
      const expected = await signSessionToken(adminKey);
      return constantTimeEqual(cookieToken, expected);
    }

    function isSameOriginMutation(req) {
      const origin = req.headers.get("Origin");
      if (!origin) return true;
      try {
        const reqHost = req.headers.get("X-Forwarded-Host") || req.headers.get("Host") || url.host;
        return new URL(origin).host === reqHost;
      } catch (_e) {
        return false;
      }
    }

    function wantsJson(req) {
      const accept = req.headers.get("Accept") || "";
      const xrw = req.headers.get("X-Requested-With") || "";
      return accept.includes("application/json") || xrw === "fetch";
    }

    // CORS preflight for public mobile telemetry endpoints
    if (request.method === "OPTIONS") {
      return new Response(null, { headers: PUBLIC_CORS });
    }

    // ══════════════════════════════════════════════════════════════════════
    // PUBLIC ANDROID APP TELEMETRY & UPDATE ENDPOINTS (100% Compatible)
    // ══════════════════════════════════════════════════════════════════════

    // 1. POST /api/install
    if (url.pathname === "/api/install" && request.method === "POST") {
      try {
        const body = await request.json().catch(() => ({}));
        const installId = String(body.install_id || crypto.randomUUID()).slice(0, 128);
        const deviceModel = String(body.device_model || "Unknown Device").slice(0, 120);
        const country = request.cf?.country || "Unknown";
        const city = request.cf?.city || "Unknown";
        const region = request.cf?.region || "Unknown";

        await env.DB.prepare(
          "INSERT OR IGNORE INTO installs (install_id, country, city, region, device_model) VALUES (?, ?, ?, ?, ?)"
        ).bind(installId, country, city, region, deviceModel).run();

        await env.DB.prepare(
          "UPDATE installs SET device_model = ? WHERE install_id = ? AND (device_model IS NULL OR device_model = 'Unknown Device')"
        ).bind(deviceModel, installId).run();

        return jsonResponse({ success: true, country, city, deviceModel });
      } catch (e) {
        return jsonResponse({ error: e.message }, 500);
      }
    }

    // 2. POST /api/rating
    if (url.pathname === "/api/rating" && request.method === "POST") {
      try {
        const body = await request.json().catch(() => ({}));
        const installId = String(body.install_id || "unknown").slice(0, 128);
        const stars = Math.min(5, Math.max(1, parseInt(body.stars, 10) || 5));
        const deviceModel = String(body.device_model || "Unknown Device").slice(0, 120);

        await env.DB.prepare(
          "INSERT INTO ratings (install_id, stars, device_model) VALUES (?, ?, ?)"
        ).bind(installId, stars, deviceModel).run();

        return jsonResponse({ success: true, stars });
      } catch (e) {
        return jsonResponse({ error: e.message }, 500);
      }
    }

    // 3. POST /api/heartbeat
    if (url.pathname === "/api/heartbeat" && request.method === "POST") {
      try {
        const body = await request.json().catch(() => ({}));
        const installId = String(body.install_id || "").slice(0, 128);
        if (!installId) return jsonResponse({ error: "install_id required" }, 400);

        const deviceModel = String(body.device_model || "Unknown Device").slice(0, 120);
        const appVersion = String(body.app_version || "v1.1.3").slice(0, 32);

        await env.DB.prepare(
          `INSERT INTO device_heartbeats (install_id, device_model, app_version, last_ping_at)
           VALUES (?, ?, ?, CURRENT_TIMESTAMP)
           ON CONFLICT(install_id) DO UPDATE SET
             device_model = excluded.device_model,
             app_version = excluded.app_version,
             last_ping_at = CURRENT_TIMESTAMP`
        ).bind(installId, deviceModel, appVersion).run();

        return jsonResponse({ success: true, install_id: installId });
      } catch (e) {
        return jsonResponse({ error: e.message }, 500);
      }
    }

    // 4. POST /api/trending or /api/log-search
    if ((url.pathname === "/api/trending" || url.pathname === "/api/log-search") && request.method === "POST") {
      try {
        const body = await request.json().catch(() => ({}));
        const installId = String(body.install_id || "").slice(0, 128);
        const deviceModel = String(body.device_model || "Unknown Device").slice(0, 120);
        const videoUrl = String(body.url || "").trim();
        const videoTitle = String(body.title || "").slice(0, 300);
        const playlistUrl = String(body.playlist_url || "").trim();

        if (!videoUrl) return jsonResponse({ error: "url parameter required" }, 400);

        if (videoTitle && videoTitle !== "null" && videoTitle !== "undefined") {
          await env.DB.prepare(
            "UPDATE trending_searches SET title = ? WHERE url = ? AND (title LIKE '%Video #%' OR title LIKE '%Video (%' OR title LIKE 'YouTube Video%' OR title LIKE 'Instagram Video%' OR title LIKE 'Facebook Video%' OR title IS NULL OR title = '')"
          ).bind(videoTitle, videoUrl).run().catch(() => {});
        }

        await env.DB.prepare(
          "INSERT INTO trending_searches (install_id, device_model, url, title, playlist_url) VALUES (?, ?, ?, ?, ?)"
        ).bind(installId, deviceModel, videoUrl, videoTitle || null, playlistUrl || null).run();

        return jsonResponse({ success: true });
      } catch (e) {
        return jsonResponse({ error: e.message }, 500);
      }
    }

    // POST /api/log-update-event
    if (url.pathname === "/api/log-update-event" && request.method === "POST") {
      try {
        const body = await request.json().catch(() => ({}));
        const installId = String(body.install_id || "").slice(0, 128);
        const deviceModel = String(body.device_model || "Unknown Device").slice(0, 120);
        const fromVersion = String(body.from_version || "").slice(0, 60);
        const toVersion = String(body.to_version || "").slice(0, 60);

        await env.DB.prepare(
          "INSERT INTO app_updates_log (install_id, device_model, from_version, to_version) VALUES (?, ?, ?, ?)"
        ).bind(installId, deviceModel, fromVersion, toVersion).run();

        return jsonResponse({ success: true });
      } catch (e) {
        return jsonResponse({ error: e.message }, 500);
      }
    }

    // 5. GET /api/check-update
    if (url.pathname === "/api/check-update" && request.method === "GET") {
      try {
        const currentCode = parseInt(url.searchParams.get("version_code") || "0", 10);
        const currentVersionName = url.searchParams.get("version_name") || "";
        const installId = url.searchParams.get("install_id") || "";
        const deviceModel = url.searchParams.get("device_model") || "Unknown Device";

        let latest = await env.DB.prepare(
          "SELECT version_code, version_name, download_url, release_notes FROM app_updates ORDER BY id DESC LIMIT 1"
        ).first();

        if (!latest) {
          latest = {
            version_code: 12,
            version_name: "v1.2.0",
            download_url: "https://github.com/arvindminz/video-downloader-releases/releases/download/Downloader/VideoDownloader.v1.2.0.apk",
            release_notes: "v1.2.0 release: Improved layout, built-in player/browser, WhatsApp status saver, 4K multi-threaded downloads, and performance fixes."
          };
        }

        const dynamicDownloadUrl = getDynamicDownloadUrl(latest.version_name, latest.download_url);
        const isUpdateAvailable = latest.version_code > currentCode || (Boolean(currentVersionName) && latest.version_name !== currentVersionName && !currentVersionName.includes("1.2.0"));

        if (isUpdateAvailable && installId) {
          await env.DB.prepare(
            "INSERT INTO app_updates_log (install_id, device_model, from_version, to_version) VALUES (?, ?, ?, ?)"
          ).bind(installId, deviceModel, currentVersionName || ("code_" + currentCode), latest.version_name).run().catch(() => {});
        }

        return jsonResponse({
          update_available: isUpdateAvailable,
          has_update: isUpdateAvailable,
          version_code: latest.version_code,
          version_name: latest.version_name,
          latest_version: latest.version_name,
          download_url: dynamicDownloadUrl,
          release_notes: latest.release_notes
        });
      } catch (e) {
        return jsonResponse({
          update_available: false,
          has_update: false,
          version_code: 12,
          version_name: "v1.2.0",
          latest_version: "v1.2.0",
          download_url: "https://github.com/arvindminz/video-downloader-releases/releases/download/Downloader/VideoDownloader.v1.2.0.apk",
          release_notes: "v1.2.0 release."
        });
      }
    }

    // 6. POST /api/feedback
    if (url.pathname === "/api/feedback" && request.method === "POST") {
      try {
        const body = await request.json().catch(() => ({}));
        const installId = String(body.install_id || "unknown").slice(0, 128);
        const review = String(body.review || "").trim().slice(0, 2000);
        const deviceModel = String(body.device_model || "Unknown Device").slice(0, 120);

        if (!review) return jsonResponse({ error: "review content is required" }, 400);

        await env.DB.prepare(
          "INSERT INTO feedbacks (install_id, review, device_model) VALUES (?, ?, ?)"
        ).bind(installId, review, deviceModel).run();

        return jsonResponse({ success: true, review });
      } catch (e) {
        return jsonResponse({ error: e.message }, 500);
      }
    }

    // 7. GET /api/my-feedback-reply or /api/feedback-reply
    if ((url.pathname === "/api/my-feedback-reply" || url.pathname === "/api/feedback-reply") && request.method === "GET") {
      try {
        const installId = url.searchParams.get("install_id") || "";
        if (!installId) return jsonResponse({ id: 0, review: "", admin_reply: "" });

        const reply = await env.DB.prepare(
          "SELECT id, review, admin_reply, created_at FROM feedbacks WHERE install_id = ? AND admin_reply IS NOT NULL AND admin_reply != '' ORDER BY id DESC LIMIT 1"
        ).bind(installId).first();

        return jsonResponse(reply || { id: 0, review: "", admin_reply: "" });
      } catch (e) {
        return jsonResponse({ id: 0, review: "", admin_reply: "" });
      }
    }

    // 7.5 GET /api/active-broadcast (Returns latest admin broadcast message for Android app)
    if (url.pathname === "/api/active-broadcast" && request.method === "GET") {
      try {
        const latest = await env.DB.prepare(
          "SELECT id, title, message, COALESCE(action_url, '') as action_url, created_at FROM broadcast_messages ORDER BY id DESC LIMIT 1"
        ).first();

        return jsonResponse(latest || { id: 0, title: "", message: "", action_url: "" });
      } catch (e) {
        return jsonResponse({ id: 0, title: "", message: "", action_url: "" });
      }
    }

    // 8. POST /api/publish-broadcast
    if (url.pathname === "/api/publish-broadcast" && request.method === "POST") {
      if (!(await isAdminAuthorized(request)) || !isSameOriginMutation(request)) {
        return jsonResponse({ error: "Unauthorized" }, 401, false);
      }
      try {
        const body = await request.json().catch(() => ({}));
        const title = String(body.title || "").trim();
        const message = String(body.message || "").trim();
        const actionUrl = safeHttpUrl(body.action_url);

        if (!title || !message) {
          return jsonResponse({ error: "title and message parameters required" }, 400, false);
        }

        await env.DB.prepare(
          "INSERT INTO broadcast_messages (title, message, action_url) VALUES (?, ?, ?)"
        ).bind(title, message, actionUrl || null).run();

        if (wantsJson(request)) {
          return jsonResponse({ success: true, title, message }, 200, false);
        }
        return Response.redirect(url.origin + "/stats#broadcast", 303);
      } catch (e) {
        return jsonResponse({ error: e.message }, 500, false);
      }
    }

    // 9. POST /api/publish-update
    if (url.pathname === "/api/publish-update" && request.method === "POST") {
      if (!(await isAdminAuthorized(request)) || !isSameOriginMutation(request)) {
        return jsonResponse({ error: "Unauthorized" }, 401, false);
      }
      try {
        const body = await request.json().catch(() => ({}));
        const versionCode = parseInt(body.version_code, 10);
        const versionName = String(body.version_name || "").trim();
        const downloadUrl = safeHttpUrl(body.download_url);
        const releaseNotes = String(body.release_notes || "").trim();

        if (!versionCode || !versionName || !downloadUrl || !releaseNotes) {
          return jsonResponse({ error: "Valid version_code, version_name, https download_url, and release_notes required" }, 400, false);
        }

        await env.DB.prepare(
          "INSERT INTO app_updates (version_code, version_name, download_url, release_notes) VALUES (?, ?, ?, ?)"
        ).bind(versionCode, versionName, downloadUrl, releaseNotes).run();

        if (wantsJson(request)) {
          return jsonResponse({ success: true, version_code: versionCode, version_name: versionName }, 200, false);
        }
        return Response.redirect(url.origin + "/stats#releases", 303);
      } catch (e) {
        return jsonResponse({ error: e.message }, 500, false);
      }
    }

    // ══════════════════════════════════════════════════════════════════════
    // ADMIN AUTH ROUTES & APIs
    // ══════════════════════════════════════════════════════════════════════

    if (url.pathname === "/api/admin/login" && request.method === "POST") {
      const body = await request.json().catch(() => ({}));
      const adminKey = (env.ADMIN_KEY || "").trim();
      if (!adminKey) return jsonResponse({ success: true }, 200, false);

      if (!constantTimeEqual((body.admin_key || "").trim(), adminKey)) {
        return jsonResponse({ error: "Invalid admin key" }, 401, false);
      }

      const token = await signSessionToken(adminKey);
      return new Response(JSON.stringify({ success: true }), {
        status: 200,
        headers: {
          "Content-Type": "application/json",
          "Set-Cookie": ADMIN_COOKIE + "=" + encodeURIComponent(token) + "; Path=/; HttpOnly; Secure; SameSite=Lax"
        }
      });
    }

    if (url.pathname === "/api/admin/logout" && request.method === "POST") {
      return new Response(JSON.stringify({ success: true }), {
        status: 200,
        headers: {
          "Content-Type": "application/json",
          "Set-Cookie": ADMIN_COOKIE + "=; Path=/; HttpOnly; Secure; SameSite=Lax; Max-Age=0"
        }
      });
    }

    let tablesEnsured = false;
    async function ensureTablesExist(env) {
      if (tablesEnsured || !env || !env.DB) return;
      try {
        await env.DB.exec(`
          CREATE TABLE IF NOT EXISTS installs (
            id INTEGER PRIMARY KEY AUTOINCREMENT,
            install_id TEXT UNIQUE,
            country TEXT,
            city TEXT,
            region TEXT,
            device_model TEXT,
            created_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP
          );
          CREATE TABLE IF NOT EXISTS ratings (
            id INTEGER PRIMARY KEY AUTOINCREMENT,
            install_id TEXT,
            stars INTEGER NOT NULL,
            device_model TEXT,
            created_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP
          );
          CREATE TABLE IF NOT EXISTS feedbacks (
            id INTEGER PRIMARY KEY AUTOINCREMENT,
            install_id TEXT,
            review TEXT NOT NULL,
            device_model TEXT,
            admin_reply TEXT,
            created_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP
          );
          CREATE TABLE IF NOT EXISTS trending_searches (
            id INTEGER PRIMARY KEY AUTOINCREMENT,
            install_id TEXT,
            device_model TEXT,
            url TEXT NOT NULL,
            title TEXT,
            playlist_url TEXT,
            created_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP
          );
          CREATE TABLE IF NOT EXISTS app_updates (
            id INTEGER PRIMARY KEY AUTOINCREMENT,
            version_code INTEGER NOT NULL,
            version_name TEXT NOT NULL,
            download_url TEXT NOT NULL,
            release_notes TEXT NOT NULL,
            created_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP
          );
          CREATE TABLE IF NOT EXISTS broadcast_messages (
            id INTEGER PRIMARY KEY AUTOINCREMENT,
            title TEXT NOT NULL,
            message TEXT NOT NULL,
            action_url TEXT,
            created_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP
          );
          CREATE TABLE IF NOT EXISTS device_heartbeats (
            install_id TEXT PRIMARY KEY,
            device_model TEXT,
            app_version TEXT,
            last_ping_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP
          );
          CREATE TABLE IF NOT EXISTS app_updates_log (
            id INTEGER PRIMARY KEY AUTOINCREMENT,
            install_id TEXT,
            device_model TEXT,
            from_version TEXT,
            to_version TEXT,
            created_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP
          );
        `);
        tablesEnsured = true;
      } catch (e) {
        console.warn("Table auto-creation notice:", e);
      }
    }

    async function loadDashboardPayload() {
      await ensureTablesExist(env);

      const [
        totalCount,
        avgRating,
        ratingRows,
        dailyRows,
        heartbeatSummary,
        versionRows,
        countryRows,
        deviceRows,
        recentInstalls,
        feedbackRows,
        broadcastRows,
        releaseRows,
        updatesLog,
        uninstalledDevices
      ] = await Promise.all([
        env.DB.prepare("SELECT COUNT(*) as count FROM installs").first().catch(() => ({ count: 0 })),
        env.DB.prepare("SELECT AVG(stars) as avg, COUNT(*) as count FROM ratings").first().catch(() => ({ avg: 5.0, count: 0 })),
        env.DB.prepare("SELECT stars, COUNT(*) as count FROM ratings GROUP BY stars ORDER BY stars DESC").all().catch(() => ({ results: [] })),
        env.DB.prepare("SELECT DATE(created_at) as day, COUNT(*) as count FROM installs WHERE created_at >= datetime('now', '-30 days') GROUP BY day ORDER BY day ASC").all().catch(() => ({ results: [] })),
        env.DB.prepare("SELECT SUM(CASE WHEN last_ping_at >= datetime('now', '-2 days') THEN 1 ELSE 0 END) as active_48h, SUM(CASE WHEN last_ping_at < datetime('now', '-2 days') THEN 1 ELSE 0 END) as inactive_48h FROM device_heartbeats").first().catch(() => ({ active_48h: 0, inactive_48h: 0 })),
        env.DB.prepare("SELECT COALESCE(app_version, 'Unknown') as label, COUNT(*) as count FROM device_heartbeats GROUP BY label ORDER BY count DESC LIMIT 12").all().catch(() => ({ results: [] })),
        env.DB.prepare("SELECT COALESCE(country, 'Unknown') as label, COUNT(*) as count FROM installs GROUP BY label ORDER BY count DESC LIMIT 20").all().catch(() => ({ results: [] })),
        env.DB.prepare("SELECT COALESCE(device_model, 'Unknown Device') as label, COUNT(*) as count FROM installs GROUP BY label ORDER BY count DESC LIMIT 20").all().catch(() => ({ results: [] })),
        env.DB.prepare("SELECT install_id, COALESCE(country, 'Unknown') as country, COALESCE(city, '') as city, COALESCE(device_model, 'Unknown Device') as device_model, created_at FROM installs ORDER BY id DESC LIMIT 50").all().catch(() => ({ results: [] })),
        env.DB.prepare("SELECT id, install_id, review, COALESCE(device_model, 'Unknown Device') as device_model, COALESCE(admin_reply, '') as admin_reply, created_at FROM feedbacks ORDER BY id DESC LIMIT 120").all().catch(() => {
          return env.DB.prepare("SELECT id, install_id, review, COALESCE(device_model, 'Unknown Device') as device_model, created_at FROM feedbacks ORDER BY id DESC LIMIT 120").all().catch(() => ({ results: [] }));
        }),
        env.DB.prepare("SELECT id, title, message, COALESCE(action_url, '') as action_url, created_at FROM broadcast_messages ORDER BY id DESC LIMIT 30").all().catch(() => ({ results: [] })),
        env.DB.prepare("SELECT id, version_code, version_name, download_url, release_notes, created_at FROM app_updates ORDER BY id DESC LIMIT 20").all().catch(() => ({ results: [] })),
        env.DB.prepare("SELECT id, install_id, COALESCE(device_model, 'Unknown Device') as device_model, from_version, to_version, created_at FROM app_updates_log ORDER BY id DESC LIMIT 100").all().catch(() => ({ results: [] })),
        env.DB.prepare("SELECT install_id, COALESCE(device_model, 'Unknown Device') as device_model, app_version, last_ping_at FROM device_heartbeats WHERE last_ping_at < datetime('now', '-2 days') ORDER BY last_ping_at DESC LIMIT 100").all().catch(() => ({ results: [] }))
      ]);

      let trendingRows = { results: [] };
      try {
        trendingRows = await env.DB.prepare(
          "SELECT device_model, url, COALESCE(MAX(CASE WHEN title NOT LIKE '%Video #%' AND title NOT LIKE '%Video (%' AND title NOT LIKE 'YouTube Video%' AND title NOT LIKE 'Instagram Video%' AND title NOT LIKE 'Facebook Video%' AND title NOT LIKE 'Shared Video%' AND title != 'video' AND title != '' THEN title END), MAX(title)) as title, MAX(playlist_url) as playlist_url, COUNT(*) as total_count, MAX(created_at) as created_at FROM trending_searches GROUP BY device_model, url ORDER BY MAX(created_at) DESC LIMIT 500"
        ).all();
      } catch (_e) {
        trendingRows = { results: [] };
      }

      return {
        generatedAt: new Date().toISOString(),
        authProtected: Boolean((env.ADMIN_KEY || "").trim()),
        totalInstalls: Number(totalCount?.count || 0),
        avgRating: avgRating && avgRating.avg != null ? Number(avgRating.avg) : 5.0,
        totalRatings: Number(avgRating?.count || 0),
        activeDevices48h: Number(heartbeatSummary?.active_48h || 0),
        inactiveDevices48h: Number(heartbeatSummary?.inactive_48h || 0),
        dailyInstalls: dailyRows?.results || [],
        ratingDistribution: ratingRows?.results || [],
        versionAdoption: versionRows?.results || [],
        topCountries: countryRows?.results || [],
        topDevices: deviceRows?.results || [],
        trendingSearches: trendingRows?.results || [],
        feedbacks: feedbackRows?.results || [],
        broadcasts: broadcastRows?.results || [],
        releases: releaseRows?.results || [],
        updatesLog: updatesLog?.results || [],
        uninstalledDevices: uninstalledDevices?.results || [],
        recentInstalls: recentInstalls?.results || []
      };
    }

    // GET /api/dashboard-data (Powers live auto-refresh & SPA actions)
    if (url.pathname === "/api/dashboard-data" && request.method === "GET") {
      if (!(await isAdminAuthorized(request))) {
        return jsonResponse({ error: "Unauthorized" }, 401, false);
      }
      const payload = await loadDashboardPayload();
      return jsonResponse(payload, 200, false);
    }

    // POST /api/reply-feedback
    if (url.pathname === "/api/reply-feedback" && request.method === "POST") {
      if (!(await isAdminAuthorized(request)) || !isSameOriginMutation(request)) {
        return jsonResponse({ error: "Unauthorized" }, 401, false);
      }
      try {
        let feedbackId = 0;
        let replyText = "";
        if (request.headers.get("Content-Type")?.includes("application/json")) {
          const body = await request.json().catch(() => ({}));
          feedbackId = parseInt(body.feedback_id, 10);
          replyText = String(body.admin_reply || "").trim().slice(0, 1500);
        } else {
          const formData = await request.formData();
          feedbackId = parseInt(formData.get("feedback_id"), 10);
          replyText = String(formData.get("admin_reply") || "").trim().slice(0, 1500);
        }

        if (!feedbackId || !replyText) {
          return jsonResponse({ error: "feedback_id and admin_reply are required" }, 400, false);
        }

        await env.DB.prepare(
          "UPDATE feedbacks SET admin_reply = ? WHERE id = ?"
        ).bind(replyText, feedbackId).run();

        if (wantsJson(request)) {
          return jsonResponse({ success: true, feedback_id: feedbackId, admin_reply: replyText }, 200, false);
        }
        return Response.redirect(url.origin + "/stats#reviews", 303);
      } catch (e) {
        return jsonResponse({ error: e.message }, 500, false);
      }
    }

    // ══════════════════════════════════════════════════════════════════════
    // UNIFIED ADMIN DASHBOARD & RELEASE PORTAL (/, /stats, /admin)
    // ══════════════════════════════════════════════════════════════════════

    if (url.pathname === "/" || url.pathname === "/stats" || url.pathname === "/admin") {
      const defaultView = url.pathname === "/admin" ? "releases" : "overview";
      const authed = await isAdminAuthorized(request);

      if (!authed) {
        return new Response(renderLoginHtml(), {
          headers: { "Content-Type": "text/html; charset=UTF-8", "Cache-Control": "no-store" }
        });
      }

      try {
        const initialData = await loadDashboardPayload();
        const safeJson = JSON.stringify(initialData).replace(/</g, "\\u003c");
        return new Response(renderDashboardHtml(safeJson, defaultView), {
          headers: { "Content-Type": "text/html; charset=UTF-8", "Cache-Control": "no-store" }
        });
      } catch (e) {
        return new Response("Dashboard error: " + escapeHtml(e.message), { status: 500 });
      }
    }

    return new Response("Not Found", { status: 404 });
  }
};

function renderLoginHtml() {
  return `<!DOCTYPE html>
<html lang="en" class="dark">
<head>
  <meta charset="UTF-8" />
  <meta name="viewport" content="width=device-width, initial-scale=1" />
  <title>Admin Unlock — Video Downloader</title>
  <style>
    :root { --bg:#0b1120; --surface:#111827; --border:#1e293b; --text:#f8fafc; --muted:#94a3b8; --accent:#0284c7; }
    * { box-sizing:border-box; }
    body { margin:0; min-height:100vh; display:grid; place-items:center; background:var(--bg); color:var(--text); font-family:system-ui,-apple-system,sans-serif; padding:24px; }
    .box { width:100%; max-width:380px; background:var(--surface); border:1px solid var(--border); border-radius:16px; padding:28px; }
    h1 { margin:0 0 6px; font-size:20px; }
    p { margin:0 0 20px; color:var(--muted); font-size:13px; line-height:1.5; }
    label { display:block; font-size:12px; font-weight:600; color:var(--muted); margin-bottom:6px; }
    input { width:100%; padding:10px 12px; border-radius:10px; border:1px solid var(--border); background:#090e1a; color:var(--text); font-size:14px; }
    button { width:100%; margin-top:16px; padding:11px; border:none; border-radius:10px; background:var(--accent); color:#fff; font-weight:600; font-size:14px; cursor:pointer; }
    .err { margin-top:12px; color:#fb7185; font-size:12.5px; min-height:18px; }
  </style>
</head>
<body>
  <form class="box" id="loginForm">
    <h1>Video Downloader Admin</h1>
    <p>Enter your Cloudflare Worker ADMIN_KEY secret to access telemetry and release controls.</p>
    <label for="keyInput">Admin Key</label>
    <input id="keyInput" type="password" autocomplete="current-password" placeholder="Enter admin key" required />
    <button type="submit" id="submitBtn">Sign In</button>
    <div class="err" id="errBox"></div>
  </form>
  <script>
    document.getElementById("loginForm").addEventListener("submit", async function(e) {
      e.preventDefault();
      const btn = document.getElementById("submitBtn");
      const err = document.getElementById("errBox");
      err.textContent = ""; btn.disabled = true; btn.textContent = "Verifying...";
      try {
        const res = await fetch("/api/admin/login", {
          method: "POST",
          headers: { "Content-Type": "application/json", "X-Requested-With": "fetch" },
          body: JSON.stringify({ admin_key: document.getElementById("keyInput").value })
        });
        if (res.ok) { location.reload(); return; }
        const data = await res.json().catch(() => ({}));
        err.textContent = data.error || "Invalid admin key";
      } catch (_) {
        err.textContent = "Connection error. Please try again.";
      } finally {
        btn.disabled = false; btn.textContent = "Sign In";
      }
    });
  </script>
</body>
</html>`;
}

function renderDashboardHtml(safeJson, defaultView) {
  return `<!DOCTYPE html>
<html lang="en" class="dark">
<head>
  <meta charset="UTF-8" />
  <meta name="viewport" content="width=device-width, initial-scale=1" />
  <title>Video Downloader — Telemetry & Release Admin</title>
  <link rel="preconnect" href="https://fonts.googleapis.com" />
  <link href="https://fonts.googleapis.com/css2?family=DM+Sans:wght@400;500;600;700&family=JetBrains+Mono:wght@400;500;600&family=Plus+Jakarta+Sans:wght@600;700;800&display=swap" rel="stylesheet" />
  <style>
    :root {
      --bg:#f8fafc; --surface:#ffffff; --subtle:#f1f5f9; --border:#e2e8f0;
      --text:#0f172a; --muted:#64748b; --accent:#2563eb; --accent-soft:rgba(37,99,235,0.1);
      --emerald:#16a34a; --amber:#d97706; --rose:#e11d48;
    }
    html.dark {
      --bg:#0b1120; --surface:#111827; --subtle:#172033; --border:#1e293b;
      --text:#f8fafc; --muted:#94a3b8; --accent:#38bdf8; --accent-soft:rgba(56,189,248,0.14);
      --emerald:#34d399; --amber:#fbbf24; --rose:#fb7185;
    }
    * { box-sizing:border-box; }
    body { margin:0; background:var(--bg); color:var(--text); font-family:"DM Sans",system-ui,sans-serif; }
    h1,h2,h3 { font-family:"Plus Jakarta Sans",system-ui,sans-serif; margin:0; }
    .mono { font-family:"JetBrains Mono",monospace; font-variant-numeric:tabular-nums; }
    .layout { display:flex; min-height:100vh; }
    .sidebar { width:252px; flex-shrink:0; background:var(--surface); border-right:1px solid var(--border); display:flex; flex-direction:column; padding:20px 14px; position:sticky; top:0; height:100vh; }
    .brand { font-family:"Plus Jakarta Sans",sans-serif; font-weight:800; font-size:16px; padding:6px 10px 18px; letter-spacing:-0.02em; }
    .nav-btn { width:100%; display:flex; align-items:center; justify-content:space-between; gap:10px; padding:10px 12px; margin-bottom:4px; border:none; border-radius:10px; background:transparent; color:var(--muted); font:500 13.5px "DM Sans",sans-serif; cursor:pointer; text-align:left; transition:background .15s,color .15s; }
    .nav-btn:hover { background:var(--subtle); color:var(--text); }
    .nav-btn.active { background:var(--accent-soft); color:var(--accent); font-weight:600; }
    .main { flex:1; min-width:0; display:flex; flex-direction:column; }
    .topbar { height:60px; position:sticky; top:0; z-index:20; background:var(--surface); border-bottom:1px solid var(--border); display:flex; align-items:center; justify-content:space-between; gap:12px; padding:0 24px; }
    .top-actions { display:flex; align-items:center; gap:8px; flex-wrap:wrap; }
    .btn { height:36px; padding:0 13px; border-radius:9px; border:1px solid var(--border); background:var(--surface); color:var(--text); font:500 12.5px "DM Sans",sans-serif; cursor:pointer; display:inline-flex; align-items:center; gap:6px; white-space:nowrap; }
    .btn:hover { background:var(--subtle); }
    .btn-primary { background:#2563eb; border-color:#2563eb; color:#fff; font-weight:600; }
    .btn-primary:hover { background:#1d4ed8; }
    .content { padding:24px; max-width:1360px; width:100%; margin:0 auto; }
    .kpi-grid { display:grid; grid-template-columns:repeat(4,minmax(0,1fr)); gap:16px; margin-bottom:20px; }
    .card { background:var(--surface); border:1px solid var(--border); border-radius:14px; padding:18px; }
    .kpi-label { font-size:12px; color:var(--muted); font-weight:500; }
    .kpi-val { font-size:28px; font-weight:700; margin:6px 0 4px; letter-spacing:-0.02em; }
    .kpi-sub { font-size:12px; color:var(--muted); }
    .grid-2 { display:grid; grid-template-columns:1.5fr 1fr; gap:16px; margin-bottom:20px; }
    .grid-3 { display:grid; grid-template-columns:repeat(3,minmax(0,1fr)); gap:16px; }
    .chart-bars { display:flex; align-items:flex-end; gap:6px; height:180px; padding-top:16px; }
    .vbar-col { flex:1; display:flex; flex-direction:column; align-items:center; gap:6px; height:100%; justify-content:flex-end; position:relative; }
    .vbar { width:100%; max-width:26px; background:var(--accent); border-radius:6px 6px 2px 2px; min-height:4px; transition:opacity .15s,transform .15s; cursor:pointer; }
    .vbar:hover { opacity:0.85; transform:translateY(-2px); }
    .hbar-row { display:flex; flex-direction:column; gap:5px; padding:7px 8px; border-radius:9px; cursor:pointer; }
    .hbar-row:hover { background:var(--subtle); }
    .hbar-track { height:7px; border-radius:99px; background:var(--subtle); overflow:hidden; }
    .hbar-fill { height:100%; border-radius:99px; background:var(--accent); }
    .filters { display:grid; grid-template-columns:2fr 1fr 1fr 1fr 1fr auto; gap:10px; margin-bottom:16px; }
    input,select,textarea { background:var(--bg); color:var(--text); border:1px solid var(--border); border-radius:9px; padding:8px 11px; font:400 13px "DM Sans",sans-serif; width:100%; }
    table { width:100%; border-collapse:collapse; }
    th { text-align:left; font-size:11.5px; color:var(--muted); font-weight:600; padding:10px 12px; border-bottom:1px solid var(--border); }
    td { padding:11px 12px; border-bottom:1px solid var(--border); font-size:13px; vertical-align:top; }
    tr:hover td { background:var(--subtle); }
    .toast { position:fixed; right:20px; bottom:20px; z-index:60; background:#0f172a; color:#fff; border:1px solid #334155; padding:11px 16px; border-radius:11px; font-size:13px; box-shadow:0 12px 30px rgba(0,0,0,.35); display:none; }
    @media (max-width:1024px) { .sidebar { display:none; } .kpi-grid { grid-template-columns:repeat(2,1fr); } .grid-2,.grid-3,.filters { grid-template-columns:1fr; } }
  </style>
</head>
<body>
  <div class="layout">
    <aside class="sidebar">
      <div class="brand">Video Downloader</div>
      <nav id="sideNav"></nav>
      <div style="margin-top:auto;padding-top:16px;border-top:1px solid var(--border);font-size:11.5px;color:var(--muted);" id="syncStamp">Synced just now</div>
    </aside>
    <div class="main">
      <header class="topbar">
        <h2 id="pageTitle" style="font-size:16px;">Overview</h2>
        <div class="top-actions">
          <select id="autoRefreshSelect" style="width:auto;height:36px;padding:0 10px;">
            <option value="0">Auto-refresh: Off</option>
            <option value="15">Every 15s</option>
            <option value="30">Every 30s</option>
            <option value="60">Every 60s</option>
          </select>
          <button class="btn" id="refreshBtn" type="button">Refresh</button>
          <button class="btn" id="themeBtn" type="button">Light Mode</button>
          <button class="btn btn-primary" id="exportCsvBtn" type="button">Export CSV</button>
        </div>
      </header>
      <main class="content" id="appRoot"></main>
    </div>
  </div>
  <div class="toast" id="toastBox"></div>
  <script id="initial-data-json" type="application/json">${safeJson}</script>
  <script>
    window.__DEFAULT_VIEW__ = "${defaultView}";
  </script>
  <script>
    (function() {
      var initialData = {};
      try {
        var jsonEl = document.getElementById("initial-data-json");
        if (jsonEl && jsonEl.textContent) {
          initialData = JSON.parse(jsonEl.textContent);
        }
      } catch (err) {
        console.error("Failed to parse initial data JSON:", err);
      }

      var VIEWS = [
        { id: "overview", label: "Overview" },
        { id: "trending", label: "Trending Searches" },
        { id: "reviews", label: "User Feedback" },
        { id: "broadcast", label: "Broadcast Studio" },
        { id: "releases", label: "Releases & Updates" },
        { id: "audience", label: "Audience & Logs" }
      ];

      var initialView = location.hash.replace("#", "") || window.__DEFAULT_VIEW__ || "overview";
      if (!VIEWS.some(function(v){ return v.id === initialView; })) {
        initialView = "overview";
      }

      var state = {
        data: initialData || {},
        view: initialView,
        rangeDays: 14,
        search: "",
        deviceFilter: "",
        typeFilter: "all",
        dateFilter: "",
        rankFilter: "",
        sortBy: "recent",
        feedbackFilter: "all",
        timerId: null
      };

      function esc(v) {
        return String(v == null ? "" : v).replace(/&/g,"&amp;").replace(/</g,"&lt;").replace(/>/g,"&gt;").replace(/"/g,"&quot;").replace(/'/g,"&#039;");
      }

      function safeHref(u) {
        var s = String(u || "").trim();
        return (s.startsWith("http://") || s.startsWith("https://")) ? esc(s) : "#";
      }

      function fmtIST(utc) {
        if (!utc) return "Unknown";
        var d = new Date(utc.includes("T") ? (utc.endsWith("Z") ? utc : utc + "Z") : utc.replace(" ", "T") + "Z");
        if (isNaN(d.getTime())) return esc(utc);
        return d.toLocaleString("en-IN", { timeZone: "Asia/Kolkata", day: "2-digit", month: "short", year: "numeric", hour: "2-digit", minute: "2-digit", hour12: true }) + " IST";
      }

      function toast(msg) {
        var el = document.getElementById("toastBox");
        if (!el) return;
        el.textContent = msg; el.style.display = "block";
        clearTimeout(el._t); el._t = setTimeout(function() { el.style.display = "none"; }, 2600);
      }

      function csvCell(v) {
        var s = String(v == null ? "" : v);
        var badStart = "=+-@" + String.fromCharCode(9, 13);
        if (s.length > 0 && badStart.indexOf(s.charAt(0)) !== -1) s = "'" + s;
        var q = String.fromCharCode(34);
        var nl = String.fromCharCode(10);
        var cr = String.fromCharCode(13);
        if (s.indexOf(q) !== -1 || s.indexOf(',') !== -1 || s.indexOf(nl) !== -1 || s.indexOf(cr) !== -1) {
          return q + s.replace(/"/g, '""') + q;
        }
        return s;
      }

      function getFilteredTrending() {
        var d = state.data || {};
        var rows = (d.trendingSearches || []).map(function(r, i) { return Object.assign({ _rank: i + 1 }, r); });
        var kw = state.search.trim().toLowerCase();
        var out = rows.filter(function(r) {
          if (kw && !((r.url || "").toLowerCase().includes(kw) || (r.title || "").toLowerCase().includes(kw) || (r.device_model || "").toLowerCase().includes(kw))) return false;
          if (state.deviceFilter && (r.device_model || "") !== state.deviceFilter) return false;
          if (state.typeFilter === "playlist" && !r.playlist_url) return false;
          if (state.typeFilter === "video" && r.playlist_url) return false;
          if (state.dateFilter && !(r.created_at || "").startsWith(state.dateFilter)) return false;
          if (state.rankFilter) {
            var rf = state.rankFilter.trim();
            if (rf.includes("-")) {
              var p = rf.split("-").map(function(n) { return parseInt(n, 10); });
              if (isNaN(p[0]) || isNaN(p[1]) || r._rank < p[0] || r._rank > p[1]) return false;
            } else if (String(r._rank) !== rf) return false;
          }
          return true;
        });
        if (state.sortBy === "count") out.sort(function(a, b) { return (b.total_count || 1) - (a.total_count || 1); });
        return out;
      }

      async function refreshData(silent) {
        try {
          var res = await fetch("/api/dashboard-data", { headers: { "Accept": "application/json" } });
          if (res.status === 401) { location.reload(); return; }
          if (!res.ok) throw new Error("Refresh failed");
          state.data = await res.json();
          var syncEl = document.getElementById("syncStamp");
          if (syncEl) syncEl.textContent = "Synced " + fmtIST(state.data.generatedAt);
          render();
          if (!silent) toast("Dashboard data refreshed");
        } catch (err) {
          if (!silent) toast("Refresh failed: " + err.message);
        }
      }

      function renderNav() {
        var nav = document.getElementById("sideNav");
        if (!nav) return;
        var d = state.data || {};
        var counts = {
          trending: (d.trendingSearches || []).length,
          reviews: (d.feedbacks || []).filter(function(f){ return !f.admin_reply; }).length
        };
        nav.innerHTML = VIEWS.map(function(v) {
          var badge = counts[v.id] ? '<span class="mono" style="font-size:11px;opacity:.8;">' + counts[v.id] + "</span>" : "";
          return '<button type="button" class="nav-btn ' + (state.view === v.id ? "active" : "") + '" data-view="' + v.id + '"><span>' + esc(v.label) + "</span>" + badge + "</button>";
        }).join("");
        nav.querySelectorAll("button").forEach(function(btn) {
          btn.onclick = function() {
            state.view = btn.dataset.view;
            history.replaceState(null, "", "#" + state.view);
            render();
          };
        });
        var cur = VIEWS.find(function(v){ return v.id === state.view; });
        var pageTitle = document.getElementById("pageTitle");
        if (pageTitle) pageTitle.textContent = cur ? cur.label : "Overview";
      }

      function renderOverview() {
        var d = state.data || {};
        var latestRel = (d.releases || [])[0];
        var daily = (d.dailyInstalls || []).slice(-state.rangeDays);
        var maxDaily = Math.max.apply(null, [1].concat(daily.map(function(x){ return Number(x.count || 0); })));
        if (!isFinite(maxDaily) || maxDaily <= 0) maxDaily = 1;

        var rMap = { 5:0, 4:0, 3:0, 2:0, 1:0 };
        (d.ratingDistribution || []).forEach(function(r){ if (r && r.stars) rMap[r.stars] = Number(r.count || 0); });
        var totalRatings = Number(d.totalRatings || 0);
        var totalRatingsForPct = totalRatings || 1;

        function rankCard(title, rows, onClickKind) {
          var top = (rows || []).slice(0, 6);
          var maxV = Math.max.apply(null, [1].concat(top.map(function(r){ return Number(r.count || 0); })));
          if (!isFinite(maxV) || maxV <= 0) maxV = 1;
          return '<div class="card"><h3 style="font-size:14px;margin-bottom:12px;">' + esc(title) + "</h3>" +
            (top.length ? top.map(function(r){
              var cnt = Number(r.count || 0);
              var pct = Math.round((cnt / maxV) * 100);
              return '<div class="hbar-row" data-kind="' + onClickKind + '" data-val="' + esc(r.label) + '">' +
                '<div style="display:flex;justify-content:space-between;font-size:12.5px;"><span>' + esc(r.label) + '</span><span class="mono" style="font-weight:600;">' + cnt + "</span></div>" +
                '<div class="hbar-track"><div class="hbar-fill" style="width:' + pct + '%"></div></div></div>';
            }).join("") : '<p style="font-size:12.5px;color:var(--muted);">No data recorded yet.</p>') + "</div>";
        }

        var totalInstalls = Number(d.totalInstalls || 0);
        var active48h = Number(d.activeDevices48h || 0);
        var inactive48h = Number(d.inactiveDevices48h || 0);
        var avgRating = Number(d.avgRating || 5);

        return '<div class="kpi-grid">' +
          '<div class="card"><div class="kpi-label">Total Unique Installs</div><div class="kpi-val mono">' + totalInstalls.toLocaleString() + '</div><div class="kpi-sub">First-launch verified devices</div></div>' +
          '<div class="card"><div class="kpi-label">Active Devices (48h)</div><div class="kpi-val mono" style="color:var(--emerald);">' + active48h.toLocaleString() + '</div><div class="kpi-sub">' + inactive48h + ' inactive / uninstalled</div></div>' +
          '<div class="card"><div class="kpi-label">Average Rating</div><div class="kpi-val mono" style="color:var(--amber);">' + avgRating.toFixed(2) + ' / 5</div><div class="kpi-sub">' + totalRatings + ' ratings submitted</div></div>' +
          '<div class="card"><div class="kpi-label">Active Release</div><div class="kpi-val mono">' + esc(latestRel ? latestRel.version_name : "v1.1.3") + '</div><div class="kpi-sub">Code ' + (latestRel ? latestRel.version_code : 5) + ' · Live channel</div></div>' +
        "</div>" +
        '<div class="grid-2">' +
          '<div class="card"><div style="display:flex;justify-content:space-between;align-items:center;margin-bottom:8px;"><h3 style="font-size:14px;">Daily Installs Trend</h3><div>' +
            [7,14,30].map(function(n){ return '<button type="button" class="btn" style="height:28px;margin-left:4px;' + (state.rangeDays===n?"border-color:var(--accent);color:var(--accent);":"") + '" data-days="' + n + '">' + n + "D</button>"; }).join("") +
          '</div></div><div class="chart-bars">' +
            (daily.length ? daily.map(function(pt){
              var cnt = Number(pt.count || 0);
              var h = Math.max(6, Math.round((cnt / maxDaily) * 100));
              var dayStr = String(pt.day || "");
              return '<div class="vbar-col" title="' + esc(dayStr) + ": " + cnt + ' installs"><div class="vbar" style="height:' + h + '%"></div><span class="mono" style="font-size:10px;color:var(--muted);">' + esc(dayStr.length >= 5 ? dayStr.slice(5) : dayStr) + "</span></div>";
            }).join("") : '<p style="color:var(--muted);font-size:13px;">No install trend data in window.</p>') +
          "</div></div>" +
          '<div class="card"><h3 style="font-size:14px;margin-bottom:14px;">Rating Breakdown</h3>' +
            [5,4,3,2,1].map(function(st){
              var cnt = rMap[st] || 0; var pct = Math.round((cnt / totalRatingsForPct) * 100);
              return '<div class="hbar-row" style="cursor:default;"><div style="display:flex;justify-content:space-between;font-size:12.5px;"><span>' + st + ' Stars</span><span class="mono">' + cnt + " (" + pct + '%)</span></div><div class="hbar-track"><div class="hbar-fill" style="width:' + pct + '%;background:var(--amber);"></div></div></div>';
            }).join("") +
          "</div>" +
        "</div>" +
        '<div class="grid-3">' +
          rankCard("Version Adoption", d.versionAdoption, "version") +
          rankCard("Top Countries", d.topCountries, "country") +
          rankCard("Top Device Models", d.topDevices, "device") +
        "</div>";
      }

      function renderTrending() {
        var d = state.data || {};
        var rows = getFilteredTrending();
        var devices = Array.from(new Set((d.trendingSearches || []).map(function(r){ return r.device_model || "Unknown Device"; }))).sort();
        return '<div class="card"><div class="filters">' +
          '<input id="fSearch" placeholder="Search URL, title, or device..." value="' + esc(state.search) + '" />' +
          '<select id="fDevice"><option value="">All Devices (' + devices.length + ')</option>' + devices.map(function(dev){ return '<option value="' + esc(dev) + '" ' + (state.deviceFilter===dev?"selected":"") + '>' + esc(dev) + "</option>"; }).join("") + "</select>" +
          '<select id="fType"><option value="all" ' + (state.typeFilter==="all"?"selected":"") + '>All Types</option><option value="video" ' + (state.typeFilter==="video"?"selected":"") + '>Single Videos</option><option value="playlist" ' + (state.typeFilter==="playlist"?"selected":"") + '>Playlists</option></select>' +
          '<input id="fRank" placeholder="Rank e.g. 1-10" value="' + esc(state.rankFilter) + '" />' +
          '<input id="fDate" type="date" value="' + esc(state.dateFilter) + '" />' +
          '<button class="btn" id="fClear" type="button">Reset</button>' +
        "</div>" +
        '<div style="display:flex;justify-content:space-between;align-items:center;margin-bottom:10px;font-size:12.5px;color:var(--muted);"><span>Showing <b class="mono" style="color:var(--text);">' + rows.length + '</b> entries</span><select id="fSort" style="width:auto;padding:5px 9px;"><option value="recent" ' + (state.sortBy==="recent"?"selected":"") + '>Sort: Most Recent</option><option value="count" ' + (state.sortBy==="count"?"selected":"") + '>Sort: Highest Count</option></select></div>' +
        '<div style="overflow-x:auto;"><table><thead><tr><th>Rank</th><th>Device</th><th>Title & URL</th><th>Count</th><th>Timestamp (IST)</th></tr></thead><tbody>' +
          (rows.length ? rows.map(function(r){
            return '<tr><td class="mono" style="font-weight:700;">#' + r._rank + '</td><td>' + esc(r.device_model || "Unknown") + '</td><td>' +
              (r.title ? '<div style="font-weight:600;margin-bottom:2px;">' + esc(r.title) + "</div>" : "") +
              '<a href="' + safeHref(r.url) + '" target="_blank" rel="noopener noreferrer" style="color:var(--accent);text-decoration:none;word-break:break-all;font-size:12px;">' + esc(r.url) + "</a>" +
              (r.playlist_url ? '<div style="margin-top:4px;font-size:11.5px;color:var(--muted);">Playlist · <a href="' + safeHref(r.playlist_url) + '" target="_blank" rel="noopener noreferrer" style="color:var(--accent);">Open parent</a></div>' : "") +
            '</td><td class="mono" style="font-weight:600;color:var(--emerald);">' + (r.total_count || 1) + 'x</td><td class="mono" style="font-size:11.5px;color:var(--muted);white-space:nowrap;">' + esc(fmtIST(r.created_at)) + "</td></tr>";
          }).join("") : '<tr><td colspan="5" style="text-align:center;color:var(--muted);padding:28px;">No matching searches found.</td></tr>') +
        "</tbody></table></div></div>";
      }

      function renderReviews() {
        var d = state.data || {};
        var list = (d.feedbacks || []).filter(function(f){
          if (state.feedbackFilter === "unreplied") return !f.admin_reply;
          if (state.feedbackFilter === "replied") return Boolean(f.admin_reply);
          return true;
        });
        return '<div style="display:flex;gap:8px;margin-bottom:14px;">' +
          ["all","unreplied","replied"].map(function(k){ return '<button type="button" class="btn" data-rf="' + k + '" style="' + (state.feedbackFilter===k?"border-color:var(--accent);color:var(--accent);":"") + '">' + k[0].toUpperCase() + k.slice(1) + "</button>"; }).join("") +
        "</div>" +
        (list.length ? list.map(function(f){
          return '<div class="card" style="margin-bottom:12px;"><div style="font-size:14px;line-height:1.55;">' + esc(f.review) + '</div>' +
            '<div style="margin-top:6px;font-size:12px;color:var(--muted);">' + esc(f.device_model || "Unknown") + ' · <span class="mono">' + esc(fmtIST(f.created_at)) + "</span></div>" +
            (f.admin_reply ? '<div style="margin-top:10px;padding:10px 12px;border-radius:10px;background:var(--subtle);font-size:12.5px;"><strong style="color:var(--emerald);">Reply sent:</strong> ' + esc(f.admin_reply) + "</div>" : "") +
            '<form class="replyForm" data-id="' + f.id + '" style="display:flex;gap:8px;margin-top:10px;"><input name="admin_reply" placeholder="Write inline reply to device..." required /><button class="btn btn-primary" type="submit">Send Reply</button></form></div>';
        }).join("") : '<div class="card" style="color:var(--muted);">No reviews in this filter.</div>');
      }

      function renderBroadcast() {
        var d = state.data || {};
        var hist = d.broadcasts || [];
        return '<div class="grid-2"><div class="card"><h3 style="font-size:15px;margin-bottom:12px;">Compose Announcement</h3>' +
          '<form id="broadcastForm" style="display:flex;flex-direction:column;gap:12px;">' +
            '<div><label class="kpi-label">Title</label><input id="bcTitle" name="title" required placeholder="e.g. Faster 4K downloads now live" /></div>' +
            '<div><label class="kpi-label">Message</label><textarea id="bcMsg" name="message" rows="4" required placeholder="Message shown on user devices..."></textarea></div>' +
            '<div><label class="kpi-label">Action URL (Optional)</label><input id="bcUrl" name="action_url" type="url" placeholder="https://..." /></div>' +
            '<button class="btn btn-primary" type="submit" style="justify-content:center;">Publish Broadcast Now</button>' +
          "</form></div>" +
          '<div class="card"><h3 style="font-size:15px;margin-bottom:12px;">Broadcast History</h3>' +
            (hist.length ? hist.map(function(b, idx){
              return '<div style="padding:12px 0;border-bottom:1px solid var(--border);"><div style="font-weight:600;font-size:13.5px;">' + esc(b.title) + '</div><div style="font-size:12.5px;color:var(--muted);margin-top:3px;">' + esc(b.message) + '</div><div style="display:flex;justify-content:space-between;align-items:center;margin-top:8px;"><span class="mono" style="font-size:11px;color:var(--muted);">' + esc(fmtIST(b.created_at)) + '</span><div style="display:flex;gap:6px;"><button type="button" class="btn" style="height:28px;" data-load-bc="' + idx + '">Load</button><button type="button" class="btn btn-primary" style="height:28px;" data-resend-bc="' + idx + '">Resend</button></div></div></div>';
            }).join("") : '<p style="font-size:13px;color:var(--muted);">No broadcasts sent yet.</p>') +
          "</div></div>";
      }

      function renderReleases() {
        var d = state.data || {};
        var rels = d.releases || [];
        var cur = rels[0] || { version_code: 1, version_name: "v1.1.3", download_url: "https://github.com/arvindminz/video-downloader-releases/releases/download/Downloader/VideoDownloader.v1.1.3.apk", release_notes: "" };
        var logs = d.updatesLog || [];
        return '<div class="grid-2"><div class="card"><h3 style="font-size:15px;margin-bottom:12px;">Publish New APK Update</h3>' +
          '<form id="releaseForm" style="display:flex;flex-direction:column;gap:12px;">' +
            '<div style="display:grid;grid-template-columns:1fr 1fr;gap:10px;"><div><label class="kpi-label">Version Code</label><input name="version_code" type="number" value="' + (cur.version_code + 1) + '" required /></div><div><label class="kpi-label">Version Name</label><input name="version_name" id="relVer" value="' + esc(cur.version_name) + '" required /></div></div>' +
            '<div><label class="kpi-label">GitHub Direct APK URL</label><input name="download_url" id="relUrl" type="url" value="' + esc(cur.download_url) + '" required /></div>' +
            '<div><label class="kpi-label">Release Notes</label><textarea name="release_notes" rows="3" required>' + esc(cur.release_notes) + "</textarea></div>" +
            '<button class="btn btn-primary" type="submit" style="justify-content:center;">Publish App Update</button>' +
          "</form></div>" +
          '<div class="card"><h3 style="font-size:15px;margin-bottom:12px;">Recent Device Updates (' + logs.length + ')</h3><div style="max-height:360px;overflow:auto;"><table><thead><tr><th>Device</th><th>Upgrade</th><th>Time</th></tr></thead><tbody>' +
            (logs.slice(0,25).map(function(u){ return "<tr><td>" + esc(u.device_model) + '</td><td class="mono">' + esc(u.from_version) + " &rarr; <b>" + esc(u.to_version) + '</b></td><td class="mono" style="font-size:11px;color:var(--muted);">' + esc(fmtIST(u.created_at)) + "</td></tr>"; }).join("") || '<tr><td colspan="3" style="color:var(--muted);">No update events yet.</td></tr>') +
          "</tbody></table></div></div></div>";
      }

      function renderAudience() {
        var d = state.data || {};
        var installs = d.recentInstalls || [];
        var inactive = d.uninstalledDevices || [];
        return '<div class="grid-2"><div class="card"><h3 style="font-size:15px;margin-bottom:12px;">Recent Install Logs</h3><table><thead><tr><th>Install ID</th><th>Device</th><th>Location</th><th>Time</th></tr></thead><tbody>' +
          (installs.length ? installs.map(function(r){ return '<tr><td class="mono" style="font-size:11.5px;">' + esc((r.install_id||"").slice(0,8)) + "</td><td>" + esc(r.device_model) + "</td><td>" + esc(r.city) + ", " + esc(r.country) + '</td><td class="mono" style="font-size:11px;color:var(--muted);">' + esc(fmtIST(r.created_at)) + "</td></tr>"; }).join("") : '<tr><td colspan="4" style="color:var(--muted);">No installs recorded yet.</td></tr>') +
        "</tbody></table></div>" +
        '<div class="card"><h3 style="font-size:15px;margin-bottom:12px;">Inactive / Uninstalled (&gt;48h)</h3><table><thead><tr><th>Device</th><th>Version</th><th>Last Ping</th></tr></thead><tbody>' +
          (inactive.length ? inactive.map(function(u){ return "<tr><td>" + esc(u.device_model) + '</td><td class="mono">' + esc(u.app_version) + '</td><td class="mono" style="font-size:11px;color:var(--rose);">' + esc(fmtIST(u.last_ping_at)) + "</td></tr>"; }).join("") : '<tr><td colspan="3" style="color:var(--muted);">No inactive devices detected.</td></tr>') +
        "</tbody></table></div></div>";
      }

      function bindViewEvents() {
        document.querySelectorAll("[data-days]").forEach(function(b){ b.onclick = function(){ state.rangeDays = parseInt(b.dataset.days,10); render(); }; });
        document.querySelectorAll("[data-kind='device']").forEach(function(el){ el.onclick = function(){ state.deviceFilter = el.dataset.val; state.view = "trending"; render(); toast("Filtered trending by " + el.dataset.val); }; });
        var fSearch = document.getElementById("fSearch");
        if (fSearch) {
          fSearch.oninput = function(){ state.search = fSearch.value; render(); var sEl = document.getElementById("fSearch"); if (sEl) sEl.focus(); };
          var fDevice = document.getElementById("fDevice"); if (fDevice) fDevice.onchange = function(e){ state.deviceFilter = e.target.value; render(); };
          var fType = document.getElementById("fType"); if (fType) fType.onchange = function(e){ state.typeFilter = e.target.value; render(); };
          var fRank = document.getElementById("fRank"); if (fRank) fRank.oninput = function(e){ state.rankFilter = e.target.value; render(); };
          var fDate = document.getElementById("fDate"); if (fDate) fDate.onchange = function(e){ state.dateFilter = e.target.value; render(); };
          var fSort = document.getElementById("fSort"); if (fSort) fSort.onchange = function(e){ state.sortBy = e.target.value; render(); };
          var fClear = document.getElementById("fClear"); if (fClear) fClear.onclick = function(){ state.search=""; state.deviceFilter=""; state.typeFilter="all"; state.rankFilter=""; state.dateFilter=""; render(); };
        }
        document.querySelectorAll("[data-rf]").forEach(function(b){ b.onclick = function(){ state.feedbackFilter = b.dataset.rf; render(); }; });
        document.querySelectorAll(".replyForm").forEach(function(form){
          form.onsubmit = async function(e){
            e.preventDefault();
            var inputEl = form.querySelector("input");
            var txt = inputEl ? inputEl.value.trim() : ""; if (!txt) return;
            var res = await fetch("/api/reply-feedback", { method:"POST", headers:{ "Content-Type":"application/json", "Accept":"application/json", "X-Requested-With":"fetch" }, body: JSON.stringify({ feedback_id: parseInt(form.dataset.id,10), admin_reply: txt }) });
            if (res.ok) { toast("Reply saved & queued for device"); await refreshData(true); } else { toast("Failed to send reply"); }
          };
        });
        var bcForm = document.getElementById("broadcastForm");
        if (bcForm) {
          bcForm.onsubmit = async function(e){
            e.preventDefault();
            var res = await fetch("/api/publish-broadcast", { method:"POST", headers:{ "Content-Type":"application/json", "Accept":"application/json", "X-Requested-With":"fetch" }, body: JSON.stringify({ title: document.getElementById("bcTitle").value, message: document.getElementById("bcMsg").value, action_url: document.getElementById("bcUrl").value }) });
            if (res.ok) { toast("Broadcast published to all devices"); await refreshData(true); } else { toast("Broadcast failed"); }
          };
        }
        document.querySelectorAll("[data-load-bc]").forEach(function(b){ b.onclick = function(){ var item = (state.data.broadcasts || [])[parseInt(b.dataset.loadBc,10)]; if (!item) return; document.getElementById("bcTitle").value = item.title; document.getElementById("bcMsg").value = item.message; document.getElementById("bcUrl").value = item.action_url || ""; toast("Loaded into editor"); }; });
        document.querySelectorAll("[data-resend-bc]").forEach(function(b){ b.onclick = async function(){ var item = (state.data.broadcasts || [])[parseInt(b.dataset.resendBc,10)]; if (!item) return; var res = await fetch("/api/publish-broadcast", { method:"POST", headers:{ "Content-Type":"application/json", "Accept":"application/json", "X-Requested-With":"fetch" }, body: JSON.stringify({ title: item.title, message: item.message, action_url: item.action_url || "" }) }); if (res.ok) { toast("Broadcast resent!"); await refreshData(true); } }; });
        var relForm = document.getElementById("releaseForm");
        if (relForm) {
          relForm.onsubmit = async function(e){
            e.preventDefault();
            var fd = new FormData(relForm);
            var res = await fetch("/api/publish-update", { method:"POST", headers:{ "Content-Type":"application/json", "Accept":"application/json", "X-Requested-With":"fetch" }, body: JSON.stringify({ version_code: Number(fd.get("version_code")), version_name: fd.get("version_name"), download_url: fd.get("download_url"), release_notes: fd.get("release_notes") }) });
            if (res.ok) { toast("New release published!"); await refreshData(true); } else { toast("Failed to publish release"); }
          };
        }
      }

      function render() {
        try {
          renderNav();
          var root = document.getElementById("appRoot");
          if (!root) return;
          if (state.view === "trending") root.innerHTML = renderTrending();
          else if (state.view === "reviews") root.innerHTML = renderReviews();
          else if (state.view === "broadcast") root.innerHTML = renderBroadcast();
          else if (state.view === "releases") root.innerHTML = renderReleases();
          else if (state.view === "audience") root.innerHTML = renderAudience();
          else root.innerHTML = renderOverview();
          bindViewEvents();
        } catch (err) {
          console.error("Dashboard render error:", err);
          var root = document.getElementById("appRoot");
          if (root) {
            root.innerHTML = '<div class="card" style="color:var(--rose);"><h3>Dashboard UI Render Error</h3><p>' + esc(err.message) + '</p></div>';
          }
        }
      }

      window.addEventListener("hashchange", function() {
        var h = location.hash.replace("#", "");
        if (h && VIEWS.some(function(v){ return v.id === h; })) {
          state.view = h;
          render();
        }
      });

      var refreshBtn = document.getElementById("refreshBtn");
      if (refreshBtn) refreshBtn.onclick = function(){ refreshData(false); };

      var autoSel = document.getElementById("autoRefreshSelect");
      if (autoSel) {
        autoSel.onchange = function(e){
          clearInterval(state.timerId);
          var sec = parseInt(e.target.value, 10);
          if (sec > 0) { state.timerId = setInterval(function(){ refreshData(true); }, sec * 1000); toast("Auto-refresh every " + sec + "s"); }
        };
      }

      var themeBtn = document.getElementById("themeBtn");
      if (themeBtn) {
        themeBtn.onclick = function(){
          var isDark = document.documentElement.classList.toggle("dark");
          themeBtn.textContent = isDark ? "Light Mode" : "Dark Mode";
        };
      }

      var csvBtn = document.getElementById("exportCsvBtn");
      if (csvBtn) {
        csvBtn.onclick = function(){
          var rows = getFilteredTrending();
          var csvHeader = "Rank,Device,Title,URL,Count,Timestamp_IST";
          var csvLines = rows.map(function(r){ return [r._rank, r.device_model, r.title, r.url, r.total_count, fmtIST(r.created_at)].map(csvCell).join(","); });
          var csv = [csvHeader].concat(csvLines).join(String.fromCharCode(10));
          var a = document.createElement("a"); a.href = URL.createObjectURL(new Blob([csv], { type: "text/csv;charset=utf-8" })); a.download = "video-downloader-telemetry.csv"; a.click();
          toast("Exported " + rows.length + " rows to CSV");
        };
      }

      render();
    })();
  </script>
</body>
</html>`;
}
