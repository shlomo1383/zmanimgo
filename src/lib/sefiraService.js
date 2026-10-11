/**
 * Sefirat HaOmer helpers - calculated locally, no network.
 * Omer goes from 16 Nisan (day after Pesach) to 5 Sivan (day before Shavuot).
 */
import { gematriya } from "@hebcal/core";
import { getHebrewDateInfo } from "./hebrewDateService";

const OMER_MIDOS = ["", "Chesed", "Gevurah", "Tiferet", "Netzach", "Hod", "Yesod", "Malchut"];

export function formatOmerCount(dayNum) {
  if (!dayNum || dayNum < 1 || dayNum > 49) return null;
  const week = Math.floor((dayNum - 1) / 7) + 1;
  const dayOfWeek = ((dayNum - 1) % 7) + 1;
  const weekLabel = OMER_MIDOS[week];
  const dayLabel = OMER_MIDOS[dayOfWeek];
  const hebrewNum = gematriya(dayNum);
  return {
    day: dayNum,
    hebrew: hebrewNum,
    week,
    dayOfWeek,
    weekLabel,
    dayLabel,
    sefira: dayOfWeek === 7 ? `Malchut she${weekLabel}` : `${dayLabel} she${weekLabel}`,
    display: dayNum === 1 ? "יום אחד לעמר" : `יום ${hebrewNum} לעמר`,
  };
}

export function getOmerCount(date) {
  const { omer } = getHebrewDateInfo(date);
  if (!omer) return null;
  return formatOmerCount(omer);
}
