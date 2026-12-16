// Process the Apple Health XML stream locally. Ignore all records except step counts and body mass.
export function healthReader() {
  let tail = "";
  const byDay = new Map();
  const attr = (s, k) => s.match(new RegExp(" " + k + '="([^"]*)"'))?.[1];
  return {
    push(chunk) {
      const text = tail + chunk;
      let i = 0;
      while ((i = text.indexOf("<Record ", i)) !== -1) {
        const end = text.indexOf(">", i);
        if (end < 0) {
          tail = text.slice(i).slice(-65536);
          return;
        }
        const row = text.slice(i, end);
        i = end + 1;
        const type = attr(row, "type");
        if (
          ![
            "HKQuantityTypeIdentifierStepCount",
            "HKQuantityTypeIdentifierBodyMass",
          ].includes(type)
        )
          continue;
        const time = attr(row, "startDate"),
          date = time?.slice(0, 10),
          value = Number(attr(row, "value"));
        if (
          !date ||
          !/^\d{4}-\d\d-\d\d$/.test(date) ||
          !Number.isFinite(value) ||
          value <= 0
        )
          continue;
        const item = byDay.get(date) || { steps: new Map() };
        if (type.endsWith("StepCount")) {
          const source = attr(row, "sourceName") || "Other";
          item.steps.set(source, (item.steps.get(source) || 0) + value);
        } else if (!item.time || time > item.time) {
          const unit = attr(row, "unit");
          if (["lb", "kg", "st"].includes(unit)) {
            item.w = value * { lb: 0.45359237, kg: 1, st: 6.35029318 }[unit];
            item.time = time;
          }
        }
        byDay.set(date, item);
      }
      tail = text.slice(-8);
    },
    result() {
      return [...byDay].map(([day, x]) => ({
        day,
        ...(x.w ? { w: Math.round(x.w * 100) / 100 } : {}),
        ...(x.steps.size
          ? { steps: Math.round(Math.max(...x.steps.values())) }
          : {}),
      }));
    },
  };
}
