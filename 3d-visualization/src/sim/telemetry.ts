export type ViewMode = 'assembled' | 'xray' | 'exploded';
export type TiltDirection = 'left' | 'center' | 'right';

export const MIN_DISTANCE_CM = 1;
export const MAX_DISTANCE_CM = 206;
export const TILT_TRIGGER_DEG = 25;
export const TILT_RELEASE_DEG = 17;
export const STEP_FILTER_MS = 250;
export const TELEMETRY_INTERVAL_MS = 180;
export const SONAR_POLL_INTERVAL_MS = 60;

const CHARGING_SAMPLE_MS = 20;
const CHARGING_SAMPLES = 3;
const CHARGING_PHASE_MS = 60;
const SONAR_PULSE_MS = 40;

export interface SensorInputs {
  distanceCm: number;
  angleDeg: number;
  chargingAdc: number;
}

interface TiltFilter {
  direction: TiltDirection;
  pending: TiltDirection;
  since: number;
}

export function classifyTilt(filter: TiltFilter, angle: number, now: number): TiltFilter {
  const { direction } = filter;
  const candidate = angle >= TILT_TRIGGER_DEG || (direction === 'right' && angle >= TILT_RELEASE_DEG)
    ? 'right'
    : angle <= -TILT_TRIGGER_DEG || (direction === 'left' && angle <= -TILT_RELEASE_DEG)
      ? 'left' : 'center';
  if (candidate === direction || candidate !== filter.pending) {
    return { direction, pending: candidate, since: now };
  }
  return now - filter.since >= STEP_FILTER_MS
    ? { direction: candidate, pending: candidate, since: now }
    : filter;
}

export function sonarPauseMs(distance: number): number {
  if (distance < 1 || distance > 50) return 0;
  return 40 + (Math.max(5, distance) - 5) * 8;
}

export function formatTelemetryPacket(distance: number, direction: TiltDirection): string {
  return `DIST:${distance},DIR:${direction.toUpperCase()}`;
}

export interface CaneSimulation {
  angleDeg: number;
  direction: TiltDirection;
  activeLed: TiltDirection;
  distanceCm: number;
  packet: string | null;
  phoneP1: boolean;
  sonarPauseMs: number;
  d9: boolean;
  motorPulseAt: number;
  charging: boolean;
  chargingPulse: boolean;
}

export const DEFAULT_SENSOR_INPUTS: Readonly<SensorInputs> = {
  distanceCm: 105,
  angleDeg: 0,
  chargingAdc: 0,
};

// A millisecond clock models the sketch loop after its stationary IMU calibration.
// Poll and packet times are nominal. Echo duration and serial transmission do not block this clock.
export class CaneSimulator {
  private inputs = { ...DEFAULT_SENSOR_INPUTS };
  private now: number;
  private nextSonar: number;
  private nextPacket: number;
  private nextCharge: number;
  private tilt: TiltFilter;
  private distance = -1;
  private packet: string | null = null;
  private phoneP1 = false;
  private chargeCount = 0;
  private charging = false;
  private chargePhase = 0;
  private chargePhaseAt = 0;
  private sonarPulse = false;
  private lastToggle: number;
  private d9 = false;
  private motorPulseAt = -Infinity;

  constructor(start = 0) {
    this.now = Math.floor(start);
    this.nextSonar = this.now + SONAR_POLL_INTERVAL_MS;
    this.nextPacket = this.now + TELEMETRY_INTERVAL_MS;
    this.nextCharge = this.now + CHARGING_SAMPLE_MS;
    this.lastToggle = this.now;
    this.tilt = { direction: 'center', pending: 'center', since: this.now };
  }

  updateInputs(inputs: Partial<SensorInputs>, at: number) {
    this.advance(at);
    Object.assign(this.inputs, inputs);
    this.tilt = classifyTilt(this.tilt, this.inputs.angleDeg, this.now);
  }

  advance(at: number): CaneSimulation {
    for (; this.now < Math.floor(at);) {
      this.now++;
      this.step(this.now);
    }
    return this.snapshot();
  }

  snapshot(): CaneSimulation {
    return {
      angleDeg: this.inputs.angleDeg,
      direction: this.tilt.direction,
      activeLed: this.tilt.direction,
      distanceCm: this.distance,
      packet: this.packet,
      phoneP1: this.phoneP1,
      sonarPauseMs: sonarPauseMs(this.distance),
      d9: this.d9,
      motorPulseAt: this.motorPulseAt,
      charging: this.charging,
      chargingPulse: this.chargePhase !== 0,
    };
  }

  private writeD9(high: boolean, now: number) {
    if (high && !this.d9) this.motorPulseAt = now;
    this.d9 = high;
  }

  private step(now: number) {
    this.tilt = classifyTilt(this.tilt, this.inputs.angleDeg, now);
    if (now === this.nextSonar) {
      this.nextSonar += SONAR_POLL_INTERVAL_MS;
      this.distance = this.inputs.distanceCm === -1 ? -1
        : Math.min(MAX_DISTANCE_CM, Math.max(MIN_DISTANCE_CM, Math.trunc(this.inputs.distanceCm)));
    }
    if (now === this.nextPacket) {
      this.nextPacket += TELEMETRY_INTERVAL_MS;
      this.packet = formatTelemetryPacket(this.distance, this.tilt.direction);
      this.phoneP1 = this.distance > 0 && this.distance < 60;
    }
    if (now === this.nextCharge) {
      this.nextCharge += CHARGING_SAMPLE_MS;
      this.chargeCount = Math.max(0, Math.min(CHARGING_SAMPLES,
        this.chargeCount + (this.inputs.chargingAdc > 512 ? 1 : -1)));
      if (this.chargeCount === CHARGING_SAMPLES && !this.charging) {
        this.charging = true;
        this.chargePhase = 1;
        this.chargePhaseAt = now;
        this.writeD9(true, now);
      } else if (this.chargeCount === 0) {
        this.charging = false;
      }
    }
    if (this.chargePhase && now - this.chargePhaseAt >= CHARGING_PHASE_MS) {
      this.chargePhase = (this.chargePhase + 1) % 4;
      this.chargePhaseAt = now;
      this.writeD9(this.chargePhase === 3, now);
      if (this.chargePhase === 0) this.lastToggle = now;
    }
    if (this.chargePhase) return;

    const pause = sonarPauseMs(this.distance);
    if (pause === 0) {
      this.sonarPulse = false;
      this.writeD9(false, now);
    } else if (now - this.lastToggle >= (this.sonarPulse ? SONAR_PULSE_MS : pause)) {
      this.sonarPulse = !this.sonarPulse;
      this.lastToggle = now;
      this.writeD9(this.sonarPulse, now);
    }
  }
}

export function getViewModeTargets(mode: ViewMode) {
  switch (mode) {
    case 'xray': return { explodeTarget: 0, xrayTarget: 1 };
    case 'exploded': return { explodeTarget: 1, xrayTarget: 0.35 };
    case 'assembled': return { explodeTarget: 0, xrayTarget: 0 };
  }
}
