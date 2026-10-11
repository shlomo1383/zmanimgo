// Hebrew date and Omer count, calculated locally via @hebcal/core.
// No network required.
import { HDate, gematriya } from "@hebcal/core";

const NISAN = 1;

export function getHebrewDateInfo(date) {
  const hd = new HDate(date);
  const hebrewText = hd.renderGematriya();

  const year = hd.getFullYear();
  const nisan16 = new HDate(16, NISAN, year);
  const dayNum = hd.abs() - nisan16.abs() + 1;
  const omer = dayNum >= 1 && dayNum <= 49 ? dayNum : null;

  return {
    hebrew: hebrewText,
    omer,
  };
}
