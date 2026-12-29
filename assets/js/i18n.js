/* Shared Czech/English translation helpers for the website and the web demo. */
(function () {
  const STORAGE_KEY = "skolnicek-lang";
  const dict = window.SK_LANG || { cs: {}, en: {} };

  function normalizeLang(value) {
    return value === "en" ? "en" : "cs";
  }

  function getLang() {
    try {
      return normalizeLang(localStorage.getItem(STORAGE_KEY) || "cs");
    } catch (_) {
      return "cs";
    }
  }

  function setLang(lang) {
    const value = normalizeLang(lang);
    try {
      localStorage.setItem(STORAGE_KEY, value);
    } catch (_) {
      /* Private mode can block storage; the page still switches for this visit. */
    }
    document.documentElement.lang = value;
    document.documentElement.dataset.lang = value;
    applyTranslations(document, value);
    document.dispatchEvent(new CustomEvent("sk:langchange", { detail: { lang: value } }));
    return value;
  }

  function t(key, vars, lang) {
    const active = normalizeLang(lang || getLang());
    const table = dict[active] || {};
    const fallback = dict.cs || {};
    let value = table[key] ?? fallback[key] ?? key;
    if (vars) {
      value = value.replace(/\{(\w+)\}/g, (_, name) =>
        Object.prototype.hasOwnProperty.call(vars, name) ? String(vars[name]) : `{${name}}`,
      );
    }
    return value;
  }

  function applyTranslations(root, lang) {
    const active = normalizeLang(lang || getLang());
    document.documentElement.lang = active;
    document.documentElement.dataset.lang = active;
    root.querySelectorAll("[data-i18n]").forEach((node) => {
      node.textContent = t(node.dataset.i18n, null, active);
    });
    root.querySelectorAll("[data-i18n-html]").forEach((node) => {
      node.innerHTML = t(node.dataset.i18nHtml, null, active);
    });
    root.querySelectorAll("[data-i18n-aria]").forEach((node) => {
      node.setAttribute("aria-label", t(node.dataset.i18nAria, null, active));
    });
    root.querySelectorAll("[data-i18n-title]").forEach((node) => {
      node.setAttribute("title", t(node.dataset.i18nTitle, null, active));
    });
    root.querySelectorAll("[data-i18n-placeholder]").forEach((node) => {
      node.setAttribute("placeholder", t(node.dataset.i18nPlaceholder, null, active));
    });
    root.querySelectorAll("[data-i18n-alt]").forEach((node) => {
      node.setAttribute("alt", t(node.dataset.i18nAlt, null, active));
    });
    document.documentElement.lang = active;
    document.documentElement.dataset.lang = active;
    document.querySelectorAll("[data-lang-label]").forEach((node) => {
      node.textContent = active === "cs" ? "EN" : "CS";
    });
    const titleKey = document.documentElement.dataset.titleKey;
    if (titleKey) document.title = t(titleKey, null, active);
    const descKey = document.documentElement.dataset.descriptionKey;
    const meta = document.querySelector('meta[name="description"]');
    if (descKey && meta) meta.setAttribute("content", t(descKey, null, active));
  }

  window.addEventListener("storage", (event) => {
    if (event.key !== STORAGE_KEY) return;
    const lang = normalizeLang(event.newValue);
    applyTranslations(document, lang);
    document.dispatchEvent(new CustomEvent("sk:langchange", { detail: { lang } }));
  });

  function pluralCs(count, one, few, many) {
    const n = Math.abs(Number(count) || 0);
    if (n === 1) return one;
    if (n >= 2 && n <= 4) return few;
    return many;
  }

  function pluralEn(count, one, many) {
    return Math.abs(Number(count) || 0) === 1 ? one : many;
  }

  function countLabel(count, lang) {
    const active = normalizeLang(lang || getLang());
    if (active === "cs") return pluralCs(count, "hodina", "hodiny", "hodin");
    return pluralEn(count, "hour", "hours");
  }

  function formatDate(date, lang, style = "long") {
    const active = normalizeLang(lang || getLang());
    const locale = active === "cs" ? "cs-CZ" : "en-GB";
    const options =
      style === "short"
        ? { day: "numeric", month: "numeric" }
        : style === "dayMonth"
          ? { day: "numeric", month: "long" }
          : { weekday: "long", day: "numeric", month: "long" };
    return new Intl.DateTimeFormat(locale, options).format(date);
  }

  function formatNumber(value, digits = 2, lang) {
    const active = normalizeLang(lang || getLang());
    return new Intl.NumberFormat(active === "cs" ? "cs-CZ" : "en-GB", {
      minimumFractionDigits: digits,
      maximumFractionDigits: digits,
    }).format(value);
  }

  window.SK = {
    getLang,
    setLang,
    t,
    applyTranslations,
    pluralCs,
    pluralEn,
    countLabel,
    formatDate,
    formatNumber,
  };
})();
