(function () {
  function pad2(n) {
    n = String(n);
    return n.length < 2 ? "0" + n : n;
  }

  function addDays(days) {
    var d = new Date();
    d.setHours(0, 0, 0, 0);
    d.setDate(d.getDate() + days);
    return d;
  }

  function fmt(d) {
    return pad2(d.getDate()) + "." + pad2(d.getMonth() + 1) + "." + d.getFullYear();
  }

  function fill(id, days) {
    var el = document.getElementById(id);
    if (!el || !el.classList || !el.classList.contains("is-empty")) return;
    var t = (el.textContent || "").replace(/\s+/g, " ").trim();
    if (t && !/выберите|дд-мм|дд\.мм/i.test(t)) return;
    el.textContent = fmt(addDays(days));
  }

  fill("drivebit-hero-start-display", 1);
  fill("drivebit-hero-end-display", 8);
})();
