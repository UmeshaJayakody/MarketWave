"use client";

import { useEffect, useMemo, useRef, useState, type KeyboardEvent, type PointerEvent } from "react";
import { formatPrice, formatPriceShort } from "@/lib/listings/format";
import { monthIndex, monthName, runs, separate, shortMonth, yDomain } from "@/lib/search/price-history";
import type { PriceHistory, PriceHistoryMonth } from "@/lib/search/types";
import { cn } from "@/lib/utils";

type Range = "12" | "24" | "all";

const RANGES: { value: Range; label: string; months: number }[] = [
  { value: "12", label: "1 year", months: 12 },
  { value: "24", label: "2 years", months: 24 },
  { value: "all", label: "Since first listed", months: Infinity },
];

/**
 * The spec's monthly average asking price as one line over a 10% wash (the middle half of
 * asking prices), with this ad's price as a ringed dot at the latest month. Months are placed
 * by date, so a month without any such ad shows as a gap. Hover, or focus and use the arrow
 * keys, to read a month.
 */
export function PriceHistoryChart({ history }: { history: PriceHistory }) {
  const { months, currency, adPrice } = history;
  const plot = useRef<HTMLDivElement>(null);
  const [size, setSize] = useState({ width: 0, height: 0 });
  const [range, setRange] = useState<Range>("all");
  const [active, setActive] = useState<number | null>(null);

  useEffect(() => {
    const element = plot.current;
    if (!element) return;
    const observer = new ResizeObserver(([entry]) => setSize({ width: entry.contentRect.width, height: entry.contentRect.height }));
    observer.observe(element);
    return () => observer.disconnect();
  }, []);

  const last = monthIndex(months[months.length - 1].month);
  const span = last - monthIndex(months[0].month);
  const ranges = RANGES.filter((option) => option.value === "all" || span > option.months);
  const shown = useMemo(() => {
    const months_ = RANGES.find((option) => option.value === range)!.months;
    return months.filter((month) => last - monthIndex(month.month) < months_);
  }, [months, range, last]);

  const { width, height } = size;
  const narrow = width < 560;
  const margin = { top: 14, right: narrow ? 78 : 116, bottom: 30, left: narrow ? 58 : 70 };
  const first = monthIndex(shown[0].month);
  const domain = yDomain(shown, adPrice);
  const innerWidth = Math.max(1, width - margin.left - margin.right);
  const x = (month: string) => margin.left + (last === first ? innerWidth : ((monthIndex(month) - first) / (last - first)) * innerWidth);
  const y = (value: number) => margin.top + (1 - (value - domain.min) / (domain.max - domain.min)) * (height - margin.top - margin.bottom);

  const gridlines: number[] = [];
  for (let value = domain.min; value <= domain.max + 1; value += domain.step) gridlines.push(value);

  const every = last - first > 24 ? (narrow ? 12 : 6) : last - first > 12 ? (narrow ? 6 : 3) : narrow ? 3 : 2;
  const ticks: string[] = [];
  for (let index = last; index >= first; index -= every) ticks.unshift(`${Math.floor(index / 12)}-${String((index % 12) + 1).padStart(2, "0")}`);

  const latest = shown[shown.length - 1];
  // Two-line direct labels, kept apart and inside the plot (clear of the month axis).
  const [avgY, adY] = separate(y(latest.average), y(adPrice), 34);
  const overshoot = Math.max(0, Math.max(avgY, adY) + 17 - (height - margin.bottom - 4))
    - Math.max(0, margin.top + 10 - Math.min(avgY, adY));
  const avgLabelY = avgY - overshoot;
  const adLabelY = adY - overshoot;
  const current = active === null ? null : shown[Math.min(active, shown.length - 1)];

  const pick = (event: PointerEvent<HTMLDivElement>) => {
    const left = event.clientX - event.currentTarget.getBoundingClientRect().left;
    let nearest = 0;
    shown.forEach((month, index) => {
      if (Math.abs(x(month.month) - left) < Math.abs(x(shown[nearest].month) - left)) nearest = index;
    });
    setActive(nearest);
  };

  const onKeyDown = (event: KeyboardEvent<HTMLDivElement>) => {
    if (event.key === "ArrowRight" || event.key === "ArrowLeft") {
      event.preventDefault();
      const next = active === null ? shown.length - 1 : active + (event.key === "ArrowRight" ? 1 : -1);
      setActive(Math.max(0, Math.min(shown.length - 1, next)));
    } else if (event.key === "Escape") {
      setActive(null);
    }
  };

  const describe = `Line chart of the average asking price each month of the ${history.vehicle}, from ${formatPrice(shown[0].average, currency)} in ${monthName(shown[0].month, true)} to ${formatPrice(latest.average, currency)} in ${monthName(latest.month, true)}. This ad asks ${formatPrice(adPrice, currency)}. Use the left and right arrow keys to read each month.`;

  return (
    <div className="flex flex-col gap-4">
      <div className="flex flex-wrap items-center justify-between gap-3">
        {ranges.length > 1 ? (
          <div role="group" aria-label="Time range" className="inline-flex border">
            {ranges.map((option) => (
              <button key={option.value} type="button" aria-pressed={range === option.value}
                onClick={() => { setRange(option.value); setActive(null); }}
                className="h-[34px] border-r px-3.5 text-[0.8125rem] font-semibold text-muted-foreground last:border-r-0 aria-pressed:bg-foreground aria-pressed:text-background">
                {option.label}
              </button>
            ))}
          </div>
        ) : <span />}
        <ul className="flex flex-wrap gap-4 text-[0.8125rem] text-muted-foreground" aria-label="Key">
          <li className="flex items-center gap-2"><span aria-hidden className="h-0.5 w-[18px] bg-chart" />Monthly average</li>
          <li className="flex items-center gap-2"><span aria-hidden className="h-2.5 w-[18px] bg-chart/15" />Middle half of asking prices</li>
          <li className="flex items-center gap-2"><span aria-hidden className="size-2.5 rounded-full bg-foreground ring-2 ring-card" />{history.adLive ? "This ad" : "This ad asked"}</li>
        </ul>
      </div>

      <div ref={plot} role="img" aria-label={describe} tabIndex={0} onPointerMove={pick} onPointerLeave={() => setActive(null)}
        onKeyDown={onKeyDown} onBlur={() => setActive(null)}
        className="relative h-[260px] touch-pan-y outline-none focus-visible:outline-2 focus-visible:outline-offset-4 focus-visible:outline-ring sm:h-[340px]">
        {width > 0 && (
          <svg viewBox={`0 0 ${width} ${height}`} className="block size-full overflow-visible" aria-hidden>
            <g className="stroke-chart-grid">
              {gridlines.map((value) => <line key={value} x1={margin.left} x2={width - margin.right} y1={y(value)} y2={y(value)} />)}
            </g>
            <g className="fill-muted-foreground text-[11px] font-medium tabular-nums">
              {gridlines.map((value) => (
                <text key={value} x={margin.left - 10} y={y(value) + 4} textAnchor="end">{formatPriceShort(value, currency)}</text>
              ))}
              {ticks.map((tick, index) => (
                <text key={tick} x={x(tick)} y={height - 8} textAnchor={index === 0 && ticks.length > 1 && x(tick) - margin.left < 30 ? "start" : "middle"}>
                  {tick.endsWith("-01") || index === 0 || every >= 6 ? monthName(tick) : shortMonth(tick)}
                </text>
              ))}
            </g>
            {runs(shown).map((run) => (
              <g key={run[0].month}>
                {run.length > 1 ? (
                  <>
                    <polygon className="fill-chart/10"
                      points={[...run.map((m) => `${x(m.month)},${y(m.high)}`), ...[...run].reverse().map((m) => `${x(m.month)},${y(m.low)}`)].join(" ")} />
                    <polyline className="fill-none stroke-chart" strokeWidth={2} strokeLinejoin="round" strokeLinecap="round"
                      points={run.map((m) => `${x(m.month)},${y(m.average)}`).join(" ")} />
                  </>
                ) : (
                  <>
                    <line className="stroke-chart/25" strokeWidth={6} x1={x(run[0].month)} x2={x(run[0].month)} y1={y(run[0].high)} y2={y(run[0].low)} />
                    <circle className="fill-chart" r={3} cx={x(run[0].month)} cy={y(run[0].average)} />
                  </>
                )}
              </g>
            ))}
            <circle className="fill-chart stroke-card" strokeWidth={2} r={5} cx={x(latest.month)} cy={y(latest.average)} />
            <circle className="fill-foreground stroke-card" strokeWidth={2} r={5} cx={x(latest.month)} cy={y(adPrice)} />
            <g className="text-xs tabular-nums">
              <text x={x(latest.month) + 12} y={avgLabelY - 2} className="fill-foreground font-semibold">{formatPriceShort(latest.average, currency)}</text>
              <text x={x(latest.month) + 12} y={avgLabelY + 13} className="fill-muted-foreground">average</text>
              <text x={x(latest.month) + 12} y={adLabelY + 2} className="fill-foreground font-semibold">{formatPriceShort(adPrice, currency)}</text>
              <text x={x(latest.month) + 12} y={adLabelY + 17} className="fill-muted-foreground">{history.adLive ? "this ad" : "asked"}</text>
            </g>
            {current && (
              <>
                <line className="stroke-muted-foreground" x1={x(current.month)} x2={x(current.month)} y1={margin.top} y2={height - margin.bottom} />
                <circle className="fill-chart stroke-card" strokeWidth={2} r={5} cx={x(current.month)} cy={y(current.average)} />
              </>
            )}
          </svg>
        )}
        {current && <Tooltip month={current} currency={currency} left={x(current.month)} width={width} />}
      </div>
    </div>
  );
}

