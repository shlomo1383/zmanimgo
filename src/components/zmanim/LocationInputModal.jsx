import React, { useState } from "react";
import { MapPin, Navigation, X } from "lucide-react";

export default function LocationInputModal({ open, onClose, onSubmit, onUseGPS }) {
  const [city, setCity] = useState("");

  if (!open) return null;

  const handleSubmit = (e) => {
    e.preventDefault();
    if (city.trim()) {
      onSubmit(city.trim());
      onClose();
    }
  };

  const handleGPS = () => {
    onUseGPS();
    onClose();
  };

  return (
    <div className="fixed inset-0 z-50 bg-background flex flex-col">
      {/* Header */}
      <div className="flex items-center justify-between px-3 py-1 text-white" style={{ background: "linear-gradient(160deg, #1a2e5a 0%, #22386e 100%)", minHeight: 44 }}>
        <h2 className="font-bold" style={{ fontSize: 15 }}>Set Location</h2>
        <button
          onClick={onClose}
          className="flex items-center justify-center rounded bg-white/15"
          style={{ minWidth: 38, minHeight: 38 }}
          aria-label="Close"
        >
          <X style={{ width: 17, height: 17 }} />
        </button>
      </div>

      <div className="px-3 py-3">
        <form onSubmit={handleSubmit} className="flex flex-col gap-2">
          <label className="block">
            <span className="block font-semibold text-foreground mb-1" style={{ fontSize: 13 }}>
              City or Zip Code
            </span>
            <input
              type="text"
              tabIndex={0}
              placeholder="e.g. Brooklyn, NY or 11213"
              value={city}
              onChange={(e) => setCity(e.target.value)}
              autoFocus
              className="w-full border-2 border-input rounded px-3 bg-background text-foreground"
              style={{ minHeight: 44, fontSize: 15 }}
            />
          </label>

          <button
            type="submit"
            tabIndex={0}
            className="w-full text-white rounded font-semibold flex items-center justify-center gap-2"
            style={{ minHeight: 44, fontSize: 14, background: "linear-gradient(135deg, #1a2e5a 0%, #22386e 100%)" }}
            disabled={!city.trim()}
          >
            <MapPin style={{ width: 17, height: 17 }} />
            Search
          </button>

          <div className="text-center text-muted-foreground" style={{ fontSize: 12 }}>— or —</div>

          <button
            type="button"
            tabIndex={0}
            onClick={handleGPS}
            className="w-full border-2 border-primary text-primary rounded font-semibold flex items-center justify-center gap-2"
            style={{ minHeight: 44, fontSize: 14 }}
          >
            <Navigation style={{ width: 17, height: 17 }} />
            Use My GPS
          </button>
        </form>
      </div>
    </div>
  );
}