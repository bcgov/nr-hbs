import { InlineLoading } from '@carbon/react';
import { lazy, Suspense, useEffect, useMemo, useState, type FC } from 'react';

import type { ChartDef } from '@/screens/types';
import type { Row } from '@/services/screens';

import { useScreenApi } from './screenApi';
import { paramsFrom } from './TotalsRow';

const ChartView = lazy(() => import('./ChartView'));

interface ScreenChartProps {
  chart: ChartDef;
  /** The table's own rows, used when the chart has no query of its own. */
  rows?: Row[] | null;
  /** The record (detail table) or searched criteria (search) the chart's params read. */
  source: Row;
}

/**
 * A screen's chart (the legacy Cewolf graphs): its data from its own list
 * query or from the table beside it, drawn by Carbon Charts. Shows nothing
 * when there is nothing to plot.
 */
const ScreenChart: FC<ScreenChartProps> = ({ chart, rows, source }) => {
  const api = useScreenApi();
  const [own, setOwn] = useState<Row[] | null>(null);
  const params = useMemo(() => paramsFrom(chart.params, source), [chart.params, source]);
  const paramKey = JSON.stringify(params);

  useEffect(() => {
    if (!chart.query) return;
    setOwn(null);
    let cancelled = false;
    api
      .listQuery(chart.query, JSON.parse(paramKey) as Record<string, string>)
      .then((r) => !cancelled && setOwn(r))
      .catch(() => !cancelled && setOwn([]));
    return () => {
      cancelled = true;
    };
  }, [api, chart.query, paramKey]);

  const data = chart.query ? own : rows;
  if (chart.when && !chart.when.values.includes(String(source[chart.when.key] ?? ''))) return null;
  if (!data || data.length === 0) return null;
  return (
    <figure className="hbs-chart" aria-label={chart.title}>
      <Suspense fallback={<InlineLoading description="Loading chart…" />}>
        <ChartView chart={chart} rows={data} />
      </Suspense>
    </figure>
  );
};

export default ScreenChart;