function Tooltip({ month, currency, left, width }: { month: PriceHistoryMonth; currency: string; left: number; width: number }) {
  const box = useRef<HTMLDivElement>(null);
  const [boxWidth, setBoxWidth] = useState(200);
  useEffect(() => {
    if (box.current) setBoxWidth(box.current.offsetWidth);
  }, [month]);
  const place = left + 14 + boxWidth > width ? left - 14 - boxWidth : left + 14;
  return (
    <div ref={box} aria-hidden style={{ left: Math.max(0, place) }}
      className={cn("night pointer-events-none absolute top-2 grid min-w-[190px] gap-0.5 px-3 py-2.5 text-[0.8125rem] shadow-xl outline outline-white/10")}>
      <span className="caps text-muted-foreground">{monthName(month.month, true)}</span>
      <b className="text-[1.05rem] tracking-[-0.01em] tabular-nums">{formatPrice(month.average, currency)}</b>
      <span className="flex items-center gap-2 text-[#c9c7c0]"><span className="h-0.5 w-3 bg-chart" /> Average asking price</span>
      <span className="tabular-nums">Middle half {formatPriceShort(month.low, currency)} to {formatPriceShort(month.high, currency)}</span>
      <span>{month.ads} {month.ads === 1 ? "ad" : "ads"} that month</span>
    </div>
  );
}
