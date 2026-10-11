import React from "react";
import { MapPin, RefreshCw, Calendar, Edit3, Settings } from "lucide-react";
import { format } from "date-fns";

function stripNikudAndBeis(hebrewStr) {
  if (!hebrewStr) return "";
  let s = hebrewStr.replace(/[\u0591-\u05C7]/g, "");
  s = s.replace(/\s\u05D1(\S)/g, " $1");
  return s.trim();
}

export default function ZmanimHeader({
  locationName,
  selectedDate,
  hebrewDate,
  onRefreshLocation,
  onOpenDatePicker,
  onOpenLocationInput,
  onOpenSettings,
  isRefreshing,
}) {
  const glass = { background: "rgba(255,255,255,0.12)", boxShadow: "0 1px 2px rgba(0,0,0,0.15)" };

  return (
    <header style={{ background: "linear-gradient(160deg, #1a2e5a 0%, #22386e 60%, #1c3060 100%)" }} className="text-white px-3 pt-3 pb-3 shadow-lg relative z-10">
      <div className="flex items-center justify-between mb-2">
        <div className="flex-1 text-center">
          <h1 className="font-display font-bold text-white" style={{ fontSize: 19, letterSpacing: 0.5 }} dir="ltr">Zmanim <span style={{ opacity: 0.6, fontWeight: 400 }}>-</span> <span dir="rtl" style={{ unicodeBidi: "isolate" }}>זמנים</span></h1>
        </div>
        <button
          tabIndex={0}
          className="header-btn flex items-center justify-center rounded-lg"
          style={{ minWidth: 40, minHeight: 40, ...glass }}
          onClick={onOpenSettings}
          aria-label="Open settings"
        >
          <Settings style={{ width: 18, height: 18 }} />
        </button>
      </div>

      <div className="flex items-center mb-2">
        <div className="flex items-center min-w-0 flex-1 rounded-lg px-3" style={{ minHeight: 42, marginRight: 8, ...glass }}>
          <MapPin style={{ width: 13, height: 13, flexShrink: 0, opacity: 0.8, marginRight: 6 }} />
          <span className="font-medium text-white" style={{ fontSize: 13 }}>
            {locationName || "Detecting..."}
          </span>
        </div>
        <button
          tabIndex={0}
          className="header-btn flex items-center justify-center rounded-lg shrink-0"
          style={{ minWidth: 42, minHeight: 42, marginRight: 8, ...glass }}
          onClick={onOpenLocationInput}
          aria-label="Enter city"
        >
          <Edit3 style={{ width: 16, height: 16 }} />
        </button>
        <button
          tabIndex={0}
          className="header-btn flex items-center justify-center rounded-lg shrink-0"
          style={{ minWidth: 42, minHeight: 42, ...glass }}
          onClick={onRefreshLocation}
          disabled={isRefreshing}
          aria-label="Refresh location and date"
        >
          <RefreshCw style={{ width: 16, height: 16 }} className={isRefreshing ? "animate-spin" : ""} />
        </button>
      </div>

      <button
        tabIndex={0}
        onClick={onOpenDatePicker}
        className="header-btn w-full rounded-lg px-3 text-left"
        style={{ minHeight: 46, ...glass }}
        aria-label="Change date"
      >
        <div className="flex items-center mb-0.5">
          <Calendar style={{ width: 12, height: 12, opacity: 0.75, marginRight: 6 }} />
          <span className="font-medium text-white" style={{ fontSize: 13 }}>
            {format(selectedDate, "EEE, MMM d, yyyy")}
          </span>
        </div>
        {hebrewDate && (
          <div className="text-yellow-200 font-bold font-display" dir="rtl" style={{ fontSize: 13 }}>
            {stripNikudAndBeis(hebrewDate)}
          </div>
        )}
      </button>
    </header>
  );
}