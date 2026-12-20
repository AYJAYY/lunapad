// SVG versions of the app's drawn icons (ui/theme/LunaLogo.kt and friends).

let uid = 0;

/** The Lunapad mark: glossy orb with a crescent moon, and a tilted notepad in front. Colours follow the scheme. */
export function logoSvg(size = 28) {
  const id = `lg${++uid}`;
  return `<svg width="${size}" height="${size}" viewBox="0 0 100 100" aria-hidden="true">
  <defs>
    <radialGradient id="${id}o" cx="28%" cy="22%" r="85%"><stop offset="0" stop-color="var(--t0)"/><stop offset=".5" stop-color="var(--t2)"/><stop offset="1" stop-color="var(--t4)"/></radialGradient>
    <linearGradient id="${id}m" x1="0" y1="0" x2="1" y2="1"><stop offset="0" stop-color="#FFFCE8"/><stop offset="1" stop-color="#F5D86A"/></linearGradient>
    <linearGradient id="${id}g" x1="0" y1="0" x2="0" y2="1"><stop offset="0" stop-color="#fff" stop-opacity=".7"/><stop offset="1" stop-color="#fff" stop-opacity="0"/></linearGradient>
    <radialGradient id="${id}s"><stop offset="0" stop-color="#000" stop-opacity=".33"/><stop offset="1" stop-color="#000" stop-opacity="0"/></radialGradient>
    <mask id="${id}k"><rect width="100" height="100" fill="#fff"/><circle cx="49" cy="37.8" r="16.8" fill="#000"/></mask>
  </defs>
  <ellipse cx="46" cy="86" rx="36" ry="8" fill="url(#${id}s)"/>
  <circle cx="42" cy="42" r="36" fill="url(#${id}o)" stroke="var(--title-edge)" stroke-opacity=".8" stroke-width="2.5"/>
  <circle cx="39.1" cy="42.7" r="19.8" fill="url(#${id}m)" mask="url(#${id}k)"/>
  <ellipse cx="42" cy="25.1" rx="25.2" ry="16.2" fill="url(#${id}g)"/>
  <g transform="rotate(12 74 72)">
    <rect x="58" y="52.5" width="36" height="44" rx="3" fill="#000" opacity=".25"/>
    <rect x="56" y="50" width="36" height="44" rx="3" fill="#F7F8FB" stroke="#7C8396" stroke-width="1.8"/>
    <rect x="56" y="55.3" width="36" height="4.4" fill="var(--accent)"/>
    <path d="M61.4 67.6h25.2M61.4 75.1h25.2M61.4 82.6h16.2" stroke="#9DB3D9" stroke-width="2"/>
    <circle cx="63.9" cy="50" r="3" fill="none" stroke="#9A9FAD" stroke-width="1.6"/>
    <circle cx="74" cy="50" r="3" fill="none" stroke="#9A9FAD" stroke-width="1.6"/>
    <circle cx="84.1" cy="50" r="3" fill="none" stroke="#9A9FAD" stroke-width="1.6"/>
  </g>
</svg>`;
}

/** Small document icon for list rows. */
export const docIcon = `<svg class="doc-icon" width="20" height="24" viewBox="0 0 22 26" aria-hidden="true">
  <path d="M1 1h14l6 6v18H1z" fill="var(--content)" stroke="#8C93A4"/>
  <path d="M15 1v6h6" fill="none" stroke="#8C93A4"/>
  <path d="M4.4 11h13.2" stroke="var(--accent)" stroke-width="1.5"/>
  <path d="M4.4 15h13.2M4.4 19.2h8.8" stroke="var(--accent)" stroke-opacity=".45" stroke-width="1.5"/>
</svg>`;

export const pinIcon = `<svg width="14" height="14" viewBox="0 0 14 14" aria-hidden="true">
  <path d="M7 7v7" stroke="#6D6D6D" stroke-width="1.5" stroke-linecap="round"/>
  <circle cx="7" cy="5.2" r="4.2" fill="var(--accent)"/><circle cx="5.9" cy="4" r="1.5" fill="#fff" opacity=".6"/>
</svg>`;

export const closeGlyph = `<svg viewBox="0 0 10 10"><path d="M2 2l6 6M8 2l-6 6" stroke="currentColor" stroke-width="2" stroke-linecap="round"/></svg>`;
export const menuGlyph = `<svg viewBox="0 0 10 10"><path d="M1.5 2.5h7M1.5 5h7M1.5 7.5h7" stroke="currentColor" stroke-width="1.4" stroke-linecap="round"/></svg>`;
export const backGlyph = `<svg width="30" height="30" viewBox="0 0 30 30" aria-hidden="true">
  <defs><linearGradient id="bk" x1="0" y1="0" x2="0" y2="1"><stop offset="0" stop-color="#8DE08D"/><stop offset=".5" stop-color="#3AA53A"/><stop offset="1" stop-color="#237D23"/></linearGradient></defs>
  <circle cx="15" cy="15.6" r="13" fill="#000" opacity=".3"/><circle cx="15" cy="15" r="13" fill="url(#bk)" stroke="#1A631A"/>
  <ellipse cx="15" cy="8.5" rx="8" ry="4.6" fill="#fff" opacity=".4"/>
  <path d="M21.5 15H10M14.5 10l-5 5 5 5" fill="none" stroke="#fff" stroke-width="3" stroke-linecap="round" stroke-linejoin="round"/>
</svg>`;

