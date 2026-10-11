import React, { useState, useEffect, useCallback, useRef } from "react";

function getCountdown(isoString) {
  if (!isoString) return null;
  const diff = new Date(isoString).getTime() - Date.now();
  const totalSec = Math.floor(Math.abs(diff) / 1000);
  const h = Math.floor(totalSec / 3600);
  const m = Math.floor((totalSec % 3600) / 60);
  const s = totalSec % 60;
  const past = diff < 0;
  let timeStr = "";
  if (h > 0) timeStr = `${h}h ${m}m`;
  else if (m > 0) timeStr = `${m}m ${s}s`;
  else timeStr = `${s}s`;
  return { timeStr, past };
}

export default function ZmanRow({ label, time, isNext, isoTime, isFirst, isLast }) {
  const [showCountdown, setShowCountdown] = useState(false);
  const [countdown, setCountdown] = useState(null);
  const touchHandledRef = useRef(false);

  useEffect(() => {
    if (!showCountdown || !isoTime) return;
    const update = () => setCountdown(getCountdown(isoTime));
    update();
    const timer = setInterval(update, 1000);
    return () => clearInterval(timer);
  }, [showCountdown, isoTime]);

  const handlePress = useCallback(() => {
    if (!isoTime) return;
    setShowCountdown(v => !v);
    setCountdown(getCountdown(isoTime));
  }, [isoTime]);

  // Mobile WebViews sometimes swallow onClick if the element is inside
  // a scroll container, especially with scroll-snap active. Handling
  // touchend directly guarantees the tap registers. The ref flag stops
  // the click event that usually follows a touchend from firing the
  // press a second time.
  const handleTouchEnd = useCallback((e) => {
    touchHandledRef.current = true;
    handlePress();
    setTimeout(() => { touchHandledRef.current = false; }, 400);
  }, [handlePress]);

  const handleClick = useCallback(() => {
    if (touchHandledRef.current) return;
    handlePress();
  }, [handlePress]);

  const handleKey = useCallback((e) => {
    if (e.key === "Enter" || e.key === " ") {
      e.preventDefault();
      handlePress();
    }
  }, [handlePress]);

  const handleFocus = useCallback((e) => {
    e.currentTarget.scrollIntoView({ block: "nearest", behavior: "smooth" });
  }, []);

  return (
    <div
      tabIndex={0}
      role="listitem"
      aria-label={`${label}: ${time}`}
      className="zman-row"
      onClick={handleClick}
      onTouchEnd={handleTouchEnd}
      onKeyDown={handleKey}
      onFocus={handleFocus}
      style={{
        minHeight: 44,
        display: "flex",
        alignItems: "center",
        justifyContent: "space-between",
        padding: "0 12px",
        borderBottom: isLast ? "none" : "1px solid hsl(var(--border))",
        borderTopLeftRadius: isFirst ? "var(--radius)" : 0,
        borderTopRightRadius: isFirst ? "var(--radius)" : 0,
        borderBottomLeftRadius: isLast ? "var(--radius)" : 0,
        borderBottomRightRadius: isLast ? "var(--radius)" : 0,
        background: isNext ? "hsl(28 70% 50% / 0.10)" : "transparent",
        borderLeft: isNext ? "3px solid hsl(var(--accent))" : "3px solid transparent",
        cursor: "pointer",
        outline: "none",
        touchAction: "manipulation",
      }}
    >
      <span
        style={{
          fontSize: 14,
          fontWeight: isNext ? 700 : 500,
          color: isNext ? "hsl(28 75% 32%)" : "hsl(var(--foreground))",
          overflow: "hidden",
          textOverflow: "ellipsis",
          whiteSpace: "nowrap",
          flex: 1,
          paddingRight: 8,
        }}
      >
        {label}
      </span>
      <div style={{ display: "flex", flexDirection: "column", alignItems: "flex-end", flexShrink: 0 }}>
        <span
          style={{
            fontSize: 15,
            fontWeight: 700,
            color: isNext ? "hsl(28 75% 32%)" : "hsl(var(--primary))",
            fontVariantNumeric: "tabular-nums",
          }}
        >
          {time || "-"}
        </span>
        {isNext && !showCountdown && (
          <span style={{ fontSize: 10, color: "hsl(28 75% 38%)", fontWeight: 600, letterSpacing: 0.5 }}>NEXT</span>
        )}
        {showCountdown && countdown && (
          <span style={{ fontSize: 11, color: "hsl(var(--primary))", fontWeight: 700, fontVariantNumeric: "tabular-nums" }}>
            {countdown.past ? `${countdown.timeStr} ago` : `in ${countdown.timeStr}`}
          </span>
        )}
      </div>
    </div>
  );
}

