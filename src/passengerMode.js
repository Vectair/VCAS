/**
 * PassengerMode — user declares they are a passenger (car, train, etc.), not
 * the driver. A persisted boolean that lifts the 5mph interaction lock-out
 * (CONFIG.GPS_HEADING_MIN_SPEED_MPH) for the controls whose lock exists purely
 * as a driver-distraction measure: the LOG panel, the aircraft popup's
 * log/Suppress buttons, USEREP weather reports, and Hybrid's manual tilt.
 *
 * Deliberately does NOT lift locks that exist for a sensor reason rather than
 * a safety one: 3D View and compass calibration rely on the phone's own
 * compass, which GPS course overrides above the same speed threshold.
 *
 * A self-declared honesty setting, like any such toggle — there is no way to
 * verify the user isn't driving.
 */
const PassengerMode = (() => {
  const STORAGE_KEY = "vcas-passenger-mode";
  let _enabled = false;

  function init() {
    try { _enabled = localStorage.getItem(STORAGE_KEY) === "1"; } catch (e) { _enabled = false; }
    return _enabled;
  }

  function isEnabled() { return _enabled; }

  function toggle() {
    _enabled = !_enabled;
    try { localStorage.setItem(STORAGE_KEY, _enabled ? "1" : "0"); } catch (e) { /* ignore */ }
    return _enabled;
  }

  return { init, isEnabled, toggle };
})();

if (typeof module !== "undefined") module.exports = PassengerMode;
