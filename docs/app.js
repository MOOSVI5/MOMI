// Momi Web App — Synced with Momi Android (v2.3) & Supabase
(function () {
  const cfg = window.MOMI_CONFIG || {};
  const sb = window.MomiSupabase;

  const THEME_KEY = "momi_web_theme_mode";
  const SCHEME_KEY = "momi_web_color_scheme";
  const GUEST_KEY = "momi_web_guest_mode";

  const ColorSchemes = [
    { id: "EMERALD_MAROON", name: "Emerald Green + Maroon", sub: "Deep Emerald & Rich Maroon", grad: "linear-gradient(135deg,#10b981,#047857,#881337)" },
    { id: "WHITE_GREY", name: "White + Grey", sub: "Crisp Minimal Studio", grad: "linear-gradient(135deg,#ffffff,#d1d5db,#4b5563)" },
    { id: "GOLD_EMERALD", name: "Gold + Emerald Green", sub: "Warm Gold & Deep Emerald", grad: "linear-gradient(135deg,#fbbf24,#d97706,#059669)" }
  ];

  const Filters = [
    "NONE", "BLUE", "MAROON", "MONO", "WARM", "VINTAGE", "VIVID", "NOIR", "CINEMA", "PASTEL",
    "TEAL_ORANGE", "SUNSET", "CYBER", "EMERALD", "ROSE", "MATTE_FILM", "DREAMY", "VHS"
  ];

  const FilterLabels = {
    NONE: "Original",
    BLUE: "Silk Blue",
    MAROON: "Maroon",
    MONO: "Mono",
    WARM: "Golden",
    VINTAGE: "Vintage",
    VIVID: "Vivid",
    NOIR: "Noir",
    CINEMA: "Cinema",
    PASTEL: "Pastel",
    TEAL_ORANGE: "Teal & Orange",
    SUNSET: "Sunset Glow",
    CYBER: "Cyber Neon",
    EMERALD: "Emerald Film",
    ROSE: "Rose Quartz",
    MATTE_FILM: "Matte Film",
    DREAMY: "Dreamy",
    VHS: "Retro VHS"
  };

  const FilterParticleLabels = {
    NONE: "",
    BLUE: "Frost Drift",
    MAROON: "Velvet Bokeh",
    WARM: "Sun Motes",
    VINTAGE: "35mm Dust",
    VIVID: "Prism Glint",
    CINEMA: "Anamorphic Dust",
    PASTEL: "Petal Float",
    MONO: "Silver Dust",
    NOIR: "Noir Rain",
    TEAL_ORANGE: "Anamorphic Dust",
    SUNSET: "Golden Embers",
    CYBER: "Cyber Sparks",
    EMERALD: "Fireflies",
    ROSE: "Petal Float",
    MATTE_FILM: "35mm Dust",
    DREAMY: "Starlight",
    VHS: "VHS Glints"
  };

  function particleCanvasHtml(filterTag, isPrebakedVideo) {
    if (isPrebakedVideo) return "";
    const clean = Filters.includes(filterTag) ? filterTag : "NONE";
    if (clean === "NONE") return "";
    return `<canvas class="momi-particle-canvas" data-particle-filter="${esc(clean)}"></canvas>`;
  }

  function encodeStoryImageKey(baseKey, filterTag) {
    const cleanBase = String(baseKey || "img_post_coastal").split("|flt:")[0].trim() || "img_post_coastal";
    const cleanFilter = String(filterTag || "NONE").trim().toUpperCase().replace(/\|/g, "");
    if (!cleanFilter || cleanFilter === "NONE") return cleanBase.slice(0, 64);
    return `${cleanBase}|flt:${cleanFilter}`.slice(0, 64);
  }

  function decodeStoryFilterTag(rawImageKey) {
    const raw = String(rawImageKey || "");
    const idx = raw.indexOf("|flt:");
    if (idx < 0) return "NONE";
    const tag = raw.slice(idx + 5).split("|")[0].trim().toUpperCase();
    return Filters.includes(tag) ? tag : "NONE";
  }

  const state = {
    session: sb.getSession(),
    guestMode: localStorage.getItem(GUEST_KEY) === "1",
    themeMode: localStorage.getItem(THEME_KEY) || "AUTO", // LIGHT | DARK | AUTO
    colorScheme: localStorage.getItem(SCHEME_KEY) || "EMERALD_MAROON",
    tab: "home", // home | explore | create | clips | profile | communities | notifications | messages
    feedFilter: "For You", // For You | Following | Saved
    exploreCategory: "All",
    searchQuery: "",
    profileTab: "posts", // posts | clips | saved
    homeMenuOpen: false,
    signInMenuOpen: false,
    signInMode: "signin", // signin | signup | reset
    signInError: "",
    signInInfo: "",
    signInBusy: false,
    feedMuted: true,
    loading: true,
    syncing: false,
    currentProfile: null,
    profiles: [],
    posts: [],
    stories: [],
    comments: [],
    liveStreams: [],
    pages: [],
    groups: [],
    showcaseAccounts: [],
    follows: [],
    likedPostIds: new Set(),
    viewedPostIds: new Set(),
    bookmarkedPostIds: new Set(),
    seenStoryIds: new Set(),
    likedCommentIds: new Set(),
    pageFollowedIds: new Set(),
    groupJoinedIds: new Set(),
    notifications: [],
    threads: [],
    wallet: null,
    transactions: [],
    carouselIdx: {}, // postId -> index
    expandedComments: new Set(),
    activeModal: null, // { type, ... }
    createDraft: {
      mode: "POST", // POST | STORY
      file: null,
      previewUrl: "",
      mediaType: "IMAGE",
      width: 0,
      height: 0,
      durationSec: 0,
      sizeBytes: 0,
      processedBlob: null,
      filter: "NONE",
      aspect: "1:1",
      caption: "",
      location: "",
      isReel: false,
      communityId: "",
      busy: false,
      error: ""
    },
    activeChatMessages: [],
    activeLiveRoom: null,
    deepLinkHandled: false
  };

  // ---------- Helpers ----------
  function esc(val) {
    return String(val == null ? "" : val)
      .replace(/&/g, "&amp;")
      .replace(/</g, "&lt;")
      .replace(/>/g, "&gt;")
      .replace(/"/g, "&quot;")
      .replace(/'/g, "&#39;");
  }

  function safeUrl(raw) {
    if (!raw) return "";
    const s = String(raw).trim();
    if (/^(https?:\/\/|blob:|data:image\/|data:video\/)/i.test(s)) return s;
    return "";
  }

  function formatCount(n) {
    const num = Number(n || 0);
    if (num >= 1_000_000) return (num / 1_000_000).toFixed(1).replace(/\.0$/, "") + "M";
    if (num >= 1_000) return (num / 1_000).toFixed(1).replace(/\.0$/, "") + "K";
    return String(num);
  }

  function timeAgo(iso) {
    if (!iso) return "Just now";
    const diffSec = Math.max(0, Math.floor((Date.now() - new Date(iso).getTime()) / 1000));
    if (diffSec < 60) return "Just now";
    if (diffSec < 3600) return `${Math.floor(diffSec / 60)}m`;
    if (diffSec < 86400) return `${Math.floor(diffSec / 3600)}h`;
    return `${Math.floor(diffSec / 86400)}d`;
  }

  function formatDuration(sec) {
    const s = Math.max(0, Math.round(sec || 0));
    const m = Math.floor(s / 60);
    const r = s % 60;
    return `${m}:${r < 10 ? "0" : ""}${r}`;
  }

  function formatBytesMB(bytes) {
    return (Math.max(0, bytes || 0) / (1024 * 1024)).toFixed(1) + " MB";
  }

  function showToast(msg) {
    const root = document.getElementById("toast-root");
    if (!root) return;
    const el = document.createElement("div");
    el.className = "toast-item";
    el.textContent = msg;
    root.appendChild(el);
    setTimeout(() => el.remove(), 2600);
  }

  // ---------- Theme & Color Scheme ----------
  const darkMql = window.matchMedia && window.matchMedia("(prefers-color-scheme: dark)");
  function applyTheme() {
    const isDark = state.themeMode === "DARK" || (state.themeMode === "AUTO" && darkMql && darkMql.matches);
    const html = document.documentElement;
    html.setAttribute("data-theme", isDark ? "dark" : "light");
    html.setAttribute("data-scheme", state.colorScheme);
    const meta = document.getElementById("meta-theme-color");
    if (meta) {
      meta.setAttribute("content", isDark ? "#06110e" : "#047857");
    }
  }

  if (darkMql && darkMql.addEventListener) {
    darkMql.addEventListener("change", () => {
      if (state.themeMode === "AUTO") applyTheme();
    });
  }

  function setThemeMode(mode) {
    state.themeMode = mode;
    localStorage.setItem(THEME_KEY, mode);
    applyTheme();
    render();
  }

  function setColorScheme(scheme) {
    state.colorScheme = scheme;
    localStorage.setItem(SCHEME_KEY, scheme);
    applyTheme();
    render();
  }

  // ---------- SVG Icons ----------
  const Icons = {
    home: '<svg viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2"><path d="M3 10.5 12 3l9 7.5V20a1 1 0 0 1-1 1h-5v-6H9v6H4a1 1 0 0 1-1-1z"/></svg>',
    search: '<svg viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2"><circle cx="11" cy="11" r="7"/><path d="m20 20-3.5-3.5"/></svg>',
    create: '<svg viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2"><rect x="3" y="3" width="18" height="18" rx="4"/><path d="M12 8v8M8 12h8"/></svg>',
    clips: '<svg viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2"><rect x="3" y="4" width="18" height="16" rx="3"/><path d="m10 9 5 3-5 3z" fill="currentColor" stroke="none"/></svg>',
    profile: '<svg viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2"><circle cx="12" cy="8" r="4"/><path d="M4 20c1.8-3.8 5-5.5 8-5.5s6.2 1.7 8 5.5"/></svg>',
    heart: '<svg viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2"><path d="M12 20.5s-7-4.5-9-9a5.2 5.2 0 0 1 9-4.5 5.2 5.2 0 0 1 9 4.5c-2 4.5-9 9-9 9z"/></svg>',
    heartFill: '<svg viewBox="0 0 24 24" fill="currentColor"><path d="M12 20.5s-7-4.5-9-9a5.2 5.2 0 0 1 9-4.5 5.2 5.2 0 0 1 9 4.5c-2 4.5-9 9-9 9z"/></svg>',
    comment: '<svg viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2"><path d="M21 11.5a8.5 8.5 0 0 1-12.5 7.5L3 20.5l1.5-5A8.5 8.5 0 1 1 21 11.5z"/></svg>',
    share: '<svg viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2"><path d="M22 2 11 13M22 2l-7 20-4-9-9-4z"/></svg>',
    bookmark: '<svg viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2"><path d="M6 3h12a1 1 0 0 1 1 1v17l-7-4-7 4V4a1 1 0 0 1 1-1z"/></svg>',
    bookmarkFill: '<svg viewBox="0 0 24 24" fill="currentColor"><path d="M6 3h12a1 1 0 0 1 1 1v17l-7-4-7 4V4a1 1 0 0 1 1-1z"/></svg>',
    groups: '<svg viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2"><circle cx="9" cy="8" r="3"/><circle cx="16.5" cy="9.5" r="2.5"/><path d="M3 19c.6-3.2 3-4.8 6-4.8s5.4 1.6 6 4.8M15 14.5c2.2.3 4 1.6 4.5 4.5"/></svg>',
    chevronDown: '<svg width="18" height="18" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2.4"><path d="m6 9 6 6 6-6"/></svg>',
    moreVert: '<svg viewBox="0 0 24 24" fill="currentColor"><circle cx="12" cy="5" r="1.8"/><circle cx="12" cy="12" r="1.8"/><circle cx="12" cy="19" r="1.8"/></svg>',
    menu: '<svg viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2.2"><path d="M4 6h16M4 12h16M4 18h16"/></svg>',
    verified: '<svg width="15" height="15" viewBox="0 0 24 24" fill="currentColor"><path d="M12 2 9.2 4.3 5.6 4.1 4.8 7.6 2 10l1.4 3.4L2.6 17l3.3 1.6.9 3.5 3.6-.3L12 23l2.6-1.2 3.6.3.9-3.5L22.4 17l-.8-3.6L23 10l-2.8-2.4-.8-3.5-3.6.2z"/><path d="m10.5 14.6-2.7-2.7 1.3-1.3 1.4 1.4 3.8-3.8 1.3 1.3z" fill="#fff"/></svg>',
    mute: '<svg width="18" height="18" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2"><path d="M11 5 6 9H2v6h4l5 4zM22 9l-6 6M16 9l6 6"/></svg>',
    sound: '<svg width="18" height="18" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2"><path d="M11 5 6 9H2v6h4l5 4zM15.5 8.5a5 5 0 0 1 0 7M18.5 5.5a9 9 0 0 1 0 13"/></svg>',
    trash: '<svg width="18" height="18" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2"><path d="M3 6h18M8 6V4h8v2M6 6l1 14h10l1-14"/></svg>',
    close: '<svg width="20" height="20" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2.2"><path d="M18 6 6 18M6 6l12 12"/></svg>'
  };

  function avatarHtml(name, avatarUrl, size = 40) {
    const clean = safeUrl(avatarUrl);
    const letter = esc((name || "M").trim().charAt(0).toUpperCase() || "M");
    if (clean) {
      return `<div class="avatar" style="width:${size}px;height:${size}px;"><img src="${esc(clean)}" alt="${esc(name || "Creator")}" loading="lazy" /></div>`;
    }
    return `<div class="avatar" style="width:${size}px;height:${size}px;font-size:${Math.round(size * 0.42)}px;">${letter}</div>`;
  }

  function themeSwitcherHtml(contextPrefix) {
    const opts = [
      { id: "LIGHT", label: "Light" },
      { id: "DARK", label: "Dark" },
      { id: "AUTO", label: "Auto" }
    ];
    return `
      <div class="theme-segment" role="group" aria-label="Theme">
        ${opts.map((o) => `
          <button type="button"
            class="theme-seg-btn ${state.themeMode === o.id ? "active" : ""}"
            data-action="set-theme"
            data-theme="${o.id}"
            data-testid="${contextPrefix}-theme-${o.id.toLowerCase()}">
            ${o.label}
          </button>
        `).join("")}
      </div>
    `;
  }

  function findProfile(uid, username) {
    if (uid) {
      const byUid = state.profiles.find((p) => p.user_id === uid);
      if (byUid) return byUid;
    }
    if (username) {
      const lower = username.toLowerCase();
      const byUser = state.profiles.find((p) => (p.username || "").toLowerCase() === lower);
      if (byUser) return byUser;
      const sc = state.showcaseAccounts.find((s) => (s.username || "").toLowerCase() === lower);
      if (sc) {
        return {
          user_id: `showcase_${sc.username}`,
          username: sc.username,
          display_name: sc.display_name,
          avatar_url: sc.avatar_url,
          bio: sc.bio,
          category: sc.category,
          is_verified: sc.is_verified,
          followers_count: 120,
          following_count: 18
        };
      }
    }
    return null;
  }

  function isFollowingUid(targetUid) {
    const me = state.session && state.session.userId;
    if (!me || !targetUid) return false;
    return state.follows.some((f) => f.follower_uid === me && f.target_uid === targetUid);
  }

  function formatCaptionWithTags(text) {
    const escaped = esc(text || "");
    return escaped
      .replace(/#([a-zA-Z0-9_]+)/g, '<span class="post-tag-link" data-action="search-tag" data-tag="#$1">#$1</span>')
      .replace(/@([a-zA-Z0-9._]+)/g, '<span class="post-tag-link" data-action="open-username" data-username="$1">@$1</span>');
  }

  // ---------- Data Sync ----------
  function applyBundle(bundle) {
    if (!bundle) return;
    state.profiles = bundle.profiles || [];
    state.posts = bundle.posts || [];
    state.stories = bundle.stories || [];
    state.comments = bundle.comments || [];
    state.liveStreams = bundle.liveStreams || [];
    state.pages = bundle.pages || [];
    state.groups = bundle.groups || [];
    state.showcaseAccounts = bundle.showcaseAccounts || [];
    state.follows = bundle.follows || [];
    state.notifications = bundle.notifications || [];
    state.threads = bundle.threads || [];
    state.wallet = bundle.wallet || null;
    state.transactions = bundle.transactions || [];
    state.pageFollowedIds = new Set(bundle.pageFollowedIds || []);
    state.groupJoinedIds = new Set(bundle.groupJoinedIds || []);

    const interactions = bundle.userInteractions || [];
    state.likedPostIds = new Set(interactions.filter((i) => i.target_type === "LIKED_POST").map((i) => i.target_id));
    state.viewedPostIds = new Set(interactions.filter((i) => i.target_type === "VIEWED_POST").map((i) => i.target_id));
    state.bookmarkedPostIds = new Set(interactions.filter((i) => i.target_type === "BOOKMARK").map((i) => i.target_id));
    state.seenStoryIds = new Set(interactions.filter((i) => i.target_type === "SEEN_STORY").map((i) => i.target_id));
    state.likedCommentIds = new Set(interactions.filter((i) => i.target_type === "LIKED_COMMENT").map((i) => i.target_id));

    if (state.session && state.session.userId) {
      state.currentProfile = state.profiles.find((p) => p.user_id === state.session.userId) || state.currentProfile;
    }
  }

  function handleDeepLinksOnce() {
    if (state.deepLinkHandled) return;
    state.deepLinkHandled = true;
    const params = new URLSearchParams(window.location.search);
    const postParam = params.get("post") || params.get("p");
    const userParam = params.get("user") || params.get("u");
    if (postParam) {
      const post = state.posts.find((p) => p.id === postParam);
      if (post) {
        state.activeModal = { type: "post-detail", postId: post.id };
        return;
      }
      // Fetch specific post if outside latest 20
      sb.fetchArray(`posts?select=*&id=eq.${encodeURIComponent(postParam)}&limit=1`).then((rows) => {
        if (rows[0]) {
          state.posts = [rows[0], ...state.posts];
          state.activeModal = { type: "post-detail", postId: rows[0].id };
          render();
        }
      });
    } else if (userParam) {
      const cleanUser = userParam.replace(/^@/, "");
      const prof = findProfile(null, cleanUser);
      if (prof) {
        state.activeModal = { type: "user-profile", userId: prof.user_id, username: prof.username };
      } else {
        sb.fetchArray(`profiles?select=*&username=ilike.${encodeURIComponent(cleanUser)}&limit=1`).then((rows) => {
          if (rows[0]) {
            state.profiles.push(rows[0]);
            state.activeModal = { type: "user-profile", userId: rows[0].user_id, username: rows[0].username };
            render();
          }
        });
      }
    }
  }

  async function refreshAll(silent = false) {
    if (!silent) {
      state.syncing = true;
      render();
    }
    try {
      const uid = state.session ? state.session.userId : "";
      if (state.session && !state.currentProfile) {
        state.currentProfile = await sb.ensureUserProfile(state.session);
      }
      const bundle = await sb.fetchFeedBundle(uid);
      applyBundle(bundle);
      handleDeepLinksOnce();
    } catch (e) {
      console.error(e);
    } finally {
      state.loading = false;
      state.syncing = false;
      render();
    }
  }

  // ---------- Actions & Mutations ----------
  function requireAuth(actionLabel) {
    if (state.session && state.session.userId) return true;
    showToast(`Sign in to ${actionLabel || "continue"}`);
    state.guestMode = false;
    render();
    return false;
  }

  async function toggleLikePost(postId) {
    if (!requireAuth("like posts")) return;
    const post = state.posts.find((p) => p.id === postId);
    if (!post) return;
    const uid = state.session.userId;
    const liked = state.likedPostIds.has(postId);
    const nextLikes = Math.max(0, Number(post.likes_count || 0) + (liked ? -1 : 1));
    post.likes_count = nextLikes;
    if (liked) state.likedPostIds.delete(postId);
    else state.likedPostIds.add(postId);
    render();

    try {
      if (liked) {
        await sb.deleteRows("user_interactions", `user_id=eq.${encodeURIComponent(uid)}&target_type=eq.LIKED_POST&target_id=eq.${encodeURIComponent(postId)}`);
      } else {
        await sb.upsertRow("user_interactions", { user_id: uid, target_type: "LIKED_POST", target_id: postId }, "user_id,target_type,target_id");
      }
      await sb.updateRows("posts", `id=eq.${encodeURIComponent(postId)}`, { likes_count: nextLikes });
      if (!liked && post.user_id && post.user_id !== uid) {
        const me = state.currentProfile;
        await sb.upsertRow("notifications", {
          user_id: post.user_id,
          actor_uid: uid,
          actor_username: (me && me.username) || "momi.user",
          actor_avatar_key: (me && me.avatar_key) || "avatar_aria",
          message: "liked your post.",
          section: "Today",
          is_unread: true
        });
      }
    } catch (e) {
      showToast(e.message || "Could not update like");
    }
  }

  async function toggleBookmarkPost(postId) {
    if (!requireAuth("save posts")) return;
    const uid = state.session.userId;
    const saved = state.bookmarkedPostIds.has(postId);
    if (saved) state.bookmarkedPostIds.delete(postId);
    else state.bookmarkedPostIds.add(postId);
    render();
    showToast(saved ? "Removed from Saved" : "Saved to bookmarks");
    try {
      if (saved) {
        await sb.deleteRows("user_interactions", `user_id=eq.${encodeURIComponent(uid)}&target_type=eq.BOOKMARK&target_id=eq.${encodeURIComponent(postId)}`);
      } else {
        await sb.upsertRow("user_interactions", { user_id: uid, target_type: "BOOKMARK", target_id: postId }, "user_id,target_type,target_id");
      }
    } catch (e) {
      showToast(e.message || "Could not update saved state");
    }
  }

  async function submitComment(postId, text) {
    if (!requireAuth("comment")) return;
    const clean = (text || "").trim().slice(0, 500);
    if (!clean) return;
    const uid = state.session.userId;
    const me = state.currentProfile || {};
    const post = state.posts.find((p) => p.id === postId);
    const id = (crypto.randomUUID && crypto.randomUUID()) || `c_${Date.now()}`;
    const newComment = {
      id,
      post_id: postId,
      user_id: uid,
      author_username: me.username || "momi.user",
      author_avatar_key: me.avatar_key || "avatar_aria",
      text: clean,
      likes_count: 0,
      created_at: new Date().toISOString()
    };
    state.comments.push(newComment);
    if (post) post.comments_count = Number(post.comments_count || 0) + 1;
    state.expandedComments.add(postId);
    render();

    try {
      await sb.upsertRow("comments", newComment, "id");
      if (post) {
        await sb.updateRows("posts", `id=eq.${encodeURIComponent(postId)}`, { comments_count: post.comments_count });
        if (post.user_id && post.user_id !== uid) {
          await sb.upsertRow("notifications", {
            user_id: post.user_id,
            actor_uid: uid,
            actor_username: me.username || "momi.user",
            actor_avatar_key: me.avatar_key || "avatar_aria",
            message: `commented: "${clean.slice(0, 80)}"`,
            section: "Today",
            is_unread: true
          });
        }
      }
    } catch (e) {
      showToast(e.message || "Failed to post comment");
    }
  }

  async function deleteComment(commentId, postId) {
    if (!requireAuth("delete comments")) return;
    state.comments = state.comments.filter((c) => c.id !== commentId);
    const post = state.posts.find((p) => p.id === postId);
    if (post) post.comments_count = Math.max(0, Number(post.comments_count || 0) - 1);
    render();
    try {
      await sb.deleteRows("comments", `id=eq.${encodeURIComponent(commentId)}`);
      if (post) await sb.updateRows("posts", `id=eq.${encodeURIComponent(postId)}`, { comments_count: post.comments_count });
      showToast("Comment deleted");
    } catch (e) {
      showToast(e.message || "Could not delete comment");
    }
  }

  async function deletePost(postId) {
    if (!requireAuth("delete posts")) return;
    if (!window.confirm("Delete this post permanently?")) return;
    state.posts = state.posts.filter((p) => p.id !== postId);
    if (state.activeModal && state.activeModal.type === "post-detail" && state.activeModal.postId === postId) {
      state.activeModal = null;
    }
    render();
    try {
      await sb.deleteRows("posts", `id=eq.${encodeURIComponent(postId)}`);
      showToast("Post deleted");
    } catch (e) {
      showToast(e.message || "Could not delete post");
    }
  }

  async function toggleFollow(targetUid, targetUsername) {
    if (!requireAuth("follow creators")) return;
    const uid = state.session.userId;
    if (!targetUid || targetUid === uid || targetUid.startsWith("showcase_")) return;
    const edgeId = `${uid}_${targetUid}`;
    const following = isFollowingUid(targetUid);
    const me = state.currentProfile || {};
    const targetProf = state.profiles.find((p) => p.user_id === targetUid);

    if (following) {
      state.follows = state.follows.filter((f) => f.id !== edgeId);
      if (targetProf) targetProf.followers_count = Math.max(0, Number(targetProf.followers_count || 0) - 1);
      if (state.currentProfile) state.currentProfile.following_count = Math.max(0, Number(state.currentProfile.following_count || 0) - 1);
    } else {
      state.follows.push({
        id: edgeId,
        follower_uid: uid,
        target_uid: targetUid,
        follower_username: me.username || "momi.user",
        target_username: targetUsername || (targetProf && targetProf.username) || "creator"
      });
      if (targetProf) targetProf.followers_count = Number(targetProf.followers_count || 0) + 1;
      if (state.currentProfile) state.currentProfile.following_count = Number(state.currentProfile.following_count || 0) + 1;
    }
    render();

    try {
      if (following) {
        await sb.deleteRows("follows", `id=eq.${encodeURIComponent(edgeId)}`);
      } else {
        await sb.upsertRow("follows", {
          id: edgeId,
          follower_uid: uid,
          target_uid: targetUid,
          follower_username: me.username || "momi.user",
          target_username: targetUsername || (targetProf && targetProf.username) || "creator"
        }, "id");
        await sb.upsertRow("notifications", {
          user_id: targetUid,
          actor_uid: uid,
          actor_username: me.username || "momi.user",
          actor_avatar_key: me.avatar_key || "avatar_aria",
          message: "started following you.",
          section: "Today",
          is_follow_action: true,
          is_unread: true
        });
      }
      if (targetProf) await sb.updateRows("profiles", `user_id=eq.${encodeURIComponent(targetUid)}`, { followers_count: targetProf.followers_count });
      if (state.currentProfile) await sb.updateRows("profiles", `user_id=eq.${encodeURIComponent(uid)}`, { following_count: state.currentProfile.following_count });
    } catch (e) {
      showToast(e.message || "Could not update follow");
    }
  }

  async function sharePost(post) {
    const url = `${cfg.WEB_APP_URL}?post=${encodeURIComponent(post.id)}`;
    const text = `See @${post.author_username}'s post on Momi:\n${url}`;
    if (navigator.share) {
      try {
        await navigator.share({ title: "Momi", text, url });
        return;
      } catch {
        // Fallback to clipboard
      }
    }
    try {
      await navigator.clipboard.writeText(url);
      showToast("Post link copied!");
    } catch {
      showToast(url);
    }
  }

  async function shareProfile(prof) {
    const url = `${cfg.WEB_APP_URL}?user=${encodeURIComponent(prof.username || "")}`;
    if (navigator.share) {
      try {
        await navigator.share({ title: `${prof.display_name} on Momi`, url });
        return;
      } catch {
        // Fallback
      }
    }
    try {
      await navigator.clipboard.writeText(url);
      showToast("Profile link copied!");
    } catch {
      showToast(url);
    }
  }

  // ---------- Image Compression & Media Preparation ----------
  async function compressImageFile(file) {
    return new Promise((resolve, reject) => {
      const img = new Image();
      const objUrl = URL.createObjectURL(file);
      img.onload = () => {
        const maxDim = 1600;
        let w = img.naturalWidth || 1080;
        let h = img.naturalHeight || 1080;
        if (w > maxDim || h > maxDim) {
          if (w >= h) {
            h = Math.round((h * maxDim) / w);
            w = maxDim;
          } else {
            w = Math.round((w * maxDim) / h);
            h = maxDim;
          }
        }
        const canvas = document.createElement("canvas");
        canvas.width = w;
        canvas.height = h;
        const ctx = canvas.getContext("2d");
        ctx.drawImage(img, 0, 0, w, h);
        canvas.toBlob((blob) => {
          URL.revokeObjectURL(objUrl);
          if (!blob) reject(new Error("Could not compress image"));
          else resolve({ blob, width: w, height: h });
        }, "image/jpeg", 0.86);
      };
      img.onerror = () => {
        URL.revokeObjectURL(objUrl);
        reject(new Error("Unsupported image format"));
      };
      img.src = objUrl;
    });
  }

  function inspectVideoFile(file) {
    return new Promise((resolve) => {
      const video = document.createElement("video");
      const objUrl = URL.createObjectURL(file);
      video.preload = "metadata";
      video.onloadedmetadata = () => {
        const info = {
          width: video.videoWidth || 0,
          height: video.videoHeight || 0,
          durationSec: video.duration || 0
        };
        URL.revokeObjectURL(objUrl);
        resolve(info);
      };
      video.onerror = () => {
        URL.revokeObjectURL(objUrl);
        resolve({ width: 0, height: 0, durationSec: 0 });
      };
      video.src = objUrl;
    });
  }

  async function handleCreateMediaSelected(file) {
    if (!file) return;
    const d = state.createDraft;
    if (d.previewUrl) URL.revokeObjectURL(d.previewUrl);
    d.file = file;
    d.error = "";
    d.sizeBytes = file.size || 0;
    d.previewUrl = URL.createObjectURL(file);

    if (file.type.startsWith("video/")) {
      d.mediaType = "VIDEO";
      d.processedBlob = file;
      const meta = await inspectVideoFile(file);
      d.width = meta.width;
      d.height = meta.height;
      d.durationSec = meta.durationSec;
      if (file.size > cfg.MAX_VIDEO_UPLOAD_BYTES) {
        d.error = `Video is ${formatBytesMB(file.size)}, which exceeds the 48 MB web upload cap (50 MB server limit). Pick a shorter or compressed clip.`;
      }
    } else {
      d.mediaType = "IMAGE";
      d.durationSec = 0;
      try {
        const res = await compressImageFile(file);
        d.processedBlob = res.blob;
        d.width = res.width;
        d.height = res.height;
        d.sizeBytes = res.blob.size;
      } catch (e) {
        d.processedBlob = file;
        d.error = e.message || "Could not process image";
      }
    }
    render();
  }

  async function publishCreateDraft() {
    if (!requireAuth("publish")) return;
    const d = state.createDraft;
    if (!d.processedBlob && !d.caption.trim()) {
      d.error = "Choose a photo/video or write a caption first.";
      render();
      return;
    }
    if (d.mediaType === "VIDEO" && d.sizeBytes > cfg.MAX_VIDEO_UPLOAD_BYTES) {
      d.error = "Please select a video under 48 MB before uploading.";
      render();
      return;
    }

    d.busy = true;
    d.error = "";
    render();

    try {
      const uid = state.session.userId;
      const me = state.currentProfile || (await sb.ensureUserProfile(state.session)) || {};
      const stamp = Date.now();
      let imageUrl = null;
      let videoUrl = null;

      if (d.processedBlob) {
        if (d.mediaType === "VIDEO") {
          const ext = (d.file && d.file.name && d.file.name.split(".").pop()) || "mp4";
          const safeExt = ext.replace(/[^a-z0-9]/gi, "").toLowerCase() || "mp4";
          videoUrl = await sb.uploadStorageObject("momi-videos", `${uid}/vid_${stamp}.${safeExt}`, d.processedBlob, d.file.type || "video/mp4");
        } else {
          imageUrl = await sb.uploadStorageObject("momi-media", `${uid}/img_${stamp}.jpg`, d.processedBlob, "image/jpeg");
        }
      }

      if (d.mode === "STORY") {
        const storyId = (crypto.randomUUID && crypto.randomUUID()) || `story_${stamp}`;
        const row = {
          id: storyId,
          user_id: uid,
          username: me.username || "momi.user",
          avatar_key: me.avatar_key || "avatar_aria",
          image_key: encodeStoryImageKey("img_post_coastal", d.filter),
          image_url: imageUrl,
          media_type: d.mediaType,
          video_url: videoUrl,
          video_duration_ms: Math.round((d.durationSec || 0) * 1000),
          caption: d.caption.trim().slice(0, 300),
          created_at: new Date().toISOString()
        };
        const saved = await sb.upsertRow("stories", row, "id");
        state.stories = [saved || row, ...state.stories];
        showToast("Story published!");
      } else {
        const postId = (crypto.randomUUID && crypto.randomUUID()) || `post_${stamp}`;
        const caption = d.caption.trim().slice(0, 1000);
        const hashtags = Array.from(new Set((caption.match(/#[a-zA-Z0-9_]+/g) || []).map((t) => t.slice(1).toLowerCase()))).slice(0, 15);
        const tagged = Array.from(new Set((caption.match(/@[a-zA-Z0-9._]+/g) || []).map((t) => t.slice(1).toLowerCase()))).slice(0, 10);

        let pageId = null;
        let groupId = null;
        let communityName = "";
        if (d.communityId) {
          if (d.communityId.startsWith("page:")) {
            pageId = d.communityId.slice(5);
            const p = state.pages.find((x) => x.id === pageId);
            communityName = p ? p.name : "";
          } else if (d.communityId.startsWith("group:")) {
            groupId = d.communityId.slice(6);
            const g = state.groups.find((x) => x.id === groupId);
            communityName = g ? g.name : "";
          }
        }

        const row = {
          id: postId,
          user_id: uid,
          author_username: me.username || "momi.user",
          author_display_name: me.display_name || me.username || "Momi Creator",
          author_avatar_key: me.avatar_key || "avatar_aria",
          author_verified: Boolean(me.is_verified),
          location: d.location.trim().slice(0, 120),
          image_key: "img_post_coastal",
          image_url: imageUrl,
          media_type: d.mediaType,
          video_url: videoUrl,
          video_duration_ms: Math.round((d.durationSec || 0) * 1000),
          filter_tag: d.filter || "NONE",
          aspect_ratio: d.aspect || "1:1",
          tagged_usernames: tagged,
          hashtags,
          caption,
          category: d.isReel ? "Clips" : "For You",
          is_reel: Boolean(d.isReel || d.mediaType === "VIDEO"),
          page_id: pageId,
          group_id: groupId,
          community_name: communityName,
          created_at: new Date().toISOString()
        };
        const saved = await sb.upsertRow("posts", row, "id");
        state.posts = [saved || row, ...state.posts];
        showToast("Post shared!");
      }

      if (d.previewUrl) URL.revokeObjectURL(d.previewUrl);
      state.createDraft = {
        mode: "POST", file: null, previewUrl: "", mediaType: "IMAGE", width: 0, height: 0, durationSec: 0, sizeBytes: 0,
        processedBlob: null, filter: "NONE", aspect: "1:1", caption: "", location: "", isReel: false, communityId: "", busy: false, error: ""
      };
      state.tab = "home";
      render();
    } catch (e) {
      d.busy = false;
      d.error = e.message || "Could not publish";
      render();
    }
  }

  // ---------- Viewport-Centered Autoplay ----------
  let mediaObserver = null;
  function setupAutoPlayVideos() {
    if (mediaObserver) mediaObserver.disconnect();
    const videos = document.querySelectorAll("video[data-autoplay-card='1']");
    if (!videos.length || !("IntersectionObserver" in window)) return;
    mediaObserver = new IntersectionObserver((entries) => {
      entries.forEach((entry) => {
        const vid = entry.target;
        if (entry.isIntersecting && entry.intersectionRatio >= 0.55) {
          vid.muted = state.feedMuted;
          vid.play().catch(() => {});
        } else {
          vid.pause();
        }
      });
    }, { threshold: [0.25, 0.55, 0.85] });
    videos.forEach((v) => mediaObserver.observe(v));
  }

  // ---------- Rendering ----------
  function renderSignIn() {
    const isSignUp = state.signInMode === "signup";
    const isReset = state.signInMode === "reset";
    return `
      <div class="signin-wrap">
        <div class="signin-topbar">
          <div class="menu-anchor">
            <button type="button" class="icon-btn" data-action="toggle-signin-menu" aria-label="Theme menu">
              ${Icons.moreVert}
            </button>
            ${state.signInMenuOpen ? `
              <div class="dropdown-menu align-right">
                <div class="menu-section-label">Theme</div>
                ${themeSwitcherHtml("signin")}
              </div>
            ` : ""}
          </div>
        </div>

        <div class="signin-card">
          <div class="signin-head">
            <div class="brand-orb"><span>M</span></div>
            <div class="momi-wordmark">Momi</div>
            <div class="signin-sub">
              ${isSignUp ? "Create your Momi account to share moments, stories &amp; clips." : isReset ? "Reset your Momi account password." : "Sign in to share moments, stories &amp; clips."}
            </div>
          </div>

          ${state.signInError ? `<div class="alert-box error">${esc(state.signInError)}</div>` : ""}
          ${state.signInInfo ? `<div class="alert-box info">${esc(state.signInInfo)}</div>` : ""}

          ${!isReset ? `
            <button type="button" class="btn btn-primary" data-action="google-signin" ${state.signInBusy ? "disabled" : ""}>
              Continue with Google
            </button>
            <div class="menu-divider"></div>
          ` : ""}

          <form id="auth-form" class="form-stack">
            ${isSignUp ? `<input class="input" id="auth-name" type="text" placeholder="Display name" autocomplete="name" required />` : ""}
            <input class="input" id="auth-email" type="email" placeholder="Email address" autocomplete="email" required />
            ${!isReset ? `<input class="input" id="auth-password" type="password" placeholder="Password (6+ chars)" autocomplete="${isSignUp ? "new-password" : "current-password"}" required minlength="6" />` : ""}
            <button type="submit" class="btn btn-tonal" ${state.signInBusy ? "disabled" : ""}>
              ${state.signInBusy ? "Please wait..." : isSignUp ? "Create Account with Email" : isReset ? "Send Reset Link" : "Sign In with Email"}
            </button>
          </form>

          <div style="display:flex;justify-content:space-between;flex-wrap:wrap;gap:8px;font-size:13px;">
            ${isSignUp ? `
              <button type="button" class="btn btn-sm btn-outline" data-action="set-auth-mode" data-mode="signin">Already have an account?</button>
            ` : isReset ? `
              <button type="button" class="btn btn-sm btn-outline" data-action="set-auth-mode" data-mode="signin">Back to Sign In</button>
            ` : `
              <button type="button" class="btn btn-sm btn-outline" data-action="set-auth-mode" data-mode="signup">Create Account</button>
              <button type="button" class="btn btn-sm btn-outline" data-action="set-auth-mode" data-mode="reset">Forgot password?</button>
            `}
          </div>

          <button type="button" class="btn btn-outline" data-action="browse-guest">
            Browse Public Feed
          </button>

          <div style="text-align:center;font-size:12px;color:var(--on-surface-variant);">
            Prefer the Android app? <a href="${esc(cfg.ANDROID_APK_URL)}" target="_blank" rel="noopener">Download Momi APK v${esc(cfg.APP_VERSION)}</a>
          </div>
        </div>
      </div>
    `;
  }

  function renderPostCard(post) {
    const authorProf = findProfile(post.user_id, post.author_username);
    const avatarUrl = (authorProf && authorProf.avatar_url) || "";
    const liked = state.likedPostIds.has(post.id);
    const saved = state.bookmarkedPostIds.has(post.id);
    const meUid = state.session && state.session.userId;
    const isOwn = Boolean(meUid && post.user_id === meUid);
    const isFollowing = isFollowingUid(post.user_id);

    const frames = [];
    if (post.image_url) frames.push(post.image_url);
    if (Array.isArray(post.extra_image_urls)) {
      post.extra_image_urls.forEach((u) => { if (u) frames.push(u); });
    }
    const idx = Math.min(state.carouselIdx[post.id] || 0, Math.max(0, frames.length - 1));
    const ratioClass = post.media_type === "VIDEO" || post.video_url
      ? "ratio-video"
      : post.aspect_ratio === "16:9" ? "ratio-16-9" : post.aspect_ratio === "4:5" ? "ratio-4-5" : "ratio-1-1";
    const filterClass = `filter-${Filters.includes(post.filter_tag) ? post.filter_tag : "NONE"}`;
    const isPrebakedVideo = Boolean(post.video_url && String(post.video_url).includes("_flt."));
    const videoFilterClass = isPrebakedVideo ? "filter-NONE" : filterClass;

    const postComments = state.comments.filter((c) => c.post_id === post.id);
    const expanded = state.expandedComments.has(post.id);
    const shownComments = expanded ? postComments : postComments.slice(-2);

    return `
      <article class="post-card" data-post-id="${esc(post.id)}">
        <div class="post-header">
          <div class="post-author-row" data-action="open-profile" data-uid="${esc(post.user_id)}" data-username="${esc(post.author_username)}">
            ${avatarHtml(post.author_display_name || post.author_username, avatarUrl, 40)}
            <div class="post-author-meta">
              <div class="post-author-name">
                <span>${esc(post.author_display_name || post.author_username)}</span>
                ${post.author_verified ? `<span class="verified-badge" title="Verified">${Icons.verified}</span>` : ""}
              </div>
              <div class="post-author-sub">
                @${esc(post.author_username)}${post.location ? ` · ${esc(post.location)}` : ""}${post.community_name ? ` · ${esc(post.community_name)}` : ""}
              </div>
            </div>
          </div>

          <div style="display:flex;align-items:center;gap:6px;">
            ${post.is_boosted && post.recommended_label ? `<span class="boost-pill">${esc(post.recommended_label)}</span>` : ""}
            ${!isOwn && post.user_id && !post.user_id.startsWith("showcase_") ? `
              <button type="button" class="btn btn-sm ${isFollowing ? "btn-outline" : "btn-tonal"}" data-action="toggle-follow" data-uid="${esc(post.user_id)}" data-username="${esc(post.author_username)}">
                ${isFollowing ? "Following" : "Follow"}
              </button>
            ` : ""}
            ${isOwn ? `
              <button type="button" class="icon-btn" data-action="delete-post" data-id="${esc(post.id)}" title="Delete post" aria-label="Delete post">
                ${Icons.trash}
              </button>
            ` : ""}
          </div>
        </div>

        ${(post.video_url && safeUrl(post.video_url)) ? `
          <div class="post-media-wrap ${ratioClass}">
            <video src="${esc(safeUrl(post.video_url))}" class="${videoFilterClass}" playsinline loop muted data-autoplay-card="1" controlslist="nodownload" preload="metadata"></video>
            ${particleCanvasHtml(post.filter_tag, isPrebakedVideo)}
            <button type="button" class="mute-toggle-btn" data-action="toggle-feed-mute" aria-label="Toggle sound">
              ${state.feedMuted ? Icons.mute : Icons.sound}
            </button>
          </div>
        ` : frames.length > 0 ? `
          <div class="post-media-wrap ${ratioClass}">
            <img src="${esc(safeUrl(frames[idx]))}" class="${filterClass}" alt="Post by @${esc(post.author_username)}" loading="lazy" data-action="open-post-detail" data-id="${esc(post.id)}" style="cursor:pointer;" />
            ${particleCanvasHtml(post.filter_tag, false)}
            ${frames.length > 1 ? `
              ${idx > 0 ? `<button type="button" class="carousel-btn prev" data-action="carousel-prev" data-id="${esc(post.id)}">&#8249;</button>` : ""}
              ${idx < frames.length - 1 ? `<button type="button" class="carousel-btn next" data-action="carousel-next" data-id="${esc(post.id)}">&#8250;</button>` : ""}
              <div class="carousel-dots">
                ${frames.map((_, i) => `<span class="carousel-dot ${i === idx ? "active" : ""}"></span>`).join("")}
              </div>
            ` : ""}
          </div>
        ` : ""}

        <div class="post-actions">
          <div class="post-actions-left">
            <button type="button" class="action-stat-btn ${liked ? "liked" : ""}" data-action="like-post" data-id="${esc(post.id)}">
              ${liked ? Icons.heartFill : Icons.heart}
              <span>${formatCount(post.likes_count)}</span>
            </button>
            <button type="button" class="action-stat-btn" data-action="toggle-comments" data-id="${esc(post.id)}">
              ${Icons.comment}
              <span>${formatCount(post.comments_count || postComments.length)}</span>
            </button>
            <button type="button" class="action-stat-btn" data-action="share-post" data-id="${esc(post.id)}">
              ${Icons.share}
            </button>
          </div>
          <button type="button" class="action-stat-btn ${saved ? "saved" : ""}" data-action="bookmark-post" data-id="${esc(post.id)}" aria-label="Save post">
            ${saved ? Icons.bookmarkFill : Icons.bookmark}
          </button>
        </div>

        <div class="post-body">
          ${Number(post.views_count || 0) > 0 ? `<div class="post-stats-line"><span>${formatCount(post.views_count)} views</span></div>` : ""}
          ${post.caption ? `
            <div class="post-caption">
              <span class="post-caption-author" data-action="open-profile" data-uid="${esc(post.user_id)}" data-username="${esc(post.author_username)}">@${esc(post.author_username)}</span>
              <span>${formatCaptionWithTags(post.caption)}</span>
            </div>
          ` : ""}
          <div class="post-time">${esc(timeAgo(post.created_at))}</div>

          ${postComments.length > 0 ? `
            <div class="post-comments-preview">
              ${postComments.length > 2 ? `
                <button type="button" style="text-align:left;font-size:12px;color:var(--on-surface-variant);font-weight:600;" data-action="toggle-comments" data-id="${esc(post.id)}">
                  ${expanded ? "Hide comments" : `View all ${postComments.length} comments`}
                </button>
              ` : ""}
              ${shownComments.map((c) => `
                <div class="comment-line">
                  <div>
                    <strong style="cursor:pointer;" data-action="open-username" data-username="${esc(c.author_username)}">@${esc(c.author_username)}</strong>
                    <span>${esc(c.text)}</span>
                  </div>
                  ${meUid && c.user_id === meUid ? `
                    <button type="button" style="font-size:11px;color:var(--on-surface-variant);" data-action="delete-comment" data-cid="${esc(c.id)}" data-pid="${esc(post.id)}">Delete</button>
                  ` : ""}
                </div>
              `).join("")}
            </div>
          ` : ""}

          <form class="comment-composer" data-comment-post="${esc(post.id)}">
            <input type="text" placeholder="Add a comment..." maxlength="500" />
            <button type="submit" class="btn btn-sm btn-tonal">Post</button>
          </form>
        </div>
      </article>
    `;
  }

  function renderHome() {
    const unreadNotifs = state.notifications.filter((n) => n.is_unread).length;
    const meUid = state.session && state.session.userId;
    const unreadMsgs = state.threads.reduce((acc, t) => acc + ((t.unread_uid === meUid || !t.unread_uid) ? Number(t.unread_count || 0) : 0), 0);

    let displayed = state.posts;
    if (state.feedFilter === "Following") {
      displayed = state.posts.filter((p) => p.user_id === meUid || isFollowingUid(p.user_id));
    } else if (state.feedFilter === "Saved") {
      displayed = state.posts.filter((p) => state.bookmarkedPostIds.has(p.id));
    }

    const me = state.currentProfile;
    const suggestedCreators = state.profiles.filter((p) => p.user_id && p.user_id !== meUid).slice(0, 12);

    return `
      <header class="top-bar">
        <div class="top-bar-inner">
          <div class="menu-anchor">
            <button type="button" class="momi-wordmark-btn" data-action="toggle-home-menu" data-testid="home-momi-dropdown">
              <span class="momi-wordmark">Momi</span>
              ${Icons.chevronDown}
            </button>
            ${state.homeMenuOpen ? `
              <div class="dropdown-menu">
                ${["For You", "Following", "Saved"].map((opt) => `
                  <button type="button" class="dropdown-item ${state.feedFilter === opt ? "active" : ""}" data-action="set-feed-filter" data-filter="${opt}">
                    <span>${opt}</span>
                    ${state.feedFilter === opt ? "<span>&#10003;</span>" : ""}
                  </button>
                `).join("")}
                <div class="menu-divider"></div>
                <div class="menu-section-label">Theme</div>
                ${themeSwitcherHtml("home")}
              </div>
            ` : ""}
          </div>

          <div class="icon-actions">
            <button type="button" class="icon-btn" data-action="nav" data-tab="communities" title="Communities" aria-label="Communities">
              ${Icons.groups}
            </button>
            <button type="button" class="icon-btn" data-action="nav" data-tab="notifications" title="Notifications" aria-label="Notifications">
              ${Icons.heart}
              ${unreadNotifs > 0 ? `<span class="badge-dot"></span>` : ""}
            </button>
            <button type="button" class="icon-btn" data-action="nav" data-tab="messages" title="Messages" aria-label="Messages">
              ${Icons.share}
              ${unreadMsgs > 0 ? `<span class="badge-count">${Math.min(9, unreadMsgs)}</span>` : ""}
            </button>
          </div>
        </div>
      </header>

      <div class="page-container">
        <div class="stories-row">
          <button type="button" class="story-chip" data-action="open-create-story">
            <div class="story-ring">
              <div class="story-ring-inner">
                ${avatarHtml((me && (me.display_name || me.username)) || "You", me && me.avatar_url, 56)}
              </div>
              <span class="story-add-badge">+</span>
            </div>
            <span class="story-label">Your story</span>
          </button>

          ${state.stories.map((st) => {
            const prof = findProfile(st.user_id, st.username);
            const seen = state.seenStoryIds.has(st.id);
            return `
              <button type="button" class="story-chip" data-action="open-story" data-id="${esc(st.id)}">
                <div class="story-ring ${seen ? "seen" : ""}">
                  <div class="story-ring-inner">
                    ${avatarHtml(st.username, prof && prof.avatar_url, 56)}
                  </div>
                </div>
                <span class="story-label">@${esc(st.username)}</span>
              </button>
            `;
          }).join("")}
        </div>

        ${state.liveStreams.length > 0 ? `
          <div class="status-banner">
            <div>
              <strong>Live Now:</strong> @${esc(state.liveStreams[0].username)} — ${esc(state.liveStreams[0].title || "Live Broadcast")}
            </div>
            <button type="button" class="btn btn-sm btn-secondary" data-action="open-live" data-id="${esc(state.liveStreams[0].id)}">Watch</button>
          </div>
        ` : ""}

        ${!state.session ? `
          <div class="status-banner">
            <span>Browsing public Momi feed. Sign in to like, comment, or share posts.</span>
            <button type="button" class="btn btn-sm btn-primary" data-action="open-signin">Sign In</button>
          </div>
        ` : ""}

        ${suggestedCreators.length > 0 && state.feedFilter === "For You" ? `
          <div class="creators-strip">
            <div class="strip-head">
              <span>Creators on Momi</span>
              <button type="button" style="color:var(--primary);font-size:12px;" data-action="refresh-feed">${state.syncing ? "Syncing..." : "Refresh"}</button>
            </div>
            <div class="creators-scroll">
              ${suggestedCreators.map((c) => {
                const following = isFollowingUid(c.user_id);
                return `
                  <div class="creator-mini-card">
                    <div style="cursor:pointer;" data-action="open-profile" data-uid="${esc(c.user_id)}" data-username="${esc(c.username)}">
                      ${avatarHtml(c.display_name || c.username, c.avatar_url, 48)}
                    </div>
                    <div class="creator-mini-name">
                      <span>${esc(c.display_name || c.username)}</span>
                      ${c.is_verified ? `<span class="verified-badge">${Icons.verified}</span>` : ""}
                    </div>
                    <div class="creator-mini-handle">@${esc(c.username)}</div>
                    <button type="button" class="btn btn-sm ${following ? "btn-outline" : "btn-primary"}" style="width:100%;" data-action="toggle-follow" data-uid="${esc(c.user_id)}" data-username="${esc(c.username)}">
                      ${following ? "Following" : "Follow"}
                    </button>
                  </div>
                `;
              }).join("")}
            </div>
          </div>
        ` : ""}

        ${displayed.length === 0 ? `
          <div class="empty-state">
            <div style="font-weight:700;font-size:16px;">No posts in ${esc(state.feedFilter)} yet</div>
            <div>${state.feedFilter === "Saved" ? "Tap the bookmark icon on any post to save it here." : "Follow creators or create the first post!"}</div>
            <button type="button" class="btn btn-tonal" data-action="nav" data-tab="create">Create Post</button>
          </div>
        ` : displayed.map(renderPostCard).join("")}
      </div>
    `;
  }

  function renderExplore() {
    const q = state.searchQuery.trim().toLowerCase();
    const cats = ["All", "Clips", "Photos", "Travel", "Food", "Design", "Music"];
    const matchingCreators = q
      ? state.profiles.filter((p) => (p.username || "").toLowerCase().includes(q) || (p.display_name || "").toLowerCase().includes(q)).slice(0, 8)
      : [];

    const filteredPosts = state.posts.filter((p) => {
      const catOk = state.exploreCategory === "All"
        || (state.exploreCategory === "Clips" && (p.is_reel || p.media_type === "VIDEO"))
        || (state.exploreCategory === "Photos" && p.media_type !== "VIDEO")
        || (p.caption || "").toLowerCase().includes(state.exploreCategory.toLowerCase())
        || (p.category || "").toLowerCase() === state.exploreCategory.toLowerCase();
      if (!catOk) return false;
      if (!q) return true;
      return (p.caption || "").toLowerCase().includes(q)
        || (p.author_username || "").toLowerCase().includes(q)
        || (p.location || "").toLowerCase().includes(q);
    });

    return `
      <header class="top-bar">
        <div class="top-bar-inner">
          <input id="explore-search-input" class="input" type="search" value="${esc(state.searchQuery)}" placeholder="Search creators, #tags, or places..." />
        </div>
      </header>
      <div class="page-container">
        <div class="chips-row">
          ${cats.map((c) => `
            <button type="button" class="chip-btn ${state.exploreCategory === c ? "active" : ""}" data-action="set-explore-cat" data-cat="${c}">${c}</button>
          `).join("")}
        </div>

        ${matchingCreators.length > 0 ? `
          <div class="page-padded" style="display:flex;flex-direction:column;gap:8px;">
            <div style="font-size:13px;font-weight:700;color:var(--on-surface-variant);">Creators</div>
            ${matchingCreators.map((c) => `
              <div class="list-card" style="cursor:pointer;" data-action="open-profile" data-uid="${esc(c.user_id)}" data-username="${esc(c.username)}">
                <div style="display:flex;align-items:center;gap:10px;">
                  ${avatarHtml(c.display_name || c.username, c.avatar_url, 40)}
                  <div>
                    <div style="font-weight:700;font-size:14px;">${esc(c.display_name || c.username)}</div>
                    <div style="font-size:12px;color:var(--on-surface-variant);">@${esc(c.username)}</div>
                  </div>
                </div>
                <span style="font-size:12px;color:var(--primary);font-weight:600;">View</span>
              </div>
            `).join("")}
          </div>
        ` : ""}

        ${filteredPosts.length === 0 ? `
          <div class="empty-state">
            <div>No matching posts found.</div>
          </div>
        ` : `
          <div class="media-grid">
            ${filteredPosts.map((p) => `
              <div class="grid-tile" data-action="open-post-detail" data-id="${esc(p.id)}">
                ${p.video_url && safeUrl(p.video_url) ? `
                  <video src="${esc(safeUrl(p.video_url))}" muted preload="metadata"></video>
                  <span class="grid-tile-badge">Clip</span>
                ` : p.image_url && safeUrl(p.image_url) ? `
                  <img src="${esc(safeUrl(p.image_url))}" alt="Post" loading="lazy" />
                ` : `
                  <div style="padding:12px;font-size:12px;display:grid;place-items:center;height:100%;text-align:center;">${esc((p.caption || "").slice(0, 70))}</div>
                `}
              </div>
            `).join("")}
          </div>
        `}
      </div>
    `;
  }

  function renderCreate() {
    const d = state.createDraft;
    const communityOpts = [
      ...state.pages.map((p) => ({ val: `page:${p.id}`, label: `Page: ${p.name}` })),
      ...state.groups.map((g) => ({ val: `group:${g.id}`, label: `Group: ${g.name}` }))
    ];
    const filterClass = `filter-${d.filter}`;

    return `
      <header class="top-bar">
        <div class="top-bar-inner">
          <div style="font-weight:800;font-size:18px;">New ${d.mode === "STORY" ? "Story" : "Post"}</div>
          <button type="button" class="btn btn-sm btn-primary" data-action="publish-create" ${d.busy ? "disabled" : ""}>
            ${d.busy ? "Uploading..." : "Share"}
          </button>
        </div>
      </header>
      <div class="page-container">
        <div class="create-card">
          <div class="mode-pills">
            <button type="button" class="mode-pill ${d.mode === "POST" ? "active" : ""}" data-action="set-create-mode" data-mode="POST">Post</button>
            <button type="button" class="mode-pill ${d.mode === "STORY" ? "active" : ""}" data-action="set-create-mode" data-mode="STORY">Story</button>
          </div>

          ${d.error ? `<div class="alert-box error">${esc(d.error)}</div>` : ""}

          ${d.previewUrl ? `
            <div class="preview-card">
              ${d.mediaType === "VIDEO"
                ? `<video src="${esc(d.previewUrl)}" class="${filterClass}" controls playsinline></video>`
                : `<img src="${esc(d.previewUrl)}" class="${filterClass}" alt="Selected preview" />`}
              ${particleCanvasHtml(d.filter, false)}
            </div>
            <!-- Summary placed cleanly BELOW the preview card (zero overlay badges on media) -->
            <div class="video-summary-strip ${d.sizeBytes > cfg.MAX_VIDEO_UPLOAD_BYTES && d.mediaType === "VIDEO" ? "error" : ""}">
              <span>
                ${d.mediaType === "VIDEO"
                  ? `Video${d.durationSec ? ` ${formatDuration(d.durationSec)}` : ""}${d.width && d.height ? ` · ${d.width}x${d.height}` : ""} · ${formatBytesMB(d.sizeBytes)} (max 48 MB)`
                  : `Photo${d.width && d.height ? ` · ${d.width}x${d.height}` : ""} · ${formatBytesMB(d.sizeBytes)}`}
              </span>
              <button type="button" style="color:var(--primary);font-weight:700;" data-action="clear-create-media">Clear</button>
            </div>
          ` : `
            <label class="btn btn-tonal" style="width:100%;cursor:pointer;">
              Choose Photo or Video from Device
              <input id="create-file-input" type="file" accept="image/*,video/*" hidden />
            </label>
          `}

          ${d.mode === "POST" ? `
            <div>
              <div style="font-size:12px;font-weight:700;color:var(--on-surface-variant);margin-bottom:6px;">Aspect Ratio</div>
              <div style="display:flex;gap:8px;">
                ${["1:1", "4:5", "16:9"].map((r) => `
                  <button type="button" class="chip-btn ${d.aspect === r ? "active" : ""}" data-action="set-create-aspect" data-aspect="${r}">${r}</button>
                `).join("")}
              </div>
            </div>
          ` : ""}

          <div>
            <div style="font-size:12px;font-weight:700;color:var(--on-surface-variant);margin-bottom:6px;">
              ${d.mediaType === "VIDEO" ? "Video Filter" : "Filter"} · ${esc(FilterLabels[d.filter] || d.filter)}
              ${FilterParticleLabels[d.filter] ? `<span class="particle-badge">&#10022; ${esc(FilterParticleLabels[d.filter])}</span>` : ""}
            </div>
            <div class="chips-row" style="padding:0;">
              ${Filters.map((f) => `
                <button type="button" class="chip-btn ${d.filter === f ? "active" : ""}" data-action="set-create-filter" data-filter="${f}">${esc(FilterLabels[f] || f)}</button>
              `).join("")}
            </div>
          </div>

          <textarea id="create-caption" class="textarea" placeholder="Write a caption... Use #hashtags or @mentions" maxlength="1000">${esc(d.caption)}</textarea>

          ${d.mode === "POST" ? `
            <input id="create-location" class="input" type="text" value="${esc(d.location)}" placeholder="Add location (optional)" maxlength="120" />
            ${communityOpts.length > 0 ? `
              <select id="create-community" class="select">
                <option value="">Share to Main Feed</option>
                ${communityOpts.map((c) => `<option value="${esc(c.val)}" ${d.communityId === c.val ? "selected" : ""}>${esc(c.label)}</option>`).join("")}
              </select>
            ` : ""}
            <label style="display:flex;align-items:center;gap:10px;font-size:14px;font-weight:600;cursor:pointer;">
              <input id="create-is-reel" type="checkbox" ${d.isReel ? "checked" : ""} />
              Share in Clips feed
            </label>
          ` : ""}
        </div>
      </div>
    `;
  }

  function renderClips() {
    const clips = state.posts.filter((p) => p.is_reel || p.media_type === "VIDEO" || p.video_url);
    return `
      <header class="top-bar">
        <div class="top-bar-inner">
          <div style="font-weight:800;font-size:18px;">Clips</div>
          <button type="button" class="btn btn-sm btn-tonal" data-action="toggle-feed-mute">
            ${state.feedMuted ? "Unmute" : "Mute"}
          </button>
        </div>
      </header>
      <div class="page-container">
        ${clips.length === 0 ? `
          <div class="empty-state">
            <div style="font-weight:700;">No Clips yet</div>
            <div>Upload a video post to appear in Clips.</div>
            <button type="button" class="btn btn-primary" data-action="nav" data-tab="create">Upload Clip</button>
          </div>
        ` : `
          <div class="clips-feed">
            ${clips.map((p) => {
              const liked = state.likedPostIds.has(p.id);
              const saved = state.bookmarkedPostIds.has(p.id);
              const clipPrebaked = Boolean(p.video_url && String(p.video_url).includes("_flt."));
              const clipFilterClass = `filter-${clipPrebaked ? "NONE" : (Filters.includes(p.filter_tag) ? p.filter_tag : "NONE")}`;
              return `
                <div class="clip-card">
                  <video src="${esc(safeUrl(p.video_url))}" class="${clipFilterClass}" playsinline loop muted data-autoplay-card="1" controls></video>
                  ${particleCanvasHtml(p.filter_tag, clipPrebaked)}
                  <div class="clip-overlay">
                    <div style="min-width:0;flex:1;">
                      <div style="font-weight:700;cursor:pointer;" data-action="open-profile" data-uid="${esc(p.user_id)}" data-username="${esc(p.author_username)}">@${esc(p.author_username)}</div>
                      <div style="font-size:13px;opacity:0.92;margin-top:4px;">${esc(p.caption || "")}</div>
                    </div>
                    <div class="clip-actions-col">
                      <button type="button" class="clip-side-btn" data-action="like-post" data-id="${esc(p.id)}">
                        ${liked ? Icons.heartFill : Icons.heart}
                        <span>${formatCount(p.likes_count)}</span>
                      </button>
                      <button type="button" class="clip-side-btn" data-action="open-post-detail" data-id="${esc(p.id)}">
                        ${Icons.comment}
                        <span>${formatCount(p.comments_count)}</span>
                      </button>
                      <button type="button" class="clip-side-btn" data-action="bookmark-post" data-id="${esc(p.id)}">
                        ${saved ? Icons.bookmarkFill : Icons.bookmark}
                      </button>
                      <button type="button" class="clip-side-btn" data-action="share-post" data-id="${esc(p.id)}">
                        ${Icons.share}
                      </button>
                    </div>
                  </div>
                </div>
              `;
            }).join("")}
          </div>
        `}
      </div>
    `;
  }

  function renderProfile() {
    if (!state.session) {
      return `
        <header class="top-bar">
          <div class="top-bar-inner">
            <div style="font-weight:800;font-size:18px;">Profile</div>
            <button type="button" class="icon-btn" data-action="open-profile-menu" aria-label="Menu">${Icons.menu}</button>
          </div>
        </header>
        <div class="empty-state">
          <div style="font-weight:700;font-size:17px;">Sign in to view your Momi profile</div>
          <div>Create posts, save clips, manage your wallet, and follow creators across Android and Web.</div>
          <button type="button" class="btn btn-primary" data-action="open-signin">Sign In / Create Account</button>
        </div>
      `;
    }

    const me = state.currentProfile || {
      user_id: state.session.userId,
      username: (state.session.email || "momi.user").split("@")[0],
      display_name: state.session.displayName || "Momi Creator",
      avatar_url: state.session.avatarUrl,
      bio: "",
      followers_count: 0,
      following_count: 0
    };
    const ownPosts = state.posts.filter((p) => p.user_id === me.user_id);
    const ownClips = ownPosts.filter((p) => p.is_reel || p.media_type === "VIDEO");
    const savedPosts = state.posts.filter((p) => state.bookmarkedPostIds.has(p.id));
    const shown = state.profileTab === "clips" ? ownClips : state.profileTab === "saved" ? savedPosts : ownPosts;

    return `
      <header class="top-bar">
        <div class="top-bar-inner">
          <div style="font-weight:800;font-size:17px;display:flex;align-items:center;gap:5px;">
            <span>@${esc(me.username)}</span>
            ${me.is_verified ? `<span class="verified-badge">${Icons.verified}</span>` : ""}
          </div>
          <button type="button" class="icon-btn" data-action="open-profile-menu" data-testid="profile-menu-btn" aria-label="Profile Menu">
            ${Icons.menu}
          </button>
        </div>
      </header>
      <div class="page-container">
        <div class="profile-header">
          <div class="profile-top-row">
            ${avatarHtml(me.display_name || me.username, me.avatar_url, 78)}
            <div class="profile-stats">
              <div class="stat-box">
                <div class="stat-num">${ownPosts.length}</div>
                <div class="stat-lbl">Posts</div>
              </div>
              <div class="stat-box clickable" data-action="open-follows-modal" data-uid="${esc(me.user_id)}" data-kind="followers">
                <div class="stat-num">${formatCount(me.followers_count)}</div>
                <div class="stat-lbl">Followers</div>
              </div>
              <div class="stat-box clickable" data-action="open-follows-modal" data-uid="${esc(me.user_id)}" data-kind="following">
                <div class="stat-num">${formatCount(me.following_count)}</div>
                <div class="stat-lbl">Following</div>
              </div>
            </div>
          </div>

          <div>
            <div style="font-weight:800;font-size:15px;">${esc(me.display_name || me.username)}</div>
            ${me.category ? `<div style="font-size:12px;color:var(--primary);font-weight:600;">${esc(me.category)}</div>` : ""}
            ${me.bio ? `<div style="font-size:14px;margin-top:4px;">${esc(me.bio)}</div>` : ""}
            ${me.website && safeUrl(me.website) ? `<div style="font-size:13px;margin-top:4px;"><a href="${esc(safeUrl(me.website))}" target="_blank" rel="noopener">${esc(me.website)}</a></div>` : ""}
          </div>

          <div style="display:flex;gap:8px;flex-wrap:wrap;">
            <button type="button" class="btn btn-sm btn-tonal" style="flex:1;" data-action="open-edit-profile">Edit profile</button>
            <button type="button" class="btn btn-sm btn-outline" style="flex:1;" data-action="share-profile" data-uid="${esc(me.user_id)}">Share profile</button>
          </div>
        </div>

        <div class="profile-tabs">
          <button type="button" class="profile-tab-btn ${state.profileTab === "posts" ? "active" : ""}" data-action="set-profile-tab" data-ptab="posts">Posts</button>
          <button type="button" class="profile-tab-btn ${state.profileTab === "clips" ? "active" : ""}" data-action="set-profile-tab" data-ptab="clips">Clips</button>
          <button type="button" class="profile-tab-btn ${state.profileTab === "saved" ? "active" : ""}" data-action="set-profile-tab" data-ptab="saved">Saved</button>
        </div>

        ${shown.length === 0 ? `
          <div class="empty-state">
            <div>${state.profileTab === "saved" ? "Nothing saved yet." : "No posts yet."}</div>
          </div>
        ` : `
          <div class="media-grid">
            ${shown.map((p) => `
              <div class="grid-tile" data-action="open-post-detail" data-id="${esc(p.id)}">
                ${p.video_url && safeUrl(p.video_url) ? `
                  <video src="${esc(safeUrl(p.video_url))}" muted preload="metadata"></video>
                  <span class="grid-tile-badge">Clip</span>
                ` : p.image_url && safeUrl(p.image_url) ? `
                  <img src="${esc(safeUrl(p.image_url))}" alt="Post" loading="lazy" />
                ` : `
                  <div style="padding:10px;font-size:12px;display:grid;place-items:center;height:100%;text-align:center;">${esc((p.caption || "").slice(0, 60))}</div>
                `}
              </div>
            `).join("")}
          </div>
        `}
      </div>
    `;
  }

  function renderCommunities() {
    return `
      <header class="top-bar">
        <div class="top-bar-inner">
          <button type="button" class="btn btn-sm btn-outline" data-action="nav" data-tab="home">Back</button>
          <div style="font-weight:800;font-size:17px;">Communities</div>
          <button type="button" class="btn btn-sm btn-primary" data-action="open-create-community">+ New</button>
        </div>
      </header>
      <div class="page-container page-padded" style="display:flex;flex-direction:column;gap:14px;">
        <div style="font-size:13px;font-weight:700;color:var(--on-surface-variant);">Creator Pages (${state.pages.length})</div>
        ${state.pages.length === 0 ? `<div style="font-size:13px;color:var(--on-surface-variant);">No creator pages yet.</div>` : state.pages.map((p) => {
          const joined = state.pageFollowedIds.has(p.id);
          return `
            <div class="list-card">
              <div style="min-width:0;">
                <div style="font-weight:700;">${esc(p.name)} ${p.is_verified ? `<span class="verified-badge">${Icons.verified}</span>` : ""}</div>
                <div style="font-size:12px;color:var(--on-surface-variant);">${esc(p.category || "Creator")} · ${formatCount(p.followers_count)} followers</div>
                ${p.bio ? `<div style="font-size:13px;margin-top:3px;">${esc(p.bio)}</div>` : ""}
              </div>
              <button type="button" class="btn btn-sm ${joined ? "btn-outline" : "btn-tonal"}" data-action="toggle-page-follow" data-id="${esc(p.id)}">
                ${joined ? "Following" : "Follow"}
              </button>
            </div>
          `;
        }).join("")}

        <div style="font-size:13px;font-weight:700;color:var(--on-surface-variant);margin-top:8px;">Groups (${state.groups.length})</div>
        ${state.groups.length === 0 ? `<div style="font-size:13px;color:var(--on-surface-variant);">No community groups yet.</div>` : state.groups.map((g) => {
          const joined = state.groupJoinedIds.has(g.id);
          return `
            <div class="list-card">
              <div style="min-width:0;">
                <div style="font-weight:700;">${esc(g.name)}</div>
                <div style="font-size:12px;color:var(--on-surface-variant);">${esc(g.category || "Community")} · ${esc(g.privacy || "PUBLIC")} · ${formatCount(g.members_count)} members</div>
                ${g.description ? `<div style="font-size:13px;margin-top:3px;">${esc(g.description)}</div>` : ""}
              </div>
              <button type="button" class="btn btn-sm ${joined ? "btn-outline" : "btn-primary"}" data-action="toggle-group-join" data-id="${esc(g.id)}">
                ${joined ? "Joined" : "Join"}
              </button>
            </div>
          `;
        }).join("")}
      </div>
    `;
  }

  function renderNotifications() {
    return `
      <header class="top-bar">
        <div class="top-bar-inner">
          <button type="button" class="btn btn-sm btn-outline" data-action="nav" data-tab="home">Back</button>
          <div style="font-weight:800;font-size:17px;">Notifications</div>
          <button type="button" class="btn btn-sm btn-tonal" data-action="mark-notifs-read">Mark all read</button>
        </div>
      </header>
      <div class="page-container page-padded" style="display:flex;flex-direction:column;gap:10px;">
        ${!state.session ? `
          <div class="empty-state"><div>Sign in to see your notifications.</div><button type="button" class="btn btn-primary" data-action="open-signin">Sign In</button></div>
        ` : state.notifications.length === 0 ? `
          <div class="empty-state"><div>All caught up! No notifications yet.</div></div>
        ` : state.notifications.map((n) => `
          <div class="list-card" style="${n.is_unread ? "border-color:var(--primary);" : ""}">
            <div style="display:flex;align-items:center;gap:10px;min-width:0;">
              ${avatarHtml(n.actor_username, null, 38)}
              <div style="min-width:0;">
                <div style="font-size:14px;"><strong>@${esc(n.actor_username)}</strong> ${esc(n.message)}</div>
                <div style="font-size:12px;color:var(--on-surface-variant);">${esc(timeAgo(n.created_at))}</div>
              </div>
            </div>
          </div>
        `).join("")}
      </div>
    `;
  }

  function renderMessages() {
    const meUid = state.session && state.session.userId;
    return `
      <header class="top-bar">
        <div class="top-bar-inner">
          <button type="button" class="btn btn-sm btn-outline" data-action="nav" data-tab="home">Back</button>
          <div style="font-weight:800;font-size:17px;">Messages</div>
          <button type="button" class="btn btn-sm btn-primary" data-action="open-new-dm">+ New Chat</button>
        </div>
      </header>
      <div class="page-container page-padded" style="display:flex;flex-direction:column;gap:10px;">
        ${!state.session ? `
          <div class="empty-state"><div>Sign in to send and read direct messages.</div><button type="button" class="btn btn-primary" data-action="open-signin">Sign In</button></div>
        ` : state.threads.length === 0 ? `
          <div class="empty-state"><div>No conversations yet. Start a chat with any creator!</div></div>
        ` : state.threads.map((t) => {
          const otherName = t.user_a_id === meUid ? t.user_b_display_name : t.user_a_display_name;
          const otherHandle = t.user_a_id === meUid ? t.user_b_username : t.user_a_username;
          return `
            <div class="list-card" style="cursor:pointer;" data-action="open-thread" data-id="${esc(t.id)}">
              <div style="display:flex;align-items:center;gap:10px;min-width:0;">
                ${avatarHtml(otherName || otherHandle, null, 44)}
                <div style="min-width:0;">
                  <div style="font-weight:700;">${esc(otherName || otherHandle)} <span style="font-weight:500;color:var(--on-surface-variant);">@${esc(otherHandle)}</span></div>
                  <div style="font-size:13px;color:var(--on-surface-variant);white-space:nowrap;overflow:hidden;text-overflow:ellipsis;">${esc(t.last_message || "Tap to open chat")}</div>
                </div>
              </div>
              <span style="font-size:12px;color:var(--on-surface-variant);">${esc(timeAgo(t.updated_at))}</span>
            </div>
          `;
        }).join("")}
      </div>
    `;
  }

  function renderModal() {
    const m = state.activeModal;
    if (!m) return "";

    if (m.type === "profile-menu") {
      return `
        <div class="modal-backdrop" data-action="close-modal-backdrop">
          <div class="modal-card">
            <div class="modal-head">
              <div class="modal-title">Menu &amp; Appearance</div>
              <button type="button" class="icon-btn" data-action="close-modal">${Icons.close}</button>
            </div>
            <div>
              <div class="menu-section-label">Theme</div>
              ${themeSwitcherHtml("profile")}
            </div>
            <div>
              <div class="menu-section-label">Color Scheme</div>
              <div class="swatch-grid">
                ${ColorSchemes.map((s) => `
                  <button type="button" class="swatch-btn ${state.colorScheme === s.id ? "active" : ""}" data-action="set-scheme" data-scheme="${s.id}">
                    <span class="swatch-dot" style="background:${s.grad};"></span>
                    <div>
                      <div style="font-weight:700;font-size:14px;">${esc(s.name)}</div>
                      <div style="font-size:12px;color:var(--on-surface-variant);">${esc(s.sub)}</div>
                    </div>
                  </button>
                `).join("")}
              </div>
            </div>
            <div class="menu-divider"></div>
            ${state.session ? `
              <button type="button" class="btn btn-tonal" data-action="open-wallet">Momi Wallet &amp; Credits</button>
            ` : ""}
            <button type="button" class="btn btn-outline" data-action="nav-close-modal" data-tab="communities">Communities (Pages &amp; Groups)</button>
            <a class="btn btn-outline" href="${esc(cfg.ANDROID_APK_URL)}" target="_blank" rel="noopener">Get Momi Android APK v${esc(cfg.APP_VERSION)}</a>
            ${state.session ? `
              <button type="button" class="btn btn-danger" data-action="signout">Sign Out</button>
            ` : `
              <button type="button" class="btn btn-primary" data-action="open-signin">Sign In</button>
            `}
          </div>
        </div>
      `;
    }

    if (m.type === "post-detail") {
      const post = state.posts.find((p) => p.id === m.postId);
      if (!post) return "";
      return `
        <div class="modal-backdrop" data-action="close-modal-backdrop">
          <div class="modal-card" style="max-width:600px;padding:0;overflow:hidden;">
            <div class="modal-head" style="padding:14px 16px 0;">
              <div class="modal-title">Post</div>
              <button type="button" class="icon-btn" data-action="close-modal">${Icons.close}</button>
            </div>
            <div style="overflow-y:auto;">${renderPostCard(post)}</div>
          </div>
        </div>
      `;
    }

    if (m.type === "story-viewer") {
      const st = state.stories.find((s) => s.id === m.storyId);
      if (!st) return "";
      const prof = findProfile(st.user_id, st.username);
      const isOwn = Boolean(state.session && st.user_id === state.session.userId);
      return `
        <div class="story-viewer-backdrop">
          <div class="story-viewer-frame">
            <div class="story-progress-bars">
              ${state.stories.map((x) => `<div class="story-progress-bar ${x.id === st.id ? "done" : ""}"></div>`).join("")}
            </div>
            <div class="story-viewer-top">
              <div style="display:flex;align-items:center;gap:8px;">
                ${avatarHtml(st.username, prof && prof.avatar_url, 34)}
                <strong>@${esc(st.username)}</strong>
                <span style="font-size:12px;opacity:0.75;">${esc(timeAgo(st.created_at))}</span>
              </div>
              <div style="display:flex;gap:4px;">
                ${isOwn ? `<button type="button" class="icon-btn" style="color:#fff;" data-action="delete-story" data-id="${esc(st.id)}">${Icons.trash}</button>` : ""}
                <button type="button" class="icon-btn" style="color:#fff;" data-action="close-modal">${Icons.close}</button>
              </div>
            </div>
            <div class="story-viewer-media">
              ${(() => {
                const storyFilterTag = decodeStoryFilterTag(st.image_key);
                const storyIsPrebaked = Boolean(st.video_url && String(st.video_url).includes("_flt."));
                const storyMediaClass = `filter-${storyIsPrebaked ? "NONE" : storyFilterTag}`;
                if (st.video_url && safeUrl(st.video_url)) {
                  return `<video src="${esc(safeUrl(st.video_url))}" class="${storyMediaClass}" autoplay playsinline controls></video>${particleCanvasHtml(storyFilterTag, storyIsPrebaked)}`;
                }
                if (st.image_url && safeUrl(st.image_url)) {
                  return `<img src="${esc(safeUrl(st.image_url))}" class="${storyMediaClass}" alt="Story" />${particleCanvasHtml(storyFilterTag, false)}`;
                }
                return `<div style="padding:24px;text-align:center;font-size:20px;font-weight:700;">${esc(st.caption || "Story")}</div>${particleCanvasHtml(storyFilterTag, false)}`;
              })()}
              ${st.caption && (st.image_url || st.video_url) ? `<div class="story-viewer-caption">${esc(st.caption)}</div>` : ""}
            </div>
          </div>
        </div>
      `;
    }

    if (m.type === "user-profile") {
      const prof = findProfile(m.userId, m.username) || { user_id: m.userId, username: m.username, display_name: m.username };
      const posts = state.posts.filter((p) => p.user_id === prof.user_id || p.author_username === prof.username);
      const following = isFollowingUid(prof.user_id);
      const isMe = Boolean(state.session && state.session.userId === prof.user_id);
      return `
        <div class="modal-backdrop" data-action="close-modal-backdrop">
          <div class="modal-card" style="max-width:560px;">
            <div class="modal-head">
              <div class="modal-title">@${esc(prof.username)} ${prof.is_verified ? `<span class="verified-badge">${Icons.verified}</span>` : ""}</div>
              <button type="button" class="icon-btn" data-action="close-modal">${Icons.close}</button>
            </div>
            <div style="display:flex;align-items:center;gap:14px;">
              ${avatarHtml(prof.display_name || prof.username, prof.avatar_url, 68)}
              <div>
                <div style="font-weight:800;font-size:16px;">${esc(prof.display_name || prof.username)}</div>
                <div style="font-size:13px;color:var(--on-surface-variant);">${posts.length} posts · ${formatCount(prof.followers_count)} followers · ${formatCount(prof.following_count)} following</div>
                ${prof.bio ? `<div style="font-size:13px;margin-top:4px;">${esc(prof.bio)}</div>` : ""}
              </div>
            </div>
            ${!isMe && prof.user_id && !prof.user_id.startsWith("showcase_") ? `
              <div style="display:flex;gap:8px;">
                <button type="button" class="btn btn-sm ${following ? "btn-outline" : "btn-primary"}" style="flex:1;" data-action="toggle-follow" data-uid="${esc(prof.user_id)}" data-username="${esc(prof.username)}">
                  ${following ? "Following" : "Follow"}
                </button>
                <button type="button" class="btn btn-sm btn-tonal" style="flex:1;" data-action="start-dm-with" data-uid="${esc(prof.user_id)}">Message</button>
              </div>
            ` : ""}
            <div class="media-grid">
              ${posts.map((p) => `
                <div class="grid-tile" data-action="open-post-detail" data-id="${esc(p.id)}">
                  ${p.image_url && safeUrl(p.image_url)
                    ? `<img src="${esc(safeUrl(p.image_url))}" alt="Post" loading="lazy" />`
                    : p.video_url && safeUrl(p.video_url)
                      ? `<video src="${esc(safeUrl(p.video_url))}" muted preload="metadata"></video><span class="grid-tile-badge">Clip</span>`
                      : `<div style="padding:8px;font-size:11px;">${esc((p.caption || "").slice(0, 50))}</div>`}
                </div>
              `).join("")}
            </div>
          </div>
        </div>
      `;
    }

    if (m.type === "edit-profile") {
      const me = state.currentProfile || {};
      return `
        <div class="modal-backdrop" data-action="close-modal-backdrop">
          <div class="modal-card">
            <div class="modal-head">
              <div class="modal-title">Edit Profile</div>
              <button type="button" class="icon-btn" data-action="close-modal">${Icons.close}</button>
            </div>
            <form id="edit-profile-form" class="form-stack">
              <label style="font-size:12px;font-weight:700;">Change Avatar (optional)
                <input id="edit-avatar-file" class="input" type="file" accept="image/*" />
              </label>
              <input id="edit-display-name" class="input" type="text" value="${esc(me.display_name || "")}" placeholder="Display name" required maxlength="80" />
              <input id="edit-username" class="input" type="text" value="${esc(me.username || "")}" placeholder="Username" required maxlength="50" />
              <input id="edit-category" class="input" type="text" value="${esc(me.category || "")}" placeholder="Category (e.g. Creator, Photography)" maxlength="80" />
              <textarea id="edit-bio" class="textarea" placeholder="Bio" maxlength="300">${esc(me.bio || "")}</textarea>
              <input id="edit-website" class="input" type="url" value="${esc(me.website || "")}" placeholder="https://..." maxlength="200" />
              <button type="submit" class="btn btn-primary">Save Changes</button>
            </form>
          </div>
        </div>
      `;
    }

    if (m.type === "wallet") {
      const w = state.wallet || { balance: 0, total_earned: 0, total_spent: 0, account_tier: "STANDARD" };
      return `
        <div class="modal-backdrop" data-action="close-modal-backdrop">
          <div class="modal-card">
            <div class="modal-head">
              <div class="modal-title">Momi Wallet &amp; Credits</div>
              <button type="button" class="icon-btn" data-action="close-modal">${Icons.close}</button>
            </div>
            <div class="list-card">
              <div>
                <div style="font-size:12px;color:var(--on-surface-variant);">Available Credits</div>
                <div style="font-size:28px;font-weight:800;color:var(--primary);">${formatCount(w.balance)}</div>
              </div>
              <div style="text-align:right;font-size:12px;color:var(--on-surface-variant);">
                <div>Tier: <strong>${esc(w.account_tier || "STANDARD")}</strong></div>
                <div>Earned: ${formatCount(w.total_earned)} · Spent: ${formatCount(w.total_spent)}</div>
              </div>
            </div>
            <div style="font-size:13px;font-weight:700;">Recent Transactions</div>
            ${state.transactions.length === 0 ? `<div style="font-size:13px;color:var(--on-surface-variant);">No credit transactions yet.</div>` : state.transactions.map((tx) => `
              <div class="list-card">
                <div>
                  <div style="font-weight:700;font-size:13px;">${esc(tx.type)}</div>
                  <div style="font-size:12px;color:var(--on-surface-variant);">${esc(timeAgo(tx.created_at))} · ${esc(tx.status)}</div>
                </div>
                <strong>${formatCount(tx.credits_amount)} cr</strong>
              </div>
            `).join("")}
          </div>
        </div>
      `;
    }

    if (m.type === "thread") {
      const t = state.threads.find((x) => x.id === m.threadId);
      const meUid = state.session && state.session.userId;
      const otherName = t ? (t.user_a_id === meUid ? t.user_b_display_name : t.user_a_display_name) : "Chat";
      return `
        <div class="modal-backdrop" data-action="close-modal-backdrop">
          <div class="modal-card">
            <div class="modal-head">
              <div class="modal-title">${esc(otherName || "Chat")}</div>
              <button type="button" class="icon-btn" data-action="close-modal">${Icons.close}</button>
            </div>
            <div class="chat-messages-box" id="chat-messages-scroll">
              ${state.activeChatMessages.length === 0 ? `<div style="text-align:center;color:var(--on-surface-variant);font-size:13px;padding:18px;">Say hello!</div>` : state.activeChatMessages.map((msg) => `
                <div class="chat-bubble ${msg.sender_uid === meUid ? "mine" : "theirs"}">
                  ${esc(msg.text)}
                </div>
              `).join("")}
            </div>
            <form id="dm-send-form" class="comment-composer">
              <input id="dm-message-input" type="text" placeholder="Type a message..." maxlength="1000" required />
              <button type="submit" class="btn btn-sm btn-primary">Send</button>
            </form>
          </div>
        </div>
      `;
    }

    if (m.type === "new-dm") {
      const meUid = state.session && state.session.userId;
      const others = state.profiles.filter((p) => p.user_id && p.user_id !== meUid);
      return `
        <div class="modal-backdrop" data-action="close-modal-backdrop">
          <div class="modal-card">
            <div class="modal-head">
              <div class="modal-title">Start Conversation</div>
              <button type="button" class="icon-btn" data-action="close-modal">${Icons.close}</button>
            </div>
            <div style="display:flex;flex-direction:column;gap:8px;">
              ${others.map((p) => `
                <div class="list-card" style="cursor:pointer;" data-action="start-dm-with" data-uid="${esc(p.user_id)}">
                  <div style="display:flex;align-items:center;gap:10px;">
                    ${avatarHtml(p.display_name || p.username, p.avatar_url, 38)}
                    <div>
                      <div style="font-weight:700;">${esc(p.display_name || p.username)}</div>
                      <div style="font-size:12px;color:var(--on-surface-variant);">@${esc(p.username)}</div>
                    </div>
                  </div>
                  <span style="color:var(--primary);font-size:13px;font-weight:600;">Chat</span>
                </div>
              `).join("")}
            </div>
          </div>
        </div>
      `;
    }

    if (m.type === "create-community") {
      return `
        <div class="modal-backdrop" data-action="close-modal-backdrop">
          <div class="modal-card">
            <div class="modal-head">
              <div class="modal-title">Create Page or Group</div>
              <button type="button" class="icon-btn" data-action="close-modal">${Icons.close}</button>
            </div>
            <form id="create-community-form" class="form-stack">
              <select id="comm-kind" class="select">
                <option value="PAGE">Creator Page</option>
                <option value="GROUP">Community Group</option>
              </select>
              <input id="comm-name" class="input" type="text" placeholder="Name" required maxlength="80" />
              <input id="comm-category" class="input" type="text" placeholder="Category (e.g. Travel, Art)" maxlength="40" />
              <textarea id="comm-desc" class="textarea" placeholder="Description or bio" maxlength="300"></textarea>
              <button type="submit" class="btn btn-primary">Create</button>
            </form>
          </div>
        </div>
      `;
    }

    if (m.type === "follows") {
      const list = m.kind === "followers"
        ? state.follows.filter((f) => f.target_uid === m.uid).map((f) => findProfile(f.follower_uid, f.follower_username) || { user_id: f.follower_uid, username: f.follower_username, display_name: f.follower_username })
        : state.follows.filter((f) => f.follower_uid === m.uid).map((f) => findProfile(f.target_uid, f.target_username) || { user_id: f.target_uid, username: f.target_username, display_name: f.target_username });
      return `
        <div class="modal-backdrop" data-action="close-modal-backdrop">
          <div class="modal-card">
            <div class="modal-head">
              <div class="modal-title">${m.kind === "followers" ? "Followers" : "Following"}</div>
              <button type="button" class="icon-btn" data-action="close-modal">${Icons.close}</button>
            </div>
            ${list.length === 0 ? `<div style="color:var(--on-surface-variant);font-size:13px;">None yet.</div>` : list.map((p) => `
              <div class="list-card" style="cursor:pointer;" data-action="open-profile" data-uid="${esc(p.user_id)}" data-username="${esc(p.username)}">
                <div style="display:flex;align-items:center;gap:10px;">
                  ${avatarHtml(p.display_name || p.username, p.avatar_url, 36)}
                  <div>
                    <div style="font-weight:700;">${esc(p.display_name || p.username)}</div>
                    <div style="font-size:12px;color:var(--on-surface-variant);">@${esc(p.username)}</div>
                  </div>
                </div>
              </div>
            `).join("")}
          </div>
        </div>
      `;
    }

    if (m.type === "live-viewer" && state.activeLiveRoom) {
      const room = state.activeLiveRoom;
      return `
        <div class="modal-backdrop" data-action="close-modal-backdrop">
          <div class="modal-card">
            <div class="modal-head">
              <div class="modal-title">Live: @${esc(room.stream.username)}</div>
              <button type="button" class="icon-btn" data-action="close-modal">${Icons.close}</button>
            </div>
            <div class="preview-card">
              ${room.frame && room.frame.frame_data
                ? `<img src="data:image/jpeg;base64,${esc(room.frame.frame_data)}" alt="Live broadcast" />`
                : `<div style="color:#fff;padding:40px;">Waiting for live video frame...</div>`}
            </div>
            <div style="font-weight:700;">${esc(room.stream.title || "Live Stream")}</div>
            <div style="max-height:160px;overflow-y:auto;display:flex;flex-direction:column;gap:6px;">
              ${room.comments.map((c) => `<div style="font-size:13px;"><strong>@${esc(c.username)}</strong> ${esc(c.text)}</div>`).join("")}
            </div>
            <form id="live-comment-form" class="comment-composer">
              <input id="live-comment-input" type="text" placeholder="Say something live..." maxlength="300" required />
              <button type="submit" class="btn btn-sm btn-primary">Send</button>
            </form>
          </div>
        </div>
      `;
    }

    return "";
  }

  function renderNavTabs() {
    const tabs = [
      { id: "home", label: "Home", icon: Icons.home },
      { id: "explore", label: "Search", icon: Icons.search },
      { id: "create", label: "Create", icon: Icons.create },
      { id: "clips", label: "Clips", icon: Icons.clips },
      { id: "profile", label: "Profile", icon: Icons.profile }
    ];
    return {
      rail: `
        <aside class="nav-rail" aria-label="Primary Navigation">
          <div class="rail-logo">
            <div class="brand-orb" style="width:40px;height:40px;font-size:22px;"><span>M</span></div>
            <span class="rail-logo-word">Momi</span>
          </div>
          ${tabs.map((t) => `
            <button type="button" class="rail-btn ${state.tab === t.id ? "active" : ""}" data-action="nav" data-tab="${t.id}">
              ${t.icon}
              <span>${t.label}</span>
            </button>
          `).join("")}
          <button type="button" class="rail-btn ${state.tab === "communities" ? "active" : ""}" data-action="nav" data-tab="communities">
            ${Icons.groups}
            <span>Communities</span>
          </button>
          <div class="rail-spacer"></div>
          <div class="rail-apk-card">
            <strong>Momi for Android</strong>
            <span style="color:var(--on-surface-variant);">Get the latest APK release (v${esc(cfg.APP_VERSION)}).</span>
            <a class="btn btn-sm btn-tonal" href="${esc(cfg.ANDROID_APK_URL)}" target="_blank" rel="noopener">Download APK</a>
          </div>
        </aside>
      `,
      bottom: `
        <nav class="bottom-nav" aria-label="Bottom Navigation">
          ${tabs.map((t) => `
            <button type="button" class="bottom-nav-btn ${state.tab === t.id ? "active" : ""}" data-action="nav" data-tab="${t.id}">
              ${t.icon}
              <span>${t.label}</span>
            </button>
          `).join("")}
        </nav>
      `
    };
  }

  function render() {
    const root = document.getElementById("app");
    if (!root) return;

    if (!state.session && !state.guestMode) {
      root.innerHTML = renderSignIn();
      bindForms();
      return;
    }

    const nav = renderNavTabs();
    let content = "";
    switch (state.tab) {
      case "explore": content = renderExplore(); break;
      case "create": content = renderCreate(); break;
      case "clips": content = renderClips(); break;
      case "profile": content = renderProfile(); break;
      case "communities": content = renderCommunities(); break;
      case "notifications": content = renderNotifications(); break;
      case "messages": content = renderMessages(); break;
      default: content = renderHome();
    }

    root.innerHTML = `
      <div class="app-shell">
        ${nav.rail}
        <main class="main-area">${content}</main>
        ${nav.bottom}
      </div>
      ${renderModal()}
    `;

    bindForms();
    setupAutoPlayVideos();
    setupParticleOverlays();
  }

  let particleRafId = 0;
  function buildParticleSeeds(filterTag) {
    let s = 42;
    for (let i = 0; i < filterTag.length; i++) {
      s = (s * 31 + filterTag.charCodeAt(i)) & 0x7fffffff;
    }
    const nextRand = () => {
      s = (s * 1664525 + 1013904223) >>> 0;
      return s / 4294967296;
    };
    const count = 24;
    const list = [];
    for (let i = 0; i < count; i++) {
      list.push({
        x0: nextRand(),
        y0: nextRand(),
        r: 0.35 + nextRand() * 0.65,
        vy: (filterTag === "NOIR") ? (0.45 + nextRand() * 0.4)
          : (filterTag === "BLUE" || filterTag === "ROSE" || filterTag === "PASTEL") ? (0.07 + nextRand() * 0.09)
          : -(0.04 + nextRand() * 0.08),
        vx: (filterTag === "NOIR") ? -0.14 : (filterTag === "VHS" ? 0.22 : (nextRand() - 0.5) * 0.03),
        swayAmp: 0.015 + nextRand() * 0.03,
        swayFreq: 0.7 + nextRand() * 1.4,
        phase: nextRand() * Math.PI * 2,
        twinkle: 1.4 + nextRand() * 2.5,
        ci: Math.floor(nextRand() * 3)
      });
    }
    return list;
  }

  function particlePalette(filterTag, ci) {
    switch (filterTag) {
      case "SUNSET": return ["rgba(251,146,60,", "rgba(251,191,36,", "rgba(254,240,138,"][ci];
      case "CYBER": return ["rgba(34,211,238,", "rgba(232,121,249,", "rgba(56,189,248,"][ci];
      case "EMERALD": return ["rgba(74,222,128,", "rgba(163,230,53,", "rgba(52,211,153,"][ci];
      case "ROSE":
      case "PASTEL": return ["rgba(249,168,212,", "rgba(251,207,232,", "rgba(255,228,230,"][ci];
      case "TEAL_ORANGE":
      case "CINEMA": return ["rgba(34,211,238,", "rgba(251,146,60,", "rgba(253,230,138,"][ci];
      case "BLUE": return ["rgba(224,242,254,", "rgba(186,230,253,", "rgba(255,255,255,"][ci];
      case "MAROON": return ["rgba(251,113,133,", "rgba(253,230,138,", "rgba(253,164,175,"][ci];
      case "WARM": return ["rgba(252,211,77,", "rgba(251,191,36,", "rgba(254,243,199,"][ci];
      case "DREAMY": return ["rgba(254,249,195,", "rgba(224,231,255,", "rgba(252,231,243,"][ci];
      case "VHS": return ["rgba(34,211,238,", "rgba(244,63,94,", "rgba(226,232,240,"][ci];
      case "VINTAGE":
      case "MATTE_FILM": return ["rgba(254,243,199,", "rgba(253,230,138,", "rgba(231,229,228,"][ci];
      case "VIVID": return ["rgba(56,189,248,", "rgba(244,114,182,", "rgba(250,204,21,"][ci];
      default: return ["rgba(243,244,246,", "rgba(209,213,219,", "rgba(255,255,255,"][ci];
    }
  }

  function setupParticleOverlays() {
    if (particleRafId) {
      cancelAnimationFrame(particleRafId);
      particleRafId = 0;
    }
    const canvases = Array.from(document.querySelectorAll("canvas[data-particle-filter]"));
    if (canvases.length === 0) return;

    const entries = canvases.map((cv) => {
      const f = cv.getAttribute("data-particle-filter") || "NONE";
      return { cv, ctx: cv.getContext("2d"), filter: f, seeds: buildParticleSeeds(f) };
    }).filter((e) => e.ctx && e.filter !== "NONE");
    if (entries.length === 0) return;

    const wrap = (v) => ((v % 1) + 1) % 1;
    const drawFrame = (nowMs) => {
      const t = nowMs / 1000;
      let anyAlive = false;
      for (const item of entries) {
        if (!item.cv.isConnected) continue;
        anyAlive = true;
        const rect = item.cv.getBoundingClientRect();
        if (rect.width < 4 || rect.height < 4 || rect.bottom < -40 || rect.top > window.innerHeight + 40) continue;
        const w = Math.round(rect.width);
        const h = Math.round(rect.height);
        if (item.cv.width !== w || item.cv.height !== h) {
          item.cv.width = w;
          item.cv.height = h;
        }
        const ctx = item.ctx;
        ctx.clearRect(0, 0, w, h);
        const minDim = Math.min(w, h);
        const f = item.filter;
        for (let i = 0; i < item.seeds.length; i++) {
          const p = item.seeds[i];
          const x = wrap(p.x0 + p.vx * t + Math.sin(t * p.swayFreq + p.phase) * p.swayAmp) * w;
          const y = wrap(p.y0 + p.vy * t) * h;
          const tw = 0.45 + 0.55 * (0.5 + 0.5 * Math.sin(t * p.twinkle + p.phase));
          const col = particlePalette(f, p.ci);
          const rad = Math.max(1.8, Math.min(18, minDim * (0.006 + 0.012 * p.r)));

          if (f === "NOIR") {
            ctx.strokeStyle = `${col}${(0.22 + 0.35 * tw).toFixed(2)})`;
            ctx.lineWidth = 1.3;
            ctx.beginPath();
            ctx.moveTo(x, y);
            ctx.lineTo(x - rad * 0.6, y + rad * 2.5);
            ctx.stroke();
          } else if (f === "VHS") {
            const snapY = wrap(p.y0 + ((Math.floor(t * 8) * 17 + i * 7) % 100) / 100) * h;
            ctx.fillStyle = `${col}${(0.28 + 0.42 * tw).toFixed(2)})`;
            ctx.fillRect(x - rad * 1.4, snapY, rad * 2.8, 2.2);
          } else if (f === "DREAMY" || f === "VIVID") {
            const a = (0.38 + 0.52 * tw).toFixed(2);
            ctx.fillStyle = `${col}${a})`;
            ctx.beginPath();
            ctx.moveTo(x, y - rad * 1.3);
            ctx.lineTo(x + rad * 0.32, y - rad * 0.32);
            ctx.lineTo(x + rad * 1.3, y);
            ctx.lineTo(x + rad * 0.32, y + rad * 0.32);
            ctx.lineTo(x, y + rad * 1.3);
            ctx.lineTo(x - rad * 0.32, y + rad * 0.32);
            ctx.lineTo(x - rad * 1.3, y);
            ctx.lineTo(x - rad * 0.32, y - rad * 0.32);
            ctx.closePath();
            ctx.fill();
          } else {
            const a = (0.35 + 0.48 * tw).toFixed(2);
            const g = ctx.createRadialGradient(x, y, 0, x, y, rad * 1.9);
            g.addColorStop(0, `${col}${a})`);
            g.addColorStop(1, `${col}0)`);
            ctx.fillStyle = g;
            ctx.beginPath();
            ctx.arc(x, y, rad * 1.9, 0, Math.PI * 2);
            ctx.fill();
          }
        }
      }
      if (anyAlive) {
        particleRafId = requestAnimationFrame(drawFrame);
      }
    };
    particleRafId = requestAnimationFrame(drawFrame);
  }

  // ---------- Event Delegation & Form Binding ----------
  function bindForms() {
    const authForm = document.getElementById("auth-form");
    if (authForm) {
      authForm.onsubmit = async (ev) => {
        ev.preventDefault();
        const email = (document.getElementById("auth-email") || {}).value || "";
        const pass = (document.getElementById("auth-password") || {}).value || "";
        const name = (document.getElementById("auth-name") || {}).value || "";
        state.signInBusy = true;
        state.signInError = "";
        state.signInInfo = "";
        render();
        try {
          if (state.signInMode === "reset") {
            await sb.sendPasswordReset(email);
            state.signInInfo = "Password reset link sent to your email.";
            state.signInBusy = false;
            render();
          } else if (state.signInMode === "signup") {
            const res = await sb.signUpWithEmail(email, pass, name);
            state.signInBusy = false;
            if (res.confirmationRequired) {
              state.signInInfo = "Check your email to confirm your Momi account.";
              render();
            } else {
              state.session = res.session;
              state.guestMode = false;
              await refreshAll();
            }
          } else {
            state.session = await sb.signInWithEmail(email, pass);
            state.signInBusy = false;
            state.guestMode = false;
            await refreshAll();
          }
        } catch (err) {
          state.signInBusy = false;
          state.signInError = err.message || "Authentication failed.";
          render();
        }
      };
    }

    const searchInput = document.getElementById("explore-search-input");
    if (searchInput) {
      searchInput.oninput = (ev) => {
        state.searchQuery = ev.target.value;
        const pos = ev.target.selectionStart;
        render();
        const el = document.getElementById("explore-search-input");
        if (el) {
          el.focus();
          if (typeof pos === "number") el.setSelectionRange(pos, pos);
        }
      };
    }

    const createFile = document.getElementById("create-file-input");
    if (createFile) {
      createFile.onchange = (ev) => {
        if (ev.target.files && ev.target.files[0]) {
          handleCreateMediaSelected(ev.target.files[0]);
        }
      };
    }
    const createCaption = document.getElementById("create-caption");
    if (createCaption) createCaption.oninput = (e) => { state.createDraft.caption = e.target.value; };
    const createLocation = document.getElementById("create-location");
    if (createLocation) createLocation.oninput = (e) => { state.createDraft.location = e.target.value; };
    const createComm = document.getElementById("create-community");
    if (createComm) createComm.onchange = (e) => { state.createDraft.communityId = e.target.value; };
    const createReel = document.getElementById("create-is-reel");
    if (createReel) createReel.onchange = (e) => { state.createDraft.isReel = e.target.checked; };

    document.querySelectorAll("form[data-comment-post]").forEach((form) => {
      form.onsubmit = (ev) => {
        ev.preventDefault();
        const postId = form.getAttribute("data-comment-post");
        const input = form.querySelector("input");
        if (input && input.value.trim()) {
          const val = input.value;
          input.value = "";
          submitComment(postId, val);
        }
      };
    });

    const editProfileForm = document.getElementById("edit-profile-form");
    if (editProfileForm) {
      editProfileForm.onsubmit = async (ev) => {
        ev.preventDefault();
        if (!requireAuth("edit profile")) return;
        const uid = state.session.userId;
        const me = state.currentProfile || {};
        const displayName = document.getElementById("edit-display-name").value.trim().slice(0, 80);
        const username = document.getElementById("edit-username").value.trim().toLowerCase().replace(/[^a-z0-9._]/g, "").slice(0, 50) || me.username;
        const category = document.getElementById("edit-category").value.trim().slice(0, 80);
        const bio = document.getElementById("edit-bio").value.trim().slice(0, 300);
        const website = document.getElementById("edit-website").value.trim().slice(0, 200);
        const avatarInput = document.getElementById("edit-avatar-file");
        let avatarUrl = me.avatar_url || null;

        try {
          if (avatarInput && avatarInput.files && avatarInput.files[0]) {
            const compressed = await compressImageFile(avatarInput.files[0]);
            avatarUrl = await sb.uploadStorageObject("momi-avatars", `${uid}/avatar_${Date.now()}.jpg`, compressed.blob, "image/jpeg");
          }
          const updated = await sb.updateRows("profiles", `user_id=eq.${encodeURIComponent(uid)}`, {
            display_name: displayName,
            username,
            category,
            bio,
            website,
            avatar_url: avatarUrl
          });
          state.currentProfile = updated[0] || { ...me, display_name: displayName, username, category, bio, website, avatar_url: avatarUrl };
          state.activeModal = null;
          showToast("Profile updated!");
          render();
        } catch (e) {
          showToast(e.message || "Could not save profile");
        }
      };
    }

    const dmForm = document.getElementById("dm-send-form");
    if (dmForm && state.activeModal && state.activeModal.type === "thread") {
      dmForm.onsubmit = async (ev) => {
        ev.preventDefault();
        const input = document.getElementById("dm-message-input");
        const text = (input.value || "").trim().slice(0, 1000);
        if (!text || !state.session) return;
        const t = state.threads.find((x) => x.id === state.activeModal.threadId);
        if (!t) return;
        const uid = state.session.userId;
        const me = state.currentProfile || {};
        const msg = {
          id: (crypto.randomUUID && crypto.randomUUID()) || `msg_${Date.now()}`,
          thread_id: t.id,
          participant_uids: t.participant_uids,
          sender_uid: uid,
          sender_username: me.username || "momi.user",
          text,
          message_type: "TEXT",
          created_at: new Date().toISOString()
        };
        input.value = "";
        state.activeChatMessages.push(msg);
        t.last_message = text;
        t.updated_at = msg.created_at;
        render();
        try {
          await sb.upsertRow("chat_messages", msg, "id");
          await sb.updateRows("threads", `id=eq.${encodeURIComponent(t.id)}`, {
            last_message: text,
            last_sender_uid: uid,
            unread_uid: t.participant_uids.find((x) => x !== uid) || "",
            unread_count: 1
          });
        } catch (e) {
          showToast(e.message || "Failed to send message");
        }
      };
    }

    const commForm = document.getElementById("create-community-form");
    if (commForm) {
      commForm.onsubmit = async (ev) => {
        ev.preventDefault();
        if (!requireAuth("create a community")) return;
        const kind = document.getElementById("comm-kind").value;
        const name = document.getElementById("comm-name").value.trim().slice(0, 80);
        const category = document.getElementById("comm-category").value.trim().slice(0, 40) || "Community";
        const desc = document.getElementById("comm-desc").value.trim().slice(0, 300);
        const uid = state.session.userId;
        const me = state.currentProfile || {};
        const id = (crypto.randomUUID && crypto.randomUUID()) || `comm_${Date.now()}`;
        try {
          if (kind === "PAGE") {
            const page = { id, owner_uid: uid, owner_username: me.username || "creator", name, handle: name.toLowerCase().replace(/[^a-z0-9]/g, ""), category, bio: desc, followers_count: 1 };
            await sb.upsertRow("pages", page, "id");
            state.pages = [page, ...state.pages];
          } else {
            const group = { id, owner_uid: uid, owner_username: me.username || "creator", name, category, description: desc, privacy: "PUBLIC", members_count: 1 };
            await sb.upsertRow("groups", group, "id");
            state.groups = [group, ...state.groups];
          }
          state.activeModal = null;
          showToast(`${name} created!`);
          render();
        } catch (e) {
          showToast(e.message || "Could not create community");
        }
      };
    }

    const liveForm = document.getElementById("live-comment-form");
    if (liveForm && state.activeLiveRoom) {
      liveForm.onsubmit = async (ev) => {
        ev.preventDefault();
        if (!requireAuth("comment on live streams")) return;
        const input = document.getElementById("live-comment-input");
        const text = (input.value || "").trim().slice(0, 300);
        if (!text) return;
        const me = state.currentProfile || {};
        const c = {
          id: (crypto.randomUUID && crypto.randomUUID()) || `lc_${Date.now()}`,
          stream_id: state.activeLiveRoom.stream.id,
          user_id: state.session.userId,
          username: me.username || "momi.user",
          text
        };
        input.value = "";
        state.activeLiveRoom.comments.push(c);
        render();
        try {
          await sb.upsertRow("live_comments", c, "id");
        } catch (e) {
          showToast(e.message || "Could not send live comment");
        }
      };
    }
  }

  document.addEventListener("click", async (ev) => {
    const target = ev.target.closest("[data-action]");
    if (!target) {
      if (state.homeMenuOpen || state.signInMenuOpen) {
        state.homeMenuOpen = false;
        state.signInMenuOpen = false;
        render();
      }
      return;
    }

    const action = target.getAttribute("data-action");
    switch (action) {
      case "toggle-home-menu":
        state.homeMenuOpen = !state.homeMenuOpen;
        render();
        break;
      case "toggle-signin-menu":
        state.signInMenuOpen = !state.signInMenuOpen;
        render();
        break;
      case "set-theme":
        setThemeMode(target.getAttribute("data-theme") || "AUTO");
        break;
      case "set-scheme":
        setColorScheme(target.getAttribute("data-scheme") || "EMERALD_MAROON");
        break;
      case "set-feed-filter":
        state.feedFilter = target.getAttribute("data-filter") || "For You";
        state.homeMenuOpen = false;
        render();
        break;
      case "set-auth-mode":
        state.signInMode = target.getAttribute("data-mode") || "signin";
        state.signInError = "";
        state.signInInfo = "";
        render();
        break;
      case "google-signin":
        sb.startGoogleOAuth();
        break;
      case "browse-guest":
        state.guestMode = true;
        localStorage.setItem(GUEST_KEY, "1");
        refreshAll();
        break;
      case "open-signin":
        state.guestMode = false;
        state.activeModal = null;
        localStorage.removeItem(GUEST_KEY);
        render();
        break;
      case "signout":
        sb.signOut();
        state.session = null;
        state.currentProfile = null;
        state.activeModal = null;
        state.guestMode = false;
        localStorage.removeItem(GUEST_KEY);
        render();
        break;
      case "nav":
        state.tab = target.getAttribute("data-tab") || "home";
        state.homeMenuOpen = false;
        render();
        window.scrollTo({ top: 0 });
        break;
      case "nav-close-modal":
        state.activeModal = null;
        state.tab = target.getAttribute("data-tab") || "home";
        render();
        break;
      case "refresh-feed":
        refreshAll();
        break;
      case "like-post":
        toggleLikePost(target.getAttribute("data-id"));
        break;
      case "bookmark-post":
        toggleBookmarkPost(target.getAttribute("data-id"));
        break;
      case "delete-post":
        deletePost(target.getAttribute("data-id"));
        break;
      case "delete-comment":
        deleteComment(target.getAttribute("data-cid"), target.getAttribute("data-pid"));
        break;
      case "toggle-comments": {
        const pid = target.getAttribute("data-id");
        if (state.expandedComments.has(pid)) state.expandedComments.delete(pid);
        else state.expandedComments.add(pid);
        render();
        break;
      }
      case "share-post": {
        const p = state.posts.find((x) => x.id === target.getAttribute("data-id"));
        if (p) sharePost(p);
        break;
      }
      case "share-profile": {
        const prof = findProfile(target.getAttribute("data-uid"), null) || state.currentProfile;
        if (prof) shareProfile(prof);
        break;
      }
      case "toggle-follow":
        toggleFollow(target.getAttribute("data-uid"), target.getAttribute("data-username"));
        break;
      case "toggle-feed-mute":
        state.feedMuted = !state.feedMuted;
        document.querySelectorAll("video").forEach((v) => { v.muted = state.feedMuted; });
        render();
        break;
      case "carousel-prev": {
        const pid = target.getAttribute("data-id");
        state.carouselIdx[pid] = Math.max(0, (state.carouselIdx[pid] || 0) - 1);
        render();
        break;
      }
      case "carousel-next": {
        const pid = target.getAttribute("data-id");
        state.carouselIdx[pid] = (state.carouselIdx[pid] || 0) + 1;
        render();
        break;
      }
      case "open-post-detail":
        state.activeModal = { type: "post-detail", postId: target.getAttribute("data-id") };
        render();
        break;
      case "open-profile":
        state.activeModal = {
          type: "user-profile",
          userId: target.getAttribute("data-uid"),
          username: target.getAttribute("data-username")
        };
        render();
        break;
      case "open-username":
        state.activeModal = {
          type: "user-profile",
          userId: "",
          username: target.getAttribute("data-username")
        };
        render();
        break;
      case "search-tag":
        state.searchQuery = target.getAttribute("data-tag") || "";
        state.activeModal = null;
        state.tab = "explore";
        render();
        break;
      case "set-explore-cat":
        state.exploreCategory = target.getAttribute("data-cat") || "All";
        render();
        break;
      case "open-create-story":
        state.createDraft.mode = "STORY";
        state.tab = "create";
        render();
        break;
      case "set-create-mode":
        state.createDraft.mode = target.getAttribute("data-mode") || "POST";
        render();
        break;
      case "set-create-aspect":
        state.createDraft.aspect = target.getAttribute("data-aspect") || "1:1";
        render();
        break;
      case "set-create-filter":
        state.createDraft.filter = target.getAttribute("data-filter") || "NONE";
        render();
        break;
      case "clear-create-media":
        if (state.createDraft.previewUrl) URL.revokeObjectURL(state.createDraft.previewUrl);
        state.createDraft.file = null;
        state.createDraft.previewUrl = "";
        state.createDraft.processedBlob = null;
        state.createDraft.error = "";
        render();
        break;
      case "publish-create":
        publishCreateDraft();
        break;
      case "set-profile-tab":
        state.profileTab = target.getAttribute("data-ptab") || "posts";
        render();
        break;
      case "open-profile-menu":
        state.activeModal = { type: "profile-menu" };
        render();
        break;
      case "open-edit-profile":
        state.activeModal = { type: "edit-profile" };
        render();
        break;
      case "open-wallet":
        state.activeModal = { type: "wallet" };
        render();
        break;
      case "open-follows-modal":
        state.activeModal = {
          type: "follows",
          uid: target.getAttribute("data-uid"),
          kind: target.getAttribute("data-kind")
        };
        render();
        break;
      case "open-story": {
        const sid = target.getAttribute("data-id");
        state.seenStoryIds.add(sid);
        state.activeModal = { type: "story-viewer", storyId: sid };
        render();
        if (state.session) {
          sb.upsertRow("user_interactions", { user_id: state.session.userId, target_type: "SEEN_STORY", target_id: sid }, "user_id,target_type,target_id").catch(() => {});
        }
        break;
      }
      case "delete-story": {
        const sid = target.getAttribute("data-id");
        state.stories = state.stories.filter((s) => s.id !== sid);
        state.activeModal = null;
        render();
        sb.deleteRows("stories", `id=eq.${encodeURIComponent(sid)}`).then(() => showToast("Story deleted")).catch(() => {});
        break;
      }
      case "toggle-page-follow": {
        if (!requireAuth("follow pages")) break;
        const pid = target.getAttribute("data-id");
        const uid = state.session.userId;
        const eid = `${pid}_${uid}`;
        const joined = state.pageFollowedIds.has(pid);
        if (joined) state.pageFollowedIds.delete(pid);
        else state.pageFollowedIds.add(pid);
        render();
        if (joined) sb.deleteRows("page_follows", `id=eq.${encodeURIComponent(eid)}`).catch(() => {});
        else sb.upsertRow("page_follows", { id: eid, page_id: pid, user_id: uid, username: (state.currentProfile && state.currentProfile.username) || "user" }, "id").catch(() => {});
        break;
      }
      case "toggle-group-join": {
        if (!requireAuth("join groups")) break;
        const gid = target.getAttribute("data-id");
        const uid = state.session.userId;
        const eid = `${gid}_${uid}`;
        const joined = state.groupJoinedIds.has(gid);
        if (joined) state.groupJoinedIds.delete(gid);
        else state.groupJoinedIds.add(gid);
        render();
        if (joined) sb.deleteRows("group_members", `id=eq.${encodeURIComponent(eid)}`).catch(() => {});
        else sb.upsertRow("group_members", { id: eid, group_id: gid, user_id: uid, username: (state.currentProfile && state.currentProfile.username) || "user", role: "MEMBER" }, "id").catch(() => {});
        break;
      }
      case "open-create-community":
        if (!requireAuth("create communities")) break;
        state.activeModal = { type: "create-community" };
        render();
        break;
      case "mark-notifs-read":
        if (!state.session) break;
        state.notifications.forEach((n) => { n.is_unread = false; });
        render();
        sb.updateRows("notifications", `user_id=eq.${encodeURIComponent(state.session.userId)}`, { is_unread: false }).catch(() => {});
        break;
      case "open-new-dm":
        if (!requireAuth("message creators")) break;
        state.activeModal = { type: "new-dm" };
        render();
        break;
      case "open-thread": {
        const tid = target.getAttribute("data-id");
        state.activeModal = { type: "thread", threadId: tid };
        state.activeChatMessages = [];
        render();
        const rows = await sb.fetchArray(`chat_messages?select=*&thread_id=eq.${encodeURIComponent(tid)}&order=created_at.asc&limit=100`);
        state.activeChatMessages = rows;
        render();
        const box = document.getElementById("chat-messages-scroll");
        if (box) box.scrollTop = box.scrollHeight;
        break;
      }
      case "start-dm-with": {
        if (!requireAuth("message creators")) break;
        const targetUid = target.getAttribute("data-uid");
        const uid = state.session.userId;
        let existing = state.threads.find((t) => Array.isArray(t.participant_uids) && t.participant_uids.includes(targetUid) && t.participant_uids.includes(uid));
        if (!existing) {
          const me = state.currentProfile || {};
          const other = findProfile(targetUid, null) || { user_id: targetUid, username: "creator", display_name: "Creator" };
          const tid = [uid, targetUid].sort().join("_");
          existing = {
            id: tid,
            participant_uids: [uid, targetUid],
            user_a_id: uid,
            user_a_username: me.username || "momi.user",
            user_a_display_name: me.display_name || me.username || "Momi User",
            user_b_id: targetUid,
            user_b_username: other.username || "creator",
            user_b_display_name: other.display_name || other.username || "Creator",
            last_message: ""
          };
          await sb.upsertRow("threads", existing, "id");
          state.threads = [existing, ...state.threads];
        }
        state.tab = "messages";
        state.activeModal = { type: "thread", threadId: existing.id };
        state.activeChatMessages = await sb.fetchArray(`chat_messages?select=*&thread_id=eq.${encodeURIComponent(existing.id)}&order=created_at.asc&limit=100`);
        render();
        break;
      }
      case "open-live": {
        const streamId = target.getAttribute("data-id");
        const stream = state.liveStreams.find((s) => s.id === streamId);
        if (!stream) break;
        const [frames, comments] = await Promise.all([
          sb.fetchArray(`live_frames?select=*&stream_id=eq.${encodeURIComponent(streamId)}&limit=1`),
          sb.fetchArray(`live_comments?select=*&stream_id=eq.${encodeURIComponent(streamId)}&order=created_at.asc&limit=60`)
        ]);
        state.activeLiveRoom = { stream, frame: frames[0] || null, comments };
        state.activeModal = { type: "live-viewer" };
        render();
        break;
      }
      case "close-modal":
        state.activeModal = null;
        render();
        break;
      case "close-modal-backdrop":
        if (ev.target === target) {
          state.activeModal = null;
          render();
        }
        break;
    }
  });

  // ---------- Boot ----------
  async function boot() {
    applyTheme();
    const cached = sb.loadCachedFeedSnapshot();
    if (cached) applyBundle(cached);

    const oauthSession = await sb.completeAuthFromOAuthHash();
    if (oauthSession) {
      state.session = oauthSession;
      state.guestMode = false;
    }

    if (window.location.search.includes("post=") || window.location.search.includes("user=")) {
      if (!state.session) state.guestMode = true;
    }

    await refreshAll(true);

    let realtimeTimer = null;
    sb.connectRealtime(() => {
      if (document.hidden) return;
      clearTimeout(realtimeTimer);
      realtimeTimer = setTimeout(() => refreshAll(true), 1200);
    });
  }

  boot();
})();
