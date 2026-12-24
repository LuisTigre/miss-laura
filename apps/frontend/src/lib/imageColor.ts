/** Finds the colour that stands out in a picture, as the starting brand colour from a logo or a cover. */

const HUE_GROUPS = 18;
/** Below this difference between the strongest and weakest channel a colour reads as white, grey or black. */
const MIN_CHROMA = 40;
/** A colour must cover this share of the visible picture, so edges and compression noise do not count. */
const MIN_SHARE = 0.01;

interface Bucket {
  count: number;
  r: number;
  g: number;
  b: number;
}

type Rgb = [number, number, number];

function hue([r, g, b]: Rgb): number {
  const max = Math.max(r, g, b);
  const chroma = max - Math.min(r, g, b);
  if (max === r) return ((g - b) / chroma + 6) % 6;
  if (max === g) return (b - r) / chroma + 2;
  return (r - g) / chroma + 4;
}

const hex = (rgb: Rgb) => `#${rgb.map((v) => v.toString(16).padStart(2, '0')).join('')}`;

/** The main colour (#rrggbb) of RGBA pixels, or null for a black, white or grey picture. */
export function dominantColor(pixels: Uint8ClampedArray): string | null {
  const groups = Array.from({ length: HUE_GROUPS }, () => ({ weight: 0, count: 0, buckets: new Map<number, Bucket>() }));
  let visible = 0;
  for (let i = 0; i < pixels.length; i += 4) {
    if (pixels[i + 3] < 128) continue;
    visible++;
    const rgb: Rgb = [pixels[i], pixels[i + 1], pixels[i + 2]];
    const chroma = Math.max(...rgb) - Math.min(...rgb);
    if (chroma < MIN_CHROMA) continue;
    const group = groups[Math.floor((hue(rgb) / 6) * HUE_GROUPS) % HUE_GROUPS];
    group.count++;
    // Vivid colours count for more than dull ones: a small bright mark beats a beige background.
    group.weight += chroma / 255;
    const key = ((rgb[0] >> 5) << 6) | ((rgb[1] >> 5) << 3) | (rgb[2] >> 5);
    const bucket = group.buckets.get(key) ?? { count: 0, r: 0, g: 0, b: 0 };
    bucket.count++;
    bucket.r += rgb[0];
    bucket.g += rgb[1];
    bucket.b += rgb[2];
    group.buckets.set(key, bucket);
  }
  const [strongest] = groups.filter((g) => g.count > 0 && g.count >= visible * MIN_SHARE).sort((a, b) => b.weight - a.weight);
  if (!strongest) return null;
  const top = [...strongest.buckets.values()].reduce((a, b) => (b.count > a.count ? b : a));
  return hex([top.r, top.g, top.b].map((v) => Math.round(v / top.count)) as Rgb);
}

/** The main colour of a picture. Only a starting point, so a picture that cannot be read gives null instead of an error. */
export async function imageColor(image: Blob): Promise<string | null> {
  try {
    const bitmap = await createImageBitmap(image);
    const scale = Math.min(1, 96 / Math.max(bitmap.width, bitmap.height));
    const canvas = document.createElement('canvas');
    canvas.width = Math.max(1, Math.round(bitmap.width * scale));
    canvas.height = Math.max(1, Math.round(bitmap.height * scale));
    const ctx = canvas.getContext('2d', { willReadFrequently: true });
    if (!ctx) return null;
    ctx.drawImage(bitmap, 0, 0, canvas.width, canvas.height);
    bitmap.close();
    return dominantColor(ctx.getImageData(0, 0, canvas.width, canvas.height).data);
  } catch {
    return null;
  }
}
