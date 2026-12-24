/* ── State ────────────────────────────────────────────── */
const MEM = Array(10).fill(0);          // STO/RCL registers 0-9
let lastResult   = 0;                    // ANS
let is2nd        = false;                // 2ND key toggle
let cfEntries    = [{ cf: 0, freq: 1 }]; // CF worksheet entries

/* ── DOM Refs ─────────────────────────────────────────── */
const screenEl    = document.getElementById("screen");
const exprEl      = document.getElementById("displayExpr");
const statusLeft  = document.getElementById("statusLeft");
const statusRight = document.getElementById("statusRight");
const btn2nd      = document.getElementById("btn2nd");

const tvmPanel    = document.getElementById("tvmPanel");
const cfPanel     = document.getElementById("cfPanel");
const regOverlay  = document.getElementById("registerOverlay");
const regGrid     = document.getElementById("regGrid");
const regTitle    = document.getElementById("regTitle");

const tvmInputs = {
  n:   document.getElementById("tvmN"),
  iy:  document.getElementById("tvmIY"),
  pv:  document.getElementById("tvmPV"),
  pmt: document.getElementById("tvmPMT"),
  fv:  document.getElementById("tvmFV"),
};
const tvmPY = document.getElementById("tvmPY");

/* ── Display helpers ─────────────────────────────────── */
const fmt = (v) => {
  if (!Number.isFinite(v)) return "Error";
  if (Math.abs(v) >= 1e12 || (v !== 0 && Math.abs(v) < 1e-7))
    return v.toExponential(6);
  const s = v.toFixed(9).replace(/\.?0+$/, "");
  return s === "-0" ? "0" : s;
};

const setScreen = (val) => { screenEl.textContent = val; };
const setExpr   = (val) => { exprEl.textContent = val; };
const setStatus = (left = "", right = "") => {
  statusLeft.textContent  = left;
  statusRight.textContent = right;
};

const showError = (msg) => {
  setScreen("Error");
  setExpr(msg);
  setStatus("ERR");
  resetCalc();
};

/* ── 2ND key ────────────────────────────────────────── */
const toggle2nd = () => {
  is2nd = !is2nd;
  btn2nd.classList.toggle("active", is2nd);
  setStatus(is2nd ? "2ND" : "", statusRight.textContent);
};

const consume2nd = () => {
  if (!is2nd) return false;
  is2nd = false;
  btn2nd.classList.remove("active");
  setStatus("", statusRight.textContent);
  return true;
};

/* ── Arithmetic engine ──────────────────────────────────
   Chain (Chn) order, the BA II Plus default: operations run in the
   order they are keyed, so 2 + 3 × 4 = 20. Parentheses override it.
   Each frame is one open parenthesis level: a running total and the
   operator waiting for its second number.                          */
const OP_LABEL   = { "+": "+", "-": "−", "*": "×", "/": "÷", "**": "^" };
const MAX_DIGITS = 12;

let frames, entry, value, operand;
const resetCalc = () => {
  frames  = [{ acc: null, op: null }];
  entry   = null;   // number being typed, as text (null when not typing)
  value   = 0;      // number on the display
  operand = "none"; // "none" | "typed" | "computed" | "group" | "result"
};
resetCalc();

const topFrame = () => frames[frames.length - 1];

const applyOp = (a, op, b) => {
  if (op === "/" && b === 0) throw new Error("Divide by 0");
  const r = { "+": a + b, "-": a - b, "*": a * b, "/": a / b, "**": a ** b }[op];
  if (!Number.isFinite(r)) throw new Error("Math error");
  return r;
};

const showCalc = () => {
  setScreen(entry ?? fmt(value));
  setExpr(frames
    .map((f) => (f.op ? `${fmt(f.acc)} ${OP_LABEL[f.op]} ` : ""))
    .join("( "));
};

// Put a finished number on the display, ready to be used in a calculation.
const setValue = (v, kind = "computed") => {
  value = v;
  entry = null;
  operand = kind;
  showCalc();
};

