import { ComboChart, ScaleTypes, ScatterChart, SimpleBarChart } from '@carbon/charts-react';
import type { FC } from 'react';

import { useTheme } from '@/context/theme/useTheme';
import type { ChartDef } from '@/screens/types';
import type { Row } from '@/services/screens';

import '@carbon/charts-react/styles.css';

/** One plotted point in Carbon Charts' tabular data format. */
interface Point {
  group: string;
  key: string | number | Date;
  value: number;
}

const toNumber = (v: unknown): number | null => {
  if (v === null || v === undefined || v === '') return null;
  const n = Number(v);
  return Number.isFinite(n) ? n : null;
};

const xValue = (v: unknown, scale: ChartDef['x']['scale']): string | number | Date | null => {
  if (v === null || v === undefined || v === '') return null;
  if (scale === 'linear') return toNumber(v);
  if (scale === 'time') {
    const d = new Date(String(v));
    return Number.isNaN(d.getTime()) ? null : d;
  }
  return String(v);
};

/** The chart's rows as Carbon Charts points: one group per series. */
export const chartPoints = (chart: ChartDef, rows: Row[]): Point[] => {
  const points: Point[] = [];
  for (const s of chart.series) {
    const total = chart.percentOfTotal ? rows.reduce((t, r) => t + (toNumber(r[s.key]) ?? 0), 0) : 0;
    for (const r of rows) {
      const key = xValue(r[chart.x.key], chart.x.scale);
      const raw = toNumber(r[s.key]);
      if (key === null || raw === null) continue;
      const value = chart.percentOfTotal ? (total ? Math.round((raw / total) * 10000) / 100 : 0) : raw;
      points.push({ group: s.label, key, value });
    }
  }
  // Lines join their points in order: on a date or number axis, put them in axis order.
  if (chart.x.scale === 'linear' || chart.x.scale === 'time') {
    points.sort((a, b) => Number(a.key) - Number(b.key));
  }
  return points;
};

const SCALE: Record<NonNullable<ChartDef['x']['scale']>, ScaleTypes> = {
  labels: ScaleTypes.LABELS,
  linear: ScaleTypes.LINEAR,
  time: ScaleTypes.TIME,
};

/**
 * Carbon Charts drawing of a {@link ChartDef}. Loaded lazily (ScreenChart), so
 * the chart library is only fetched by the pages that show a chart.
 */
const ChartView: FC<{ chart: ChartDef; rows: Row[] }> = ({ chart, rows }) => {
  const { theme } = useTheme();
  const data = chartPoints(chart, rows);
  const percent = chart.percentOfTotal || chart.y.format === 'percent';
  const scale = chart.x.scale ?? 'labels';
  const options = {
    title: chart.title,
    height: '320px',
    theme,
    toolbar: { enabled: false },
    legend: { enabled: chart.series.length > 1 },
    axes: {
      left: {
        mapsTo: 'value',
        title: chart.y.label,
        ...(percent ? { ticks: { formatter: (v: number | Date) => `${v}%` } } : {}),
      },
      bottom: { mapsTo: 'key', title: chart.x.label, scaleType: SCALE[scale] },
    },
  };

  if (chart.kind === 'bar') return <SimpleBarChart data={data} options={options} />;
  if (chart.kind === 'scatter') return <ScatterChart data={data} options={options} />;
  const lines = chart.series.filter((s) => s.line).map((s) => s.label);
  const dots = chart.series.filter((s) => !s.line).map((s) => s.label);
  return (
    <ComboChart
      data={data}
      options={{
        ...options,
        comboChartTypes: [
          { type: 'scatter', correspondingDatasets: dots },
          { type: 'line', correspondingDatasets: lines },
        ],
      }}
    />
  );
};

export default ChartView;
