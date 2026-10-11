import React, { useMemo } from "react";
import ZmanRow from "./ZmanRow";
import ShabbatBanner from "./ShabbatBanner";
import OmerBanner from "./OmerBanner";
import { format, isToday } from "date-fns";
import { ALL_ZMANIM_CONFIG } from "@/lib/zmanimConfig";

export { ALL_ZMANIM_CONFIG };

function formatTime(isoString) {
  if (!isoString) return null;
  return format(new Date(isoString), "h:mm a");
}

function findNextZman(times, configs) {
  if (!times) return null;
  const now = new Date();
  let closest = null;
  let closestDiff = Infinity;
  for (const config of configs) {
    const val = times[config.key];
    if (!val) continue;
    const diff = new Date(val).getTime() - now.getTime();
    if (diff > 0 && diff < closestDiff) {
      closestDiff = diff;
      closest = config.key;
    }
  }
  return closest;
}

export default function ZmanimList({ times, selectedDate, mainScreenKeys, omerDay }) {
  const visibleConfigs = useMemo(() => {
    return ALL_ZMANIM_CONFIG.filter((z) => mainScreenKeys.includes(z.key));
  }, [mainScreenKeys]);

  const nextZmanKey = useMemo(() => {
    if (!isToday(selectedDate)) return null;
    return findNextZman(times, visibleConfigs);
  }, [times, selectedDate, visibleConfigs]);

  const availableZmanim = useMemo(() => {
    return visibleConfigs.filter((z) => times && times[z.key]);
  }, [visibleConfigs, times]);

  if (!times) return null;

  return (
    <div className="px-3 pt-3 pb-8 space-y-3">
      <ShabbatBanner selectedDate={selectedDate} times={times} />
      <OmerBanner omerDay={omerDay} />
      <div className="card-soft" role="list">
        {availableZmanim.map((z, i) => (
          <ZmanRow
            key={z.key}
            label={z.label}
            time={formatTime(times[z.key])}
            isoTime={times[z.key]}
            isNext={z.key === nextZmanKey}
            isFirst={i === 0}
            isLast={i === availableZmanim.length - 1}
          />
        ))}
      </div>
    </div>
  );
}