const closeFrame = () => {
  const f = topFrame();
  return f.op ? applyOp(f.acc, f.op, value) : value;
};

const pressOperator = (op) => {
  try {
    const f = topFrame();
    // With no new number yet, a second operator replaces the first.
    if (operand !== "none" || !f.op) f.acc = closeFrame();
    f.op = op;
    value = f.acc;
    entry = null;
    operand = "none";
    showCalc();
  } catch (e) { showError(e.message); }
};

const pressDigit = (d) => {
  if (operand === "group") {          // (2 + 3) 4 means (2 + 3) × 4
    pressOperator("*");
    if (statusLeft.textContent === "ERR") return;
  }
  if (operand === "result") resetCalc();
  let text = operand === "typed" ? entry : "0";
  if (d === ".") {
    if (text.includes(".")) return;
    text += ".";
  } else {
    if (text.replace(/\D/g, "").length >= MAX_DIGITS) return;
    text = text === "0" ? d : text === "-0" ? "-" + d : text + d;
  }
  entry = text;
  value = Number(text);
  operand = "typed";
  showCalc();
};

// Digits, "." and operators, from the keypad or the keyboard.
const pressKey = (v) => {
  if (statusLeft.textContent === "ERR") setStatus("");
  if (v === "(") {
    if (operand === "result") resetCalc();
    else if (operand !== "none") pressOperator("*");
    frames.push({ acc: null, op: null });
    entry = null;
    value = 0;
    operand = "none";
    showCalc();
  } else if (v === ")") {
    if (frames.length === 1) return;
    try {
      const v2 = closeFrame();
      frames.pop();
      setValue(v2, "group");
    } catch (e) { showError(e.message); }
  } else if (v in OP_LABEL) pressOperator(v);
  else pressDigit(v);
};

const pressEquals = () => {
  try {
    while (frames.length > 1) {
      value = closeFrame();
      frames.pop();
    }
    const result = closeFrame();
    resetCalc();
    lastResult = result;
    setValue(result, "result");
    setStatus("");
  } catch (e) { showError(e.message); }
};

const pressBackspace = () => {
  if (operand !== "typed") return;
  entry = entry.slice(0, -1);
  if (entry === "" || entry === "-") entry = "0";
  value = Number(entry);
  showCalc();
};

const pressSign = () => {
  if (operand === "none") {           // sign first, then the digits
    entry = "0";
    operand = "typed";
  }
  if (operand === "typed") {
    entry = entry.startsWith("-") ? entry.slice(1) : "-" + entry;
    value = Number(entry);
    showCalc();
  } else {
    setValue(-value, operand);
  }
};

/* ── STO / RCL ───────────────────────────────────────── */
// Bring back a stored number; it starts afresh unless a sum is under way.
const recallValue = (v) => {
  if (operand === "result") resetCalc();
  setValue(v);
};

const buildRegGrid = (mode) => {
  regGrid.innerHTML = "";
  MEM.forEach((val, i) => {
    const btn = document.createElement("button");
    btn.className = "reg-btn";
    btn.innerHTML = `<span class="reg-btn-num">${i}</span><span class="reg-btn-val">${fmt(val)}</span>`;
    btn.addEventListener("click", () => {
      if (mode === "sto") {
        MEM[i] = value;
        setStatus(``, `STO ${i} ✓`);
        setExpr(`Stored to register ${i}`);
      } else {
        recallValue(MEM[i]);
        setExpr(`Recalled register ${i}`);
        setStatus("", `RCL ${i}`);
      }
      regOverlay.hidden = true;
    });
    regGrid.appendChild(btn);
  });
};

const openRegOverlay = (mode) => {
  regTitle.textContent = mode === "sto"
    ? "STO — select register (0–9)"
    : "RCL — select register (0–9)";
  buildRegGrid(mode);
  regOverlay.hidden = false;
};

document.getElementById("regCancel").addEventListener("click", () => {
  regOverlay.hidden = true;
});

/* ── TVM solver ──────────────────────────────────────── */
const numVal = (input) => {
  const raw = input.value.trim();
  if (raw === "") return null;
  const n = Number(raw);
  return Number.isFinite(n) ? n : null;
};

