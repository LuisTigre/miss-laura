/** z-index of a stacked sheet at `level` (0 = first sheet); each level sits above the one below. Confirm dialogs use 1000. */
export function sheetZ(level: number): number {
  return 150 + level * 10;
}
