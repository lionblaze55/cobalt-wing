// Keeps the download button current between site builds: asks GitHub for the latest release
// and updates the link if a newer one is out. If the request fails, the built link stays.
(function () {
  var buttons = document.querySelectorAll("[data-download]");
  if (!buttons.length) return;
  fetch("https://api.github.com/repos/lionblaze55/cobalt-wing/releases/latest", { headers: { Accept: "application/vnd.github+json" } })
    .then(function (r) { return r.ok ? r.json() : null; })
    .then(function (rel) {
      if (!rel) return;
      var file = (rel.assets || []).filter(function (a) { return a.name.endsWith(".apk"); })[0];
      if (file) buttons.forEach(function (b) {
        b.href = file.browser_download_url;
        b.querySelector("[data-size]").textContent = Math.round(file.size / 1024) + " KB";
      });
      // The status line was drawn when the site was built. Only replace it if a newer release is out.
      var version = rel.tag_name.replace(/^v/, "");
      var date = new Date(rel.published_at).toLocaleDateString("en-US", { month: "long", day: "numeric", year: "numeric" });
      document.querySelectorAll("[data-latest-meta]").forEach(function (m) {
        if (m.dataset.version === version) return;
        m.textContent = "Version " + version + " / " + date + " / Android 8.0 or newer / Free and open source";
        m.classList.add("plain");
      });
    })
    .catch(function () {});
})();

// On a phone the wiki's page list is one row you swipe along: start it at the page you're on.
(function () {
  var cur = document.querySelector(".wiki-nav a[aria-current]");
  if (cur && cur.parentElement.scrollWidth > cur.parentElement.clientWidth) {
    cur.parentElement.scrollLeft = cur.offsetLeft - cur.parentElement.clientWidth / 2 + cur.clientWidth / 2;
  }
})();

// The silent film behind the top of the front page. The page comes first: until everything else has
// loaded there is only its first picture. It plays while it is on screen and the tab is in front, can be
// paused, and does not start by itself, or load, for anyone who asked for less motion or to save data.
(function () {
  var v = document.querySelector(".hero-bg video"), b = document.querySelector(".hero-pause");
  if (!v || !window.IntersectionObserver) return;
  var calm = window.matchMedia("(prefers-reduced-motion: reduce)").matches || (navigator.connection && navigator.connection.saveData);
  var wanted = !calm, seen = true;
  function update() {
    b.textContent = wanted ? "Pause" : "Play";
    b.setAttribute("aria-label", b.textContent + " the background video");
    if (!wanted || !seen || document.hidden) { v.pause(); return; }
    if (!v.src) v.src = window.matchMedia("(max-width: 700px)").matches ? v.dataset.small : v.dataset.wide;
    // a phone saving its battery refuses to start it: then the button does
    v.play().catch(function (e) { if (e.name === "NotAllowedError") { wanted = false; update(); } });
  }
  function start() {
    b.hidden = false;
    b.addEventListener("click", function () { wanted = !wanted; update(); });
    v.addEventListener("playing", function () { v.classList.add("on"); });
    document.addEventListener("visibilitychange", update);
    new IntersectionObserver(function (l) { seen = l[l.length - 1].isIntersecting; update(); }).observe(v);
  }
  if (document.readyState === "complete") start(); else window.addEventListener("load", start);
})();