// Present value of 1 paid at the end of each of n periods. g = ln(1 + rate).
const annuity = (g, n) => (g === 0 ? n : -Math.expm1(-g * n) / Math.expm1(g));

// Find the rate where fn(ln(1 + rate)) = 0, searching outwards from 0% so the
// answer closest to zero wins. Returns null when there is no such rate.
const solveRate = (fn) => {
  const f0 = fn(0);
  if (f0 === 0) return 0;
  const ends = [{ dir: 1, g: 0, f: f0 }, { dir: -1, g: 0, f: f0 }];
  for (let g = 0.005; g < 12; g = Math.max(g + 0.005, g * 1.03)) {
    for (const end of ends) {
      if (end.done) continue;
      const next = end.dir * g;
      const f = fn(next);
      if (!Number.isFinite(f)) { end.done = true; continue; }
      if (Math.sign(f) !== Math.sign(end.f)) {
        let a = end.g, b = next;
        for (let i = 0; i < 100; i++) {
          const mid = (a + b) / 2;
          if (Math.sign(fn(mid)) === Math.sign(end.f)) a = mid; else b = mid;
        }
        return Math.expm1((a + b) / 2);
      }
      end.g = next;
      end.f = f;
    }
  }
  return null;
};

const solveTVM = (target) => {
  const vals = {};
  for (const id of Object.keys(tvmInputs)) vals[id] = numVal(tvmInputs[id]);
  if (Object.keys(vals).some((id) => id !== target && vals[id] === null)) {
    showError("Fill the other 4 TVM fields first");
    return;
  }
  const { n, iy, pv, pmt, fv } = vals;
  const perYear = numVal(tvmPY);
  if (perYear === null || perYear <= 0) { showError("P/Y must be above 0"); return; }
  if (target !== "n" && n <= 0) { showError("N must be above 0"); return; }

  // I/Y is a yearly rate; interest is charged once per payment period.
  const r = iy / 100 / perYear;
  if (target !== "iy" && r <= -1) { showError("I/Y is too low"); return; }
  const g = Math.log1p(r);

  let result;
  if (target === "iy") {
    const rate = solveRate((x) => pv + pmt * annuity(x, n) + fv * Math.exp(-x * n));
    result = rate === null ? NaN : rate * perYear * 100;
  } else if (target === "n") {
    result = r === 0
      ? -(pv + fv) / pmt
      : Math.log((pmt / r - fv) / (pmt / r + pv)) / g;
    if (!(result > 0)) result = NaN;
  } else {
    const a = annuity(g, n);
    const v = Math.exp(-g * n);
    if (target === "pv")  result = -(pmt * a + fv * v);
    if (target === "pmt") result = -(pv + fv * v) / a;
    if (target === "fv")  result = -(pv + pmt * a) / v;
  }
  if (!Number.isFinite(result)) {
    showError("TVM: no solution — check signs");
    return;
  }

  tvmInputs[target].value = fmt(result);
  lastResult = result;
  setValue(result);
  setExpr((target === "iy" ? "I/Y" : target.toUpperCase()) + " =");
  setStatus("TVM", `CPT ${target === "iy" ? "I/Y" : target.toUpperCase()} ✓`);
};

/* ── TVM worksheet buttons ───────────────────────────── */
document.querySelectorAll("[data-tvm]").forEach((btn) => {
  btn.addEventListener("click", () => solveTVM(btn.dataset.tvm));
});

document.getElementById("tvmClose").addEventListener("click", () => {
  tvmPanel.hidden = true;
  setStatus("", "");
});

