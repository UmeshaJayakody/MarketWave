import { Container } from "@/components/ui/container";
import { SectionHeading } from "@/components/ui/headings";
import { formatPrice, formatPriceShort, label } from "@/lib/listings/format";
import { monthName, signedPercent, summarize } from "@/lib/search/price-history";
import { getPriceHistory } from "@/lib/search/server";
import { PriceHistoryChart } from "./price-history-chart";

/**
 * "What a 2023 Genesis GV70 has cost on MarketWave": the monthly average asking price of ads
 * with this ad's spec, from the first one to today, against this ad's price. Nothing when
 * search-service has no history for it (or is down): the ad page works without it.
 */
export async function PriceHistorySection({ adId }: { adId: string }) {
  const history = await getPriceHistory(adId);
  if (!history || history.months.length === 0) return null;
  const { currency } = history;
  const summary = summarize(history);
  const spec = [label(history.fuelType), label(history.transmission)].filter(Boolean).join(", ").toLowerCase();

  const figures = [
    { key: "First listed", value: formatPriceShort(summary.first.average, currency), note: `${monthName(summary.first.month, true)} average` },
    { key: "Since then", value: history.months.length > 1 ? signedPercent(summary.sinceFirst) : "–", note: "to this month's average" },
    {
      key: "Last 12 months",
      value: summary.sinceYearAgo == null ? "–" : signedPercent(summary.sinceYearAgo),
      note: summary.yearAgo ? `from ${monthName(summary.yearAgo.month, true)}` : "History is younger than a year",
    },
    {
      key: history.adLive ? "This ad" : "This ad asked",
      value: Math.abs(summary.adVsLatest) < 0.05 ? "At average" : `${Math.abs(summary.adVsLatest).toFixed(1)}% ${summary.adVsLatest < 0 ? "below" : "above"}`,
      note: `${monthName(summary.latest.month, true)} average`,
    },
  ];

  return (
    <section id="price-history" aria-labelledby="history-title" className="scroll-mt-24 pb-14 sm:pb-20">
      <Container className="flex flex-col gap-6">
        <SectionHeading id="history-title" className="mb-2 md:mb-4" eyebrow="Price history"
          title={<>What a {history.vehicle}<br />has cost on MarketWave.</>}
          aside={`The average asking price each month for vehicles with this ad's spec, from the first one listed in ${monthName(summary.first.month, true)} to today.`} />

        <dl className="grid grid-cols-2 border-t border-l lg:grid-cols-4">
          {figures.map((figure) => (
            <div key={figure.key} className="flex flex-col gap-1 border-r border-b bg-card px-4.5 pt-4.5 pb-4">
              <dt className="caps text-muted-foreground">{figure.key}</dt>
              <dd className="flex flex-col gap-1">
                <span className="text-[clamp(1.4rem,1.1rem+1vw,2rem)] leading-tight font-bold tracking-[-0.03em] tabular-nums">{figure.value}</span>
                <span className="text-[0.8125rem] text-muted-foreground">{figure.note}</span>
              </dd>
            </div>
          ))}
        </dl>

        <div className="flex flex-col gap-4 border bg-card p-4 sm:p-7">
          {history.months.length > 1 ? (
            <PriceHistoryChart history={history} />
          ) : (
            <p className="text-muted-foreground">
              The history starts this month: {summary.latest.ads} {summary.latest.ads === 1 ? "ad" : "ads"} like this one so far,
              averaging {formatPrice(summary.latest.average, currency)}. Check back as more are listed.
            </p>
          )}
          <p className="max-w-3xl text-[0.8125rem] text-muted-foreground">
            Same spec means the same make, model and year, with the same fuel and gearbox: here, the {history.vehicle}
            {spec && <>, {spec}</>}. Each month counts every such ad that was live, at its asking price. Sold prices are not
            public, so asking prices stand in for them.
          </p>
          <details className="group border-t">
            <summary className="flex cursor-pointer list-none items-center justify-between py-3 text-sm font-semibold [&::-webkit-details-marker]:hidden">
              Show the numbers
              <span aria-hidden className="text-xl leading-none font-medium text-primary group-open:rotate-45">+</span>
            </summary>
            <div className="max-h-80 overflow-auto border">
              <table className="w-full min-w-[480px] border-collapse text-[0.8125rem] tabular-nums">
                <thead className="sticky top-0 bg-subtle">
                  <tr className="caps text-left text-muted-foreground">
                    <th scope="col" className="px-3 py-2.5 font-bold">Month</th>
                    <th scope="col" className="px-3 py-2.5 font-bold">Average</th>
                    <th scope="col" className="px-3 py-2.5 font-bold">Middle half</th>
                    <th scope="col" className="px-3 py-2.5 font-bold">Ads</th>
                  </tr>
                </thead>
                <tbody>
                  {[...history.months].reverse().map((month) => (
                    <tr key={month.month} className="border-t">
                      <td className="px-3 py-2">{monthName(month.month, true)}</td>
                      <td className="px-3 py-2">{formatPrice(month.average, currency)}</td>
                      <td className="px-3 py-2">{formatPriceShort(month.low, currency)} to {formatPriceShort(month.high, currency)}</td>
                      <td className="px-3 py-2">{month.ads}</td>
                    </tr>
                  ))}
                </tbody>
              </table>
            </div>
          </details>
        </div>
      </Container>
    </section>
  );
}
