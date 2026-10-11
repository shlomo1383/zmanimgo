/**
 * Shabbat start/end times derived from zmanim data
 * Shabbat starts at candle lighting (18 min before shkia on Friday)
 * Shabbat ends at Tzes (Saturday night)
 */
import { format, getDay } from "date-fns";

/**
 * Get day of week: 5 = Friday, 6 = Saturday
 */
export function isFriday(date) {
  return getDay(date) === 5;
}

export function isShabbat(date) {
  return getDay(date) === 6;
}

/**
 * Given a sunset ISO string, return candle lighting time (18 min before)
 */
export function getCandleLighting(sunsetIso) {
  if (!sunsetIso) return null;
  const sunset = new Date(sunsetIso);
  const candleLighting = new Date(sunset.getTime() - 18 * 60 * 1000);
  return candleLighting;
}

/**
 * Format a Date object to "h:mm a"
 */
export function formatShabbatTime(date) {
  if (!date) return null;
  return format(date, "h:mm a");
}