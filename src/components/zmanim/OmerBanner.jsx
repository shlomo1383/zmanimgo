import React from "react";
import { formatOmerCount } from "@/lib/sefiraService";

export default function OmerBanner({ omerDay }) {
  if (!omerDay || omerDay < 1 || omerDay > 49) return null;
  const omer = formatOmerCount(omerDay);
  if (!omer) return null;

  return (
    <div className="bg-secondary border-b-2 border-border px-3 py-3">
      <p className="font-bold text-foreground" style={{ fontSize: 15 }}>
        Today is {omer.day} {omer.day === 1 ? "day" : "days"} of the Omer
      </p>
      <p className="text-muted-foreground" style={{ fontSize: 14 }}>{omer.sefira}</p>
    </div>
  );
}