/* ── CF worksheet ────────────────────────────────────── */
const renderCFList = () => {
  const list = document.getElementById("cfList");
  list.innerHTML = "";
  cfEntries.forEach((entry, i) => {
    const row = document.createElement("div");
    row.className = "cf-row";

    const label = document.createElement("span");
    label.className = "cf-row-label";
    label.textContent = i === 0 ? "CF0" : `CF${i}`;

    const cfInput = document.createElement("input");
    cfInput.type = "number";
    cfInput.inputMode = "decimal";
    cfInput.placeholder = i === 0 ? "e.g. -1000" : "0";
    cfInput.value = entry.cf || "";
    cfInput.setAttribute("aria-label", `Cash flow ${i}`);
    cfInput.addEventListener("input", () => { cfEntries[i].cf = Number(cfInput.value) || 0; });

    const freqWrap = document.createElement("div");
    freqWrap.className = "cf-row-freq";
    if (i > 0) {
      const freqLabel = document.createElement("label");
      freqLabel.textContent = "×";
      freqLabel.style.color = "#607080";
      const freqInput = document.createElement("input");
      freqInput.type = "number";
      freqInput.inputMode = "decimal";
      freqInput.placeholder = "1";
      freqInput.min = "1";
      freqInput.value = entry.freq || 1;
      freqInput.setAttribute("aria-label", `Frequency for CF ${i}`);
      freqInput.addEventListener("input", () => { cfEntries[i].freq = Math.max(1, parseInt(freqInput.value) || 1); });
      freqWrap.appendChild(freqLabel);
      freqWrap.appendChild(freqInput);
    }

    if (i > 0) {
      const removeBtn = document.createElement("button");
      removeBtn.className = "cf-remove";
      removeBtn.textContent = "✕";
      removeBtn.setAttribute("aria-label", `Remove CF ${i}`);
      removeBtn.addEventListener("click", () => {
        cfEntries.splice(i, 1);
        renderCFList();
      });
      row.append(label, cfInput, freqWrap, removeBtn);
    } else {
      row.append(label, cfInput, freqWrap);
    }
    list.appendChild(row);
  });
};

document.getElementById("btnAddCF").addEventListener("click", () => {
  cfEntries.push({ cf: 0, freq: 1 });
  renderCFList();
});

document.getElementById("cfClose").addEventListener("click", () => {
  cfPanel.hidden = true;
  setStatus("", "");
});

/* ── NPV calculation ─────────────────────────────────── */
// g = ln(1 + rate). Each group of repeated flows is valued in one step.
const calcNPV = (g, entries) => {
  let npv = entries[0].cf;
  let t = 0;
  for (const { cf, freq } of entries.slice(1)) {
    if (cf !== 0) npv += cf * annuity(g, freq) * Math.exp(-g * t);
    t += freq;
  }
  return npv;
};

const calcIRR = (entries) => {
  // Leading zero flows only shift time, which does not change the IRR.
  const first = entries.findIndex((e) => e.cf !== 0);
  if (first < 0) return null;
  const { cf, freq } = entries[first];
  const rest = entries.slice(first + 1);
  const flows = [{ cf, freq: 1 }];
  if (first > 0 && freq > 1) flows.push({ cf, freq: freq - 1 });
  flows.push(...rest);
  if (!flows.some((e) => e.cf * cf < 0)) return null;
  return solveRate((g) => calcNPV(g, flows));
};

document.getElementById("btnCptNPV").addEventListener("click", () => {
  const rateRaw = document.getElementById("cfRate").value.trim();
  if (!rateRaw) { showError("Enter I/Y % first"); return; }
  const rate = Number(rateRaw) / 100;
  if (!Number.isFinite(rate) || rate <= -1) { showError("Invalid I/Y"); return; }
  const npv = calcNPV(Math.log1p(rate), cfEntries);
  if (!Number.isFinite(npv)) { showError("NPV calculation failed"); return; }
  lastResult = npv;
  setValue(npv);
  setExpr("NPV =");
  setStatus("CF", "NPV ✓");
});

document.getElementById("btnCptIRR").addEventListener("click", () => {
  const irr = calcIRR(cfEntries);
  if (irr === null) { showError("No IRR found — check CF signs"); return; }
  lastResult = irr * 100;
  setValue(irr * 100);
  setExpr("IRR (%) =");
  setStatus("CF", "IRR ✓");
});

/* ── Panel toggling helpers ─────────────────────────── */
const openTVM = () => {
  cfPanel.hidden = true;
  regOverlay.hidden = true;
  tvmPanel.hidden = false;
  setStatus("TVM", "");
};

