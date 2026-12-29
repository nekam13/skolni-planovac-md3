(function () {
  const REPO = "nekam13/skolni-planovac-md3";
  const RELEASES = `https://github.com/${REPO}/releases`;
  const LATEST = `${RELEASES}/latest`;
  const THEME_KEY = "skolnicek-theme";
  const FALLBACK_RELEASE = {
    version: "1.1.0",
    published: "2026-12-22",
    apk: LATEST,
    ipa: LATEST,
    notes: LATEST,
    html: LATEST,
    apkSize: 3554161,
  };

  function $(selector, root = document) {
    return root.querySelector(selector);
  }

  function $$(selector, root = document) {
    return Array.from(root.querySelectorAll(selector));
  }

  function isDesktopDemo() {
    return window.matchMedia("(min-width: 900px)").matches;
  }

  function setDeviceClass() {
    document.documentElement.dataset.device = isDesktopDemo() ? "desktop" : "mobile";
  }

  function initTheme() {
    let stored = null;
    try {
      stored = localStorage.getItem(THEME_KEY);
    } catch (_) {
      /* Storage can be blocked; follow the system preference instead. */
    }
    const systemDark = window.matchMedia("(prefers-color-scheme: dark)").matches;
    const dark = stored === "dark" || (stored !== "light" && systemDark);
    document.documentElement.dataset.theme = dark ? "dark" : "light";
    updateThemeButtons(dark);
  }

  function updateThemeButtons(dark) {
    $$("[data-theme-toggle]").forEach((button) => {
      button.setAttribute("aria-pressed", String(dark));
      button.setAttribute("title", SK.t("common.theme"));
      const use = button.querySelector("use");
      if (use) use.setAttribute("href", dark ? "assets/icons.svg#i-sun" : "assets/icons.svg#i-moon");
    });
  }

  function toggleTheme() {
    const dark = document.documentElement.dataset.theme !== "dark";
    document.documentElement.dataset.theme = dark ? "dark" : "light";
    try {
      localStorage.setItem(THEME_KEY, dark ? "dark" : "light");
    } catch (_) {
      /* The theme still applies for this visit. */
    }
    updateThemeButtons(dark);
  }

  function initLanguage() {
    SK.applyTranslations(document, SK.getLang());
    $$("[data-lang-toggle]").forEach((button) => {
      button.addEventListener("click", () => {
        SK.setLang(SK.getLang() === "cs" ? "en" : "cs");
      });
    });
  }

  function initMenu() {
    const toggle = $("#menu-toggle");
    const nav = $("#site-nav");
    if (!toggle || !nav) return;
    const close = () => {
      toggle.setAttribute("aria-expanded", "false");
      nav.removeAttribute("data-open");
      document.body.classList.remove("no-scroll");
    };
    toggle.addEventListener("click", () => {
      const open = toggle.getAttribute("aria-expanded") !== "true";
      toggle.setAttribute("aria-expanded", String(open));
      if (open) nav.setAttribute("data-open", "");
      else nav.removeAttribute("data-open");
      document.body.classList.toggle("no-scroll", open);
    });
    $$("a", nav).forEach((link) => link.addEventListener("click", close));
    document.addEventListener("keydown", (event) => {
      if (event.key === "Escape") close();
    });
    document.addEventListener("click", (event) => {
      if (toggle.getAttribute("aria-expanded") !== "true") return;
      if (nav.contains(event.target) || toggle.contains(event.target)) return;
      close();
    });
    window.addEventListener("resize", () => {
      if (window.innerWidth >= 860) close();
    });
  }

  function initHeader() {
    const header = $(".site-header");
    if (!header) return;
    const update = () => header.classList.toggle("is-scrolled", window.scrollY > 8);
    update();
    window.addEventListener("scroll", update, { passive: true });
  }

  function initReveal() {
    const items = $$(".reveal");
    if (!items.length) return;
    if (!("IntersectionObserver" in window)) {
      items.forEach((item) => item.classList.add("is-visible"));
      return;
    }
    const observer = new IntersectionObserver(
      (entries) => {
        entries.forEach((entry) => {
          if (entry.isIntersecting) {
            entry.target.classList.add("is-visible");
            observer.unobserve(entry.target);
          }
        });
      },
      { rootMargin: "0px 0px -8% 0px", threshold: 0.08 },
    );
    items.forEach((item) => observer.observe(item));
  }

  function initScrollSpy() {
    const links = $$("[data-nav-link]");
    if (!links.length || !("IntersectionObserver" in window)) return;
    const sections = links
      .map((link) => document.querySelector(link.getAttribute("href")))
      .filter(Boolean);
    const observer = new IntersectionObserver(
      (entries) => {
        entries.forEach((entry) => {
          if (!entry.isIntersecting) return;
          links.forEach((link) => {
            const active = link.getAttribute("href") === `#${entry.target.id}`;
            if (active) link.setAttribute("aria-current", "true");
            else link.removeAttribute("aria-current");
          });
        });
      },
      { rootMargin: "-42% 0px -52% 0px", threshold: 0 },
    );
    sections.forEach((section) => observer.observe(section));
  }

  function initGallery() {
    const dialog = $("#lightbox");
    if (!dialog) return;
    const image = $("#lightbox-image");
    const caption = $("#lightbox-caption");
    const counter = $("#lightbox-counter");
    const items = $$("[data-gallery-item]");
    let index = 0;
    let lastFocus = null;

    function render() {
      const item = items[index];
      if (!item) return;
      image.src = item.dataset.src;
      const key = item.dataset.caption;
      image.alt = key ? SK.t(key) : item.dataset.alt || "";
      caption.textContent = key ? SK.t(key) : "";
      counter.textContent = SK.t("gallery.counter", { current: index + 1, total: items.length });
    }

    function open(item) {
      index = items.indexOf(item);
      lastFocus = document.activeElement;
      render();
      if (typeof dialog.showModal === "function") dialog.showModal();
      else dialog.setAttribute("open", "");
      document.body.classList.add("no-scroll");
      $("#lightbox-close")?.focus();
    }

    function close() {
      if (typeof dialog.close === "function") dialog.close();
      else dialog.removeAttribute("open");
      document.body.classList.remove("no-scroll");
      if (lastFocus) lastFocus.focus();
    }

    function step(delta) {
      index = (index + delta + items.length) % items.length;
      render();
    }

    items.forEach((item) => {
      item.addEventListener("click", () => open(item));
    });
    $("#lightbox-close")?.addEventListener("click", close);
    $("#lightbox-prev")?.addEventListener("click", () => step(-1));
    $("#lightbox-next")?.addEventListener("click", () => step(1));
    dialog.addEventListener("click", (event) => {
      if (event.target === dialog) close();
    });
    dialog.addEventListener("close", () => document.body.classList.remove("no-scroll"));
    document.addEventListener("keydown", (event) => {
      if (!dialog.open) return;
      if (event.key === "ArrowLeft") step(-1);
      if (event.key === "ArrowRight") step(1);
    });
    document.addEventListener("sk:langchange", render);
  }

  function formatSize(bytes) {
    if (!bytes) return "—";
    return `${new Intl.NumberFormat(SK.getLang() === "cs" ? "cs-CZ" : "en-GB", {
      maximumFractionDigits: 1,
      minimumFractionDigits: 1,
    }).format(bytes / 1024 / 1024)} MB`;
  }

  function formatDate(value) {
    if (!value) return "—";
    const date = new Date(value);
    if (Number.isNaN(date.getTime())) return value;
    return new Intl.DateTimeFormat(SK.getLang() === "cs" ? "cs-CZ" : "en-GB", {
      day: "numeric",
      month: "long",
      year: "numeric",
    }).format(date);
  }

  function applyRelease(release) {
    const version = (release.version || "").replace(/^v/, "");
    $$("[data-release-version]").forEach((node) => {
      node.textContent = version ? `v${version}` : "—";
    });
    $$("[data-release-date]").forEach((node) => {
      node.textContent = formatDate(release.published);
    });
    $$("[data-release-size]").forEach((node) => {
      node.textContent = formatSize(release.apkSize);
    });
    $$("[data-apk-link]").forEach((link) => {
      link.href = release.apk || LATEST;
    });
    $$("[data-ipa-link]").forEach((link) => {
      link.href = release.ipa || LATEST;
    });
    $$("[data-release-notes]").forEach((link) => {
      link.href = release.notes || LATEST;
    });
    $$("[data-release-url]").forEach((link) => {
      link.href = release.html || LATEST;
    });
    const json = $("#software-jsonld");
    if (json) {
      try {
        const data = JSON.parse(json.textContent);
        data.softwareVersion = version;
        data.downloadUrl = release.apk || LATEST;
        data.datePublished = release.published;
        json.textContent = JSON.stringify(data);
      } catch (_) {
        /* Structured data is progressive enhancement. */
      }
    }
  }

  async function loadRelease() {
    applyRelease(FALLBACK_RELEASE);
    try {
      const response = await fetch(`https://api.github.com/repos/${REPO}/releases/latest`, {
        headers: { Accept: "application/vnd.github+json" },
      });
      if (!response.ok) throw new Error(`GitHub ${response.status}`);
      const data = await response.json();
      const assets = Array.isArray(data.assets) ? data.assets : [];
      const apk = assets.find((asset) => /skolnicek.*\.apk$/i.test(asset.name));
      const ipa = assets.find((asset) => /skolnicek.*\.ipa$/i.test(asset.name));
      applyRelease({
        version: data.tag_name || data.name,
        published: data.published_at,
        apk: apk?.browser_download_url || LATEST,
        ipa: ipa?.browser_download_url || LATEST,
        notes: data.html_url || LATEST,
        html: data.html_url || LATEST,
        apkSize: apk?.size || FALLBACK_RELEASE.apkSize,
      });
    } catch (_) {
      /* Offline or rate-limited: the latest release page is still a valid link. */
      applyRelease(FALLBACK_RELEASE);
    }
  }

  function initCopy() {
    $$("[data-copy-link]").forEach((button) => {
      button.addEventListener("click", async () => {
        const url = button.dataset.copyLink || location.href;
        try {
          await navigator.clipboard.writeText(url);
        } catch (_) {
          const input = document.createElement("input");
          input.value = url;
          document.body.append(input);
          input.select();
          document.execCommand("copy");
          input.remove();
        }
        const label = button.querySelector("[data-copy-label]");
        const original = label ? label.textContent : button.textContent;
        if (label) label.textContent = SK.t("download.copied");
        else button.textContent = SK.t("download.copied");
        setTimeout(() => {
          if (label) label.textContent = original;
          else button.textContent = original;
        }, 1800);
      });
    });
  }

  function initDemoLinks() {
    $$("[data-demo-link]").forEach((link) => {
      if (isDesktopDemo()) link.href = "app.html?v=22&from=site";
      else link.href = "demo.html";
    });
  }

  function initYear() {
    $$("[data-year]").forEach((node) => {
      node.textContent = new Date().getFullYear();
    });
  }

  function registerServiceWorker() {
    if (!("serviceWorker" in navigator)) return;
    window.addEventListener("load", () => {
      navigator.serviceWorker.register("sw.js").catch(() => {});
    });
  }

  function init() {
    setDeviceClass();
    initTheme();
    initLanguage();
    initMenu();
    initHeader();
    initReveal();
    initScrollSpy();
    initGallery();
    initCopy();
    initDemoLinks();
    initYear();
    loadRelease();
    registerServiceWorker();
    $$("[data-theme-toggle]").forEach((button) => button.addEventListener("click", toggleTheme));
    window.addEventListener("resize", () => {
      setDeviceClass();
      initDemoLinks();
    }, { passive: true });
    document.addEventListener("sk:langchange", () => {
      applyRelease(FALLBACK_RELEASE);
      loadRelease();
    });
    window.addEventListener("storage", (event) => {
      if (event.key === "skolnicek-theme") initTheme();
    });
  }

  if (document.readyState === "loading") document.addEventListener("DOMContentLoaded", init);
  else init();
})();
