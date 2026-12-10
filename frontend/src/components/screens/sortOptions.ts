/**
 * Every drop-down lists its choices alphabetically (blank / "All" / "Choose…" stays first, as
 * the caller renders it). Numbers sort as numbers ("Area 2" before "Area 10"); a list of plain
 * numbers (sampling years, for instance) keeps the order it was given in, latest first.
 */
const collator = new Intl.Collator('en-CA', { numeric: true, sensitivity: 'base' });
const NUMBER = /^\s*-?\d+(?:[.,]\d+)?\s*$/;

export function alphabetical<T>(items: readonly T[], label: (item: T) => string): T[] {
  if (items.length > 0 && items.every((i) => NUMBER.test(label(i)))) return [...items];
  return [...items].sort((a, b) => collator.compare(label(a), label(b)));
}
