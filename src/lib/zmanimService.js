import { getZmanimJson } from "kosher-zmanim";
import tzlookup from "tz-lookup";
import { Geolocation } from "@capacitor/geolocation";
import { getHebrewDateInfo } from "./hebrewDateService";

function withTimeout(promise, ms, errorMsg) {
  return Promise.race([
    promise,
    new Promise((_, reject) =>
      setTimeout(() => reject(new Error(errorMsg || "Request timed out")), ms)
    ),
  ]);
}

// Maps our app's zman keys to kosher-zmanim's output keys.
// Verified against a live kosher-zmanim run before shipping this list.
const KZ_KEY_MAP = {
  alosBaalHatanya: "AlosBaalHatanya",
  alotHaShachar: "AlosHashachar",
  misheyakirMachmir: "Misheyakir11Point5Degrees",
  misheyakir: "Misheyakir10Point2Degrees",
  sunrise: "Sunrise",
  sofZmanShmaBaalHatanya: "SofZmanShmaBaalHatanya",
  sofZmanShmaMGA: "SofZmanShmaMGA",
  sofZmanShma: "SofZmanShmaGRA",
  sofZmanTfilaBaalHatanya: "SofZmanTfilaBaalHatanya",
  sofZmanTfillaMGA: "SofZmanTfilaMGA",
  sofZmanTfilla: "SofZmanTfilaGRA",
  chatzot: "Chatzos",
  chatzotNight: "SolarMidnight",
  minchaGedolaBaalHatanya: "MinchaGedolaBaalHatanya",
  minchaGedola: "MinchaGedola",
  minchaKetanaBaalHatanya: "MinchaKetanaBaalHatanya",
  minchaKetana: "MinchaKetana",
  plagHaminchaBaalHatanya: "PlagHaminchaBaalHatanya",
  plagHaMincha: "PlagHamincha",
  candleLighting: "CandleLighting",
  sunset: "Sunset",
  tzeit85deg: "TzaisGeonim8Point5Degrees",
  tzaisBaalHatanya: "TzaisBaalHatanya",
  tzeit7083deg: "TzaisGeonim7Point083Degrees",
  tzeit72min: "Tzais72",
};

export function calculateZmanim(lat, lng, date) {
  const timeZoneId = tzlookup(lat, lng);
  const result = getZmanimJson({
    date,
    timeZoneId,
    locationName: "",
    latitude: lat,
    longitude: lng,
    elevation: 0,
    complexZmanim: true,
  });

  const raw = result?.Zmanim || {};
  const times = {};

  for (const [ourKey, kzKey] of Object.entries(KZ_KEY_MAP)) {
    const val = raw[kzKey];
    times[ourKey] = val && val !== "N/A" ? val : null;
  }

  // Bein Hashmashos is inherently a range (sunset -> tzais), not a single
  // instant, and kosher-zmanim has no dedicated Chabad-specific value for
  // it. As a transparent default (not a psak), we show the midpoint of
  // the transition window between Sunset and Tzais (Baal HaTanya).
  if (times.sunset && times.tzaisBaalHatanya) {
    const sunsetMs = new Date(times.sunset).getTime();
    const tzaisMs = new Date(times.tzaisBaalHatanya).getTime();
    times.beinHaShmashos = new Date((sunsetMs + tzaisMs) / 2).toISOString();
  } else {
    times.beinHaShmashos = null;
  }

  return { times, timeZoneId };
}

export async function fetchZmanim(lat, lng, date) {
  // Kept async for compatibility with existing callers, but this is now a
  // pure local calculation - no network request, works fully offline.
  const { times } = calculateZmanim(lat, lng, date);
  return { times };
}

export async function fetchHebrewDate(date) {
  try {
    return getHebrewDateInfo(date);
  } catch {
    return null;
  }
}

export async function fetchAllData(lat, lng, date) {
  const { times } = calculateZmanim(lat, lng, date);
  const calData = await fetchHebrewDate(date);
  return {
    times,
    hebrewDateRaw: calData?.hebrew || null,
    omerDay: calData?.omer || null,
    calData,
  };
}

// Geocoding still needs the network - there's no offline city/zip database
// bundled here. This only affects city search / GPS reverse-lookup naming,
// not zmanim calculation itself, which is fully offline above.

export async function geocodeCity(query) {
  const trimmed = query.trim();
  const isZip = /^\d{5}(-\d{4})?$/.test(trimmed);
  const countryParam = isZip ? "&countrycodes=us" : "";
  const url = `https://nominatim.openstreetmap.org/search?format=json&q=${encodeURIComponent(trimmed)}&limit=5${countryParam}`;
  const res = await withTimeout(
    fetch(url, { headers: { "User-Agent": "ZmanimApp/1.0" } }),
    8000, "City search timed out"
  );
  if (!res.ok) throw new Error("Geocoding failed");
  const results = await res.json();
  if (!results.length) throw new Error("Location not found. Please try a different city or zip code.");
  const usResult = results.find(r => r.display_name.includes("United States")) || results[0];
  return {
    lat: parseFloat(usResult.lat),
    lng: parseFloat(usResult.lon),
    name: usResult.display_name.split(",").slice(0, 2).join(",").trim(),
  };
}

export async function reverseGeocode(lat, lng) {
  const url = `https://nominatim.openstreetmap.org/reverse?format=json&lat=${lat}&lon=${lng}`;
  try {
    const res = await withTimeout(
      fetch(url, { headers: { "User-Agent": "ZmanimApp/1.0" } }),
      8000, "Reverse geocode timed out"
    );
    if (!res.ok) return `${lat.toFixed(3)}, ${lng.toFixed(3)}`;
    const data = await res.json();
    const parts = [];
    if (data.address) {
      const locality =
        data.address.city ||
        data.address.town ||
        data.address.village ||
        data.address.suburb ||
        data.address.county;
      if (locality) parts.push(locality);
      const isUS = data.address.country_code === "us";
      if (isUS && data.address.state) parts.push(data.address.state);
      else if (!isUS && data.address.country) parts.push(data.address.country);
    }
    return parts.length > 0 ? parts.join(", ") : `${lat.toFixed(3)}, ${lng.toFixed(3)}`;
  } catch {
    return `${lat.toFixed(3)}, ${lng.toFixed(3)}`;
  }
}

async function attemptPosition(options) {
  const pos = await Geolocation.getCurrentPosition(options);
  return { lat: pos.coords.latitude, lng: pos.coords.longitude };
}

export async function getCurrentPosition(forceFresh = false) {
  const perm = await Geolocation.checkPermissions();
  if (perm.location !== "granted" && perm.coarseLocation !== "granted") {
    const requested = await Geolocation.requestPermissions();
    if (requested.location !== "granted" && requested.coarseLocation !== "granted") {
      throw new Error("Location access denied. Please allow Location for this app in Android Settings.");
    }
  }

  try {
    return await attemptPosition({
      enableHighAccuracy: false,
      timeout: 5000,
      maximumAge: 24 * 60 * 60 * 1000,
    });
  } catch {
    try {
      return await attemptPosition({
        enableHighAccuracy: false,
        timeout: 15000,
        maximumAge: 7 * 24 * 60 * 60 * 1000,
      });
    } catch (err) {
      throw new Error("Could not determine your location. Please enter your city manually.");
    }
  }
}