/** Message box icons: info, warning, error. */
export function messageIcon(kind) {
  if (kind === 'error') return `<svg class="icon" viewBox="0 0 32 32"><circle cx="16" cy="16" r="14" fill="#D9312B" stroke="#8E1410"/><ellipse cx="16" cy="9" rx="9" ry="5" fill="#fff" opacity=".35"/><path d="M11 11l10 10M21 11l-10 10" stroke="#fff" stroke-width="3.2" stroke-linecap="round"/></svg>`;
  if (kind === 'warning') return `<svg class="icon" viewBox="0 0 32 32"><path d="M16 3l14 26H2z" fill="#F7CF2E" stroke="#8A6D00" stroke-linejoin="round"/><path d="M16 12v8" stroke="#000" stroke-width="3" stroke-linecap="round"/><circle cx="16" cy="24.5" r="1.8"/></svg>`;
  return `<svg class="icon" viewBox="0 0 32 32"><circle cx="16" cy="16" r="14" fill="#2E6FDB" stroke="#fff" stroke-width="2"/><circle cx="16" cy="9.5" r="2.2" fill="#fff"/><path d="M16 14v10" stroke="#fff" stroke-width="3.6" stroke-linecap="round"/></svg>`;
}

/** Tray icon for the sync state: two arrows in a circle, coloured by state. */
export function syncIcon(state) {
  const color = { ok: '#3FBF3F', busy: '#F7CF2E', offline: '#9A9A9A', error: '#E35B33' }[state] || '#9A9A9A';
  return `<svg class="sync" viewBox="0 0 16 16" aria-hidden="true">
    <circle cx="8" cy="8" r="7.2" fill="${color}" stroke="rgba(0,0,0,.45)"/>
    <path d="M4.3 7.2a3.8 3.8 0 0 1 6.6-2.1M11.7 8.8a3.8 3.8 0 0 1-6.6 2.1" fill="none" stroke="#fff" stroke-width="1.5" stroke-linecap="round"/>
    <path d="M11.6 3.2v2.6H9M4.4 12.8v-2.6H7" fill="none" stroke="#fff" stroke-width="1.5" stroke-linecap="round" stroke-linejoin="round"/>
  </svg>`;
}

/** The favicon: the mark in Luna Blue, standalone. */
export function faviconHref() {
  const svg = logoSvg(64)
    .replaceAll('var(--t0)', '#3D95FF').replaceAll('var(--t2)', '#0058EE').replaceAll('var(--t4)', '#0044D0')
    .replaceAll('var(--title-edge)', '#0031A8').replaceAll('var(--accent)', '#1F5FD6');
  return 'data:image/svg+xml,' + encodeURIComponent(svg.replace('<svg ', '<svg xmlns="http://www.w3.org/2000/svg" '));
}

/** Start menu: a document with a green plus. */
export const newNoteIcon = `<svg viewBox="0 0 26 26" aria-hidden="true">
  <path d="M3 2h12l5 5v17H3z" fill="#fff" stroke="#7C8396"/><path d="M15 2v5h5" fill="#E8ECF4" stroke="#7C8396"/>
  <path d="M6 11h10M6 14.5h10M6 18h6" stroke="var(--accent)" stroke-opacity=".6" stroke-width="1.4"/>
  <circle cx="19" cy="19" r="6" fill="#3A9A3A" stroke="#1E6B1E"/><path d="M19 15.6v6.8M15.6 19h6.8" stroke="#fff" stroke-width="2.2" stroke-linecap="round"/>
</svg>`;

/** Start menu: Display Properties, a little monitor showing a wallpaper. */
export const displayIcon = `<svg viewBox="0 0 26 26" aria-hidden="true">
  <rect x="2" y="3" width="22" height="16" rx="2" fill="#D9D6CC" stroke="#6E6A60"/>
  <rect x="4" y="5" width="18" height="12" fill="#5C9CEB"/><path d="M4 17v-4c4-3 9-3 18 0v4z" fill="#58A33C"/>
  <path d="M10 19h6l1 4H9z" fill="#BDB9AE" stroke="#6E6A60"/>
</svg>`;