const openCF = () => {
  tvmPanel.hidden = true;
  regOverlay.hidden = true;
  cfPanel.hidden = false;
  renderCFList();
  setStatus("CF", "");
};

/* ── ↑ / ↓ step through the open worksheet's fields ──── */
let lastField = null;
document.addEventListener("focusin", (e) => {
  if (e.target.tagName === "INPUT") lastField = e.target;
});

const openPanel = () => [tvmPanel, cfPanel].find((p) => !p.hidden);

const moveField = (step) => {
  const fields = [...openPanel().querySelectorAll("input")];
  const at = fields.indexOf(lastField);
  const next = at < 0 ? 0 : (at + step + fields.length) % fields.length;
  fields[next].focus();
};

/* ── Math helpers ────────────────────────────────────── */
// Functions act on the number on the display, not on the whole sum.
const applyMath = (fn, label) => {
  try {
    const result = fn(value);
    if (!Number.isFinite(result)) throw new Error("Math error");
    if (operand === "result") lastResult = result;
    setValue(result, operand === "result" ? "result" : "computed");
    if (!topFrame().op && frames.length === 1) setExpr(label);
  } catch (e) { showError(e.message); }
};

// After + or −, % means "percent of the first number": 100 + 10 % = 110.
const pressPercent = () => {
  const { acc, op } = topFrame();
  applyMath((x) => (op === "+" || op === "-" ? (acc * x) / 100 : x / 100), "÷ 100");
};

