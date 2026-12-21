(function () {
  "use strict";
  var $ = function (id) { return document.getElementById(id); };
  var form = $("form"), errorBox = $("error"), runButton = $("run");
  var view = { r: null, cells: null, cols: [], pathIndex: {}, inspector: null, scenes: [] };
  var slots = { a: null, b: null };
  var viewerLibrary = null;

  var VIEWER_URL = "https://cdn.jsdelivr.net/npm/3dmol@2.5.5/build/3Dmol-min.js";
  var VIEWER_HASH = "sha384-OsczYbldvrHgslr9fFp/i4GiLSeuw9l+QIlv99ITw8soOwXcoGeflFMLg+CU/X1d";

  var NUCLEOTIDES = { A: "green", C: "blue", G: "amber", T: "red", U: "red" };
  var RESIDUES = {};
  [["blue", "AVLIMFW"], ["green", "STNQ"], ["red", "KRH"], ["purple", "DE"], ["amber", "CGPY"]].forEach(function (group) {
    group[1].split("").forEach(function (letter) { RESIDUES[letter] = group[0]; });
  });

  function el(tag, className, text) {
    var node = document.createElement(tag);
    if (className) node.className = className;
    if (text !== undefined) node.textContent = text;
    return node;
  }

  function mode() { return $("modeProtein").checked ? "protein" : "dna"; }

  function colourOf(ch) {
    var table = view.r && view.r.scoring === "blosum62" ? RESIDUES : NUCLEOTIDES;
    return table[ch] || "none";
  }

  function tile(ch, extra) {
    var kind = ch === "-" ? "gap" : colourOf(ch);
    return el("span", "base b-" + kind + (extra ? " " + extra : ""), ch === "-" ? "–" : ch);
  }

  function cssVar(name) { return getComputedStyle(document.documentElement).getPropertyValue(name).trim(); }

  function metric(value, label) {
    var box = el("div", "metric");
    box.appendChild(el("b", null, value));
    box.appendChild(el("span", "eyebrow", label));
    return box;
  }

  // ---------- Alignment ----------

  function track(label, sequence, start, end) {
    var row = el("div", "track");
    row.appendChild(el("span", "track-label", label));
    if (sequence.length <= 80) {
      var strip = el("div", "strip");
      for (var i = 0; i < sequence.length; i++) {
        strip.appendChild(tile(sequence[i], i >= start && i < end ? "" : "dim"));
      }
      row.appendChild(strip);
    } else {
      var bar = el("div", "bar"), fill = el("i");
      fill.style.left = (100 * start / sequence.length) + "%";
      fill.style.width = (100 * (end - start) / sequence.length) + "%";
      bar.appendChild(fill);
      row.appendChild(bar);
    }
    row.appendChild(el("span", "track-range", (start + 1) + "–" + end + " of " + sequence.length));
    return row;
  }

  function svg(tag, attributes) {
    var node = document.createElementNS("http://www.w3.org/2000/svg", tag);
    Object.keys(attributes).forEach(function (key) { node.setAttribute(key, attributes[key]); });
    return node;
  }

  function ring(percent) {
    var radius = 29, around = 2 * Math.PI * radius;
    var root = svg("svg", { width: 72, height: 72, viewBox: "0 0 72 72", role: "img", "aria-label": percent + "% identity" });
    root.appendChild(svg("circle", { cx: 36, cy: 36, r: radius, "class": "ring-track" }));
    var arc = svg("circle", { cx: 36, cy: 36, r: radius, "class": "ring-arc", transform: "rotate(-90 36 36)" });
    arc.style.strokeDasharray = (around * percent / 100) + " " + around;
    root.appendChild(arc);
    var text = svg("text", { x: 36, y: 41, "text-anchor": "middle", "class": "ring-text" });
    text.textContent = percent + "%";
    root.appendChild(text);
    return root;
  }

  var tipBox = el("div", "tip");
  tipBox.hidden = true;
  document.body.appendChild(tipBox);
  function showTip(anchor, text) {
    var rect = anchor.getBoundingClientRect();
    tipBox.textContent = text;
    tipBox.style.left = (rect.left + rect.width / 2 + window.scrollX) + "px";
    tipBox.style.top = (rect.top + window.scrollY - 8) + "px";
    tipBox.hidden = false;
  }
  function hideTip() { tipBox.hidden = true; }

  var KINDS = { "|": "same", "+": "similar", ".": "diff", " ": "gap" };
  var WORDS = { same: "identical", similar: "similar", diff: "different", gap: "gap" };

  function renderResult(r) {
    var stats = $("stats"), host = $("alignment");
    stats.replaceChildren();
    host.replaceChildren();
    hideTip();
    view.cols = [];
    var length = r.alignedA.length;
    var scoreBlock = el("div", "score-block");
    scoreBlock.appendChild(el("span", "eyebrow", "Score"));
    scoreBlock.appendChild(el("span", "score", String(r.score)));
    stats.appendChild(scoreBlock);
    $("resultSection").hidden = false;
    if (r.score === 0) {
      host.appendChild(el("p", "empty", "No local alignment with these scores."));
      return;
    }
    var ringBlock = el("div", "ring-block");
    ringBlock.appendChild(ring(Math.round(100 * r.matches / length)));
    ringBlock.appendChild(el("span", "eyebrow", "Identity"));
    stats.appendChild(ringBlock);
    var metrics = el("div", "metrics");
    metrics.appendChild(metric(String(r.matches), "identical"));
    if (r.scoring === "blosum62") metrics.appendChild(metric(String(r.positives - r.matches), "similar"));
    metrics.appendChild(metric(String(r.gaps), r.gaps === 1 ? "gap" : "gaps"));
    metrics.appendChild(metric(String(length), "columns"));
    stats.appendChild(metrics);

    var row = el("div", "alignment"), cols = null, tips = [];
    var posA = r.startA, posB = r.startB;
    for (var k = 0; k < length; k++) {
      if (k % 10 === 0) {
        var block = el("div", "block");
        block.appendChild(el("span", "ruler", "A " + (posA + 1)));
        cols = el("div", "cols");
        block.appendChild(cols);
        block.appendChild(el("span", "ruler", "B " + (posB + 1)));
        row.appendChild(block);
      }
      var x = r.alignedA[k], y = r.alignedB[k], kind = KINDS[r.midline[k]];
      var col = el("div", "col " + kind);
      col.dataset.k = k;
      col.appendChild(tile(x));
      col.appendChild(el("span", "link"));
      col.appendChild(tile(y));
      cols.appendChild(col);
      view.cols.push(col);
      var tip = (x === "-" ? "A –" : "A" + (posA + 1) + " " + x) + "   " + (y === "-" ? "B –" : "B" + (posB + 1) + " " + y) + "   " + WORDS[kind];
      if (r.pair && kind !== "gap") {
        var points = r.pair[r.path[k][0]][r.path[k][1]];
        tip += " " + (points > 0 ? "+" : "") + points;
      }
      tips.push(tip);
      if (x !== "-") posA++;
      if (y !== "-") posB++;
    }
    row.addEventListener("mouseover", function (event) {
      var col = event.target.closest(".col");
      if (!col) return;
      var k = Number(col.dataset.k);
      pointAtColumn(k);
      showTip(col, tips[k]);
    });
    row.addEventListener("mouseleave", function () { clearPointer(); hideTip(); });
    host.appendChild(row);
    host.appendChild(track("A", r.a, r.startA, r.endA));
    host.appendChild(track("B", r.b, r.startB, r.endB));
  }

  // ---------- Pointing: one column of the alignment, everywhere at once ----------

  var marked = [];
  function mark(node, className) {
    if (node) { node.classList.add(className); marked.push([node, className]); }
  }
  function unmark() {
    marked.forEach(function (item) { item[0].classList.remove(item[1]); });
    marked = [];
  }

  function pointAtColumn(k) {
    var cell = view.r.path[k];
    unmark();
    mark(view.cols[k], "hot");
    if (view.cells) explainCell(cell[0], cell[1]);
    view.scenes.forEach(function (scene) { scene.highlight(k); });
  }

  function pointAtCell(i, j) {
    unmark();
    var k = view.pathIndex[i + "," + j];
    if (k !== undefined) mark(view.cols[k], "hot");
    explainCell(i, j);
    view.scenes.forEach(function (scene) { scene.highlight(k === undefined ? null : k); });
  }

  function clearPointer() {
    unmark();
    resetInspector();
    view.scenes.forEach(function (scene) { scene.highlight(null); });
  }

  // ---------- Scoring grid ----------

  function renderMatrix(r) {
    var host = $("matrix");
    host.replaceChildren();
    view.cells = null;
    view.inspector = null;
    view.pathIndex = {};
    r.path.forEach(function (cell, k) { view.pathIndex[cell[0] + "," + cell[1]] = k; });
    $("matrixSection").hidden = !r.matrix;
    if (!r.matrix) return;
    var end = r.path.length ? r.path[r.path.length - 1] : null;
    var max = Math.max(r.score, 1);

    view.inspector = el("div", "inspector");
    host.appendChild(view.inspector);
    resetInspector();

    var table = el("table"), thead = el("thead"), tbody = el("tbody"), head = el("tr");
    head.appendChild(el("th", null, ""));
    head.appendChild(el("th", null, ""));
    for (var j = 0; j < r.b.length; j++) head.appendChild(el("th", "h-" + colourOf(r.b[j]), r.b[j]));
    thead.appendChild(head);
    view.cells = [];
    for (var i = 0; i < r.matrix.length; i++) {
      var tr = el("tr"), rowCells = [];
      tr.appendChild(i === 0 ? el("th", null, "") : el("th", "h-" + colourOf(r.a[i - 1]), r.a[i - 1]));
      for (var c = 0; c < r.matrix[i].length; c++) {
        var value = r.matrix[i][c];
        var td = el("td", value === 0 ? "zero" : null, String(value));
        td.dataset.i = i;
        td.dataset.j = c;
        if (value > 0) td.style.background = "rgba(var(--heat), " + (0.08 + 0.47 * value / max).toFixed(3) + ")";
        if (view.pathIndex[i + "," + c] !== undefined) td.classList.add("path");
        if (end && end[0] === i && end[1] === c) td.classList.add("end");
        tr.appendChild(td);
        rowCells.push(td);
      }
      tbody.appendChild(tr);
      view.cells.push(rowCells);
    }
    table.appendChild(thead);
    table.appendChild(tbody);
    function onCell(event) {
      var td = event.target.closest("td");
      if (td) pointAtCell(Number(td.dataset.i), Number(td.dataset.j));
    }
    table.addEventListener("mouseover", onCell);
    table.addEventListener("click", onCell);
    table.addEventListener("mouseleave", clearPointer);
    var wrap = el("div", "matrix-wrap");
    wrap.appendChild(table);
    host.appendChild(wrap);
    $("matrixKeys").replaceChildren(keys([
      ["higher score", "rgba(var(--heat), 0.45)"],
      ["path", null, "inset 0 0 0 2px var(--ink)"],
      ["peak", "var(--ink)"]
    ]));
  }

  function keys(items) {
    var line = el("p", "keys");
    items.forEach(function (item) {
      var entry = el("span"), swatch = el("i");
      if (item[1]) swatch.style.background = item[1];
      if (item[2]) swatch.style.boxShadow = item[2];
      entry.appendChild(swatch);
      entry.appendChild(document.createTextNode(item[0]));
      line.appendChild(entry);
    });
    return line;
  }

  function signed(n) { return (n < 0 ? "− " : "+ ") + Math.abs(n); }

  function resetInspector() {
    if (view.inspector) {
      view.inspector.replaceChildren(el("p", "hint", "Point at a cell to see how its score was chosen."));
    }
  }

  function explainCell(i, j) {
    var r = view.r, m = r.matrix, box = view.inspector;
    if (!view.cells) return;
    mark(view.cells[i][j], "hot");
    box.replaceChildren();
    if (i === 0 || j === 0) {
      box.appendChild(el("p", "where", "Border"));
      box.appendChild(el("p", "hint", "The first row and column are always 0, so an alignment may start anywhere."));
      return;
    }
    var x = r.a[i - 1], y = r.b[j - 1], pair = r.pair[i][j];
    var affine = r.gapOpen !== r.gapExtend;
    var pairLabel = x === y ? (r.scoring === "blosum62" ? "identical" : "match")
      : r.scoring === "blosum62" ? (pair > 0 ? "similar" : "substitution") : "mismatch";
    function gapOption(arrow, value, before, label) {
      if (value === before + r.gapOpen) {
        return arrow + " " + before + " " + signed(r.gapOpen) + " = " + value + "  " + label + (affine ? ", opened" : "");
      }
      return arrow + " " + value + "  " + label + ", extended";
    }
    var options = [
      ["↖ " + m[i - 1][j - 1] + " " + signed(pair) + " = " + (m[i - 1][j - 1] + pair) + "  " + pairLabel, m[i - 1][j - 1] + pair, view.cells[i - 1][j - 1]],
      [gapOption("↑", r.gapB[i][j], m[i - 1][j], "gap in B"), r.gapB[i][j], view.cells[i - 1][j]],
      [gapOption("←", r.gapA[i][j], m[i][j - 1], "gap in A"), r.gapA[i][j], view.cells[i][j - 1]],
      ["0  start afresh", 0, null]
    ];
    box.appendChild(el("p", "where", "Row " + i + " (" + x + ") × column " + j + " (" + y + ")  →  " + m[i][j] + ", the largest of:"));
    var chips = el("div", "chips"), won = false;
    options.forEach(function (option) {
      var chip = el("span", "chip", option[0]);
      if (!won && option[1] === m[i][j]) { chip.classList.add("win"); won = true; }
      chips.appendChild(chip);
      mark(option[2], "src");
    });
    box.appendChild(chips);
  }

  // ---------- 3D structures ----------

  function loadViewerLibrary() {
    if (!viewerLibrary) {
      viewerLibrary = new Promise(function (resolve, reject) {
        var script = document.createElement("script");
        script.src = VIEWER_URL;
        script.integrity = VIEWER_HASH;
        script.crossOrigin = "anonymous";
        script.onload = function () { resolve(window.$3Dmol); };
        script.onerror = function () {
          viewerLibrary = null;
          reject(new Error("The 3D viewer could not be loaded. It needs an internet connection."));
        };
        document.head.appendChild(script);
      });
    }
    return viewerLibrary;
  }

  /** For one sequence: which residue each alignment column falls on, and how it compares. */
  function columnsOf(r, which, chain) {
    var index = which === "a" ? r.startA : r.startB;
    var own = which === "a" ? r.alignedA : r.alignedB;
    var other = which === "a" ? r.alignedB : r.alignedA;
    var residueAt = [], groups = { same: [], similar: [], diff: [], gap: [] }, columnOf = {};
    for (var k = 0; k < own.length; k++) {
      if (own[k] === "-") { residueAt.push(null); continue; }
      var number = chain.residues[index++];
      var kind = other[k] === "-" ? "gap" : r.midline[k] === "|" ? "same" : r.midline[k] === "+" ? "similar" : "diff";
      residueAt.push(number);
      groups[kind].push(number);
      columnOf[number] = k;
    }
    return { residueAt: residueAt, groups: groups, columnOf: columnOf };
  }

  function buildScene(lib, r, which, slot, figure) {
    var chain = slot.chain, columns = columnsOf(r, which, chain);
    var box = el("div", "viewer"), note = el("p", "stage-note", "");
    var tools = el("div", "stage-tools"), spin = el("button", null, "Spin"), reset = el("button", null, "Reset");
    spin.type = "button";
    reset.type = "button";
    tools.appendChild(spin);
    tools.appendChild(reset);
    figure.insertBefore(box, figure.firstChild);
    figure.appendChild(tools);
    figure.appendChild(note);
    var viewer = lib.createViewer(box, { backgroundColor: cssVar("--stage") });
    viewer.addModel(slot.structure.pdb, "pdb");
    var inChain = chain.id ? { chain: chain.id } : {};
    function within(extra) {
      var selection = {};
      Object.keys(inChain).forEach(function (key) { selection[key] = inChain[key]; });
      Object.keys(extra).forEach(function (key) { selection[key] = extra[key]; });
      return selection;
    }
    var current = null;
    function paint(hot) {
      viewer.setStyle({}, { cartoon: { color: cssVar("--s-rest"), opacity: 0.45 } });
      viewer.setStyle(inChain, { cartoon: { color: cssVar("--s-rest") } });
      [["same", "--s-same"], ["similar", "--s-similar"], ["diff", "--s-diff"], ["gap", "--s-gap"]].forEach(function (pair) {
        if (columns.groups[pair[0]].length) {
          viewer.setStyle(within({ resi: columns.groups[pair[0]] }), { cartoon: { color: cssVar(pair[1]) } });
        }
      });
      if (hot !== null) {
        viewer.addStyle(within({ resi: [hot] }), { stick: { color: cssVar("--hot"), radius: 0.3 } });
        viewer.addStyle(within({ resi: [hot], atom: "CA" }), { sphere: { color: cssVar("--hot"), radius: 1.4 } });
      }
      viewer.render();
    }
    function highlight(k) {
      var number = k === null || k === undefined ? null : columns.residueAt[k];
      if (number === current) return;
      current = number;
      paint(number);
      note.textContent = number === null ? "" : "Residue " + number;
    }
    try {
      viewer.setHoverable(inChain, true, function (atom) {
        var k = columns.columnOf[atom.resi];
        if (k !== undefined) pointAtColumn(k);
        note.textContent = atom.resn + " " + atom.resi + (k === undefined ? " · not aligned" : " · column " + (k + 1));
      }, function () { clearPointer(); note.textContent = ""; });
    } catch (ignored) { /* hovering is a nicety */ }
    var spinning = false;
    spin.addEventListener("click", function () {
      spinning = !spinning;
      viewer.spin(spinning ? "y" : false, 0.6);
      spin.classList.toggle("on", spinning);
    });
    reset.addEventListener("click", function () { viewer.zoomTo(inChain); viewer.zoom(0.88); viewer.render(); });
    paint(null);
    viewer.zoomTo(inChain);
    viewer.zoom(0.88);
    viewer.render();
    return { highlight: highlight };
  }

  function renderStructures(r) {
    var host = $("structures"), section = $("structureSection");
    host.replaceChildren();
    view.scenes = [];
    var shown = ["a", "b"].filter(function (which) {
      return slots[which] && slots[which].chain.sequence === r[which];
    });
    section.hidden = shown.length === 0 || r.score === 0;
    if (section.hidden) return;
    $("structureKeys").replaceChildren(keys([
      ["identical", "var(--s-same)"], ["similar", "var(--s-similar)"], ["different", "var(--s-diff)"],
      ["facing a gap", "var(--s-gap)"], ["not aligned", "var(--s-rest)"]
    ]));
    var grid = el("div", "viewers");
    host.appendChild(grid);
    var figures = shown.map(function (which) {
      var slot = slots[which], figure = el("figure", "stage"), caption = el("figcaption");
      caption.appendChild(el("b", null, which.toUpperCase() + " · " + slot.structure.id + " " + (slot.chain.id || "–")));
      caption.appendChild(el("span", null, capitalise(slot.structure.title.toLowerCase())));
      figure.appendChild(caption);
      grid.appendChild(figure);
      return figure;
    });
    loadViewerLibrary().then(function (lib) {
      if (view.r !== r) return;
      shown.forEach(function (which, n) { view.scenes.push(buildScene(lib, r, which, slots[which], figures[n])); });
    }).catch(function (e) {
      grid.replaceChildren(el("p", "empty", e.message));
    });
  }

  function chainLabel(chain) { return "Chain " + (chain.id || "–") + " · " + chain.sequence.length; }

  function useChain(which, structure, chain) {
    slots[which] = { structure: structure, chain: chain };
    $(which).value = chain.sequence;
  }

  function loadStructure(which, preferred) {
    var upper = which.toUpperCase();
    var id = $("pdb" + upper).value.trim();
    return fetch("/api/structure?id=" + encodeURIComponent(id))
      .then(function (response) {
        return response.json().then(function (json) {
          if (!response.ok) throw new Error(json.error || "Request failed");
          return json;
        });
      })
      .then(function (structure) {
        var select = $("chain" + upper);
        select.replaceChildren();
        structure.chains.forEach(function (chain, n) {
          var option = el("option", null, chainLabel(chain));
          option.value = n;
          select.appendChild(option);
        });
        select.disabled = false;
        select.onchange = function () { useChain(which, structure, structure.chains[Number(select.value)]); run(); };
        var pick = 0;
        structure.chains.forEach(function (chain, n) { if (chain.id === preferred) pick = n; });
        select.value = pick;
        $("pdb" + upper).value = structure.id;
        useChain(which, structure, structure.chains[pick]);
      });
  }

  // ---------- Form ----------

  function showError(e) {
    errorBox.textContent = e instanceof TypeError ? "Cannot reach the server. Is it still running?" : capitalise(e.message);
  }

  function capitalise(text) { return text.charAt(0).toUpperCase() + text.slice(1); }

  function run() {
    updateCounts();
    errorBox.textContent = "";
    runButton.disabled = true;
    var body = new URLSearchParams();
    body.set("a", $("a").value);
    body.set("b", $("b").value);
    if (mode() === "protein") {
      body.set("scoring", "blosum62");
      body.set("gapOpen", $("gapOpen").value);
      body.set("gapExtend", $("gapExtend").value);
    } else {
      ["match", "mismatch", "gap"].forEach(function (id) { body.set(id, $(id).value); });
    }
    return fetch("/api/align", { method: "POST", body: body })
      .then(function (response) {
        return response.json().then(function (json) {
          if (!response.ok) throw new Error(json.error || "Request failed");
          return json;
        });
      })
      .then(function (r) {
        unmark();
        view.r = r;
        renderResult(r);
        renderStructures(r);
        renderMatrix(r);
      })
      .catch(showError)
      .then(function () { runButton.disabled = false; });
  }

  function updateCounts() {
    var unit = mode() === "protein" ? " aa" : " nt";
    ["a", "b"].forEach(function (which) {
      $("count" + which.toUpperCase()).textContent = $(which).value.replace(/\s/g, "").length + unit;
    });
  }

  function applyMode() {
    var protein = mode() === "protein";
    document.querySelectorAll(".protein-only").forEach(function (node) { node.hidden = !protein; });
    document.querySelectorAll(".dna-only").forEach(function (node) { node.hidden = protein; });
    ["match", "mismatch", "gap"].forEach(function (id) { $(id).disabled = protein; });
    ["gapOpen", "gapExtend"].forEach(function (id) { $(id).disabled = !protein; });
  }

  form.addEventListener("submit", function (event) { event.preventDefault(); run(); });

  ["modeDna", "modeProtein"].forEach(function (id) {
    $(id).addEventListener("change", function () { applyMode(); run(); });
  });

  ["a", "b"].forEach(function (which) {
    var upper = which.toUpperCase();
    $(which).addEventListener("input", function () { $("sample" + upper).value = ""; updateCounts(); });
    $(which).addEventListener("keydown", function (event) {
      if (event.key === "Enter") { event.preventDefault(); form.requestSubmit(); }
    });
    function load() {
      errorBox.textContent = "";
      loadStructure(which).then(run).catch(showError);
    }
    document.querySelector('[data-load="' + which + '"]').addEventListener("click", load);
    $("pdb" + upper).addEventListener("keydown", function (event) {
      if (event.key === "Enter") { event.preventDefault(); load(); }
    });
  });

  $("example").addEventListener("click", function () {
    errorBox.textContent = "";
    $("pdbA").value = "1A3N";
    $("pdbB").value = "1A3N";
    loadStructure("a", "A")
      .then(function () { return loadStructure("b", "B"); })
      .then(run)
      .catch(showError);
  });

  fetch("/api/samples").then(function (r) { return r.json(); }).then(function (samples) {
    ["sampleA", "sampleB"].forEach(function (id) {
      var select = $(id);
      samples.forEach(function (sample, index) {
        var option = el("option", null, (index + 1) + " · " + sample.sequence);
        option.value = sample.sequence;
        select.appendChild(option);
      });
      select.addEventListener("change", function () {
        if (select.value) { $(select.dataset.target).value = select.value; run(); }
      });
    });
  }).catch(function () { /* samples are optional */ });

  applyMode();
  run();
})();
