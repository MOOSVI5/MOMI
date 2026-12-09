// Momi Web Supabase Client (Auth + REST + Storage + Realtime + Egress Cache)
(function () {
  const cfg = window.MOMI_CONFIG || {};
  const BASE_URL = (cfg.SUPABASE_URL || "").replace(/\/+$/, "");
  const ANON_KEY = (cfg.SUPABASE_ANON_KEY || "").trim();
  const SESSION_KEY = "momi_web_session_v1";
  const FEED_CACHE_KEY = "momi_web_feed_cache_v1";

  function loadSession() {
    try {
      const raw = localStorage.getItem(SESSION_KEY);
      if (!raw) return null;
      const parsed = JSON.parse(raw);
      return parsed && parsed.accessToken && parsed.userId ? parsed : null;
    } catch {
      return null;
    }
  }

  function saveSession(session) {
    try {
      if (!session) {
        localStorage.removeItem(SESSION_KEY);
      } else {
        localStorage.setItem(SESSION_KEY, JSON.stringify(session));
      }
    } catch {
      // Ignore storage quota errors
    }
  }

  function isJwtExpiredOrSoon(token) {
    try {
      const parts = String(token || "").split(".");
      if (parts.length < 2) return false;
      const payload = JSON.parse(atob(parts[1].replace(/-/g, "+").replace(/_/g, "/")));
      if (!payload || !payload.exp) return false;
      return Date.now() / 1000 >= payload.exp - 45;
    } catch {
      return false;
    }
  }

  function authHeaders(accessToken, extra) {
    const token = (accessToken || "").trim();
    const headers = {
      apikey: ANON_KEY,
      ...(extra || {})
    };
    if (token) {
      headers.Authorization = `Bearer ${token}`;
    } else if (ANON_KEY.startsWith("eyJ")) {
      headers.Authorization = `Bearer ${ANON_KEY}`;
    }
    return headers;
  }

  async function parseJsonSafe(res) {
    const text = await res.text();
    if (!text) return null;
    try {
      return JSON.parse(text);
    } catch {
      return { message: text };
    }
  }

  let activeSession = loadSession();
  let refreshPromise = null;

  async function ensureFreshToken(force = false) {
    if (!activeSession) return null;
    if (!force && !isJwtExpiredOrSoon(activeSession.accessToken)) {
      return activeSession.accessToken;
    }
    if (!activeSession.refreshToken) return activeSession.accessToken;
    if (refreshPromise) return refreshPromise;

    refreshPromise = (async () => {
      try {
        const res = await fetch(`${BASE_URL}/auth/v1/token?grant_type=refresh_token`, {
          method: "POST",
          headers: authHeaders(null, { "Content-Type": "application/json" }),
          body: JSON.stringify({ refresh_token: activeSession.refreshToken })
        });
        const data = await parseJsonSafe(res);
        if (!res.ok || !data || !data.access_token) {
          if (res.status === 400 || res.status === 401) {
            activeSession = null;
            saveSession(null);
          }
          return activeSession ? activeSession.accessToken : null;
        }
        const user = data.user || {};
        const meta = user.user_metadata || {};
        activeSession = {
          accessToken: data.access_token,
          refreshToken: data.refresh_token || activeSession.refreshToken,
          userId: user.id || activeSession.userId,
          email: user.email || activeSession.email || "",
          displayName: meta.full_name || meta.name || activeSession.displayName || "",
          avatarUrl: meta.avatar_url || meta.picture || activeSession.avatarUrl || ""
        };
        saveSession(activeSession);
        return activeSession.accessToken;
      } catch {
        return activeSession ? activeSession.accessToken : null;
      } finally {
        refreshPromise = null;
      }
    })();

    return refreshPromise;
  }

  async function restFetch(path, options = {}) {
    let token = await ensureFreshToken(false);
    const run = async (t) => {
      return fetch(`${BASE_URL}${path}`, {
        method: options.method || "GET",
        headers: authHeaders(t, options.headers),
        body: options.body
      });
    };

    let res = await run(token);
    if (res.status === 401 && activeSession) {
      token = await ensureFreshToken(true);
      if (token) res = await run(token);
    }
    return res;
  }

  async function fetchArray(tableQuery) {
    try {
      const res = await restFetch(`/rest/v1/${tableQuery}`);
      if (!res.ok) return [];
      const data = await parseJsonSafe(res);
      return Array.isArray(data) ? data : [];
    } catch {
      return [];
    }
  }

  async function upsertRow(table, row, onConflict) {
    const qs = onConflict ? `?on_conflict=${encodeURIComponent(onConflict)}` : "";
    const res = await restFetch(`/rest/v1/${table}${qs}`, {
      method: "POST",
      headers: {
        "Content-Type": "application/json",
        Prefer: "resolution=merge-duplicates,return=representation"
      },
      body: JSON.stringify(row)
    });
    const data = await parseJsonSafe(res);
    if (!res.ok) {
      const msg = (data && (data.message || data.error_description || data.hint)) || `HTTP ${res.status}`;
      throw new Error(msg);
    }
    return Array.isArray(data) ? data[0] : data;
  }

  async function updateRows(table, filterQuery, patch) {
    const res = await restFetch(`/rest/v1/${table}?${filterQuery}`, {
      method: "PATCH",
      headers: {
        "Content-Type": "application/json",
        Prefer: "return=representation"
      },
      body: JSON.stringify(patch)
    });
    const data = await parseJsonSafe(res);
    if (!res.ok) {
      const msg = (data && (data.message || data.error_description)) || `HTTP ${res.status}`;
      throw new Error(msg);
    }
    return Array.isArray(data) ? data : [];
  }

  async function deleteRows(table, filterQuery) {
    const res = await restFetch(`/rest/v1/${table}?${filterQuery}`, {
      method: "DELETE"
    });
    if (!res.ok) {
      const data = await parseJsonSafe(res);
      const msg = (data && (data.message || data.error_description)) || `HTTP ${res.status}`;
      throw new Error(msg);
    }
    return true;
  }

  async function uploadStorageObject(bucket, path, blob, contentType) {
    const safePath = String(path || "").replace(/^\/+/, "");
    const token = await ensureFreshToken(false);
    const headers = authHeaders(token, {
      "Content-Type": contentType || blob.type || "application/octet-stream",
      "x-upsert": "true",
      "cache-control": "max-age=31536000"
    });
    const res = await fetch(`${BASE_URL}/storage/v1/object/${bucket}/${safePath}`, {
      method: "POST",
      headers,
      body: blob
    });
    if (!res.ok) {
      const errData = await parseJsonSafe(res);
      if (res.status === 413) {
        throw new Error("File exceeds the 50 MB upload limit. Please pick a smaller or shorter clip.");
      }
      throw new Error((errData && (errData.message || errData.error)) || `Upload failed (HTTP ${res.status})`);
    }
    return `${BASE_URL}/storage/v1/object/public/${bucket}/${safePath}`;
  }

  function cleanUsernameSeed(raw) {
    const base = String(raw || "momi.creator")
      .toLowerCase()
      .replace(/[^a-z0-9._]/g, "")
      .replace(/^\.+|\.+$/g, "")
      .slice(0, 28);
    return base || `momi.${Math.random().toString(36).slice(2, 7)}`;
  }

  async function ensureUserProfile(session) {
    if (!session || !session.userId) return null;
    const existing = await fetchArray(`profiles?select=*&user_id=eq.${encodeURIComponent(session.userId)}&limit=1`);
    if (existing.length > 0) return existing[0];

    if (session.email) {
      const byEmail = await fetchArray(`profiles?select=*&email=ilike.${encodeURIComponent(session.email)}&limit=1`);
      if (byEmail.length > 0) return byEmail[0];
    }

    const emailLocal = (session.email || "").split("@")[0];
    const usernameBase = cleanUsernameSeed(session.displayName || emailLocal);
    let candidate = usernameBase;
    const taken = await fetchArray(`profiles?select=user_id&username=eq.${encodeURIComponent(candidate)}&limit=1`);
    if (taken.length > 0) {
      candidate = `${usernameBase.slice(0, 22)}${Math.floor(100 + Math.random() * 900)}`;
    }

    const row = {
      user_id: session.userId,
      username: candidate,
      email: session.email || "",
      phone: "",
      display_name: (session.displayName || emailLocal || candidate).slice(0, 80),
      category: "Creator",
      bio: "Sharing moments, stories & clips on Momi.",
      website: "",
      avatar_key: "avatar_aria",
      avatar_url: session.avatarUrl || null,
      followers_count: 0,
      following_count: 0,
      is_verified: false,
      role: "USER"
    };
    try {
      return await upsertRow("profiles", row, "user_id");
    } catch {
      return row;
    }
  }

  async function completeAuthFromOAuthHash() {
    const hash = window.location.hash || "";
    if (!hash.includes("access_token=")) return null;
    const params = new URLSearchParams(hash.replace(/^#/, ""));
    const accessToken = params.get("access_token");
    const refreshToken = params.get("refresh_token") || "";
    if (!accessToken) return null;

    try {
      const res = await fetch(`${BASE_URL}/auth/v1/user`, {
        headers: authHeaders(accessToken)
      });
      const user = await parseJsonSafe(res);
      if (!res.ok || !user || !user.id) return null;
      const meta = user.user_metadata || {};
      activeSession = {
        accessToken,
        refreshToken,
        userId: user.id,
        email: user.email || "",
        displayName: meta.full_name || meta.name || "",
        avatarUrl: meta.avatar_url || meta.picture || ""
      };
      saveSession(activeSession);
      // Strip OAuth token fragment cleanly while preserving ?post= or ?user= query params
      window.history.replaceState(null, "", window.location.pathname + window.location.search);
      return activeSession;
    } catch {
      return null;
    }
  }

  function startGoogleOAuth() {
    const redirectUrl = `${window.location.origin}${window.location.pathname}${window.location.search}`;
    const target = `${BASE_URL}/auth/v1/authorize?provider=google&redirect_to=${encodeURIComponent(redirectUrl)}`;
    window.location.assign(target);
  }

  async function signInWithEmail(email, password) {
    const res = await fetch(`${BASE_URL}/auth/v1/token?grant_type=password`, {
      method: "POST",
      headers: authHeaders(null, { "Content-Type": "application/json" }),
      body: JSON.stringify({ email: email.trim().toLowerCase(), password })
    });
    const data = await parseJsonSafe(res);
    if (!res.ok || !data || !data.access_token) {
      throw new Error((data && (data.error_description || data.msg || data.message)) || "Invalid email or password.");
    }
    const user = data.user || {};
    const meta = user.user_metadata || {};
    activeSession = {
      accessToken: data.access_token,
      refreshToken: data.refresh_token || "",
      userId: user.id,
      email: user.email || email.trim().toLowerCase(),
      displayName: meta.full_name || meta.name || "",
      avatarUrl: meta.avatar_url || meta.picture || ""
    };
    saveSession(activeSession);
    return activeSession;
  }

  async function signUpWithEmail(email, password, displayName) {
    const redirectUrl = `${window.location.origin}${window.location.pathname}`;
    const res = await fetch(`${BASE_URL}/auth/v1/signup`, {
      method: "POST",
      headers: authHeaders(null, { "Content-Type": "application/json" }),
      body: JSON.stringify({
        email: email.trim().toLowerCase(),
        password,
        options: {
          emailRedirectTo: redirectUrl,
          data: { full_name: (displayName || "").trim() }
        }
      })
    });
    const data = await parseJsonSafe(res);
    if (!res.ok) {
      throw new Error((data && (data.error_description || data.msg || data.message)) || "Could not create account.");
    }
    if (data && data.access_token && data.user) {
      activeSession = {
        accessToken: data.access_token,
        refreshToken: data.refresh_token || "",
        userId: data.user.id,
        email: data.user.email || email.trim().toLowerCase(),
        displayName: (displayName || "").trim(),
        avatarUrl: ""
      };
      saveSession(activeSession);
      return { session: activeSession, confirmationRequired: false };
    }
    return { session: null, confirmationRequired: true };
  }

  async function sendPasswordReset(email) {
    const redirectUrl = `${window.location.origin}${window.location.pathname}`;
    const res = await fetch(`${BASE_URL}/auth/v1/recover`, {
      method: "POST",
      headers: authHeaders(null, { "Content-Type": "application/json" }),
      body: JSON.stringify({ email: email.trim().toLowerCase(), redirect_to: redirectUrl })
    });
    if (!res.ok) {
      const data = await parseJsonSafe(res);
      throw new Error((data && (data.msg || data.message)) || "Could not send password reset email.");
    }
    return true;
  }

  function signOut() {
    activeSession = null;
    saveSession(null);
  }

  async function fetchFeedBundle(uid) {
    const cutoffIso = new Date(Date.now() - 86_400_000).toISOString();
    const encUid = encodeURIComponent(uid || "");
    const postsLimit = cfg.POSTS_LIMIT || 20;
    const storiesLimit = cfg.STORIES_LIMIT || 25;
    const profilesLimit = cfg.PROFILES_LIMIT || 60;
    const commentsLimit = cfg.COMMENTS_LIMIT || 140;

    const tasks = [
      fetchArray(`profiles?select=*&limit=${profilesLimit}`),
      fetchArray(`posts?select=*&order=created_at.desc&limit=${postsLimit}`),
      fetchArray(`stories?select=*&created_at=gte.${encodeURIComponent(cutoffIso)}&order=created_at.desc&limit=${storiesLimit}`),
      fetchArray(`comments?select=*&order=created_at.asc&limit=${commentsLimit}`),
      fetchArray(`live_streams?select=*&is_live=eq.true&order=updated_at.desc&limit=12`),
      fetchArray(`pages?select=*&order=created_at.desc&limit=40`),
      fetchArray(`groups?select=*&order=created_at.desc&limit=40`),
      fetchArray(`showcase_accounts?select=*&limit=35`),
      fetchArray(`app_config?select=*&id=eq.monetization&limit=1`),
      fetchArray(`user_interactions?select=user_id,target_type,target_id&target_type=in.(LIKED_POST,VIEWED_POST)&limit=300`)
    ];

    if (uid) {
      tasks.push(
        fetchArray(`follows?select=*&limit=120`),
        fetchArray(`user_interactions?select=*&user_id=eq.${encUid}&limit=250`),
        fetchArray(`notifications?select=*&user_id=eq.${encUid}&order=created_at.desc&limit=30`),
        fetchArray(`threads?select=*&or=(user_a_id.eq.${encUid},user_b_id.eq.${encUid})&order=updated_at.desc&limit=25`),
        fetchArray(`wallets?select=*&user_id=eq.${encUid}&limit=1`),
        fetchArray(`credit_transactions?select=*&or=(sender_uid.eq.${encUid},recipient_uid.eq.${encUid})&order=created_at.desc&limit=25`),
        fetchArray(`page_follows?select=page_id&user_id=eq.${encUid}&limit=80`),
        fetchArray(`group_members?select=group_id&user_id=eq.${encUid}&limit=80`)
      );
    }

    const res = await Promise.all(tasks);
    const bundle = {
      profiles: res[0],
      posts: res[1],
      stories: res[2],
      comments: res[3],
      liveStreams: res[4],
      pages: res[5],
      groups: res[6],
      showcaseAccounts: res[7],
      appConfig: res[8][0] || null,
      publicEngagements: res[9],
      follows: uid ? res[10] : [],
      userInteractions: uid ? res[11] : [],
      notifications: uid ? res[12] : [],
      threads: uid ? res[13] : [],
      wallet: uid ? (res[14][0] || null) : null,
      transactions: uid ? res[15] : [],
      pageFollowedIds: uid ? res[16].map((r) => r.page_id) : [],
      groupJoinedIds: uid ? res[17].map((r) => r.group_id) : [],
      fetchedAt: Date.now()
    };

    try {
      localStorage.setItem(FEED_CACHE_KEY, JSON.stringify({
        profiles: bundle.profiles.slice(0, 40),
        posts: bundle.posts.slice(0, 20),
        stories: bundle.stories.slice(0, 20),
        pages: bundle.pages.slice(0, 25),
        groups: bundle.groups.slice(0, 25),
        showcaseAccounts: bundle.showcaseAccounts.slice(0, 25),
        fetchedAt: bundle.fetchedAt
      }));
    } catch {
      // Ignore quota errors
    }

    return bundle;
  }

  function loadCachedFeedSnapshot() {
    try {
      const raw = localStorage.getItem(FEED_CACHE_KEY);
      return raw ? JSON.parse(raw) : null;
    } catch {
      return null;
    }
  }

  function connectRealtime(onChange) {
    if (!BASE_URL || !ANON_KEY) return () => {};
    const wsUrl = `${BASE_URL.replace(/^https:/, "wss:")}/realtime/v1/websocket?apikey=${encodeURIComponent(ANON_KEY)}&vsn=1.0.0`;
    let socket = null;
    let heartbeat = null;
    let closedByCaller = false;
    let refCounter = 1;

    function open() {
      if (closedByCaller) return;
      try {
        socket = new WebSocket(wsUrl);
      } catch {
        return;
      }
      socket.onopen = () => {
        const token = activeSession && activeSession.accessToken ? activeSession.accessToken : ANON_KEY;
        const joinPayload = {
          config: {
            broadcast: { self: false },
            presence: { key: "" },
            postgres_changes: [
              { event: "*", schema: "public", table: "posts" },
              { event: "*", schema: "public", table: "comments" },
              { event: "*", schema: "public", table: "stories" },
              { event: "*", schema: "public", table: "notifications" },
              { event: "*", schema: "public", table: "chat_messages" }
            ]
          },
          access_token: token
        };
        socket.send(JSON.stringify({
          topic: "realtime:momi_web",
          event: "phx_join",
          payload: joinPayload,
          ref: String(refCounter++)
        }));
        heartbeat = setInterval(() => {
          if (socket && socket.readyState === WebSocket.OPEN) {
            socket.send(JSON.stringify({
              topic: "phoenix",
              event: "heartbeat",
              payload: {},
              ref: String(refCounter++)
            }));
          }
        }, 28000);
      };
      socket.onmessage = (ev) => {
        try {
          const msg = JSON.parse(ev.data);
          if (msg.event === "postgres_changes" && msg.payload && msg.payload.data) {
            onChange(msg.payload.data);
          }
        } catch {
          // Ignore malformed frame
        }
      };
      socket.onclose = () => {
        if (heartbeat) clearInterval(heartbeat);
        if (!closedByCaller) {
          setTimeout(open, 8000);
        }
      };
    }

    open();
    return () => {
      closedByCaller = true;
      if (heartbeat) clearInterval(heartbeat);
      if (socket) socket.close();
    };
  }

  window.MomiSupabase = {
    getSession: () => activeSession,
    completeAuthFromOAuthHash,
    startGoogleOAuth,
    signInWithEmail,
    signUpWithEmail,
    sendPasswordReset,
    signOut,
    ensureUserProfile,
    fetchFeedBundle,
    loadCachedFeedSnapshot,
    fetchArray,
    upsertRow,
    updateRows,
    deleteRows,
    uploadStorageObject,
    connectRealtime
  };
})();
