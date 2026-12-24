/** The business's own colour on the client pages, kept readable in light and dark mode. */

const HEX = /^#[0-9a-f]{6}$/i;

export function isHexColor(value: string | null | undefined): value is string {
  return !!value && HEX.test(value);
}

function channels(hex: string): [number, number, number] {
  return [1, 3, 5].map((i) => parseInt(hex.slice(i, i + 2), 16)) as [number, number, number];
}

function toHex([r, g, b]: [number, number, number]): string {
  return `#${[r, g, b].map((v) => Math.round(Math.min(255, Math.max(0, v))).toString(16).padStart(2, '0')).join('')}`;
}

/** Relative luminance (WCAG), 0 = black, 1 = white. */
export function luminance(hex: string): number {
  const [r, g, b] = channels(hex).map((v) => {
    const c = v / 255;
    return c <= 0.03928 ? c / 12.92 : ((c + 0.055) / 1.055) ** 2.4;
  });
  return 0.2126 * r + 0.7152 * g + 0.0722 * b;
}

export function contrast(a: string, b: string): number {
  const [hi, lo] = [luminance(a), luminance(b)].sort((x, y) => y - x);
  return (hi + 0.05) / (lo + 0.05);
}

/** Mixes the colour toward white (amount > 0) or black (amount < 0). */
function mix(hex: string, amount: number): string {
  const target = amount > 0 ? 255 : 0;
  const t = Math.abs(amount);
  return toHex(channels(hex).map((v) => v + (target - v) * t) as [number, number, number]);
}

/** Text on the colour: white on dark colours, near-black on light ones. */
export function textOn(hex: string): string {
  return contrast(hex, '#ffffff') >= contrast(hex, '#14111a') ? '#ffffff' : '#14111a';
}

/** Moves the colour toward black or white until it reads on the given background (at least 3:1, as for buttons and headings). */
export function readableOn(hex: string, background: string): string {
  const darken = luminance(background) > 0.5;
  let color = hex;
  for (let step = 0; step < 20 && contrast(color, background) < 3; step++) {
    color = mix(color, darken ? -0.08 : 0.08);
  }
  return color;
}

/** The brand colours for light and dark mode, or null to keep the app's own. */
export function brandPalette(hex: string | null | undefined) {
  if (!isHexColor(hex)) return null;
  const light = readableOn(hex.toLowerCase(), '#ffffff');
  const dark = readableOn(hex.toLowerCase(), '#0a101d');
  return { light, onLight: textOn(light), dark, onDark: textOn(dark) };
}

const STYLE_ID = 'business-brand';

/** Puts the business's colour in place of the app's on every page until called again with null. */
export function applyBrand(hex: string | null | undefined): void {
  const existing = document.getElementById(STYLE_ID);
  const palette = brandPalette(hex);
  if (!palette) {
    existing?.remove();
    return;
  }
  const style = existing ?? Object.assign(document.createElement('style'), { id: STYLE_ID });
  style.textContent =
    `:root{--brand:${palette.dark};--on-brand:${palette.onDark}}` + `:root.light{--brand:${palette.light};--on-brand:${palette.onLight}}`;
  if (!existing) document.head.appendChild(style);
}
