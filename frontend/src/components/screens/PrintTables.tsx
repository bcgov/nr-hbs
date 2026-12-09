import { Button } from '@carbon/react';
import { Printer } from '@carbon/icons-react';
import { useState, type FC } from 'react';

import type { ColumnDef, DetailTable } from '@/screens/types';
import type { Row } from '@/services/screens';

import { formatValue } from './format';
import { useScreenApi } from './screenApi';
import { paramsFrom } from './TotalsRow';

interface PrintTablesProps {
  /** Printed heading: the screen and tab, e.g. "Detail Scale Return — History". */
  title: string;
  /** The record's identifying fields, printed above the tables. */
  header: { label: string; value: string }[];
  tables: (DetailTable & { title: string })[];
  record: Row;
}

const esc = (s: string): string =>
  s.replace(/&/g, '&amp;').replace(/</g, '&lt;').replace(/>/g, '&gt;').replace(/"/g, '&quot;');

/** Columns that print: links and download cells have nothing to put on paper. */
const printable = (columns: ColumnDef[]) => columns.filter((c) => c.format !== 'download' && c.key !== 'actions');

const tableHtml = (t: DetailTable & { title: string }, rows: Row[]): string => {
  const cols = printable(t.columns);
  const head = cols.map((c) => `<th>${esc(c.header)}</th>`).join('');
  const body = rows.length
    ? rows
        .map((r) => `<tr>${cols.map((c) => `<td>${esc(formatValue(r[c.key], c.format))}</td>`).join('')}</tr>`)
        .join('')
    : `<tr><td colspan="${cols.length}">No records.</td></tr>`;
  return `<h2>${esc(t.title)} (${rows.length})</h2><table><thead><tr>${head}</tr></thead><tbody>${body}</tbody></table>`;
};

/**
 * "Print" for a detail tab holding several tables (the combined History tab): every row of
 * every table — not the page of ten the screen shows — under the record's identifiers, in a
 * print window. The browser's print dialog also offers "Save as PDF".
 */
const PrintTables: FC<PrintTablesProps> = ({ title, header, tables, record }) => {
  const api = useScreenApi();
  const [busy, setBusy] = useState(false);

  const print = async () => {
    // Opened in the click itself, so pop-up blockers allow it; filled once the rows arrive.
    const win = window.open('', '_blank');
    if (!win) return;
    win.document.title = title;
    win.document.body.textContent = 'Preparing…';
    setBusy(true);
    try {
      const all = await Promise.all(tables.map((t) => api.listQuery(t.query, paramsFrom(t.params, record))));
      const meta = header.map((h) => `<div><span>${esc(h.label)}</span>${esc(h.value)}</div>`).join('');
      const printed = new Date().toLocaleString('en-CA', { timeZone: 'America/Vancouver' });
      win.document.open();
      win.document.write(`<!DOCTYPE html><html><head><meta charset="utf-8"><title>${esc(title)}</title><style>
        body { font: 12px/1.4 'BC Sans', 'IBM Plex Sans', Arial, sans-serif; margin: 24px; color: #161616; }
        h1 { font-size: 18px; margin: 0 0 8px; } h2 { font-size: 14px; margin: 20px 0 6px; }
        .meta { display: flex; flex-wrap: wrap; gap: 4px 24px; margin-bottom: 8px; }
        .meta span { display: block; font-size: 10px; color: #525252; }
        table { border-collapse: collapse; width: 100%; }
        th, td { border: 1px solid #c6c6c6; padding: 3px 6px; text-align: left; vertical-align: top; }
        th { background: #e0e0e0; } tr { break-inside: avoid; } thead { display: table-header-group; }
        .printed { margin-top: 16px; font-size: 10px; color: #525252; }
      </style></head><body><h1>${esc(title)}</h1><div class="meta">${meta}</div>${tables
        .map((t, i) => tableHtml(t, all[i]))
        .join('')}<p class="printed">Printed ${esc(printed)} (Pacific Time)</p></body></html>`);
      win.document.close();
      win.focus();
      win.print();
    } catch (e) {
      win.document.body.textContent = `Could not prepare the printout: ${(e as Error).message}`;
    } finally {
      setBusy(false);
    }
  };

  return (
    <Button kind="tertiary" size="sm" renderIcon={Printer} disabled={busy} onClick={() => void print()}>
      {busy ? 'Preparing…' : 'Print'}
    </Button>
  );
};

export default PrintTables;