/* ── Keypad click handler ────────────────────────────── */
document.getElementById("keypad").addEventListener("click", (e) => {
  const btn = e.target.closest("button.key");
  if (!btn) return;

  const val    = btn.dataset.value;
  const action = btn.dataset.action;

  // ── 2ND functions that are printed on the key but not built ──
  const label2nd = btn.querySelector(".ks").textContent.trim();
  if (is2nd && label2nd && !btn.hasAttribute("data-2nd")) {
    consume2nd();
    setStatus(statusLeft.textContent, `${label2nd} not available`);
    return;
  }

  // ── Digit / operator tap ─────────────────────────
  if (val !== undefined) {
    consume2nd();
    pressKey(val);
    return;
  }

  if (!action) return;

  // ── 2ND ─────────────────────────────────────────
  if (action === "2nd") { toggle2nd(); return; }

  // ── Memory: STO ─────────────────────────────────
  if (action === "sto") {
    consume2nd();
    openRegOverlay("sto");
    return;
  }

  // ── Memory: RCL ─────────────────────────────────
  if (action === "rcl") {
    consume2nd();
    openRegOverlay("rcl");
    return;
  }

  // ── TVM panel open / 2ND+I/Y = P/Y / 2ND+FV = CLR TVM
  if (action === "tvm") {
    const second = consume2nd();
    const target = btn.dataset.target;
    openTVM();
    if (second && target === "fv") {
      Object.values(tvmInputs).forEach((inp) => { inp.value = ""; });
      setStatus("TVM", "Cleared");
    } else {
      (second ? tvmPY : tvmInputs[target]).focus();
    }
    return;
  }

  // ── CF Worksheet ─────────────────────────────────
  if (action === "cf") {
    consume2nd();
    openCF();
    return;
  }

  // ── NPV/IRR quick CPT ───────────────────────────
  if (action === "npv") {
    consume2nd();
    openCF();
    document.getElementById("cfRate").focus();
    return;
  }

  if (action === "irr") {
    consume2nd();
    openCF();
    document.getElementById("btnCptIRR").click();
    return;
  }

  // ── Equals / evaluate ────────────────────────────
  if (action === "equals") {
    if (consume2nd()) {
      // ANS
      recallValue(lastResult);
      setExpr("ANS");
    } else {
      pressEquals();
    }
    return;
  }

  // ── CPT / 2ND+CPT (QUIT = reset display to 0) ────
  if (action === "cpt") {
    if (consume2nd()) {
      // 2ND + CPT → QUIT: close panels, reset display to 0
      resetCalc();
      lastResult  = 0;
      tvmPanel.hidden   = true;
      cfPanel.hidden    = true;
      regOverlay.hidden = true;
      setScreen("0");
      setExpr("");
      setStatus("", "QUIT");
    } else {
      if (!tvmPanel.hidden) setStatus("TVM", "Use CPT buttons above");
      else if (!cfPanel.hidden) setStatus("CF", "Use CPT buttons above");
      else setStatus("", "Open TVM or CF first");
    }
    return;
  }

  // ── → and 2ND+↑ (DEL) erase the last digit ───────
  if (action === "arrow") { consume2nd(); pressBackspace(); return; }

  // ── ↑ / ↓ ────────────────────────────────────────
  if (action === "backspace") {
    if (!consume2nd() && openPanel()) moveField(-1);
    else pressBackspace();
    return;
  }

  if (action === "scrollDn") {
    if (openPanel()) moveField(1);
    else setStatus("", "Open TVM or CF first");
    return;
  }

  // ── Clear all ────────────────────────────────────
  if (action === "clearAll") {
    if (consume2nd()) {
      // CLR WORK: empty the open worksheet
      if (!tvmPanel.hidden) Object.values(tvmInputs).forEach((inp) => { inp.value = ""; });
      if (!cfPanel.hidden) {
        cfEntries = [{ cf: 0, freq: 1 }];
        renderCFList();
      }
    }
    resetCalc();
    regOverlay.hidden = true;
    setScreen("0");
    setExpr("");
    setStatus("", "Cleared");
    return;
  }

  // ── Plus/Minus sign flip ─────────────────────────
  if (action === "plusMinus") {
    consume2nd();
    pressSign();
    return;
  }

  // ── Parens ───────────────────────────────────────
  if (action === "openParen")  { consume2nd(); pressKey("("); return; }
  if (action === "closeParen") { consume2nd(); pressKey(")"); return; }

  // ── ENTER / assign ───────────────────────────────
  if (action === "enter" || action === "assign") {
    consume2nd();
    pressEquals();
    return;
  }

  // ── Math functions ───────────────────────────────
  if (action === "power")   { consume2nd(); pressKey("**"); return; }
  if (action === "percent") { consume2nd(); pressPercent(); return; }

  if (action === "sqrt") {
    consume2nd();
    applyMath((x) => {
      if (x < 0) throw new Error("√ of negative");
      return Math.sqrt(x);
    }, "√x");
    return;
  }

  if (action === "square") {
    consume2nd();
    applyMath((x) => x * x, "x²");
    return;
  }

  if (action === "reciprocal" || action === "inv") {
    consume2nd();
    applyMath((x) => {
      if (x === 0) throw new Error("Divide by 0");
      return 1 / x;
    }, action === "inv" ? "INV" : "1/x");
    return;
  }

  if (action === "ln") {
    if (consume2nd()) {
      applyMath((x) => Math.exp(x), "eˣ");
    } else {
      applyMath((x) => {
        if (x <= 0) throw new Error("LN domain error");
        return Math.log(x);
      }, "LN");
    }
  }
});

/* ── Keyboard support ────────────────────────────────── */
window.addEventListener("keydown", (e) => {
  if (e.target.tagName === "INPUT") return; // don't intercept worksheet inputs
  if (e.ctrlKey || e.metaKey || e.altKey) return; // leave copy etc. alone

  if (/^[0-9]$/.test(e.key) || ["+", "-", "*", "/", ".", "(", ")"].includes(e.key)) {
    pressKey(e.key);
    return;
  }
  if (e.key === "Enter" || e.key === "=") { e.preventDefault(); pressEquals(); return; }
  if (e.key === "Backspace") { pressBackspace(); return; }
  if (e.key === "Escape" || e.key.toLowerCase() === "c") {
    resetCalc(); setScreen("0"); setExpr(""); setStatus("");
  }
});

/* ── Boot ────────────────────────────────────────────── */
setScreen("0");
setExpr("");
setStatus("", "BA II PLUS");
