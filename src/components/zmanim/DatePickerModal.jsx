import React, { useState } from "react";
import { ChevronLeft, ChevronRight, X } from "lucide-react";
import { format, addDays, subDays, startOfMonth, endOfMonth, startOfWeek, endOfWeek, addWeeks, isSameMonth, isSameDay, isToday } from "date-fns";

function MiniCalendar({ value, onChange }) {
  const [viewMonth, setViewMonth] = useState(value || new Date());

  const start = startOfWeek(startOfMonth(viewMonth));
  const end = endOfWeek(endOfMonth(viewMonth));

  const days = [];
  let d = start;
  while (d <= end) {
    days.push(d);
    d = addDays(d, 1);
  }

  return (
    <div style={{ fontSize: 12 }}>
      {/* Month nav */}
      <div className="flex items-center justify-between mb-1">
        <button
          onClick={() => setViewMonth(m => addDays(startOfMonth(m), -1))}
          className="flex items-center justify-center rounded bg-secondary"
          style={{ minWidth: 32, minHeight: 32 }}
        >
          <ChevronLeft style={{ width: 16, height: 16 }} />
        </button>
        <span className="font-bold" style={{ fontSize: 13 }}>{format(viewMonth, "MMMM yyyy")}</span>
        <button
          onClick={() => setViewMonth(m => addDays(endOfMonth(m), 1))}
          className="flex items-center justify-center rounded bg-secondary"
          style={{ minWidth: 32, minHeight: 32 }}
        >
          <ChevronRight style={{ width: 16, height: 16 }} />
        </button>
      </div>

      {/* Day headers */}
      <div className="grid grid-cols-7 mb-0.5">
        {["Su","Mo","Tu","We","Th","Fr","Sa"].map(d => (
          <div key={d} className="text-center font-semibold text-muted-foreground" style={{ fontSize: 11 }}>{d}</div>
        ))}
      </div>

      {/* Day cells */}
      <div className="grid grid-cols-7 gap-y-0.5">
        {days.map((day, i) => {
          const inMonth = isSameMonth(day, viewMonth);
          const selected = value && isSameDay(day, value);
          const today = isToday(day);
          return (
            <button
              key={i}
              onClick={() => onChange(day)}
              className="flex items-center justify-center rounded"
              style={{
                minHeight: 30,
                fontSize: 12,
                background: selected ? "hsl(var(--primary))" : today ? "hsl(var(--secondary))" : "transparent",
                color: selected ? "hsl(var(--primary-foreground))" : !inMonth ? "hsl(var(--muted-foreground))" : "hsl(var(--foreground))",
                fontWeight: selected ? 700 : today ? 600 : 400,
              }}
            >
              {format(day, "d")}
            </button>
          );
        })}
      </div>
    </div>
  );
}

export default function DatePickerModal({ open, onClose, selectedDate, onDateChange }) {
  const [date, setDate] = useState(selectedDate);

  if (!open) return null;

  const handleSelect = (d) => {
    setDate(d);
    onDateChange(d);
    onClose();
  };

  const handlePrev = () => {
    const d = subDays(date, 1);
    setDate(d);
    onDateChange(d);
    onClose();
  };

  const handleNext = () => {
    const d = addDays(date, 1);
    setDate(d);
    onDateChange(d);
    onClose();
  };

  const handleToday = () => {
    handleSelect(new Date());
  };

  return (
    <div className="fixed inset-0 z-50 bg-background flex flex-col">
      {/* Header */}
      <div className="flex items-center justify-between px-3 py-1 text-white" style={{ background: "linear-gradient(160deg, #1a2e5a 0%, #22386e 100%)", minHeight: 44 }}>
        <h2 className="font-bold" style={{ fontSize: 15 }}>Select Date</h2>
        <button
          onClick={onClose}
          className="flex items-center justify-center rounded bg-white/15"
          style={{ minWidth: 38, minHeight: 38 }}
          aria-label="Close"
        >
          <X style={{ width: 17, height: 17 }} />
        </button>
      </div>

      <div className="px-3 py-2 flex flex-col gap-2">
        {/* Prev / date label / Next */}
        <div className="flex items-center justify-between">
          <button
            onClick={handlePrev}
            className="flex items-center justify-center bg-secondary rounded"
            style={{ minWidth: 40, minHeight: 38 }}
            aria-label="Previous day"
          >
            <ChevronLeft style={{ width: 18, height: 18 }} />
          </button>
          <span className="font-semibold text-foreground" style={{ fontSize: 13 }}>
            {format(date, "EEE, MMM d, yyyy")}
          </span>
          <button
            onClick={handleNext}
            className="flex items-center justify-center bg-secondary rounded"
            style={{ minWidth: 40, minHeight: 38 }}
            aria-label="Next day"
          >
            <ChevronRight style={{ width: 18, height: 18 }} />
          </button>
        </div>

        {/* Mini calendar */}
        <MiniCalendar value={date} onChange={handleSelect} />

        {/* Today button */}
        <button
          onClick={handleToday}
          className="w-full border border-primary text-primary rounded font-semibold"
          style={{ minHeight: 38, fontSize: 13 }}
        >
          Today
        </button>
      </div>
    </div>
  );
}