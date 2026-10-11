import React, { useEffect, useState } from "react";
import { isFriday, isShabbat, getCandleLighting, formatShabbatTime } from "@/lib/shabbatService";
import { format } from "date-fns";

function getShabbosDate(date) {
  const d = new Date(date);
  const day = d.getDay();
  if (day === 6) return d;
  if (day === 5) { d.setDate(d.getDate() + 1); return d; }
  return d;
}

async function fetchParshah(date) {
  const shabbosDate = getShabbosDate(date);
  const dateStr = format(shabbosDate, "yyyy-MM-dd");
  const url = `https://www.hebcal.com/hebcal?v=1&cfg=json&start=${dateStr}&end=${dateStr}&maj=on&min=off&mod=off&nx=off&mf=off&ss=off&s=on&c=off`;
  const res = await fetch(url);
  if (!res.ok) return null;
  const data = await res.json();
  const item = (data.items || []).find((i) => i.category === "parashat");
  return item ? item.title.replace("Parashat ", "Parshas ").replace("Parasha ", "Parshas ") : null;
}

export default function ShabbatBanner({ selectedDate, times }) {
  const [parshah, setParshah] = useState(null);

  useEffect(() => {
    if (!times) return;
    if (!isFriday(selectedDate) && !isShabbat(selectedDate)) return;
    fetchParshah(selectedDate).then(setParshah).catch(() => {});
  }, [selectedDate, times]);

  if (!times) return null;
  const friday = isFriday(selectedDate);
  const shabbos = isShabbat(selectedDate);
  if (!friday && !shabbos) return null;

  if (friday) {
    const candleLighting = getCandleLighting(times.sunset);
    return (
      <div style={{ background: "linear-gradient(135deg, #fff7ed, #fef3c7)" }} className="border-b-2 border-amber-300 px-4 py-4">
        <p className="font-bold text-amber-800 leading-tight" style={{ fontSize: 14 }}>
          {parshah || "Erev Shabbos"}
        </p>
        <p className="text-amber-900 mt-1 font-medium" style={{ fontSize: 15 }}>
          Candle Lighting: <strong>{formatShabbatTime(candleLighting)}</strong>
        </p>
        {times.sunset && (
          <p className="text-amber-700 mt-1" style={{ fontSize: 15 }}>
            Shkiah: {formatShabbatTime(new Date(times.sunset))}
          </p>
        )}
      </div>
    );
  }

  if (shabbos) {
    const tzesTime = times.tzeit50min || times.tzaisBaalHatanya || times.tzeit7083deg;
    return (
      <div style={{ background: "linear-gradient(135deg, #eff6ff, #dbeafe)" }} className="border-b-2 border-blue-300 px-4 py-4">
        <p className="font-bold text-blue-800 leading-tight" style={{ fontSize: 14 }}>
          {parshah || "Shabbos Kodesh"}
        </p>
        {tzesTime && (
          <p className="text-blue-900 mt-1 font-medium" style={{ fontSize: 15 }}>
            Shabbos Ends: <strong>{formatShabbatTime(new Date(tzesTime))}</strong>
          </p>
        )}
      </div>
    );
  }

  return null;
}
