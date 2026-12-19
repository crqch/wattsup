// Compact live counter, hosted at https://wattsup.crqch.dev.
// Keep this origin here (no trailing slash) to fetch /api/v1/global and stream /api/v1/stream
// over Server-Sent Events. Set API_BASE to "" to hide the live values and show the offline state.
const API_BASE = "https://wattsup.crqch.dev";

(function () {
  "use strict";

  const root = document.documentElement;
  const reducedMotionQuery = window.matchMedia("(prefers-reduced-motion: reduce)");
  const darkModeQuery = window.matchMedia("(prefers-color-scheme: dark)");
  let reduceMotion = reducedMotionQuery.matches;

  // First paint waits for the bundled fonts, so headlines never reflow after showing.
  if (root.classList.contains("fonts-loading")) {
    const revealPage = function () {
      root.classList.remove("fonts-loading");
    };
    if (document.fonts && document.fonts.load) {
      Promise.all([
        document.fonts.load('400 16px "Plus Jakarta Sans"'),
        document.fonts.load('500 16px "Plus Jakarta Sans"'),
        document.fonts.load('600 16px "Plus Jakarta Sans"'),
        document.fonts.load('700 16px "Plus Jakarta Sans"'),
        document.fonts.load('800 16px "Plus Jakarta Sans"'),
        document.fonts.load('500 12px "JetBrains Mono"'),
        document.fonts.load('700 12px "JetBrains Mono"')
      ]).then(revealPage, revealPage);
    } else {
      revealPage();
    }
  }

  /* ----------------------------------------------------------------------
     Theme: saved choice first, then system preference, light by default.
     ---------------------------------------------------------------------- */

  const THEME_KEY = "wattsup-site-theme";
  const themeToggle = document.getElementById("theme-toggle");
  const themeColorMeta = document.getElementById("theme-color");

  function readSavedTheme() {
    try {
      const saved = localStorage.getItem(THEME_KEY);
      return saved === "light" || saved === "dark" ? saved : null;
    } catch (error) {
      return null;
    }
  }

  function saveTheme(theme) {
    try {
      localStorage.setItem(THEME_KEY, theme);
    } catch (error) {
      // Storage can be unavailable on file:// in some browsers; the toggle still works for this visit.
    }
  }

  function applyTheme(theme, persist) {
    root.dataset.theme = theme;
    root.style.colorScheme = theme;
    if (themeColorMeta) {
      themeColorMeta.setAttribute("content", theme === "dark" ? "#131611" : "#F4F3EE");
    }
    if (themeToggle) {
      const isDark = theme === "dark";
      themeToggle.setAttribute("aria-checked", String(isDark));
      themeToggle.setAttribute("title", isDark ? "switch to light theme" : "switch to dark theme");
    }
    if (persist) saveTheme(theme);
  }

  applyTheme(root.dataset.theme === "dark" ? "dark" : "light", false);

  if (themeToggle) {
    themeToggle.addEventListener("click", function () {
      const next = root.dataset.theme === "dark" ? "light" : "dark";
      applyTheme(next, true);
    });
  }

  function handleSystemThemeChange(event) {
    if (!readSavedTheme()) applyTheme(event.matches ? "dark" : "light", false);
  }

  if (darkModeQuery.addEventListener) {
    darkModeQuery.addEventListener("change", handleSystemThemeChange);
  } else if (darkModeQuery.addListener) {
    darkModeQuery.addListener(handleSystemThemeChange);
  }

  window.addEventListener("storage", function (event) {
    if (event.key !== THEME_KEY) return;
    if (event.newValue === "light" || event.newValue === "dark") {
      applyTheme(event.newValue, false);
    } else {
      applyTheme(darkModeQuery.matches ? "dark" : "light", false);
    }
  });

  if (reducedMotionQuery.addEventListener) {
    reducedMotionQuery.addEventListener("change", function (event) {
      reduceMotion = event.matches;
    });
  }

  /* ----------------------------------------------------------------------
     Header: scrolled surface and mobile menu.
     ---------------------------------------------------------------------- */

  const header = document.getElementById("site-header");
  const scrollSentinel = document.querySelector(".scroll-sentinel");

  if (header && scrollSentinel && "IntersectionObserver" in window) {
    const sentinelObserver = new IntersectionObserver(
      function (entries) {
        header.classList.toggle("is-scrolled", !entries[0].isIntersecting);
      },
      { threshold: 0 }
    );
    sentinelObserver.observe(scrollSentinel);
  } else if (header) {
    const onScrollHeader = function () {
      header.classList.toggle("is-scrolled", window.scrollY > 12);
    };
    window.addEventListener("scroll", onScrollHeader, { passive: true });
    onScrollHeader();
  }

  const menuToggle = document.getElementById("menu-toggle");
  const mobileNav = document.getElementById("mobile-nav");

  function setMenu(open, returnFocus) {
    if (!menuToggle || !mobileNav) return;
    menuToggle.setAttribute("aria-expanded", String(open));
    menuToggle.setAttribute("aria-label", open ? "close menu" : "open menu");
    if (header) header.classList.toggle("is-menu-open", open);
    if (open) {
      mobileNav.hidden = false;
      const firstLink = mobileNav.querySelector("a");
      if (firstLink) firstLink.focus({ preventScroll: true });
    } else {
      mobileNav.hidden = true;
      if (returnFocus) menuToggle.focus({ preventScroll: true });
    }
  }

  if (menuToggle && mobileNav) {
    menuToggle.addEventListener("click", function () {
      setMenu(menuToggle.getAttribute("aria-expanded") !== "true", false);
    });

    mobileNav.addEventListener("click", function (event) {
      if (event.target.closest("a")) setMenu(false, false);
    });

    document.addEventListener("keydown", function (event) {
      if (event.key === "Escape" && menuToggle.getAttribute("aria-expanded") === "true") {
        setMenu(false, true);
      }
    });

    document.addEventListener("pointerdown", function (event) {
      if (menuToggle.getAttribute("aria-expanded") !== "true") return;
      if (header && !header.contains(event.target)) setMenu(false, false);
    });

    window.addEventListener("resize", function () {
      if (window.innerWidth > 1020 && menuToggle.getAttribute("aria-expanded") === "true") {
        setMenu(false, false);
      }
    });
  }

  /* ----------------------------------------------------------------------
     Reveal on scroll. Content is never hidden when JS is unavailable.
     ---------------------------------------------------------------------- */

  const revealEls = Array.prototype.slice.call(document.querySelectorAll("[data-reveal]"));

  if (!("IntersectionObserver" in window) || reducedMotionQuery.matches) {
    revealEls.forEach(function (el) { el.classList.add("is-visible"); });
  } else {
    const revealObserver = new IntersectionObserver(
      function (entries, observer) {
        entries.forEach(function (entry) {
          if (!entry.isIntersecting) return;
          entry.target.classList.add("is-visible");
          observer.unobserve(entry.target);
        });
      },
      { threshold: 0.08, rootMargin: "0px 0px -6% 0px" }
    );
    revealEls.forEach(function (el) { revealObserver.observe(el); });

    // Safety net: nothing should stay invisible if an observer callback is missed.
    window.setTimeout(function () {
      revealEls.forEach(function (el) { el.classList.add("is-visible"); });
    }, 3200);
  }

  /* ----------------------------------------------------------------------
     Technical details accordion: smooth, interruptible height + fade.
     ---------------------------------------------------------------------- */

  const techDetails = document.querySelector(".tech-details");

  if (techDetails) {
    const techSummary = techDetails.querySelector("summary");
    const techPanel = techDetails.querySelector(".tech-details-panel");
    let techOpenIntent = techDetails.open;
    let techAnimation = null;

    function clearTechAnimation() {
      if (techAnimation) {
        techAnimation.onfinish = null;
        techAnimation.cancel();
        techAnimation = null;
      }
      techPanel.style.height = "";
      techPanel.style.opacity = "";
    }

    function animateTechDetails(open) {
      const wasVisible = !techDetails.classList.contains("is-closing") || techDetails.getBoundingClientRect().height > 0;
      const startHeight = techDetails.open && wasVisible ? techPanel.getBoundingClientRect().height : 0;
      const computedOpacity = parseFloat(window.getComputedStyle(techPanel).opacity);
      const startOpacity = Number.isFinite(computedOpacity) && startHeight > 0
        ? computedOpacity
        : (open ? 0 : 1);
      if (techAnimation) {
        techAnimation.onfinish = null;
        techAnimation.cancel();
        techAnimation = null;
      }
      techDetails.open = true;
      techPanel.style.height = "";
      techPanel.style.opacity = "";
      const endHeight = open ? techPanel.scrollHeight : 0;
      const fromOpacity = startHeight > 0 ? startOpacity : (open ? 0 : 1);
      techDetails.classList.toggle("is-open", open);
      techDetails.classList.toggle("is-closing", !open);

      if (reduceMotion) {
        clearTechAnimation();
        techDetails.open = open;
        techDetails.classList.remove("is-closing");
        return;
      }

      techPanel.style.height = startHeight + "px";
      techPanel.style.opacity = String(fromOpacity);
      void techPanel.offsetHeight;
      techAnimation = techPanel.animate(
        [
          { height: startHeight + "px", opacity: fromOpacity },
          { height: endHeight + "px", opacity: open ? 1 : 0 }
        ],
        {
          duration: open ? 340 : 260,
          easing: "cubic-bezier(0.16, 1, 0.3, 1)",
          fill: "forwards"
        }
      );
      techAnimation.onfinish = function () {
        techAnimation = null;
        clearTechAnimation();
        techDetails.open = open;
        techDetails.classList.remove("is-closing");
      };
    }

    techSummary.addEventListener("click", function (event) {
      event.preventDefault();
      const next = !techOpenIntent;
      techOpenIntent = next;
      animateTechDetails(next);
    });
  }

  /* ----------------------------------------------------------------------
     Compact live counter.
     Real hosted totals only. Placeholders show while connecting; an honest
     offline state replaces them when the API cannot be reached. No invented
     numbers are ever displayed.
     ---------------------------------------------------------------------- */

  const proofEl = document.getElementById("live-proof");

  if (!proofEl) return;

  const numberFormatter = new Intl.NumberFormat("en-US");
  const totalEl = proofEl.querySelector("[data-live-total]");
  const todayEl = proofEl.querySelector("[data-live-today]");
  const statusEl = proofEl.querySelector("[data-live-status]");
  const metaEl = proofEl.querySelector("[data-live-meta]");
  const announceEl = proofEl.querySelector("[data-live-announce]");

  let apiBase = "";
  let current = null;
  let currentStatus = "connecting…";
  let currentMeta = "checking the live counter";
  let realSnapshot = null;
  let liveSource = null;
  let fetchState = "idle";
  let streamState = "idle";
  let liveAnnounced = false;
  let relativeTimer = null;
  let fetchRetryTimer = null;
  let connectTimer = null;

  function formatCount(value) {
    return numberFormatter.format(value);
  }

  function animateNumber(el, to, duration, fromOverride) {
    if (!el) return;
    const token = (el._wattsToken || 0) + 1;
    el._wattsToken = token;
    if (el._wattsRaf) {
      window.cancelAnimationFrame(el._wattsRaf);
      el._wattsRaf = 0;
    }

    const from = typeof fromOverride === "number"
      ? fromOverride
      : Number(el.dataset.current === undefined ? to : el.dataset.current);

    if (reduceMotion || duration <= 0 || from === to) {
      el.textContent = formatCount(to);
      el.dataset.current = String(to);
      return;
    }

    const start = performance.now();
    el.dataset.current = String(from);
    el.textContent = formatCount(from);

    function finish() {
      if (el._wattsToken !== token) return;
      el._wattsToken = token + 1;
      if (el._wattsRaf) {
        window.cancelAnimationFrame(el._wattsRaf);
        el._wattsRaf = 0;
      }
      window.clearTimeout(fallbackTimer);
      el.dataset.current = String(to);
      el.textContent = formatCount(to);
    }

    function frame(now) {
      if (el._wattsToken !== token) return;
      const progress = Math.max(0, Math.min(1, (now - start) / duration));
      const eased = 1 - Math.pow(1 - progress, 4);
      const value = Math.round(from + (to - from) * eased);
      el.dataset.current = String(value);
      el.textContent = formatCount(value);
      if (progress < 1) {
        el._wattsRaf = window.requestAnimationFrame(frame);
      } else {
        finish();
      }
    }

    // Safety net for throttled or paused frames (background tabs).
    const fallbackTimer = window.setTimeout(finish, duration + 260);
    el._wattsRaf = window.requestAnimationFrame(frame);
  }

  function updateAriaLabel() {
    if (!totalEl) return;
    if (current) {
      totalEl.setAttribute(
        "aria-label",
        formatCount(current.total) + " global push-ups, " + currentStatus + ", today " + formatCount(current.today)
      );
    } else {
      totalEl.setAttribute(
        "aria-label",
        currentStatus === "connecting…" ? "Global push-up counter connecting" : "Global push-up counter unavailable"
      );
    }
  }

  function setStrip(state, status, meta, options) {
    const opts = options || {};
    const changed = proofEl.dataset.state !== state || currentStatus !== status;
    proofEl.dataset.state = state;
    currentStatus = status;
    currentMeta = meta;
    proofEl.setAttribute("aria-busy", state === "connecting" ? "true" : "false");
    if (statusEl) statusEl.textContent = status;
    if (metaEl) metaEl.textContent = meta;
    updateAriaLabel();
    if (opts.announce && changed && announceEl) {
      announceEl.textContent = "";
      window.setTimeout(function () {
        announceEl.textContent = opts.announce;
      }, 40);
    }
  }

  function readSnapshot(value) {
    if (!value || typeof value !== "object") return null;
    const total = Number(value.total);
    const today = Number(value.today);
    const workoutsToday = Number(value.workoutsToday);
    if (![total, today, workoutsToday].every(function (n) { return Number.isSafeInteger(n) && n >= 0; })) {
      return null;
    }
    const updatedAt = Number(value.updatedAt);
    return {
      total: total,
      today: today,
      workoutsToday: workoutsToday,
      updatedAt: Number.isFinite(updatedAt) && updatedAt > 0 ? updatedAt : Date.now()
    };
  }

  function formatUpdated(updatedAt) {
    if (!Number.isFinite(updatedAt)) return "updated time unknown";
    const diff = Math.max(0, Date.now() - updatedAt);
    if (diff < 45000) return "updated just now";
    if (diff < 3600000) return "updated " + Math.floor(diff / 60000) + "m ago";
    if (diff < 86400000) return "updated " + Math.floor(diff / 3600000) + "h ago";
    try {
      return "updated " + new Date(updatedAt).toLocaleDateString("en-US", { month: "short", day: "numeric" });
    } catch (error) {
      return "updated earlier";
    }
  }

  function refreshRelativeMeta() {
    if (!current) return;
    let next = null;
    if (currentStatus === "live" || currentStatus === "snapshot") {
      next = formatUpdated(current.updatedAt);
    } else if (currentStatus === "reconnecting…") {
      next = "last snapshot / " + formatUpdated(current.updatedAt);
    }
    if (next && next !== currentMeta) {
      currentMeta = next;
      if (metaEl) metaEl.textContent = next;
      updateAriaLabel();
    }
  }

  function applyRealSnapshot(snapshot, origin) {
    if (realSnapshot && snapshot.updatedAt < realSnapshot.updatedAt) return;
    const first = realSnapshot === null;
    const changed = !current || snapshot.total !== current.total || snapshot.today !== current.today;
    realSnapshot = snapshot;
    if (origin === "fetch") fetchState = "ok";
    if (origin === "stream") streamState = "live";
    if (connectTimer) {
      window.clearTimeout(connectTimer);
      connectTimer = null;
    }
    current = {
      total: snapshot.total,
      today: snapshot.today,
      updatedAt: snapshot.updatedAt
    };
    if (first) {
      animateNumber(totalEl, snapshot.total, 800, 0);
      animateNumber(todayEl, snapshot.today, 800, 0);
    } else if (changed) {
      animateNumber(totalEl, snapshot.total, 500);
      animateNumber(todayEl, snapshot.today, 500);
    }
    if (!relativeTimer) {
      relativeTimer = window.setInterval(refreshRelativeMeta, 30000);
    }

    const previousState = proofEl.dataset.state;
    if (origin === "stream" || streamState === "live") {
      let announcement = "";
      if (!liveAnnounced) {
        liveAnnounced = true;
        announcement = "Live global push-ups: " + formatCount(snapshot.total) + ", today " + formatCount(snapshot.today) + ".";
      } else if (previousState === "reconnecting") {
        announcement = "Live counter back online. " + formatCount(snapshot.total) + " global push-ups today " + formatCount(snapshot.today) + ".";
      }
      setStrip("live", "live", formatUpdated(snapshot.updatedAt), { announce: announcement });
    } else if (fetchState === "ok") {
      setStrip("snapshot", "snapshot", formatUpdated(snapshot.updatedAt), {
        announce: first ? "Live counter snapshot loaded. " + formatCount(snapshot.total) + " global push-ups, today " + formatCount(snapshot.today) + "." : ""
      });
    }
    if (fetchRetryTimer) {
      window.clearInterval(fetchRetryTimer);
      fetchRetryTimer = null;
    }
  }

  function showUnavailable(announcement) {
    if (connectTimer) {
      window.clearTimeout(connectTimer);
      connectTimer = null;
    }
    setStrip("unavailable", "offline", "live counter unavailable", {
      announce: announcement || "Live counter unavailable right now."
    });
  }

  function showReconnecting() {
    if (realSnapshot) {
      setStrip(
        "reconnecting",
        "reconnecting…",
        "last snapshot / " + formatUpdated(realSnapshot.updatedAt),
        { announce: "Live counter interrupted. Keeping the last real count and reconnecting." }
      );
    } else if (fetchState === "pending") {
      setStrip("connecting", "connecting…", "checking the live counter");
    } else {
      showUnavailable();
    }
  }

  function requestSnapshot() {
    if (fetchState === "pending" || fetchState === "ok") return;
    fetchState = "pending";
    const controller = new AbortController();
    const timeout = window.setTimeout(function () { controller.abort(); }, 7000);

    fetch(apiBase + "/api/v1/global", {
      method: "GET",
      headers: { Accept: "application/json" },
      cache: "no-store",
      signal: controller.signal
    })
      .then(function (response) {
        if (!response.ok) throw new Error("HTTP " + response.status);
        return response.json();
      })
      .then(function (payload) {
        window.clearTimeout(timeout);
        const snapshot = readSnapshot(payload);
        if (!snapshot) throw new Error("Malformed snapshot");
        applyRealSnapshot(snapshot, "fetch");
      })
      .catch(function () {
        window.clearTimeout(timeout);
        fetchState = "failed";
        if (realSnapshot || streamState === "live") return;
        if (streamState === "error") {
          showReconnecting();
        } else {
          setStrip("connecting", "connecting…", "checking the live counter");
        }
      });
  }

  function startStream() {
    if (!("EventSource" in window)) {
      streamState = "error";
      if (fetchState === "failed" || fetchState === "ok") showReconnecting();
      return;
    }
    streamState = "connecting";
    try {
      liveSource = new EventSource(apiBase + "/api/v1/stream");
    } catch (error) {
      streamState = "error";
      if (fetchState === "failed" || fetchState === "ok") showReconnecting();
      return;
    }

    liveSource.addEventListener("snapshot", function (event) {
      let payload;
      try {
        payload = JSON.parse(event.data);
      } catch (error) {
        return;
      }
      const snapshot = readSnapshot(payload);
      if (snapshot) applyRealSnapshot(snapshot, "stream");
    });

    liveSource.onerror = function () {
      streamState = "error";
      showReconnecting();
    };
  }

  window.addEventListener("pagehide", function () {
    if (liveSource) liveSource.close();
    if (relativeTimer) window.clearInterval(relativeTimer);
    if (fetchRetryTimer) window.clearInterval(fetchRetryTimer);
    if (connectTimer) window.clearTimeout(connectTimer);
  });

  // No API base configured: show the quiet offline state without inventing numbers.
  if (!API_BASE || typeof API_BASE !== "string" || !API_BASE.trim()) {
    fetchState = "idle";
    setStrip("unavailable", "offline", "counter not configured");
    return;
  }

  const trimmedBase = API_BASE.trim().replace(/\/+$/, "");
  let parsedBase = null;
  try {
    parsedBase = new URL(trimmedBase);
  } catch (error) {
    parsedBase = null;
  }

  if (!parsedBase || (parsedBase.protocol !== "http:" && parsedBase.protocol !== "https:")) {
    fetchState = "failed";
    streamState = "error";
    showUnavailable("Live counter unavailable. Check the API_BASE setting.");
    return;
  }

  apiBase = trimmedBase;
  fetchState = "idle";
  streamState = "idle";
  setStrip("connecting", "connecting…", "checking the live counter");
  startStream();
  requestSnapshot();

  connectTimer = window.setTimeout(function () {
    if (realSnapshot || streamState === "live" || fetchState === "ok") return;
    if (proofEl.dataset.state === "connecting") showUnavailable();
  }, 9000);

  // If the first fetch failed while the stream keeps retrying, try the snapshot again every 15s.
  fetchRetryTimer = window.setInterval(function () {
    if (!realSnapshot && fetchState === "failed") requestSnapshot();
  }, 15000);
})();
