import Papa from "papaparse";
import { unzipSync, strFromU8 } from "fflate";
import data from "./programs.json" with { type: "json" };
import {
  bounds,
  check,
  lifts,
  modes,
  restRow,
  seconds,
  rows,
  plus,
  mapProgram,
} from "./blocks.js";

const fields =
  "day,stage,session,order,exercise,role,sets,reps,base,percent,rir,rest,cue,load,unit".split(
    ",",
  );
const dash = (s) => s.replace(/[−–—]/g, "-");
const col = (n) => String.fromCharCode(65 + n);
export function validateSource(p) {
  check(
    modes.includes(p.mode) &&
      p.rows.length > 0 &&
      p.rows.length <= 2000 &&
      p.days >= 1 &&
      p.days <= 366 &&
      Number.isInteger(p.rotationDays) &&
      p.rotationDays > 0,
  );
  let prev, orders, count;
  for (const [i, r] of p.rows.entries()) {
    const ok = (value) =>
      check(
        value,
        "Check block row " +
          (i + 2) +
          " · day, session, order, sets, reps, load, RIR and rest",
      );
    ok(
      Number.isInteger(r.day) &&
        Number.isInteger(r.stage) &&
        r.stage >= 1 &&
        r.stage <= 366 &&
        r.session &&
        r.order &&
        r.role &&
        !["__proto__", "constructor", "prototype"].includes(r.order),
    );
    if (r.day !== prev?.day) {
      ok(r.day === (prev?.day || 0) + 1);
      orders = new Set();
      count = 0;
    } else
      ok(
        !restRow(r) &&
          !restRow(prev) &&
          prev.session === r.session &&
          prev.stage === r.stage,
      );
    ok(!orders.has(r.order.toUpperCase()));
    orders.add(r.order.toUpperCase());
    prev = r;
    ok(
      !r.base
        ? r.percent == null
        : Object.hasOwn(lifts, r.base) && r.percent >= 1 && r.percent <= 150,
    );
    ok(
      r.load == null
        ? !r.unit
        : r.load >= 0 &&
            r.load <= 2000 &&
            !r.percent &&
            ["kg", "lb"].includes(r.unit),
    );
    if (restRow(r)) {
      ok(!r.reps && r.sets === 0 && r.load == null && !r.percent);
      continue;
    }
    const range = (v) => bounds(v)[0] <= bounds(v).at(-1);
    ok(
      r.exercise &&
        Number.isInteger(r.sets) &&
        r.sets >= 1 &&
        r.sets <= 30 &&
        (count += r.sets) <= 150 &&
        /^\d{1,3}(-\d{1,3})?$/.test(dash(r.reps)) &&
        range(r.reps) &&
        bounds(r.reps)[0] > 0 &&
        bounds(r.reps).at(-1) <= 100,
    );
    ok(
      !r.rir ||
        /^pump$/i.test(r.rir) ||
        (/^\d+(\.\d+)?(-\d+(\.\d+)?)?\+?$/.test(dash(r.rir)) &&
          range(r.rir) &&
          bounds(r.rir).at(-1) <= 10),
    );
    ok(!r.rest || seconds(r.rest));
  }
  check(prev.day === p.days && p.rows.some((r) => !restRow(r)));
  return p;
}
export function csvBlock(b, original = false) {
  const list = [];
  if (b && original) list.push(...b.source.rows);
  else if (b) {
    const slots = b.plan.slots,
      first = slots[0].date;
    for (let i = 0; i < 366 && plus(first, i) <= slots.at(-1).date; i++) {
      const s = slots.find((v) => v.date === plus(first, i));
      if (!s)
        list.push({
          day: i + 1,
          stage: 1,
          session: "Recovery",
          exercise: "Recovery",
          order: "1",
          role: "rest",
          sets: 0,
          reps: "",
        });
      else
        for (const r of rows(b, s)) {
          const w = s.weights[r.order];
          list.push({
            ...r,
            day: i + 1,
            ...(w != null
              ? { load: w, unit: "kg", base: "", percent: null }
              : {}),
          });
        }
    }
    check(
      plus(first, 365) >= slots.at(-1).date,
      "Export the original or use a full JSON backup for blocks over 366 days.",
    );
  }
  return Papa.unparse([
    fields,
    ...list.map((r) =>
      fields.map((k) => String(r[k] ?? "").replace(/^(?=\s*[=+@-])/, "'")),
    ),
  ]);
}
function simple(table, mode) {
  const header = table.shift();
  check(
    [fields.join(), fields.slice(0, 13).join()].includes(header?.join()),
    "Use the blank Block CSV headers.",
  );
  const g = table.map((row, i) => {
    check(
      row.length <= header.length &&
        row.every((v) => v.length <= 1024 && !v.trim().startsWith("=")),
      "Row " + (i + 2) + " · values only",
    );
    const r = Object.fromEntries(
      fields.map((k, j) => [k, (row[j] || "").trim()]),
    );
    for (const k of ["day", "stage", "sets", "percent", "load"])
      r[k] = r[k] ? Number(r[k].replace(",", ".")) : null;
    r.base = r.base.toLowerCase();
    r.unit = r.unit.toLowerCase();
    return r;
  });
  return {
    schema: 1,
    mode,
    days: g.at(-1)?.day,
    rotationDays: mode === "powerlifting" ? 7 : 8,
    rows: g,
    custom: true,
  };
}
function workbook(bytes, mode) {
  let size = 0;
  const files = unzipSync(bytes, {
    filter: (f) => {
      if (
        !/^xl\/(workbook.xml|_rels\/workbook.xml.rels|sharedStrings.xml|worksheets\/sheet\d+\.xml)$/.test(
          f.name,
        )
      )
        return false;
      check((size += f.originalSize) <= 16000000, "Workbook too large");
      return true;
    },
  });
  const xml = (path) => {
    check(Object.hasOwn(files, "xl/" + path), "Missing sheet");
    const text = strFromU8(files["xl/" + path]);
    check(!/<!DOCTYPE|<!ENTITY/i.test(text));
    const doc = new DOMParser().parseFromString(text, "application/xml");
    check(!doc.querySelector("parsererror"));
    return doc;
  };
  const list = (el, k) => Array.from(el.getElementsByTagNameNS("*", k));
  const strs = files["xl/sharedStrings.xml"]
    ? list(xml("sharedStrings.xml"), "si").map((x) => x.textContent)
    : [];
  const rel = new Map(
    list(xml("_rels/workbook.xml.rels"), "Relationship").map((x) => [
      x.getAttribute("Id"),
      x.getAttribute("Target").replace(/^\/?xl\//, ""),
    ]),
  );
  const sheets = new Map(
    list(xml("workbook.xml"), "sheet").map((x) => [
      x.getAttribute("name"),
      rel.get(x.getAttribute("r:id")),
    ]),
  );
  const sheet = (name) =>
    Object.fromEntries(
      list(xml(sheets.get(name)), "c").map((c) => {
        const v = list(c, "v")[0]?.textContent || "",
          t = c.getAttribute("t");
        return [
          c.getAttribute("r"),
          list(c, "f").length
            ? "=" + list(c, "f")[0].textContent
            : t === "s"
              ? strs[+v]
              : t === "inlineStr"
                ? c.textContent
                : v,
        ];
      }),
    );
  if (sheets.has("Block")) {
    const cells = sheet("Block");
    check(
      Object.keys(cells).every(
        (k) => /^[A-O]\d+$/.test(k) && +k.slice(1) <= 2001,
      ),
    );
    const lines = Array.from({ length: 2001 }, (_, i) =>
      fields.map((_, j) => cells[col(j) + (i + 1)] || ""),
    );
    for (const l of lines) while (l.length && !l.at(-1)) l.pop();
    return simple(
      lines.filter((l) => l.length),
      mode,
    );
  }
  const m = modes.find((k) =>
    ["table", "log", "setup"].every((n) => sheets.has(data.layouts[k][n])),
  );
  check(
    m,
    "Use a values-only sheet named Block or an original Android workbook.",
  );
  const layout = data.layouts[m],
    t = sheet(layout.table),
    l = sheet(layout.log),
    s = sheet(layout.setup),
    p = data.programs[m],
    bb = m === "bodybuilding",
    rows = [];
  const cell = (o, k) => {
    const v = (o[k] || "").trim();
    check(!v.startsWith("="), k + " · enter a value");
    return v;
  };
  layout.headers.forEach((g, i) =>
    g.forEach((v, j) =>
      check(
        ((i ? l : t)[col(j) + "4"] || "") === v,
        "Workbook headers changed",
      ),
    ),
  );
  const end = Math.max(...layout.lines.map((x) => x.i));
  check(
    !Object.keys(l).some((k) => /^D\d+$/.test(k) && +k.slice(1) > end && l[k]),
    "Use Block format for additional exercises",
  );
  for (let day = 1; day <= p.days; day++) {
    const stage = Math.floor((day - 1) / (bb ? 7 : p.rotationDays)) + 1;
    for (const line of layout.lines.filter(
      (v) => v.day === ((day - 1) % p.rotationDays) + 1,
    )) {
      const { i, j } = line;
      const edit = (k) =>
        (l[k + i] || "") === (line.logCells[k] ?? "") ? null : cell(l, k + i);
      const table = (k) =>
        j && (t[k + j] || "") !== (line.tableCells[k] ?? "")
          ? cell(t, k + j)
          : null;
      const group = p.rows.filter(
        (r) =>
          r.order === line.order &&
          (r.day - 1) % p.rotationDays === line.day - 1,
      );
      const r = {
        ...(group.find((r) => r.day === day) || group[0]),
        day,
        stage,
        session: cell(l, "B" + i),
        order: cell(l, "C" + i),
        exercise: edit("D") ?? table("C") ?? line.original,
      };
      check(
        ![edit("A"), edit("E"), table("A")].some((v) => v != null),
        "Use Block format to change the split",
      );
      if (!restRow(r)) {
        if (bb) {
          check(edit("G") == null, "Edit the weekly sets table");
          r.sets = Number(cell(t, col(5 + stage) + j));
          r.reps = dash(edit("H") ?? table("F") ?? r.reps);
          r.cue = edit("K") ?? r.cue;
          r.rir = cell(s, "G" + (stage + 5)).replace(/ RIR$/, "");
        } else if (j) {
          check(
            ["F", "G", "H"].every((k) => edit(k) == null),
            "Edit the progression table",
          );
          const c = 5 + 4 * (stage - 1);
          r.sets = Number(cell(t, col(c) + j));
          r.reps = cell(t, col(c + 1) + j);
          r.percent = Number((+cell(t, col(c + 2) + j) * 100).toFixed(8));
          r.role = table("D") ?? r.role;
        } else {
          check(edit("H") == null);
          r.sets = Number(edit("F") ?? r.sets);
          r.reps = dash(edit("G") ?? r.reps);
        }
        if (r.sets === 0) continue;
        r.rest = edit("J") ?? (!bb ? table("E") : null) ?? r.rest;
        r.rir = dash((edit("I") ?? r.rir ?? "").replace(/ RIR$/, ""));
      }
      rows.push(r);
    }
  }
  return {
    ...p,
    rows,
    inputs: bb
      ? {}
      : Object.fromEntries(
          Object.keys(lifts)
            .map((k, i) => [k, +cell(s, "B" + (6 + i))])
            .filter(([, v]) => v > 0),
        ),
    step: bb ? null : +cell(s, "B10"),
  };
}
export function readBlock(bytes, mode, list) {
  check(bytes.length < 5000000, "Maximum file size 5 MB");
  if (bytes[0] === 80 && bytes[1] === 75)
    return mapProgram(validateSource(workbook(bytes, mode)), list);
  const csv = Papa.parse(
    new TextDecoder("utf-8", { fatal: true }).decode(bytes),
    { delimiter: ",", skipEmptyLines: "greedy" },
  );
  check(!csv.errors.length, "Invalid CSV");
  return mapProgram(validateSource(simple(csv.data, mode)), list);
}
