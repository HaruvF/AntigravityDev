export const colors = {
  Cyan: "#00f0ff",
  Pink: "#ff69b4",
  Yellow: "#fcee0a",
  Purple: "#c391ff",
  White: "#ffffff",
};
export function cyberPalette(name) {
  const color = colors[name] || colors.Cyan;
  const channels = color
    .slice(1)
    .match(/../g)
    .map((s) => parseInt(s, 16));
  function mix(amount, base = [8, 9, 13]) {
    return (
      "#" +
      channels
        .map((v, i) =>
          Math.round(base[i] + (v - base[i]) * amount)
            .toString(16)
            .padStart(2, "0"),
        )
        .join("")
    );
  }
  return {
    "--a": color,
    "--btn": color,
    "--on": "#08090d",
    "--bg": mix(0.035),
    "--panel": mix(0.1),
    "--soft": mix(0.15),
    "--line": mix(0.38),
    "--second": mix(0.62, [255, 255, 255]),
    "--ink": mix(0.08, [255, 255, 255]),
    "--muted": mix(0.2, [168, 171, 180]),
    "--deep": mix(0.065),
    "--raised": mix(0.22),
  };
}
