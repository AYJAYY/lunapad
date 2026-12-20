// Editor toolbar icons, from shared/tool-icons.json (also drawn by the Android app's ToolIcons.kt).
// Keep in step with shared/tool-icons.json (server/test/icons.test.js checks).
export const ICONS = {
  undo: [["s","M6 9.5h8.5a5 5 0 0 1 0 10H9"],["f","M2.5 9.5 8 4.8v9.4z"]],
  redo: [["s","M18 9.5H9.5a5 5 0 0 0 0 10H15"],["f","M21.5 9.5 16 4.8v9.4z"]],
  code: [["s","M8 7l-5 5 5 5M16 7l5 5-5 5"],["t","M13.6 5l-3.2 14"]],
  link: [["s","M10 14l4-4"],["s","M8.3 11.7l-2.1 2.1a3.2 3.2 0 0 0 4.5 4.5l2.1-2.1"],["s","M15.7 12.3l2.1-2.1a3.2 3.2 0 0 0-4.5-4.5l-2.1 2.1"]],
  bullet: [["f","M3.6 6a1.8 1.8 0 1 0 3.6 0a1.8 1.8 0 1 0-3.6 0M3.6 12a1.8 1.8 0 1 0 3.6 0a1.8 1.8 0 1 0-3.6 0M3.6 18a1.8 1.8 0 1 0 3.6 0a1.8 1.8 0 1 0-3.6 0"],["s","M10.5 6H21M10.5 12H21M10.5 18H21"]],
  numbered: [["t","M4.4 4.6 5.9 3.6V8.4M4.6 8.4h2.6"],["t","M4.2 10.5a1.5 1.5 0 0 1 2.9.5c0 1-2.9 2.6-2.9 2.6h3.1"],["t","M4.3 15.9h2.8l-1.5 1.7a1.4 1.4 0 1 1-1.4 2.1"],["s","M10.5 6H21M10.5 12H21M10.5 18H21"]],
  check: [["t","M3.5 4.5h5.5v5.5H3.5zM3.5 14h5.5v5.5H3.5z"],["g","M4.6 7l1.7 1.8L10.6 3.6"],["s","M12.5 7.2H21M12.5 16.8H21"]],
  quote: [["f","M3 13.5c0-4.6 2.3-7.8 6.5-8.8v2.7c-2 .8-3 2.2-3.2 4.1h3.2V18H3zM13 13.5c0-4.6 2.3-7.8 6.5-8.8v2.7c-2 .8-3 2.2-3.2 4.1h3.2V18H13z"]],
  table: [["h","M3 4.5h18v5H3z"],["t","M3 4.5h18v15H3zM3 9.5h18M3 14.5h18M9 4.5v15M15 4.5v15"]],
  addRow: [["t","M3 3.5h18v10H3zM3 8.5h18M9 3.5v10M15 3.5v10"],["g","M12 15.5v6M9 18.5h6"]],
  addCol: [["t","M2.5 3h11v18h-11zM2.5 9h11M2.5 15h11M8 3v18"],["g","M19 9v6M16 12h6"]],
  delRow: [["t","M3 3.5h18v10H3zM3 8.5h18M9 3.5v10M15 3.5v10"],["r","M9 18.5h6"]],
  delCol: [["t","M2.5 3h11v18h-11zM2.5 9h11M2.5 15h11M8 3v18"],["r","M16 12h6"]],
  delTable: [["t","M2.5 3.5h14v12h-14zM2.5 7.5h14M2.5 11.5h14M7.2 3.5v12M11.8 3.5v12"],["r","M16 16l5.5 5.5M21.5 16 16 21.5"]],
};

const STYLE = {
  s: 'fill="none" stroke="currentColor" stroke-width="2"',
  t: 'fill="none" stroke="currentColor" stroke-width="1.5"',
  f: 'fill="currentColor"',
  h: 'fill="var(--accent)" fill-opacity=".35"',
  g: 'fill="none" stroke="#2E9B2E" stroke-width="2.2"',
  r: 'fill="none" stroke="#C0281B" stroke-width="2.2"',
};

export function toolIcon(name, size = 18) {
  const parts = ICONS[name];
  if (!parts) return '';
  return `<svg width="${size}" height="${size}" viewBox="0 0 24 24" aria-hidden="true" stroke-linecap="round" stroke-linejoin="round">${
    parts.map(([k, d]) => `<path d="${d}" ${STYLE[k]}/>`).join('')}</svg>`;
}
