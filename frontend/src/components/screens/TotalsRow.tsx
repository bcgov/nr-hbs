import { TableCell, TableRow } from '@carbon/react';
import { useEffect, useMemo, useState, type FC } from 'react';

import type { ColumnDef, TotalsDef } from '@/screens/types';
import type { Row } from '@/services/screens';

import { formatValue } from './format';
import { useScreenApi } from './screenApi';

/** Query params for a totals row or chart: param → key in the source; `=x` is a literal. */
export const paramsFrom = (map: Record<string, string> | undefined, source: Row): Record<string, string> => {
  const params: Record<string, string> = {};
  for (const [p, key] of Object.entries(map ?? {})) {
    const v = key.startsWith('=') ? key.slice(1) : source[key];
    if (v !== undefined && v !== null && String(v) !== '') params[p] = String(v);
  }
  return params;
};

interface TotalsRowProps {
  totals: TotalsDef;
  columns: ColumnDef[];
  /** The record (detail table) or the searched criteria (search) the params read. */
  source: Row;
  /** Cells before the columns (a selection check box) and after them (row actions). */
  leading?: number;
  trailing?: number;
}

/**
 * The legacy totals row ("Population Totals", "Stratum Totals" …) as the last
 * row of a table: one row from its own query, each value under the column of
 * the same key, the label in `labelColumn`. Nothing shows while it loads, or if
 * the query fails or finds nothing — the table stays usable either way.
 */
const TotalsRow: FC<TotalsRowProps> = ({ totals, columns, source, leading = 0, trailing = 0 }) => {
  const api = useScreenApi();
  const [row, setRow] = useState<Row | null>(null);
  const params = useMemo(() => paramsFrom(totals.params, source), [totals.params, source]);
  const paramKey = JSON.stringify(params);
  const complete = Object.keys(params).length === Object.keys(totals.params).length;

  useEffect(() => {
    setRow(null);
    if (!complete) return;
    let cancelled = false;
    api
      .listQuery(totals.query, JSON.parse(paramKey) as Record<string, string>)
      .then((rows) => !cancelled && setRow(rows[0] ?? null))
      .catch(() => !cancelled && setRow(null));
    return () => {
      cancelled = true;
    };
  }, [api, totals.query, paramKey, complete]);

  if (!row) return null;
  const labelColumn = totals.labelColumn ?? columns[0]?.key;
  return (
    <TableRow className="hbs-table__totals">
      {Array.from({ length: leading }, (_, i) => (
        <TableCell key={`lead-${i}`} />
      ))}
      {columns.map((c) => (
        <TableCell key={c.key}>
          {c.key === labelColumn
            ? totals.label
            : row[c.key] === undefined
              ? ''
              : `${totals.captions?.[c.key] ? `${totals.captions[c.key]} ` : ''}${formatValue(row[c.key], totals.formats?.[c.key] ?? c.format)}`}
        </TableCell>
      ))}
      {Array.from({ length: trailing }, (_, i) => (
        <TableCell key={`trail-${i}`} />
      ))}
    </TableRow>
  );
};

export default TotalsRow;
