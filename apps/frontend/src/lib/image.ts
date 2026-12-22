/** Shrinks a picked photo in the browser before upload: WebP, at most {@code maxWidth} x {@code maxHeight}, cropped when asked. */
export async function prepareImage(
  file: File,
  { maxWidth, maxHeight, crop }: { maxWidth: number; maxHeight: number; crop?: number },
): Promise<Blob> {
  if (!file.type.startsWith('image/')) throw new Error('Choose a picture (JPG, PNG or WebP).');
  const bitmap = await createImageBitmap(file).catch(() => {
    throw new Error('This picture cannot be read. Try a JPG or PNG.');
  });
  // Optional crop to a width:height ratio, centred (e.g. 1 for a square logo, 3 for a wide cover).
  let sx = 0;
  let sy = 0;
  let sw = bitmap.width;
  let sh = bitmap.height;
  if (crop) {
    if (sw / sh > crop) {
      sw = Math.round(sh * crop);
      sx = Math.round((bitmap.width - sw) / 2);
    } else {
      sh = Math.round(sw / crop);
      sy = Math.round((bitmap.height - sh) / 2);
    }
  }
  const scale = Math.min(1, maxWidth / sw, maxHeight / sh);
  const canvas = document.createElement('canvas');
  canvas.width = Math.max(1, Math.round(sw * scale));
  canvas.height = Math.max(1, Math.round(sh * scale));
  const ctx = canvas.getContext('2d');
  if (!ctx) throw new Error('This browser cannot prepare the picture.');
  ctx.drawImage(bitmap, sx, sy, sw, sh, 0, 0, canvas.width, canvas.height);
  bitmap.close();
  const blob = await new Promise<Blob | null>((resolve) => canvas.toBlob(resolve, 'image/webp', 0.86));
  if (!blob || blob.type !== 'image/webp') {
    // Older Safari cannot write WebP; JPEG is accepted too.
    const jpeg = await new Promise<Blob | null>((resolve) => canvas.toBlob(resolve, 'image/jpeg', 0.88));
    if (!jpeg) throw new Error('This browser cannot prepare the picture.');
    return jpeg;
  }
  return blob;
}
